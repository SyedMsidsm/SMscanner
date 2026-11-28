package io.github.syedmsidsm.smscanner.domain.update

import android.content.Context

/**
 * F-Droid flavor stub: no self-updater and zero network/install permissions (SPEC Block 12).
 */
class FlavorUpdateChecker(@Suppress("UNUSED_PARAMETER") context: Context) : UpdateChecker {
    override val isSupported: Boolean = false

    override suspend fun checkForUpdate(
        installedVersionCode: Long,
        includePrereleases: Boolean,
    ): ReleaseCandidate? = null

    override suspend fun downloadAndVerify(
        candidate: ReleaseCandidate,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ): UpdateVerifyResult = UpdateVerifyResult.Rejected(UpdateApkVerifier.REJECT_MESSAGE)
}
