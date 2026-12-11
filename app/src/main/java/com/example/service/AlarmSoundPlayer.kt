package com.example.service

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.data.local.AlarmTone
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

/**
 * Generates and plays loud anti-theft siren audio on USAGE_ALARM, manages audio focus,
 * drives high-intensity vibration waveforms, and pulses rear camera flashlight strobe.
 */
class AlarmSoundPlayer(private val context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        vm?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    private var audioTrack: AudioTrack? = null
    private var mediaPlayer: MediaPlayer? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var strobeJob: Job? = null
    private var torchCameraId: String? = null
    private var isPlaying = false

    fun start(
        tone: AlarmTone,
        volumePercent: Int,
        vibrationEnabled: Boolean,
        flashlightEnabled: Boolean,
        scope: CoroutineScope
    ) {
        if (isPlaying) stop()
        isPlaying = true

        requestAlarmAudioFocus()
        applyAlarmStreamVolume(volumePercent)

        when (tone) {
            AlarmTone.SYSTEM_ALARM -> startSystemRingtone()
            else -> startSynthesizedSiren(tone)
        }

        if (vibrationEnabled) {
            startVibration()
        }

        if (flashlightEnabled) {
            startFlashlightStrobe(scope)
        }
    }

    fun stop() {
        isPlaying = false
        runCatching {
            audioTrack?.pause()
            audioTrack?.flush()
            audioTrack?.release()
        }
        audioTrack = null

        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null

        runCatching { vibrator?.cancel() }

        strobeJob?.cancel()
        strobeJob = null
        setTorchSafe(false)

        abandonAlarmAudioFocus()
    }

    private fun requestAlarmAudioFocus() {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(attrs)
            .setAcceptsDelayedFocusGain(false)
            .setOnAudioFocusChangeListener { }
            .build()
        audioFocusRequest = req
        runCatching { audioManager.requestAudioFocus(req) }
    }

    private fun abandonAlarmAudioFocus() {
        audioFocusRequest?.let { req ->
            runCatching { audioManager.abandonAudioFocusRequest(req) }
        }
        audioFocusRequest = null
    }

    private fun applyAlarmStreamVolume(volumePercent: Int) {
        runCatching {
            val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_ALARM)
            val targetVol = ((maxVol * volumePercent.coerceIn(20, 100)) / 100f)
                .toInt()
                .coerceIn(1, maxVol)
            audioManager.setStreamVolume(AudioManager.STREAM_ALARM, targetVol, 0)
        }
    }

    private fun startSystemRingtone() {
        runCatching {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(context, uri)
                isLooping = true
                prepare()
                start()
            }
        }.onFailure {
            startSynthesizedSiren(AlarmTone.SIREN_EMERGENCY)
        }
    }

    private fun startSynthesizedSiren(tone: AlarmTone) {
        val sampleRate = 44_100
        val durationSec = 2
        val totalSamples = sampleRate * durationSec
        val buffer = ShortArray(totalSamples)

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / sampleRate
            val freq = when (tone) {
                AlarmTone.SIREN_EMERGENCY -> {
                    // Alternating 880 Hz / 1320 Hz patrol siren with smooth sweep
                    val phase = (t % 1.0)
                    if (phase < 0.5) 880.0 + 440.0 * (phase * 2.0) else 1320.0 - 440.0 * ((phase - 0.5) * 2.0)
                }
                AlarmTone.SIREN_PULSE -> {
                    // Rapid 4 Hz klaxon burst at 1480 Hz
                    val burst = ((t * 4.0) % 1.0)
                    if (burst < 0.65) 1480.0 else 0.0
                }
                AlarmTone.SIREN_HIGH_PITCH, AlarmTone.SYSTEM_ALARM -> {
                    // Piercing dual-tone 1850 / 2250 Hz
                    if ((t % 0.25) < 0.125) 1850.0 else 2250.0
                }
            }
            val sample = if (freq > 0.0) {
                (sin(2.0 * PI * freq * t) * Short.MAX_VALUE * 0.92).toInt().toShort()
            } else {
                0
            }
            buffer[i] = sample
        }

        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(sampleRate)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()

        val track = AudioTrack.Builder()
            .setAudioAttributes(attrs)
            .setAudioFormat(format)
            .setBufferSizeInBytes(buffer.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        track.write(buffer, 0, buffer.size)
        track.setLoopPoints(0, totalSamples, -1)
        track.play()
        audioTrack = track
    }

    private fun startVibration() {
        val vib = vibrator ?: return
        if (!vib.hasVibrator()) return
        val pattern = longArrayOf(0, 500, 180, 500, 180)
        val effect = VibrationEffect.createWaveform(pattern, 0)
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        @Suppress("DEPRECATION")
        vib.vibrate(effect, attrs)
    }

    private fun startFlashlightStrobe(scope: CoroutineScope) {
        torchCameraId = findFlashCameraId()
        if (torchCameraId == null) return
        strobeJob = scope.launch(Dispatchers.Default) {
            var on = false
            while (isActive && isPlaying) {
                on = !on
                setTorchSafe(on)
                delay(180L)
            }
            setTorchSafe(false)
        }
    }

    private fun findFlashCameraId(): String? {
        return runCatching {
            cameraManager.cameraIdList.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                    chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
            }
        }.getOrNull()
    }

    private fun setTorchSafe(enabled: Boolean) {
        val id = torchCameraId ?: return
        runCatching {
            cameraManager.setTorchMode(id, enabled)
        }
    }
}
