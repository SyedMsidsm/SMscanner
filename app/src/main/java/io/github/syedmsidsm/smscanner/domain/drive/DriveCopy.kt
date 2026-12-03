package io.github.syedmsidsm.smscanner.domain.drive

import android.content.Intent
import android.content.IntentSender
import java.io.File

/**
 * Flavor-isolated contract for Copy to Google Drive (SPEC 5.4, S10, Block 26).
 * - GitHub flavor implements Google Identity Services (`drive.file` scope ONLY) + Drive REST v3 resumable HTTPS upload.
 * - F-Droid flavor provides a clean no-op stub with zero Google/Play services dependencies and zero network access.
 */
interface DriveCopy {
    val isSupported: Boolean

    suspend fun authorizeInteractive(): DriveAuthOutcome

    suspend fun parseConsentResult(resultCode: Int, data: Intent?): DriveAuthOutcome

    suspend fun uploadBackupFile(
        localFile: File,
        fileName: String,
        keepLast: Int,
        sessionStateFile: File?,
        onProgress: (uploadedBytes: Long, totalBytes: Long) -> Unit = { _, _ -> },
    ): DriveUploadOutcome

    suspend fun revokeAccess(): Boolean

    companion object {
        /** SPEC S10: SMscanner requests ONLY drive.file — sees only files it created. */
        const val DRIVE_FILE_SCOPE = "https://www.googleapis.com/auth/drive.file"
        const val SMSCANNER_FOLDER_NAME = "SMscanner"
    }
}

sealed class DriveAuthOutcome {
    data class Authorized(
        val accountEmail: String?,
    ) : DriveAuthOutcome()

    data class NeedsUserConsent(
        val intentSender: IntentSender,
    ) : DriveAuthOutcome()

    data object Cancelled : DriveAuthOutcome()

    data class Failed(
        val message: String,
    ) : DriveAuthOutcome()
}

sealed class DriveUploadOutcome {
    data class Uploaded(
        val remoteFileId: String,
        val remoteFileName: String,
        val bytesUploaded: Long,
    ) : DriveUploadOutcome()

    data object NeedsSignIn : DriveUploadOutcome()

    data class Failed(
        val message: String,
        val retryable: Boolean,
    ) : DriveUploadOutcome()
}
