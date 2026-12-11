package com.example.service

import android.app.KeyguardManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.WaqasGuardApplication
import com.example.data.local.SecurityEventType
import com.example.data.local.SecurityMode
import com.example.data.preferences.GuardSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Primary continuous foreground monitoring service for:
 * 1) Screen-Off & Unauthorized Lock-State Protection
 * 2) Table & Movement Anti-Theft (SensorManager accelerometer)
 * 3) Smartwatch BLE Connection Protection
 * 4) Face & Voice Biometric Protection status
 */
class SecurityMonitorService : Service() {

    companion object {
        const val ACTION_SYNC_MODES = "com.example.action.SYNC_MODES"
        const val ACTION_ACTIVATE_TRUSTED_WINDOW = "com.example.action.TRUSTED_WINDOW"
        const val ACTION_RECALIBRATE_MOTION = "com.example.action.RECALIBRATE_MOTION"
        const val ACTION_TEST_MOTION_TRIGGER = "com.example.action.TEST_MOTION_TRIGGER"
        const val ACTION_BLE_SCAN = "com.example.action.BLE_SCAN"
        const val ACTION_BLE_STOP_SCAN = "com.example.action.BLE_STOP_SCAN"
        const val ACTION_BLE_CONNECT = "com.example.action.BLE_CONNECT"
        const val ACTION_BLE_DISCONNECT = "com.example.action.BLE_DISCONNECT"
        const val ACTION_TEST_BLE_DISCONNECT = "com.example.action.TEST_BLE_DISCONNECT"
        const val ACTION_STOP_MONITORING = "com.example.action.STOP_MONITORING"

        const val EXTRA_BLE_ADDRESS = "extra_ble_address"
        const val EXTRA_BLE_NAME = "extra_ble_name"

        fun startAction(context: Context, action: String, extras: (Intent.() -> Unit)? = null) {
            val intent = Intent(context, SecurityMonitorService::class.java).apply {
                this.action = action
                extras?.invoke(this)
            }
            ContextCompat.startForegroundService(context, intent)
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var motionController: MotionMonitorController
    private lateinit var bleController: BleWatchMonitorController
    private lateinit var keyguardManager: KeyguardManager
    private lateinit var powerManager: PowerManager

    private var screenOffCountdownJob: Job? = null
    private var tableCountdownJob: Job? = null
    private var trustedWindowJob: Job? = null
    private var keyguardPollJob: Job? = null

    private var screenReceiverRegistered = false
    private var screenOffArmedReady = false
    private var tableMotionArmedReady = false
    private var lastObservedKeyguardLocked = false
    private var lastScreenEventMillis = 0L

    private var currentSettings = GuardSettings()

    private val screenEventReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    handleUnexpectedScreenOrLockEvent(
                        type = SecurityEventType.SCREEN_OFF,
                        reason = "Unexpected Screen-Off / Power Button Lock Detected"
                    )
                }

                Intent.ACTION_SCREEN_ON -> {
                    val locked = keyguardManager.isKeyguardLocked
                    if (locked && !lastObservedKeyguardLocked) {
                        handleUnexpectedScreenOrLockEvent(
                            type = SecurityEventType.LOCK_STATE,
                            reason = "Device Locked While Screen-Off Protection Active"
                        )
                    }
                    lastObservedKeyguardLocked = locked
                }

                Intent.ACTION_USER_PRESENT -> {
                    lastObservedKeyguardLocked = false
                    serviceScope.launch {
                        val app = application as WaqasGuardApplication
                        app.eventRepository.logEvent(
                            eventType = SecurityEventType.LOCK_STATE,
                            title = "Screen Unlocked (User Present)",
                            details = "System USER_PRESENT broadcast received.",
                            mode = SecurityMode.SCREEN_OFF
                        )
                    }
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        NotificationChannels.createAll(this)
        keyguardManager = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager

        motionController = MotionMonitorController(this) { delta ->
            if (tableMotionArmedReady && !GuardRuntimeState.alarmActive.value) {
                triggerSecurityAlarm(
                    type = SecurityEventType.MOVEMENT_ALERT,
                    mode = SecurityMode.TABLE_MOTION,
                    title = "Unauthorized Movement Detected",
                    reason = "Phone lifted or displaced (motion delta %.2f m/s²)".format(delta)
                )
            }
        }

        bleController = BleWatchMonitorController(this, serviceScope) { devName, address ->
            if (currentSettings.smartwatchArmed && !GuardRuntimeState.alarmActive.value) {
                triggerSecurityAlarm(
                    type = SecurityEventType.SMARTWATCH_DISCONNECT,
                    mode = SecurityMode.SMARTWATCH,
                    title = "Smartwatch Disconnected",
                    reason = "BLE connection lost with $devName ($address) beyond grace period"
                )
            }
        }

        registerScreenReceiver()
        GuardRuntimeState.setMonitoringServiceRunning(true)

        serviceScope.launch {
            val app = application as WaqasGuardApplication
            app.preferencesRepository.settingsFlow
                .distinctUntilChanged()
                .collect { settings ->
                    applySettings(settings)
                }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureForegroundNotification()

        when (intent?.action) {
            ACTION_ACTIVATE_TRUSTED_WINDOW -> activateTrustedScreenOffWindow()
            ACTION_RECALIBRATE_MOTION -> motionController.recalibrate()
            ACTION_TEST_MOTION_TRIGGER -> {
                triggerSecurityAlarm(
                    type = SecurityEventType.MOVEMENT_ALERT,
                    mode = SecurityMode.TABLE_MOTION,
                    title = "Motion Sensor Test Alert",
                    reason = "Manual Table & Movement Anti-Theft test trigger"
                )
            }

            ACTION_BLE_SCAN -> bleController.startScan()
            ACTION_BLE_STOP_SCAN -> bleController.stopScan()
            ACTION_BLE_CONNECT -> {
                val addr = intent.getStringExtra(EXTRA_BLE_ADDRESS) ?: currentSettings.smartwatchAddress
                val name = intent.getStringExtra(EXTRA_BLE_NAME) ?: currentSettings.smartwatchName
                bleController.connectAndMonitor(
                    address = addr,
                    name = name,
                    graceSeconds = currentSettings.smartwatchGracePeriodSec,
                    armed = currentSettings.smartwatchArmed
                )
            }

            ACTION_BLE_DISCONNECT -> bleController.disconnect()
            ACTION_TEST_BLE_DISCONNECT -> {
                triggerSecurityAlarm(
                    type = SecurityEventType.SMARTWATCH_DISCONNECT,
                    mode = SecurityMode.SMARTWATCH,
                    title = "Smartwatch Disconnect Test Alert",
                    reason = "Manual Smartwatch Protection disconnect test trigger"
                )
            }

            ACTION_STOP_MONITORING -> {
                stopAllMonitoringAndSelf()
            }
        }

        return START_STICKY
    }

    private fun applySettings(newSettings: GuardSettings) {
        val prev = currentSettings
        currentSettings = newSettings

        // 1) Screen-Off & Lock Protection
        if (newSettings.screenOffArmed && !prev.screenOffArmed) {
            startScreenOffArming(newSettings.screenOffArmingDelaySec)
        } else if (!newSettings.screenOffArmed) {
            screenOffCountdownJob?.cancel()
            screenOffCountdownJob = null
            screenOffArmedReady = false
            keyguardPollJob?.cancel()
            keyguardPollJob = null
            GuardRuntimeState.setScreenOffState(active = false, countdownSec = 0)
        }

        // 2) Table & Movement Anti-Theft
        if (newSettings.tableMotionArmed && !prev.tableMotionArmed) {
            startTableMotionArming(newSettings.tableArmingDelaySec, newSettings.motionSensitivity)
        } else if (newSettings.tableMotionArmed && prev.tableMotionArmed) {
            motionController.updateSensitivity(newSettings.motionSensitivity)
        } else if (!newSettings.tableMotionArmed) {
            tableCountdownJob?.cancel()
            tableCountdownJob = null
            tableMotionArmedReady = false
            motionController.stop()
            GuardRuntimeState.setTableMotionState(active = false, countdownSec = 0)
        }

        // 3) Smartwatch BLE Protection
        GuardRuntimeState.setSmartwatchActive(newSettings.smartwatchArmed)
        bleController.updateArmedState(
            armed = newSettings.smartwatchArmed,
            graceSeconds = newSettings.smartwatchGracePeriodSec
        )
        if (newSettings.smartwatchArmed &&
            !prev.smartwatchArmed &&
            newSettings.smartwatchAddress.isNotBlank() &&
            GuardRuntimeState.bleConnectionState.value != BleConnectionState.CONNECTED
        ) {
            bleController.connectAndMonitor(
                address = newSettings.smartwatchAddress,
                name = newSettings.smartwatchName,
                graceSeconds = newSettings.smartwatchGracePeriodSec,
                armed = true
            )
        }

        // 4) Face & Voice Protection
        GuardRuntimeState.setFaceVoiceActive(newSettings.faceVoiceArmed)

        updateForegroundNotification(newSettings)

        // Stop foreground service automatically if no mode is armed and no BLE scan/connection is active
        val bleBusy = GuardRuntimeState.bleConnectionState.value == BleConnectionState.SCANNING ||
            GuardRuntimeState.bleConnectionState.value == BleConnectionState.CONNECTED ||
            GuardRuntimeState.bleConnectionState.value == BleConnectionState.CONNECTING
        if (!newSettings.anyModeArmed && !bleBusy && !GuardRuntimeState.alarmActive.value) {
            // Keep brief check in case user triggered a one-shot BLE scan
            serviceScope.launch {
                delay(500L)
                val latest = (application as WaqasGuardApplication).preferencesRepository.settingsFlow.first()
                val stillBleBusy = GuardRuntimeState.bleConnectionState.value == BleConnectionState.SCANNING ||
                    GuardRuntimeState.bleConnectionState.value == BleConnectionState.CONNECTED ||
                    GuardRuntimeState.bleConnectionState.value == BleConnectionState.CONNECTING
                if (!latest.anyModeArmed && !stillBleBusy && !GuardRuntimeState.alarmActive.value) {
                    stopAllMonitoringAndSelf()
                }
            }
        }
    }

    private fun startScreenOffArming(delaySec: Int) {
        screenOffCountdownJob?.cancel()
        screenOffArmedReady = false
        lastObservedKeyguardLocked = keyguardManager.isKeyguardLocked

        screenOffCountdownJob = serviceScope.launch {
            if (delaySec > 0) {
                for (sec in delaySec downTo 1) {
                    if (!isActive) return@launch
                    GuardRuntimeState.setScreenOffState(active = false, countdownSec = sec)
                    delay(1_000L)
                }
            }
            screenOffArmedReady = true
            lastObservedKeyguardLocked = keyguardManager.isKeyguardLocked
            GuardRuntimeState.setScreenOffState(active = true, countdownSec = 0)
            startKeyguardWatcher()
        }
    }

    private fun startKeyguardWatcher() {
        keyguardPollJob?.cancel()
        keyguardPollJob = serviceScope.launch {
            while (isActive && screenOffArmedReady && currentSettings.screenOffArmed) {
                val locked = keyguardManager.isKeyguardLocked
                val interactive = powerManager.isInteractive
                if (!lastObservedKeyguardLocked && (locked || !interactive)) {
                    handleUnexpectedScreenOrLockEvent(
                        type = if (!interactive) SecurityEventType.SCREEN_OFF else SecurityEventType.LOCK_STATE,
                        reason = if (!interactive) {
                            "Unexpected Screen-Off Detected"
                        } else {
                            "Unauthorized Device Lock State Detected"
                        }
                    )
                }
                lastObservedKeyguardLocked = locked
                delay(900L)
            }
        }
    }

    private fun activateTrustedScreenOffWindow() {
        val windowSec = currentSettings.trustedScreenOffWindowSec.coerceIn(5, 60)
        trustedWindowJob?.cancel()
        trustedWindowJob = serviceScope.launch {
            for (sec in windowSec downTo 1) {
                if (!isActive) return@launch
                GuardRuntimeState.setTrustedScreenOffRemaining(sec)
                delay(1_000L)
            }
            GuardRuntimeState.setTrustedScreenOffRemaining(0)
            lastObservedKeyguardLocked = keyguardManager.isKeyguardLocked
        }
    }

    private fun handleUnexpectedScreenOrLockEvent(type: SecurityEventType, reason: String) {
        if (!currentSettings.screenOffArmed || !screenOffArmedReady) return
        if (GuardRuntimeState.trustedScreenOffRemainingSec.value > 0) {
            serviceScope.launch {
                val app = application as WaqasGuardApplication
                app.eventRepository.logEvent(
                    eventType = type,
                    title = "Trusted Screen-Off Allowed",
                    details = "Screen turned off inside owner's trusted lock window.",
                    mode = SecurityMode.SCREEN_OFF
                )
            }
            return
        }
        val now = System.currentTimeMillis()
        if (now - lastScreenEventMillis < 1_500L) return
        lastScreenEventMillis = now

        if (!GuardRuntimeState.alarmActive.value) {
            triggerSecurityAlarm(
                type = type,
                mode = SecurityMode.SCREEN_OFF,
                title = "Screen-Off / Lock Breach",
                reason = reason
            )
        }
    }

    private fun startTableMotionArming(delaySec: Int, sensitivity: Float) {
        tableCountdownJob?.cancel()
        tableMotionArmedReady = false
        tableCountdownJob = serviceScope.launch {
            if (delaySec > 0) {
                for (sec in delaySec downTo 1) {
                    if (!isActive) return@launch
                    GuardRuntimeState.setTableMotionState(active = false, countdownSec = sec)
                    delay(1_000L)
                }
            }
            tableMotionArmedReady = true
            GuardRuntimeState.setTableMotionState(active = true, countdownSec = 0)
            motionController.start(sensitivity)
        }
    }

    private fun triggerSecurityAlarm(
        type: SecurityEventType,
        mode: SecurityMode,
        title: String,
        reason: String
    ) {
        serviceScope.launch {
            val app = application as WaqasGuardApplication
            app.eventRepository.logEvent(
                eventType = type,
                title = title,
                details = reason,
                mode = mode
            )
        }
        val intent = AlarmService.triggerAlarmIntent(this, reason, mode)
        ContextCompat.startForegroundService(this, intent)
    }

    private fun registerScreenReceiver() {
        if (screenReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        ContextCompat.registerReceiver(
            this,
            screenEventReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        screenReceiverRegistered = true
    }

    private fun ensureForegroundNotification() {
        val notification = buildMonitoringNotification(currentSettings)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NotificationChannels.MONITORING_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NotificationChannels.MONITORING_NOTIFICATION_ID, notification)
        }
    }

    private fun updateForegroundNotification(settings: GuardSettings) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        nm.notify(NotificationChannels.MONITORING_NOTIFICATION_ID, buildMonitoringNotification(settings))
    }

    private fun buildMonitoringNotification(settings: GuardSettings): android.app.Notification {
        val activeLabels = buildList {
            if (settings.screenOffArmed) add(getString(R.string.mode_screen_off_short))
            if (settings.tableMotionArmed) add(getString(R.string.mode_table_move_short))
            if (settings.smartwatchArmed) add(getString(R.string.mode_smartwatch_short))
            if (settings.faceVoiceArmed) add(getString(R.string.mode_face_voice_short))
        }.ifEmpty { listOf("Standby") }.joinToString(" • ")

        val contentIntent = PendingIntent.getActivity(
            this,
            100,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val trustedIntent = PendingIntent.getService(
            this,
            101,
            Intent(this, SecurityMonitorService::class.java).apply {
                action = ACTION_ACTIVATE_TRUSTED_WINDOW
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(this, NotificationChannels.CHANNEL_MONITORING)
            .setSmallIcon(R.drawable.ic_stat_shield)
            .setContentTitle(getString(R.string.notif_monitoring_title))
            .setContentText(getString(R.string.notif_monitoring_body, activeLabels))
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)

        if (settings.screenOffArmed) {
            builder.addAction(
                0,
                getString(R.string.notif_trusted_pause_btn),
                trustedIntent
            )
        }
        return builder.build()
    }

    private fun stopAllMonitoringAndSelf() {
        screenOffCountdownJob?.cancel()
        tableCountdownJob?.cancel()
        trustedWindowJob?.cancel()
        keyguardPollJob?.cancel()
        motionController.stop()
        bleController.disconnect()
        GuardRuntimeState.resetMonitoringFlags()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        if (screenReceiverRegistered) {
            runCatching { unregisterReceiver(screenEventReceiver) }
            screenReceiverRegistered = false
        }
        motionController.stop()
        bleController.disconnect()
        GuardRuntimeState.resetMonitoringFlags()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
