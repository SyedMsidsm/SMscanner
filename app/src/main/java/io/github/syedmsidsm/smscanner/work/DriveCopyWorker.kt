package io.github.syedmsidsm.smscanner.work

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import androidx.core.app.NotificationCompat
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import io.github.syedmsidsm.smscanner.R
import io.github.syedmsidsm.smscanner.SMscannerApp
import io.github.syedmsidsm.smscanner.domain.drive.DriveUploadOutcome
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Background worker that uploads an automatic backup `.smbackup` file to Google Drive
 * using resumable HTTPS chunks (SPEC Block 26 step 3, S10).
 * - Respects Wi-Fi-only constraint when `driveWifiOnly` is true.
 * - Retries transient network errors via WorkManager while resuming at the exact byte offset.
 * - After 3 failed attempts (or if authorization was revoked), sets `driveCopyFailed = true`
 *   to display the Home red banner ("Copy to Google Drive failed. Tap to try again.").
 */
class DriveCopyWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? SMscannerApp ?: return Result.failure()
        val container = app.container
        if (!container.driveCopy.isSupported) return Result.success()

        val settings = container.settingsRepository.settings.first()
        if (!settings.driveCopy) return Result.success()

        val stagingDir = File(applicationContext.cacheDir, "drive_upload").apply { mkdirs() }
        val sessionStateFile = File(stagingDir, "resumable_session.json")

        val requestedUriStr = inputData.getString(KEY_BACKUP_URI)
        val requestedName = inputData.getString(KEY_FILE_NAME)
        val isManual = inputData.getBoolean(KEY_MANUAL, false)

        val (localFile, fileName) = try {
            prepareLocalBackupFile(
                container = container,
                stagingDir = stagingDir,
                backupUriStr = requestedUriStr,
                preferredFileName = requestedName,
                autoFolderUriStr = settings.autoBackupFolderUri,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            val fails = container.settingsRepository.recordDriveUploadFailure(
                atMs = System.currentTimeMillis(),
                reason = "Could not prepare backup file",
            )
            if (fails >= 3) postFailureNotification()
            return if (!isManual && runAttemptCount < 2) Result.retry() else Result.success()
        }

        return try {
            when (
                val outcome = container.driveCopy.uploadBackupFile(
                    localFile = localFile,
                    fileName = fileName,
                    keepLast = 0, // Keep all backups in Google Drive without pruning
                    sessionStateFile = sessionStateFile,
                )
            ) {
                is DriveUploadOutcome.Uploaded -> {
                    container.settingsRepository.recordDriveUploadSuccess(
                        atMs = System.currentTimeMillis(),
                        sizeBytes = outcome.bytesUploaded,
                    )
                    localFile.delete()
                    sessionStateFile.delete()
                    Result.success()
                }
                DriveUploadOutcome.NeedsSignIn -> {
                    container.settingsRepository.recordDriveUploadFailure(
                        atMs = System.currentTimeMillis(),
                        reason = "Sign in to Google again",
                        forceShowBanner = true,
                    )
                    postFailureNotification()
                    localFile.delete()
                    sessionStateFile.delete()
                    Result.success()
                }
                is DriveUploadOutcome.Failed -> {
                    val shortReason = sanitizeDriveFailureReason(outcome.message, outcome.retryable)
                    val fails = container.settingsRepository.recordDriveUploadFailure(
                        atMs = System.currentTimeMillis(),
                        reason = shortReason,
                    )
                    if (fails >= 3) postFailureNotification()
                    if (!isManual && outcome.retryable && runAttemptCount < 2) {
                        // Keep staged file + sessionStateFile so retry resumes at exact uploaded byte!
                        Result.retry()
                    } else {
                        localFile.delete()
                        Result.success()
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            val fails = container.settingsRepository.recordDriveUploadFailure(
                atMs = System.currentTimeMillis(),
                reason = "Upload interrupted",
            )
            if (fails >= 3) postFailureNotification()
            if (!isManual && runAttemptCount < 2) Result.retry() else Result.success()
        }
    }

    private suspend fun prepareLocalBackupFile(
        container: io.github.syedmsidsm.smscanner.di.AppContainer,
        stagingDir: File,
        backupUriStr: String?,
        preferredFileName: String?,
        autoFolderUriStr: String?,
    ): Pair<File, String> {
        // 1. Copy from explicit SAF backup URI created by AutoBackupWorker
        if (!backupUriStr.isNullOrBlank()) {
            val name = preferredFileName?.takeIf { it.isNotBlank() } ?: defaultBackupFileName()
            val staged = File(stagingDir, name)
            if (staged.exists() && staged.length() > 0L) {
                return staged to name
            }
            val uri = Uri.parse(backupUriStr)
            applicationContext.contentResolver.openInputStream(uri)?.use { ins ->
                staged.outputStream().use { out -> ins.copyTo(out) }
            }
            if (staged.exists() && staged.length() > 0L) {
                return staged to name
            }
        }

        // 2. Find newest automatic backup in the user's auto-backup folder (best effort; fall back to fresh backup)
        if (!autoFolderUriStr.isNullOrBlank()) {
            val fromFolder = runCatching {
                val treeUri = Uri.parse(autoFolderUriStr)
                val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
                val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeDocId)
                var newestName: String? = null
                var newestDocId: String? = null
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
                            val id = cursor.getString(idCol) ?: continue
                            val name = cursor.getString(nameCol) ?: continue
                            if (AutoBackupWorker.AUTO_BACKUP_NAME_REGEX.matches(name)) {
                                if (newestName == null || name > newestName) {
                                    newestName = name
                                    newestDocId = id
                                }
                            }
                        }
                    }
                }
                val foundName = newestName
                val foundId = newestDocId
                if (foundName != null && foundId != null) {
                    val staged = File(stagingDir, foundName)
                    val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, foundId)
                    applicationContext.contentResolver.openInputStream(docUri)?.use { ins ->
                        staged.outputStream().use { out -> ins.copyTo(out) }
                    }
                    if (staged.exists() && staged.length() > 0L) staged to foundName else null
                } else {
                    null
                }
            }.getOrNull()
            if (fromFolder != null) return fromFolder
        }

        // 3. Fallback: create a fresh unencrypted automatic backup directly into staging
        val name = defaultBackupFileName()
        val staged = File(stagingDir, name)
        container.backupManager.writeBackupToUri(Uri.fromFile(staged), password = null)
        return staged to name
    }

    private fun defaultBackupFileName(): String {
        val stamp = SimpleDateFormat("yyyy-MM-dd-HHmm", Locale.US).format(Date())
        return "SMscanner-backup-$stamp.smbackup"
    }

    private fun postFailureNotification() {
        runCatching {
            val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val ch = NotificationChannel(
                    CHANNEL_ID,
                    applicationContext.getString(R.string.drive_copy_title),
                    NotificationManager.IMPORTANCE_DEFAULT,
                )
                nm.createNotificationChannel(ch)
            }
            val notif = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(applicationContext.getString(R.string.drive_failed_notif_title))
                .setContentText(applicationContext.getString(R.string.drive_failed_banner))
                .setAutoCancel(true)
                .build()
            nm.notify(NOTIF_ID, notif)
        }
    }

    companion object {
        const val UNIQUE_UPLOAD = "smscanner_drive_copy_upload"
        const val TAG_WIFI_ONLY = "drive_wifi_only"
        private const val KEY_BACKUP_URI = "backup_uri"
        private const val KEY_FILE_NAME = "file_name"
        private const val KEY_MANUAL = "manual"
        private const val CHANNEL_ID = "smscanner_backup"
        private const val NOTIF_ID = 1002

        internal fun sanitizeDriveFailureReason(raw: String?, retryable: Boolean): String {
            val msg = raw.orEmpty()
            return when {
                msg.contains("storage is full", ignoreCase = true) -> "Google Drive storage is full"
                msg.contains("API is disabled", ignoreCase = true) -> "Google Drive API is disabled"
                retryable -> "Connection problem"
                else -> "Upload failed"
            }
        }

        fun enqueueUpload(
            context: Context,
            backupUri: Uri?,
            fileName: String?,
            wifiOnly: Boolean,
            isManual: Boolean = false,
        ) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
                .build()
            val data = Data.Builder()
                .apply {
                    if (backupUri != null) putString(KEY_BACKUP_URI, backupUri.toString())
                    if (!fileName.isNullOrBlank()) putString(KEY_FILE_NAME, fileName)
                    putBoolean(KEY_MANUAL, isManual)
                }
                .build()
            val req = OneTimeWorkRequestBuilder<DriveCopyWorker>()
                .setConstraints(constraints)
                .setInputData(data)
                .apply { if (wifiOnly) addTag(TAG_WIFI_ONLY) }
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 5, TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork(UNIQUE_UPLOAD, ExistingWorkPolicy.REPLACE, req)
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context.applicationContext).cancelUniqueWork(UNIQUE_UPLOAD)
        }
    }
}
