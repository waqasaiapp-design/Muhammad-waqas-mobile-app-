package com.example.service

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.example.R
import com.example.WaqasGuardApplication
import com.example.data.local.SecurityEventType
import com.example.data.local.SecurityMode
import com.example.ui.alarm.AlarmActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Foreground service responsible for sustaining the loud anti-theft siren, vibration,
 * flashlight strobe, and full-screen alarm alert until owner authentication succeeds.
 */
class AlarmService : Service() {

    companion object {
        const val ACTION_TRIGGER_ALARM = "com.example.action.TRIGGER_ALARM"
        const val ACTION_STOP_ALARM_AUTHENTICATED = "com.example.action.STOP_ALARM_AUTHENTICATED"
        const val ACTION_TEST_ALARM = "com.example.action.TEST_ALARM"
        const val ACTION_STOP_TEST_ALARM = "com.example.action.STOP_TEST_ALARM"

        const val EXTRA_REASON = "extra_reason"
        const val EXTRA_MODE = "extra_mode"
        const val EXTRA_AUTH_METHOD = "extra_auth_method"

        fun triggerAlarmIntent(
            context: Context,
            reason: String,
            mode: SecurityMode?
        ): Intent = Intent(context, AlarmService::class.java).apply {
            action = ACTION_TRIGGER_ALARM
            putExtra(EXTRA_REASON, reason)
            putExtra(EXTRA_MODE, mode?.name)
        }

        fun stopAuthenticatedIntent(
            context: Context,
            authMethod: String
        ): Intent = Intent(context, AlarmService::class.java).apply {
            action = ACTION_STOP_ALARM_AUTHENTICATED
            putExtra(EXTRA_AUTH_METHOD, authMethod)
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var soundPlayer: AlarmSoundPlayer
    private var alarmWakeLock: PowerManager.WakeLock? = null

    override fun onCreate() {
        super.onCreate()
        NotificationChannels.createAll(this)
        soundPlayer = AlarmSoundPlayer(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TRIGGER_ALARM -> {
                val reason = intent.getStringExtra(EXTRA_REASON) ?: "Unauthorized Activity Detected"
                val modeName = intent.getStringExtra(EXTRA_MODE)
                val mode = modeName?.let { runCatching { SecurityMode.valueOf(it) }.getOrNull() }
                startRealAlarm(reason, mode)
            }

            ACTION_STOP_ALARM_AUTHENTICATED -> {
                val authMethod = intent.getStringExtra(EXTRA_AUTH_METHOD) ?: "PIN"
                stopRealAlarm(authMethod)
            }

            ACTION_TEST_ALARM -> {
                startTestAlarmPreview()
            }

            ACTION_STOP_TEST_ALARM -> {
                stopTestAlarmPreview()
            }
        }
        return START_STICKY
    }

    private fun startRealAlarm(reason: String, mode: SecurityMode?) {
        val startedAt = GuardRuntimeState.alarmStartedAtMillis.value ?: System.currentTimeMillis()
        GuardRuntimeState.setTestAlarmPreviewActive(false)
        GuardRuntimeState.setAlarmState(
            active = true,
            reason = reason,
            mode = mode,
            startedAt = startedAt
        )

        val notification = buildAlarmNotification(reason)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NotificationChannels.ALARM_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(NotificationChannels.ALARM_NOTIFICATION_ID, notification)
        }

        acquireShortWakeLock()

        // Launch full-screen alarm screen over lock screen where permitted
        val fullScreenIntent = Intent(this, AlarmActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
            )
        }
        runCatching { startActivity(fullScreenIntent) }

        serviceScope.launch {
            val app = application as WaqasGuardApplication
            val settings = app.preferencesRepository.settingsFlow.first()
            soundPlayer.start(
                tone = settings.alarmTone,
                volumePercent = settings.alarmVolumePercent,
                vibrationEnabled = settings.vibrationEnabled,
                flashlightEnabled = settings.flashlightEnabled,
                scope = serviceScope
            )
            app.eventRepository.logEvent(
                eventType = SecurityEventType.ALARM_STARTED,
                title = "Security Alarm Triggered",
                details = reason,
                mode = mode,
                alarmStartTime = startedAt
            )
        }
    }

    private fun stopRealAlarm(authMethod: String) {
        val startedAt = GuardRuntimeState.alarmStartedAtMillis.value
        val stoppedAt = System.currentTimeMillis()
        val mode = GuardRuntimeState.alarmTriggerMode.value
        val reason = GuardRuntimeState.alarmTriggerReason.value

        soundPlayer.stop()
        releaseWakeLock()
        GuardRuntimeState.setAlarmState(active = false, reason = "", mode = null, startedAt = null)
        GuardRuntimeState.setTestAlarmPreviewActive(false)

        serviceScope.launch {
            val app = application as WaqasGuardApplication
            app.eventRepository.logEvent(
                eventType = SecurityEventType.ALARM_STOPPED,
                title = "Alarm Disarmed by Owner",
                details = if (reason.isNotBlank()) "Stopped '$reason' via $authMethod" else "Stopped via $authMethod",
                mode = mode,
                authMethod = authMethod,
                authSuccess = true,
                alarmStartTime = startedAt,
                alarmStopTime = stoppedAt
            )
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun startTestAlarmPreview() {
        val notification = buildAlarmNotification("Siren Test Preview")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NotificationChannels.ALARM_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(NotificationChannels.ALARM_NOTIFICATION_ID, notification)
        }

        GuardRuntimeState.setTestAlarmPreviewActive(true)
        serviceScope.launch {
            val app = application as WaqasGuardApplication
            val settings = app.preferencesRepository.settingsFlow.first()
            soundPlayer.start(
                tone = settings.alarmTone,
                volumePercent = settings.alarmVolumePercent,
                vibrationEnabled = settings.vibrationEnabled,
                flashlightEnabled = settings.flashlightEnabled,
                scope = serviceScope
            )
            delay(5_000L)
            if (GuardRuntimeState.testAlarmPreviewActive.value && !GuardRuntimeState.alarmActive.value) {
                stopTestAlarmPreview()
            }
        }
    }

    private fun stopTestAlarmPreview() {
        GuardRuntimeState.setTestAlarmPreviewActive(false)
        if (!GuardRuntimeState.alarmActive.value) {
            soundPlayer.stop()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun buildAlarmNotification(reason: String) = NotificationCompat.Builder(
        this,
        NotificationChannels.CHANNEL_ALARM
    )
        .setSmallIcon(R.drawable.ic_stat_shield)
        .setContentTitle(getString(R.string.notif_alarm_title))
        .setContentText(getString(R.string.notif_alarm_body, reason))
        .setCategory(NotificationCompat.CATEGORY_ALARM)
        .setPriority(NotificationCompat.PRIORITY_MAX)
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .setOngoing(true)
        .setAutoCancel(false)
        .setFullScreenIntent(createAlarmPendingIntent(), true)
        .setContentIntent(createAlarmPendingIntent())
        .build()

    private fun createAlarmPendingIntent(): PendingIntent {
        val intent = Intent(this, AlarmActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(
            this,
            201,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun acquireShortWakeLock() {
        runCatching {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            alarmWakeLock?.let { if (it.isHeld) it.release() }
            alarmWakeLock = pm.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "WaqasGuard::AlarmWakeLock"
            ).apply {
                acquire(60_000L)
            }
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            alarmWakeLock?.let { if (it.isHeld) it.release() }
        }
        alarmWakeLock = null
    }

    override fun onDestroy() {
        soundPlayer.stop()
        releaseWakeLock()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
