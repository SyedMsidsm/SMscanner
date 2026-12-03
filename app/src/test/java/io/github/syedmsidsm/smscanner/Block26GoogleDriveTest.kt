package io.github.syedmsidsm.smscanner

import com.sun.net.httpserver.HttpServer
import io.github.syedmsidsm.smscanner.domain.drive.DriveCopy
import io.github.syedmsidsm.smscanner.domain.drive.DriveRestClient
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

class Block26GoogleDriveTest {

    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun driveScopeIsStrictlyDriveFileAndHttpsIsEnforced() {
        assertEquals("https://www.googleapis.com/auth/drive.file", DriveCopy.DRIVE_FILE_SCOPE)

        val prodClient = DriveRestClient(requireHttps = true)
        prodClient.validateUrl("https://www.googleapis.com/drive/v3/files")
        prodClient.validateUrl("https://oauth2.googleapis.com/revoke")

        for (bad in listOf(
            "http://www.googleapis.com/drive/v3/files",
            "https://evil.example.com/drive/v3/files",
            "https://googleapis.com.evil.com/upload",
        )) {
            try {
                prodClient.validateUrl(bad)
                fail("Expected $bad to be rejected")
            } catch (_: IllegalArgumentException) {
                // Expected
            }
        }
    }

    @Test
    fun resumableUploadSurvivesSimulatedNetworkDropAndResumesExactOffset() {
        val totalSize = 600_000 // > 2 chunks of 256 KB
        val originalBytes = ByteArray(totalSize) { i -> ((i * 31 + 7) and 0xFF).toByte() }
        val localFile = File(tmp.root, "SMscanner-backup-2026-12-03-1700.smbackup").apply {
            writeBytes(originalBytes)
        }
        val sessionState = File(tmp.root, "resumable_session.json")

        val received = ByteArrayOutputStream()
        val dropTriggered = AtomicBoolean(false)
        val chunkPuts = AtomicInteger(0)

        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val base = "http://127.0.0.1:${server.address.port}"

        server.createContext("/upload/drive/v3/files") { ex ->
            ex.requestBody.readBytes()
            ex.responseHeaders.add("Location", "$base/resumable/session-1")
            ex.sendResponseHeaders(200, -1)
            ex.close()
        }

        server.createContext("/resumable/session-1") { ex ->
            val range = ex.requestHeaders.getFirst("Content-Range").orEmpty()
            val body = ex.requestBody.readBytes()
            if (range.startsWith("bytes */")) {
                // Status probe after network drop
                val have = received.size()
                if (have > 0) {
                    ex.responseHeaders.add("Range", "bytes=0-${have - 1}")
                }
                ex.sendResponseHeaders(308, -1)
                ex.close()
                return@createContext
            }

            val putNum = chunkPuts.incrementAndGet()
            // Simulate a network failure on chunk 2 (without accepting it)
            if (putNum == 2 && dropTriggered.compareAndSet(false, true)) {
                ex.sendResponseHeaders(503, -1)
                ex.close()
                return@createContext
            }

            received.write(body)
            if (received.size() >= totalSize) {
                val resp = """{"id":"remote-file-99","name":"${localFile.name}"}""".toByteArray()
                ex.sendResponseHeaders(200, resp.size.toLong())
                ex.responseBody.use { it.write(resp) }
            } else {
                ex.responseHeaders.add("Range", "bytes=0-${received.size() - 1}")
                ex.sendResponseHeaders(308, -1)
            }
            ex.close()
        }

        server.start()
        try {
            val client = DriveRestClient(
                apiBaseUrl = base,
                uploadBaseUrl = base,
                revokeUrl = "$base/revoke",
                requireHttps = false,
            )

            // First attempt uploads chunk 1 (256 KB), then hits simulated 503 network drop on chunk 2
            var failedOnce = false
            try {
                client.uploadResumable(
                    accessToken = "test-token",
                    folderId = "folder-1",
                    localFile = localFile,
                    fileName = localFile.name,
                    sessionStateFile = sessionState,
                    chunkSizeBytes = DriveRestClient.CHUNK_ALIGN_BYTES,
                )
            } catch (_: IOException) {
                failedOnce = true
            }
            assertTrue("First upload attempt must simulate a mid-stream network drop", failedOnce)
            assertTrue("Session state must persist across retry", sessionState.exists())
            assertFalse("Session state must NEVER store OAuth tokens", sessionState.readText().contains("test-token"))

            // Second attempt resumes cleanly at exact 256 KB offset without re-uploading chunk 1
            val res = client.uploadResumable(
                accessToken = "test-token",
                folderId = "folder-1",
                localFile = localFile,
                fileName = localFile.name,
                sessionStateFile = sessionState,
                chunkSizeBytes = DriveRestClient.CHUNK_ALIGN_BYTES,
            )
            assertEquals("remote-file-99", res.fileId)
            assertEquals(totalSize.toLong(), res.totalBytes)
            assertFalse("Session state must be deleted once upload finishes", sessionState.exists())
            assertArrayEquals("Resumed upload bytes must match original file byte-for-byte", originalBytes, received.toByteArray())
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun folderCreationAndKeepLastThreePruningNeverTouchesUnrelatedFiles() {
        val folderCreated = AtomicBoolean(false)
        val deletedIds = mutableListOf<String>()

        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val base = "http://127.0.0.1:${server.address.port}"

        server.createContext("/drive/v3/files") { ex ->
            val path = ex.requestURI.path
            val query = ex.requestURI.rawQuery.orEmpty()
            when (ex.requestMethod) {
                "GET" -> {
                    val body = if (query.contains("folder")) {
                        if (folderCreated.get()) """{"files":[{"id":"fld-sm","name":"SMscanner"}]}""" else """{"files":[]}"""
                    } else {
                        """
                        {"files":[
                          {"id":"f1","name":"SMscanner-backup-2026-12-01-0300.smbackup"},
                          {"id":"f2","name":"SMscanner-backup-2026-12-02-0300.smbackup"},
                          {"id":"f3","name":"SMscanner-backup-2026-12-03-0300.smbackup"},
                          {"id":"f4","name":"SMscanner-backup-2026-12-04-0300.smbackup"},
                          {"id":"f5","name":"SMscanner-backup-2026-12-05-0300.smbackup"},
                          {"id":"user-note","name":"MyPersonalNotes.pdf"}
                        ]}
                        """.trimIndent()
                    }.toByteArray()
                    ex.sendResponseHeaders(200, body.size.toLong())
                    ex.responseBody.use { it.write(body) }
                }
                "POST" -> {
                    ex.requestBody.readBytes()
                    folderCreated.set(true)
                    val body = """{"id":"fld-sm"}""".toByteArray()
                    ex.sendResponseHeaders(200, body.size.toLong())
                    ex.responseBody.use { it.write(body) }
                }
                "DELETE" -> {
                    deletedIds += path.substringAfterLast('/')
                    ex.sendResponseHeaders(204, -1)
                }
            }
            ex.close()
        }

        server.start()
        try {
            val client = DriveRestClient(apiBaseUrl = base, uploadBaseUrl = base, requireHttps = false)
            val fld1 = client.findOrCreateFolder("tok")
            val fld2 = client.findOrCreateFolder("tok")
            assertEquals("fld-sm", fld1)
            assertEquals("fld-sm", fld2)

            val deletedCount = client.pruneOldBackups("tok", fld1, keepLast = 3)
            assertEquals(2, deletedCount)
            assertEquals(listOf("f2", "f1"), deletedIds)
            assertFalse("Unrelated files must never be deleted", "user-note" in deletedIds)
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `403 quota and disabled API errors report clear non-retryable reasons`() {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val base = "http://127.0.0.1:${server.address.port}"
        var errorBody = """{"error":{"errors":[{"reason":"storageQuotaExceeded"}]}}"""
        server.createContext("/drive/v3/files") { ex ->
            val bytes = errorBody.toByteArray()
            ex.sendResponseHeaders(403, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
            ex.close()
        }
        server.start()
        try {
            val client = DriveRestClient(apiBaseUrl = base, uploadBaseUrl = base, requireHttps = false)
            val quotaErr = runCatching { client.findOrCreateFolder("tok") }.exceptionOrNull()
            assertTrue(quotaErr is io.github.syedmsidsm.smscanner.domain.drive.DriveNonRetryableException)
            assertEquals(
                "Google Drive storage is full",
                io.github.syedmsidsm.smscanner.work.DriveCopyWorker.sanitizeDriveFailureReason(quotaErr?.message, retryable = false),
            )

            errorBody = """{"error":{"errors":[{"reason":"accessNotConfigured"}]}}"""
            val apiErr = runCatching { client.findOrCreateFolder("tok") }.exceptionOrNull()
            assertTrue(apiErr is io.github.syedmsidsm.smscanner.domain.drive.DriveNonRetryableException)
            assertEquals(
                "Google Drive API is disabled",
                io.github.syedmsidsm.smscanner.work.DriveCopyWorker.sanitizeDriveFailureReason(apiErr?.message, retryable = false),
            )
        } finally {
            server.stop(0)
        }
    }
}
