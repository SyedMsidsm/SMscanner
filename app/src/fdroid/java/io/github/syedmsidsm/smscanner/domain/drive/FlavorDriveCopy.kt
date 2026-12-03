package io.github.syedmsidsm.smscanner.domain.drive

import android.content.Context
import android.content.Intent
import java.io.File

/**
 * F-Droid no-op stub for [DriveCopy] (SPEC 5.4, Block 14 & Block 26).
 * Keeps F-Droid 100% free of Google Play services and network access.
 */
class FlavorDriveCopy(@Suppress("UNUSED_PARAMETER") context: Context) : DriveCopy {

    override val isSupported: Boolean = false

    override suspend fun authorizeInteractive(): DriveAuthOutcome = DriveAuthOutcome.Cancelled

    override suspend fun parseConsentResult(resultCode: Int, data: Intent?): DriveAuthOutcome = DriveAuthOutcome.Cancelled

    override suspend fun uploadBackupFile(
        localFile: File,
        fileName: String,
        keepLast: Int,
        sessionStateFile: File?,
        onProgress: (uploadedBytes: Long, totalBytes: Long) -> Unit,
    ): DriveUploadOutcome = DriveUploadOutcome.Failed("Not supported in F-Droid build", retryable = false)

    override suspend fun revokeAccess(): Boolean = true
}
