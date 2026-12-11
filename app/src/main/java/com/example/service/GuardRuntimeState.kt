package com.example.service

import com.example.data.local.SecurityMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class BleConnectionState {
    DISCONNECTED,
    SCANNING,
    CONNECTING,
    CONNECTED,
    GRACE_COUNTDOWN,
    BLUETOOTH_OFF,
    PERMISSION_REQUIRED
}

data class BleWatchDevice(
    val name: String,
    val address: String,
    val rssi: Int
)

/**
 * Single source of truth for live service, sensor, BLE, and alarm state.
 * Updated strictly by real Android services, sensors, and BluetoothGatt callbacks.
 */
object GuardRuntimeState {

    private val _isMonitoringServiceRunning = MutableStateFlow(false)
    val isMonitoringServiceRunning: StateFlow<Boolean> = _isMonitoringServiceRunning.asStateFlow()

    private val _screenOffActive = MutableStateFlow(false)
    val screenOffActive: StateFlow<Boolean> = _screenOffActive.asStateFlow()

    private val _screenOffCountdownSec = MutableStateFlow(0)
    val screenOffCountdownSec: StateFlow<Int> = _screenOffCountdownSec.asStateFlow()

    private val _trustedScreenOffRemainingSec = MutableStateFlow(0)
    val trustedScreenOffRemainingSec: StateFlow<Int> = _trustedScreenOffRemainingSec.asStateFlow()

    private val _tableMotionActive = MutableStateFlow(false)
    val tableMotionActive: StateFlow<Boolean> = _tableMotionActive.asStateFlow()

    private val _tableMotionCountdownSec = MutableStateFlow(0)
    val tableMotionCountdownSec: StateFlow<Int> = _tableMotionCountdownSec.asStateFlow()

    private val _isMotionCalibrated = MutableStateFlow(false)
    val isMotionCalibrated: StateFlow<Boolean> = _isMotionCalibrated.asStateFlow()

    private val _liveMotionDelta = MutableStateFlow(0f)
    val liveMotionDelta: StateFlow<Float> = _liveMotionDelta.asStateFlow()

    private val _smartwatchActive = MutableStateFlow(false)
    val smartwatchActive: StateFlow<Boolean> = _smartwatchActive.asStateFlow()

    private val _bleConnectionState = MutableStateFlow(BleConnectionState.DISCONNECTED)
    val bleConnectionState: StateFlow<BleConnectionState> = _bleConnectionState.asStateFlow()

    private val _bleGraceRemainingSec = MutableStateFlow(0)
    val bleGraceRemainingSec: StateFlow<Int> = _bleGraceRemainingSec.asStateFlow()

    private val _discoveredBleDevices = MutableStateFlow<List<BleWatchDevice>>(emptyList())
    val discoveredBleDevices: StateFlow<List<BleWatchDevice>> = _discoveredBleDevices.asStateFlow()

    private val _faceVoiceActive = MutableStateFlow(false)
    val faceVoiceActive: StateFlow<Boolean> = _faceVoiceActive.asStateFlow()

    private val _alarmActive = MutableStateFlow(false)
    val alarmActive: StateFlow<Boolean> = _alarmActive.asStateFlow()

    private val _alarmTriggerReason = MutableStateFlow("")
    val alarmTriggerReason: StateFlow<String> = _alarmTriggerReason.asStateFlow()

    private val _alarmTriggerMode = MutableStateFlow<SecurityMode?>(null)
    val alarmTriggerMode: StateFlow<SecurityMode?> = _alarmTriggerMode.asStateFlow()

    private val _alarmStartedAtMillis = MutableStateFlow<Long?>(null)
    val alarmStartedAtMillis: StateFlow<Long?> = _alarmStartedAtMillis.asStateFlow()

    private val _testAlarmPreviewActive = MutableStateFlow(false)
    val testAlarmPreviewActive: StateFlow<Boolean> = _testAlarmPreviewActive.asStateFlow()

    fun setMonitoringServiceRunning(running: Boolean) {
        _isMonitoringServiceRunning.value = running
    }

    fun setScreenOffState(active: Boolean, countdownSec: Int = 0) {
        _screenOffActive.value = active
        _screenOffCountdownSec.value = countdownSec
    }

    fun setTrustedScreenOffRemaining(sec: Int) {
        _trustedScreenOffRemainingSec.value = sec
    }

    fun setTableMotionState(active: Boolean, countdownSec: Int = 0) {
        _tableMotionActive.value = active
        _tableMotionCountdownSec.value = countdownSec
    }

    fun setMotionCalibrated(calibrated: Boolean) {
        _isMotionCalibrated.value = calibrated
    }

    fun setLiveMotionDelta(delta: Float) {
        _liveMotionDelta.value = delta
    }

    fun setSmartwatchActive(active: Boolean) {
        _smartwatchActive.value = active
    }

    fun setBleConnectionState(state: BleConnectionState, graceRemainingSec: Int = 0) {
        _bleConnectionState.value = state
        _bleGraceRemainingSec.value = graceRemainingSec
    }

    fun setDiscoveredBleDevices(devices: List<BleWatchDevice>) {
        _discoveredBleDevices.value = devices
    }

    fun setFaceVoiceActive(active: Boolean) {
        _faceVoiceActive.value = active
    }

    fun setAlarmState(
        active: Boolean,
        reason: String = "",
        mode: SecurityMode? = null,
        startedAt: Long? = null
    ) {
        _alarmActive.value = active
        _alarmTriggerReason.value = reason
        _alarmTriggerMode.value = mode
        _alarmStartedAtMillis.value = startedAt
    }

    fun setTestAlarmPreviewActive(active: Boolean) {
        _testAlarmPreviewActive.value = active
    }

    fun resetMonitoringFlags() {
        _isMonitoringServiceRunning.value = false
        _screenOffActive.value = false
        _screenOffCountdownSec.value = 0
        _trustedScreenOffRemainingSec.value = 0
        _tableMotionActive.value = false
        _tableMotionCountdownSec.value = 0
        _isMotionCalibrated.value = false
        _liveMotionDelta.value = 0f
        _smartwatchActive.value = false
        _faceVoiceActive.value = false
    }
}
