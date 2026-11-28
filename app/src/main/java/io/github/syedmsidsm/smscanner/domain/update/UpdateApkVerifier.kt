package io.github.syedmsidsm.smscanner.domain.update

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest
import java.util.Locale

data class ApkVerificationMetadata(
    val packageName: String,
    val versionCode: Long,
    val certSha256HexSet: Set<String>,
)

/**
 * Verifies a downloaded update APK against all 4 checks in SPEC S6:
 *  (a) SHA-256 matches `SHA256SUMS`
 *  (b) packageName == installed packageName
 *  (c) signing certificate equals installed app's signing certificate
 *  (d) versionCode > installedVersionCode
 */
object UpdateApkVerifier {

    const val REJECT_MESSAGE = "This update couldn't be checked, so it wasn't installed."

    fun computeSha256Hex(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { fis ->
            val buf = ByteArray(65_536)
            while (true) {
                val n = fis.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    /**
     * Pure S6 verification logic (unit-testable without Android framework).
     */
    fun verifyMetadata(
        actualSha256Hex: String,
        expectedSha256Hex: String,
        apkMeta: ApkVerificationMetadata,
        installedMeta: ApkVerificationMetadata,
    ): Boolean {
        val hashOk = MessageDigest.isEqual(
            actualSha256Hex.lowercase(Locale.ROOT).toByteArray(Charsets.UTF_8),
            expectedSha256Hex.lowercase(Locale.ROOT).toByteArray(Charsets.UTF_8),
        )
        if (!hashOk) return false
        if (apkMeta.packageName != installedMeta.packageName) return false
        if (apkMeta.versionCode <= installedMeta.versionCode) return false
        if (installedMeta.certSha256HexSet.isEmpty() || apkMeta.certSha256HexSet.isEmpty()) return false
        return apkMeta.certSha256HexSet == installedMeta.certSha256HexSet
    }

    fun verifyDownloadedApk(
        context: Context,
        apkFile: File,
        expectedSha256Hex: String,
    ): UpdateVerifyResult {
        if (!apkFile.exists() || apkFile.length() == 0L) {
            return UpdateVerifyResult.Rejected(REJECT_MESSAGE)
        }
        val ok = runCatching {
            val actualHash = computeSha256Hex(apkFile)
            val installed = readInstalledMetadata(context) ?: return@runCatching false
            val archive = readArchiveMetadata(context, apkFile) ?: return@runCatching false
            verifyMetadata(actualHash, expectedSha256Hex, archive, installed)
        }.getOrDefault(false)

        return if (ok) {
            UpdateVerifyResult.Verified(apkFile)
        } else {
            apkFile.delete()
            UpdateVerifyResult.Rejected(REJECT_MESSAGE)
        }
    }

    private fun readInstalledMetadata(context: Context): ApkVerificationMetadata? {
        val pm = context.packageManager
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
        }
        return extractMetadata(info)
    }

    private fun readArchiveMetadata(context: Context, apkFile: File): ApkVerificationMetadata? {
        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
        val info = pm.getPackageArchiveInfo(apkFile.absolutePath, flags) ?: return null
        return extractMetadata(info)
    }

    private fun extractMetadata(info: PackageInfo): ApkVerificationMetadata {
        val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            info.versionCode.toLong()
        }
        val sigBytes: List<ByteArray> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val si = info.signingInfo
            val sigs = when {
                si == null -> emptyArray()
                si.hasMultipleSigners() -> si.apkContentsSigners
                else -> si.signingCertificateHistory
            }
            sigs.map { it.toByteArray() }
        } else {
            @Suppress("DEPRECATION")
            info.signatures?.map { it.toByteArray() }.orEmpty()
        }
        val certHashes = sigBytes.map { bytes ->
            MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        }.toSet()
        return ApkVerificationMetadata(
            packageName = info.packageName,
            versionCode = versionCode,
            certSha256HexSet = certHashes,
        )
    }
}
