package io.github.syedmsidsm.smscanner.domain.update

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.coroutineContext

/**
 * GitHub-flavor update checker (SPEC Block 12 & S6).
 * Reads only `https://api.github.com/repos/SyedMsidsm/SMscanner/releases` (unauthenticated, zero personal data),
 * downloads the APK & `SHA256SUMS` over HTTPS into private cache, and verifies via [UpdateApkVerifier].
 */
class FlavorUpdateChecker(context: Context) : UpdateChecker {
    private val appContext = context.applicationContext
    override val isSupported: Boolean = true

    override suspend fun checkForUpdate(
        installedVersionCode: Long,
        includePrereleases: Boolean,
    ): ReleaseCandidate? = withContext(Dispatchers.IO) {
        val raw = fetchHttpsText(UpdateReleaseParser.RELEASES_API_URL, maxBytes = 2 * 1024 * 1024)
            ?: return@withContext null
        UpdateReleaseParser.findNewestRelease(raw, installedVersionCode, includePrereleases)
    }

    override suspend fun downloadAndVerify(
        candidate: ReleaseCandidate,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ): UpdateVerifyResult = withContext(Dispatchers.IO) {
        if (!UpdateReleaseParser.isAllowedHttpsUrl(candidate.apkUrl) ||
            !UpdateReleaseParser.isAllowedHttpsUrl(candidate.sha256SumsUrl)
        ) {
            return@withContext UpdateVerifyResult.Rejected(UpdateApkVerifier.REJECT_MESSAGE)
        }
        val updatesDir = File(appContext.cacheDir, "share").apply { mkdirs() }
        val apkFile = File(updatesDir, "smscanner-update-${candidate.versionCode}.apk")
        val tmpFile = File(updatesDir, "smscanner-update-${candidate.versionCode}.apk.tmp")
        try {
            val sumsText = fetchHttpsText(candidate.sha256SumsUrl, maxBytes = 256 * 1024)
                ?: return@withContext UpdateVerifyResult.Rejected(UpdateApkVerifier.REJECT_MESSAGE)
            val expectedHash = UpdateReleaseParser.extractSha256ForFile(sumsText, candidate.apkName)
                ?: return@withContext UpdateVerifyResult.Rejected(UpdateApkVerifier.REJECT_MESSAGE)

            downloadHttpsFile(candidate.apkUrl, tmpFile, candidate.apkSizeBytes, onProgress)
            if (apkFile.exists()) apkFile.delete()
            if (!tmpFile.renameTo(apkFile)) {
                tmpFile.copyTo(apkFile, overwrite = true)
                tmpFile.delete()
            }
            UpdateApkVerifier.verifyDownloadedApk(appContext, apkFile, expectedHash)
        } catch (e: CancellationException) {
            tmpFile.delete()
            apkFile.delete()
            throw e
        } catch (_: Exception) {
            tmpFile.delete()
            apkFile.delete()
            UpdateVerifyResult.Rejected(UpdateApkVerifier.REJECT_MESSAGE)
        }
    }

    private fun openHttpsFollowingRedirects(initialUrl: String): HttpURLConnection {
        var current = initialUrl
        repeat(5) {
            if (!UpdateReleaseParser.isAllowedHttpsUrl(current)) {
                throw IOException("Disallowed update host")
            }
            val conn = (URL(current).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "SMscanner-Android")
            }
            val code = conn.responseCode
            if (code in 301..308) {
                val loc = conn.getHeaderField("Location") ?: throw IOException("Missing redirect location")
                conn.disconnect()
                current = loc
            } else if (code in 200..299) {
                return conn
            } else {
                conn.disconnect()
                throw IOException("HTTP $code")
            }
        }
        throw IOException("Too many redirects")
    }

    private fun fetchHttpsText(url: String, maxBytes: Int): String? = runCatching {
        val conn = openHttpsFollowingRedirects(url)
        try {
            conn.inputStream.use { ins ->
                val out = java.io.ByteArrayOutputStream()
                val buf = ByteArray(8192)
                var total = 0
                while (true) {
                    val n = ins.read(buf)
                    if (n < 0) break
                    total += n
                    if (total > maxBytes) throw IOException("Response too large")
                    out.write(buf, 0, n)
                }
                out.toString(Charsets.UTF_8.name())
            }
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    private suspend fun downloadHttpsFile(
        url: String,
        dest: File,
        fallbackTotal: Long,
        onProgress: (Long, Long) -> Unit,
    ) {
        val conn = openHttpsFollowingRedirects(url)
        try {
            val total = conn.contentLengthLong.takeIf { it > 0L } ?: fallbackTotal
            var downloaded = 0L
            conn.inputStream.use { ins ->
                FileOutputStream(dest).use { fos ->
                    val buf = ByteArray(32_768)
                    while (true) {
                        coroutineContext.ensureActive()
                        val n = ins.read(buf)
                        if (n < 0) break
                        fos.write(buf, 0, n)
                        downloaded += n
                        onProgress(downloaded, total)
                    }
                    fos.flush()
                }
            }
        } finally {
            conn.disconnect()
        }
    }
}
