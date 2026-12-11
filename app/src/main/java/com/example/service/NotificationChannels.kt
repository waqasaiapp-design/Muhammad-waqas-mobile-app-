package com.example.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import com.example.R

object NotificationChannels {
    const val CHANNEL_MONITORING = "waqas_guard_monitoring"
    const val CHANNEL_ALARM = "waqas_guard_alarm"
    const val CHANNEL_SYSTEM = "waqas_guard_system"

    const val MONITORING_NOTIFICATION_ID = 1001
    const val ALARM_NOTIFICATION_ID = 1002
    const val BOOT_RESUME_NOTIFICATION_ID = 1003

    fun createAll(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val monitoringChannel = NotificationChannel(
            CHANNEL_MONITORING,
            context.getString(R.string.channel_monitoring_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.channel_monitoring_desc)
            setShowBadge(false)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        }

        val alarmChannel = NotificationChannel(
            CHANNEL_ALARM,
            context.getString(R.string.channel_alarm_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.channel_alarm_desc)
            enableVibration(true)
            setBypassDnd(true)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            setSound(
                null,
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
        }

        val systemChannel = NotificationChannel(
            CHANNEL_SYSTEM,
            context.getString(R.string.channel_system_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.channel_system_desc)
        }

        manager.createNotificationChannel(monitoringChannel)
        manager.createNotificationChannel(alarmChannel)
        manager.createNotificationChannel(systemChannel)
    }
}
