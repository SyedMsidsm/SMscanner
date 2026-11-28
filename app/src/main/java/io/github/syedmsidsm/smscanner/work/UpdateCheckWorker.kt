package io.github.syedmsidsm.smscanner.work

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import io.github.syedmsidsm.smscanner.BuildConfig
import io.github.syedmsidsm.smscanner.MainActivity
import io.github.syedmsidsm.smscanner.R
import io.github.syedmsidsm.smscanner.SMscannerApp
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/**
 * Daily background update checker for the GitHub flavor only (SPEC Block 12 step 1).
 * No-op on F-Droid or when `updateCheck` is off.
 */
class UpdateCheckWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? SMscannerApp ?: return Result.success()
        val container = app.container
        if (!container.updateChecker.isSupported) return Result.success()

        val settings = container.settingsRepository.settings.first()
        if (!settings.updateCheck) return Result.success()

        val candidate = container.updateChecker.checkForUpdate(
            installedVersionCode = BuildConfig.VERSION_CODE.toLong(),
            includePrereleases = settings.testVersions,
        )
        container.settingsRepository.recordUpdateCheck(System.currentTimeMillis())

        if (candidate != null) {
            postUpdateNotification(candidate.versionName)
        }
        return Result.success()
    }

    private fun postUpdateNotification(versionName: String) {
        runCatching {
            val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val ch = NotificationChannel(
                    CHANNEL_ID,
                    applicationContext.getString(R.string.settings_online_title),
                    NotificationManager.IMPORTANCE_DEFAULT,
                )
                nm.createNotificationChannel(ch)
            }
            val openIntent = Intent(applicationContext, MainActivity::class.java).apply {
                putExtra(EXTRA_OPEN_UPDATES, true)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            val pi = PendingIntent.getActivity(
                applicationContext,
                NOTIF_ID,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val notif = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(applicationContext.getString(R.string.update_notif_title, versionName))
                .setContentText(applicationContext.getString(R.string.update_notif_body))
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build()
            nm.notify(NOTIF_ID, notif)
        }
    }

    companion object {
        const val EXTRA_OPEN_UPDATES = "open_updates"
        private const val UNIQUE_NAME = "smscanner_daily_update_check"
        private const val CHANNEL_ID = "smscanner_updates"
        private const val NOTIF_ID = 1002

        fun schedule(context: Context, enabled: Boolean) {
            val wm = WorkManager.getInstance(context.applicationContext)
            if (!enabled) {
                wm.cancelUniqueWork(UNIQUE_NAME)
                return
            }
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val req = PeriodicWorkRequestBuilder<UpdateCheckWorker>(24, TimeUnit.HOURS)
                .setConstraints(constraints)
                .build()
            wm.enqueueUniquePeriodicWork(UNIQUE_NAME, ExistingPeriodicWorkPolicy.UPDATE, req)
        }
    }
}
