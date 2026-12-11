package com.example.receiver

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.WaqasGuardApplication
import com.example.service.NotificationChannels
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Handles device reboot cleanly without violating Android 14+ foreground service restrictions.
 * If the user enabled post-restart protection, resets stale runtime flags and posts a high-priority
 * resume prompt so the owner can re-arm protection safely.
 */
class BootCompletedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as? WaqasGuardApplication ?: return@launch
                val settings = app.preferencesRepository.settingsFlow.first()
                if (settings.autoStartOnBoot && settings.anyModeArmed) {
                    // Clear armed state until owner taps resume or service starts legitimately
                    // so dashboard never displays fake active status.
                    app.preferencesRepository.disarmAllModes()

                    NotificationChannels.createAll(context)
                    val openIntent = PendingIntent.getActivity(
                        context,
                        301,
                        Intent(context, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        },
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    val notification = NotificationCompat.Builder(
                        context,
                        NotificationChannels.CHANNEL_SYSTEM
                    )
                        .setSmallIcon(R.drawable.ic_stat_shield)
                        .setContentTitle(context.getString(R.string.notif_boot_resume_title))
                        .setContentText(context.getString(R.string.notif_boot_resume_body))
                        .setContentIntent(openIntent)
                        .setAutoCancel(true)
                        .setPriority(NotificationCompat.PRIORITY_HIGH)
                        .build()

                    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                    nm.notify(NotificationChannels.BOOT_RESUME_NOTIFICATION_ID, notification)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
