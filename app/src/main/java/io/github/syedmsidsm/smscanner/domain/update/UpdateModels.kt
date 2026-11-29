package io.github.syedmsidsm.smscanner.domain.update

import java.io.File

data class ReleaseCandidate(
    val tagName: String,
    val versionName: String,
    val versionCode: Long,
    val notesPlainText: String,
    val apkName: String,
    val apkUrl: String,
    val apkSizeBytes: Long,
    val sha256SumsUrl: String,
    val isPrerelease: Boolean,
)

sealed interface UpdateVerifyResult {
    data class Verified(val apkFile: File) : UpdateVerifyResult
    data class Rejected(val reason: String) : UpdateVerifyResult
}

/**
 * Flavor-specific update checker: implemented on `github`, disabled no-op on `fdroid` (SPEC Block 12).
 */
interface UpdateChecker {
    val isSupported: Boolean

    suspend fun checkForUpdate(
        installedVersionCode: Long,
        includePrereleases: Boolean,
    ): ReleaseCandidate?

    suspend fun downloadAndVerify(
        candidate: ReleaseCandidate,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ): UpdateVerifyResult
}
