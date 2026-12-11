package com.example.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.WaqasGuardApplication
import java.util.concurrent.TimeUnit

/**
 * Deferrable WorkManager task strictly for periodic security log retention cleanup.
 * Never used as a substitute for Foreground Services during live monitoring.
 */
class SecurityHealthWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? WaqasGuardApplication ?: return Result.success()
        app.eventRepository.pruneOlderThanDays(90)
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "waqas_guard_log_maintenance"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<SecurityHealthWorker>(24, TimeUnit.HOURS)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}
