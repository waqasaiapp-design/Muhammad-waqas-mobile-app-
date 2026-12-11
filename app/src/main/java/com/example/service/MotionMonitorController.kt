package com.example.service

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Monitors real Android accelerometer readings to detect unauthorized lifting, tilting,
 * or displacement while filtering out minor surface vibrations.
 */
class MotionMonitorController(
    context: Context,
    private val onMotionTriggered: (deltaMagnitude: Float) -> Unit
) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val accelerometer: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private var isMonitoring = false
    private var sensitivity = 0.55f

    private var calibrationSamples = 0
    private var sumX = 0f
    private var sumY = 0f
    private var sumZ = 0f
    private var baselineX = 0f
    private var baselineY = 0f
    private var baselineZ = SensorManager.GRAVITY_EARTH
    private var calibrated = false

    private var sustainedExceedCount = 0
    private var lastTriggerMillis = 0L

    fun hasAccelerometer(): Boolean = accelerometer != null

    fun start(sensitivity: Float) {
        this.sensitivity = sensitivity.coerceIn(0.1f, 1.0f)
        resetCalibration()
        if (accelerometer != null && !isMonitoring) {
            isMonitoring = true
            sensorManager.registerListener(
                this,
                accelerometer,
                SensorManager.SENSOR_DELAY_UI
            )
        }
    }

    fun updateSensitivity(sensitivity: Float) {
        this.sensitivity = sensitivity.coerceIn(0.1f, 1.0f)
    }

    fun recalibrate() {
        resetCalibration()
    }

    fun stop() {
        if (isMonitoring) {
            isMonitoring = false
            sensorManager.unregisterListener(this)
        }
        GuardRuntimeState.setMotionCalibrated(false)
        GuardRuntimeState.setLiveMotionDelta(0f)
    }

    private fun resetCalibration() {
        calibrationSamples = 0
        sumX = 0f
        sumY = 0f
        sumZ = 0f
        calibrated = false
        sustainedExceedCount = 0
        GuardRuntimeState.setMotionCalibrated(false)
        GuardRuntimeState.setLiveMotionDelta(0f)
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (!isMonitoring || event.sensor.type != Sensor.TYPE_ACCELEROMETER) return
        val x = event.values[0]
        val y = event.values[1]
        val z = event.values[2]

        if (!calibrated) {
            sumX += x
            sumY += y
            sumZ += z
            calibrationSamples++
            if (calibrationSamples >= CALIBRATION_SAMPLE_TARGET) {
                baselineX = sumX / calibrationSamples
                baselineY = sumY / calibrationSamples
                baselineZ = sumZ / calibrationSamples
                calibrated = true
                GuardRuntimeState.setMotionCalibrated(true)
            }
            return
        }

        val dx = x - baselineX
        val dy = y - baselineY
        val dz = z - baselineZ
        val vectorDelta = sqrt(dx * dx + dy * dy + dz * dz)
        val totalMagDelta = abs(sqrt(x * x + y * y + z * z) - sqrt(baselineX * baselineX + baselineY * baselineY + baselineZ * baselineZ))
        val effectiveDelta = maxOf(vectorDelta, totalMagDelta)

        GuardRuntimeState.setLiveMotionDelta(effectiveDelta)

        val threshold = thresholdForSensitivity(sensitivity)
        if (effectiveDelta >= threshold) {
            sustainedExceedCount++
            // Require 3 consecutive samples above threshold to reject single micro-vibrations
            if (sustainedExceedCount >= 3) {
                val now = System.currentTimeMillis()
                if (now - lastTriggerMillis > 2_000L) {
                    lastTriggerMillis = now
                    onMotionTriggered(effectiveDelta)
                }
            }
        } else {
            sustainedExceedCount = (sustainedExceedCount - 1).coerceAtLeast(0)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    companion object {
        private const val CALIBRATION_SAMPLE_TARGET = 15

        fun thresholdForSensitivity(sensitivity: Float): Float {
            // 0.1 (low sensitivity) -> 3.4 m/s^2, 1.0 (high sensitivity) -> 0.6 m/s^2
            val clamped = sensitivity.coerceIn(0.1f, 1.0f)
            return 3.4f - (clamped - 0.1f) * (2.8f / 0.9f)
        }
    }
}
