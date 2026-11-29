package io.github.syedmsidsm.smscanner

import io.github.syedmsidsm.smscanner.domain.update.ApkVerificationMetadata
import io.github.syedmsidsm.smscanner.domain.update.UpdateApkVerifier
import io.github.syedmsidsm.smscanner.domain.update.UpdateReleaseParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Security & functional unit tests for Block 12 in-app update (SPEC S6, Block 12 steps 1–3).
 */
class Block12UpdateSecurityTest {

    private val sampleReleasesJson = """
        [
          {
            "tag_name": "v0.12.0-beta.2",
            "name": "Block 12 beta 2",
            "body": "versionCode=27\n<b>Faster scans</b>\n<script>alert(1)</script>Fixed bug",
            "draft": false,
            "prerelease": true,
            "assets": [
              {"name": "SMscanner-github-0.12.0-beta.2.apk", "size": 52000000, "browser_download_url": "https://github.com/SyedMsidsm/SMscanner/releases/download/v0.12.0-beta.2/SMscanner-github-0.12.0-beta.2.apk"},
              {"name": "SHA256SUMS", "size": 120, "browser_download_url": "https://github.com/SyedMsidsm/SMscanner/releases/download/v0.12.0-beta.2/SHA256SUMS"}
            ]
          },
          {
            "tag_name": "v0.12.0",
            "name": "Block 12",
            "body": "versionCode=26\n- Stable release",
            "draft": false,
            "prerelease": false,
            "assets": [
              {"name": "SMscanner-github-0.12.0.apk", "size": 51000000, "browser_download_url": "https://github.com/SyedMsidsm/SMscanner/releases/download/v0.12.0/SMscanner-github-0.12.0.apk"},
              {"name": "SHA256SUMS", "size": 120, "browser_download_url": "https://github.com/SyedMsidsm/SMscanner/releases/download/v0.12.0/SHA256SUMS"}
            ]
          },
          {
            "tag_name": "v0.99.0",
            "name": "Draft",
            "body": "versionCode=999",
            "draft": true,
            "prerelease": false,
            "assets": []
          }
        ]
    """.trimIndent()

    @Test
    fun releaseParser_respects_prerelease_draft_versionCode_and_strips_html() {
        // Stable only: picks v0.12.0 (26), ignores prerelease (27) and draft (999)
        val stable = UpdateReleaseParser.findNewestRelease(sampleReleasesJson, installedVersionCode = 25, includePrereleases = false)
        assertNotNull(stable)
        assertEquals(26L, stable!!.versionCode)
        assertFalse(stable.isPrerelease)

        // Include prereleases: picks v0.12.0-beta.2 (27) and strips HTML tags
        val beta = UpdateReleaseParser.findNewestRelease(sampleReleasesJson, installedVersionCode = 25, includePrereleases = true)
        assertNotNull(beta)
        assertEquals(27L, beta!!.versionCode)
        assertFalse(beta.notesPlainText.contains("<b>"))
        assertFalse(beta.notesPlainText.contains("<script>"))
        assertTrue(beta.notesPlainText.contains("Faster scans"))

        // Already on 27 -> returns null
        assertNull(UpdateReleaseParser.findNewestRelease(sampleReleasesJson, installedVersionCode = 27, includePrereleases = true))

        // Malformed JSON -> returns null safely
        assertNull(UpdateReleaseParser.findNewestRelease("{not valid json", installedVersionCode = 1, includePrereleases = true))
    }

    @Test
    fun urlAllowlist_and_sha256Sums_parsing() {
        assertTrue(UpdateReleaseParser.isAllowedHttpsUrl("https://api.github.com/repos/SyedMsidsm/SMscanner/releases"))
        assertTrue(UpdateReleaseParser.isAllowedHttpsUrl("https://objects.githubusercontent.com/abc/app.apk"))
        assertFalse(UpdateReleaseParser.isAllowedHttpsUrl("http://github.com/SyedMsidsm/SMscanner/releases"))
        assertFalse(UpdateReleaseParser.isAllowedHttpsUrl("https://evil.example.com/app.apk"))

        val hash = "a".repeat(64)
        val sums = "$hash  SMscanner-github-0.12.0.apk\n${"b".repeat(64)}  SMscanner-fdroid-0.12.0.apk"
        assertEquals(hash, UpdateReleaseParser.extractSha256ForFile(sums, "SMscanner-github-0.12.0.apk"))
        assertNull(UpdateReleaseParser.extractSha256ForFile(sums, "missing.apk"))
    }

    @Test
    fun apkVerifier_S6_enforces_hash_package_cert_and_higher_versionCode() {
        val goodHash = "0123456789abcdef".repeat(4)
        val cert = setOf("fedcba9876543210".repeat(4))
        val installed = ApkVerificationMetadata("io.github.syedmsidsm.smscanner", 26L, cert)
        val goodUpdate = ApkVerificationMetadata("io.github.syedmsidsm.smscanner", 27L, cert)

        // All 4 checks pass
        assertTrue(UpdateApkVerifier.verifyMetadata(goodHash, goodHash, goodUpdate, installed))

        // (a) Wrong SHA-256 refused
        assertFalse(UpdateApkVerifier.verifyMetadata("f".repeat(64), goodHash, goodUpdate, installed))

        // (b) Wrong package name refused
        assertFalse(UpdateApkVerifier.verifyMetadata(goodHash, goodHash, goodUpdate.copy(packageName = "com.evil.app"), installed))

        // (c) Different / debug signing certificate refused
        assertFalse(UpdateApkVerifier.verifyMetadata(goodHash, goodHash, goodUpdate.copy(certSha256HexSet = setOf("1".repeat(64))), installed))

        // (d) Same or older versionCode refused
        assertFalse(UpdateApkVerifier.verifyMetadata(goodHash, goodHash, goodUpdate.copy(versionCode = 26L), installed))
        assertFalse(UpdateApkVerifier.verifyMetadata(goodHash, goodHash, goodUpdate.copy(versionCode = 20L), installed))
    }
}
