package io.github.syedmsidsm.smscanner.work

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import androidx.core.app.NotificationCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import io.github.syedmsidsm.smscanner.R
import io.github.syedmsidsm.smscanner.SMscannerApp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Weekly automatic backup worker (SPEC Block 10 step 7):
 * - Runs when storage and battery aren't low; skips if nothing changed since lastBackupAt (unless forced)
 * - Writes `SMscanner-backup-yyyy-MM-dd-HHmm.smbackup` into the user's persisted SAF tree folder
 * - Keeps the last 3 automatic backups (deleting only files matching our exact automatic backup name pattern)
 * - On failure: sets `autoBackupFailed = true` (shows Home red banner) and posts a notification
 */
class AutoBackupWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? SMscannerApp ?: return Result.failure()
        val container = app.container
        val settings = container.settingsRepository.settings.first()
        val force = inputData.getBoolean(KEY_FORCE, false)

        if (!force && !settings.autoBackup) return Result.success()
        val folderUriStr = settings.autoBackupFolderUri
        if (folderUriStr.isNullOrBlank()) {
            onFailure(container)
            return Result.success()
        }

        if (!force && !container.backupManager.hasChangesSince(settings.lastBackupAt)) {
            return Result.success()
        }

        return try {
            val treeUri = Uri.parse(folderUriStr)
            val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocId)
            val stamp = SimpleDateFormat("yyyy-MM-dd-HHmm", Locale.US).format(Date())
            val fileName = "SMscanner-backup-$stamp.smbackup"
            val childUri = DocumentsContract.createDocument(
                applicationContext.contentResolver,
                parentDocUri,
                "application/octet-stream",
                fileName,
            ) ?: throw IllegalStateException("Could not create backup file in chosen folder")

            container.backupManager.writeBackupToUri(childUri, password = null)
            if (settings.autoBackupKeep > 0) {
                pruneOldAutomaticBackups(treeUri, treeDocId, keep = settings.autoBackupKeep)
            }
            if (container.driveCopy.isSupported && settings.driveCopy) {
                DriveCopyWorker.enqueueUpload(
                    context = applicationContext,
                    backupUri = childUri,
                    fileName = fileName,
                    wifiOnly = settings.driveWifiOnly,
                )
            }
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onFailure(container)
            Result.success()
        }
    }

    private suspend fun onFailure(container: io.github.syedmsidsm.smscanner.di.AppContainer) {
        container.settingsRepository.setAutoBackupFailed(true)
        postFailureNotification()
    }

    private fun pruneOldAutomaticBackups(treeUri: Uri, treeDocId: String, keep: Int) {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeDocId)
        val matching = mutableListOf<Pair<String, String>>() // (displayName, documentId)
        applicationContext.contentResolver.query(
            childrenUri,
            arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            ),
            null,
            null,
            null,
        )?.use { cursor ->
            val idCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            if (idCol >= 0 && nameCol >= 0) {
                while (cursor.moveToNext()) {
                    val docId = cursor.getString(idCol) ?: continue
                    val name = cursor.getString(nameCol) ?: continue
                    if (AUTO_BACKUP_NAME_REGEX.matches(name)) {
                        matching += name to docId
                    }
                }
            }
        }
        // Sort newest-first by timestamped filename and delete older ones beyond keep
        val toDelete = matching.sortedByDescending { it.first }.drop(keep)
        for ((_, docId) in toDelete) {
            runCatching {
                val uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                DocumentsContract.deleteDocument(applicationContext.contentResolver, uri)
            }
        }
    }

    private fun postFailureNotification() {
        runCatching {
            val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val ch = NotificationChannel(
                    CHANNEL_ID,
                    applicationContext.getString(R.string.backup_auto_title),
                    NotificationManager.IMPORTANCE_DEFAULT,
                )
                nm.createNotificationChannel(ch)
            }
            val notif = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(applicationContext.getString(R.string.backup_failed_notif_title))
                .setContentText(applicationContext.getString(R.string.backup_failed_banner))
                .setAutoCancel(true)
                .build()
            nm.notify(NOTIF_ID, notif)
        }
    }

    companion object {
        private const val UNIQUE_PERIODIC = "smscanner_auto_backup"
        private const val UNIQUE_FORCE = "smscanner_auto_backup_now"
        private const val KEY_FORCE = "force"
        private const val CHANNEL_ID = "smscanner_backup"
        private const val NOTIF_ID = 1001
        val AUTO_BACKUP_NAME_REGEX = Regex("^SMscanner-backup-\\d{4}-\\d{2}-\\d{2}-\\d{4}\\.smbackup$")

        fun schedule(
            context: Context,
            enabled: Boolean,
            dayOfWeek: Int = 7,
            hour: Int = 3,
            minute: Int = 0,
        ) {
            val wm = WorkManager.getInstance(context.applicationContext)
            if (!enabled) {
                wm.cancelUniqueWork(UNIQUE_PERIODIC)
                return
            }
            val delayMs = computeInitialDelayMs(dayOfWeek, hour, minute)
            val constraints = Constraints.Builder()
                .setRequiresStorageNotLow(true)
                .setRequiresBatteryNotLow(true)
                .build()
            val req = PeriodicWorkRequestBuilder<AutoBackupWorker>(7, TimeUnit.DAYS)
                .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                .setConstraints(constraints)
                .build()
            wm.enqueueUniquePeriodicWork(UNIQUE_PERIODIC, ExistingPeriodicWorkPolicy.UPDATE, req)
        }

        fun computeInitialDelayMs(dayOfWeek: Int, hour: Int, minute: Int, nowMs: Long = System.currentTimeMillis()): Long {
            val cal = java.util.Calendar.getInstance().apply { timeInMillis = nowMs }
            // Convert ISO day (1=Mon..7=Sun) to Calendar day (Calendar.SUNDAY=1 .. SATURDAY=7)
            val targetCalDay = if (dayOfWeek == 7) java.util.Calendar.SUNDAY else dayOfWeek + 1
            cal.set(java.util.Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            cal.set(java.util.Calendar.MINUTE, minute.coerceIn(0, 59))
            cal.set(java.util.Calendar.SECOND, 0)
            cal.set(java.util.Calendar.MILLISECOND, 0)
            var daysAhead = (targetCalDay - cal.get(java.util.Calendar.DAY_OF_WEEK) + 7) % 7
            if (daysAhead == 0 && cal.timeInMillis <= nowMs) {
                daysAhead = 7
            }
            cal.add(java.util.Calendar.DAY_OF_YEAR, daysAhead)
            return (cal.timeInMillis - nowMs).coerceAtLeast(0L)
        }

        fun runNow(context: Context) {
            val req = OneTimeWorkRequestBuilder<AutoBackupWorker>()
                .setInputData(Data.Builder().putBoolean(KEY_FORCE, true).build())
                .build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork(UNIQUE_FORCE, ExistingWorkPolicy.REPLACE, req)
        }
    }
}
