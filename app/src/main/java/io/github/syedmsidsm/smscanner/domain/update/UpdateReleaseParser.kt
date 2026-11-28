package io.github.syedmsidsm.smscanner.domain.update

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.URI
import java.util.Locale

@Serializable
private data class GhReleaseDto(
    @SerialName("tag_name") val tagName: String = "",
    val name: String = "",
    val body: String? = null,
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val assets: List<GhAssetDto> = emptyList(),
)

@Serializable
private data class GhAssetDto(
    val name: String = "",
    val size: Long = 0L,
    @SerialName("browser_download_url") val downloadUrl: String = "",
)

/**
 * Pure parser and URL validator for GitHub Releases API answers (SPEC Block 12 step 1 & S6).
 */
object UpdateReleaseParser {
    const val RELEASES_API_URL = "https://api.github.com/repos/SyedMsidsm/SMscanner/releases"

    private val json = Json { ignoreUnknownKeys = true }
    private val VERSION_CODE_REGEX = Regex("versionCode\\s*[=:]\\s*(\\d+)", RegexOption.IGNORE_CASE)
    private val HTML_TAG_REGEX = Regex("<[^>]*>")
    private val SHA256_LINE_REGEX = Regex("^([0-9a-fA-F]{64})\\s+\\*?(.+)$")
    private val ALLOWED_HOSTS = setOf(
        "api.github.com",
        "github.com",
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com",
        "github-releases.githubusercontent.com",
    )

    fun isAllowedHttpsUrl(url: String): Boolean = runCatching {
        val uri = URI(url.trim())
        uri.scheme?.equals("https", ignoreCase = true) == true &&
            uri.host?.lowercase(Locale.ROOT) in ALLOWED_HOSTS
    }.getOrDefault(false)

    fun stripHtmlToPlainText(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        return raw
            .replace(HTML_TAG_REGEX, "")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("versionCode", ignoreCase = true) }
            .take(8)
            .joinToString("\n")
    }

    /**
     * Parses `SHA256SUMS` text and returns the lowercase 64-hex SHA-256 digest for [apkFileName], or null.
     */
    fun extractSha256ForFile(sha256SumsText: String, apkFileName: String): String? {
        for (line in sha256SumsText.lineSequence()) {
            val match = SHA256_LINE_REGEX.matchEntire(line.trim()) ?: continue
            val hash = match.groupValues[1].lowercase(Locale.ROOT)
            val name = match.groupValues[2].trim().substringAfterLast('/')
            if (name == apkFileName) return hash
        }
        return null
    }

    /**
     * Selects the newest eligible release from GitHub `/releases` JSON strictly newer than [installedVersionCode].
     */
    fun findNewestRelease(
        rawJson: String,
        installedVersionCode: Long,
        includePrereleases: Boolean,
    ): ReleaseCandidate? {
        val releases = runCatching {
            json.decodeFromString<List<GhReleaseDto>>(rawJson)
        }.getOrNull() ?: return null

        var best: ReleaseCandidate? = null
        for (rel in releases) {
            if (rel.draft) continue
            if (rel.prerelease && !includePrereleases) continue
            val versionCode = extractVersionCode(rel.body, rel.tagName) ?: continue
            if (versionCode <= installedVersionCode) continue

            val apkAsset = rel.assets.firstOrNull { a ->
                val lower = a.name.lowercase(Locale.ROOT)
                lower.endsWith(".apk") && !lower.contains("fdroid") && isAllowedHttpsUrl(a.downloadUrl)
            } ?: continue

            val sumsAsset = rel.assets.firstOrNull { a ->
                a.name.equals("SHA256SUMS", ignoreCase = true) && isAllowedHttpsUrl(a.downloadUrl)
            } ?: continue

            val versionName = rel.tagName.removePrefix("v").ifBlank { rel.name.ifBlank { rel.tagName } }
            val candidate = ReleaseCandidate(
                tagName = rel.tagName,
                versionName = versionName,
                versionCode = versionCode,
                notesPlainText = stripHtmlToPlainText(rel.body),
                apkName = apkAsset.name,
                apkUrl = apkAsset.downloadUrl,
                apkSizeBytes = apkAsset.size,
                sha256SumsUrl = sumsAsset.downloadUrl,
                isPrerelease = rel.prerelease,
            )
            if (best == null || candidate.versionCode > best.versionCode) {
                best = candidate
            }
        }
        return best
    }

    fun extractVersionCode(body: String?, tagName: String): Long? {
        val fromBody = body?.let { VERSION_CODE_REGEX.find(it)?.groupValues?.get(1)?.toLongOrNull() }
        if (fromBody != null && fromBody > 0L) return fromBody
        return null
    }
}
