package io.github.syedmsidsm.smscanner.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import io.github.syedmsidsm.smscanner.SMscannerApp
import java.util.concurrent.TimeUnit

/**
 * Daily background cleanup that permanently purges recycle-bin documents older than 30 days (SPEC Block 7 step 6, S1).
 */
class TrashPurgeWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? SMscannerApp ?: return Result.failure()
        val cutoffMs = System.currentTimeMillis() - RETENTION_MS
        app.container.documentRepository.purgeExpiredTrash(cutoffMs)
        return Result.success()
    }

    companion object {
        const val RETENTION_DAYS = 30L
        const val RETENTION_MS = RETENTION_DAYS * 24L * 60L * 60L * 1000L
        private const val WORK_NAME = "smscanner_trash_purge_daily"

        fun scheduleDaily(context: Context) {
            val req = PeriodicWorkRequestBuilder<TrashPurgeWorker>(24, TimeUnit.HOURS).build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, req)
        }
    }
}
