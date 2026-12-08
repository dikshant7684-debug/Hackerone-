package com.example.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.BountyPulseApplication
import com.example.notifications.NotificationHelper
import java.util.concurrent.TimeUnit

class HackerOneSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val app = applicationContext as BountyPulseApplication
        val syncResult = app.repository.syncAll(fromBackground = true)
        return syncResult.fold(
            onSuccess = { result ->
                if (result.newAlertsToNotify.isNotEmpty()) {
                    NotificationHelper.dispatchAlerts(applicationContext, result.newAlertsToNotify)
                }
                Result.success()
            },
            onFailure = {
                if (runAttemptCount < 3) Result.retry() else Result.failure()
            }
        )
    }

    companion object {
        private const val WORK_NAME = "hackerone_background_radar"

        fun schedulePeriodicSync(context: Context, intervalMinutes: Long) {
            val safeInterval = intervalMinutes.coerceAtLeast(15L)
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = PeriodicWorkRequestBuilder<HackerOneSyncWorker>(
                safeInterval,
                TimeUnit.MINUTES
            )
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }
    }
}
