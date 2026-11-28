package io.github.syedmsidsm.smscanner

import io.github.syedmsidsm.smscanner.domain.backup.BackupArchive
import io.github.syedmsidsm.smscanner.domain.backup.BackupArchiveFile
import io.github.syedmsidsm.smscanner.domain.backup.BackupCrypto
import io.github.syedmsidsm.smscanner.domain.backup.BackupDataDto
import io.github.syedmsidsm.smscanner.domain.backup.BackupDocumentDto
import io.github.syedmsidsm.smscanner.domain.backup.BackupManifestDto
import io.github.syedmsidsm.smscanner.domain.backup.BackupPageDto
import io.github.syedmsidsm.smscanner.domain.backup.InvalidBackupException
import io.github.syedmsidsm.smscanner.domain.backup.WrongBackupPasswordException
import io.github.syedmsidsm.smscanner.work.AutoBackupWorker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Security & functional unit tests for Block 10 (SPEC S1, S2, S9, Block 10 steps 3–7).
 */
class Block10BackupSecurityTest {

    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun plainZip_roundTrip_writes_verifies_inspects_and_extracts() {
        val dir = tmp.newFolder()
        val docId = UUID.randomUUID().toString()
        val pageId = UUID.randomUUID().toString()
        val imgSrc = File(dir, "sample.jpg").apply { writeBytes(byteArrayOf(1, 2, 3, 4, 5, 6)) }
        val zipFile = File(dir, "test.smbackup")

        val manifest = BackupManifestDto(
            appVersionName = "0.10.0",
            appVersionCode = 22,
            createdAt = 1764374400000L,
            documentCount = 1,
            pageCount = 1,
            fileCount = 1,
        )
        val data = BackupDataDto(
            documents = listOf(BackupDocumentDto(id = docId, name = "Invoice", pageCount = 1, coverPageId = pageId)),
            pages = listOf(BackupPageDto(id = pageId, documentId = docId, position = 0, filter = "ORIGINAL", ocrText = "Total 50")),
        )
        BackupArchive.writeZip(
            destZip = zipFile,
            manifest = manifest,
            data = data,
            files = listOf(BackupArchiveFile("files/docs/$docId/pages/$pageId.jpg", imgSrc, stored = true)),
        )

        val inspected = BackupArchive.inspectZip(zipFile, maxTotalBytes = 10L * 1024 * 1024)
        assertFalse(inspected.isFromOldApp)
        assertEquals(1, inspected.manifest.documentCount)
        assertEquals("Invoice", inspected.data.documents.single().name)

        val docsRoot = File(dir, "out_docs")
        val sigsRoot = File(dir, "out_sigs")
        BackupArchive.extractFiles(zipFile, docsRoot, sigsRoot, skipDocIds = emptySet(), maxTotalBytes = 10L * 1024 * 1024)
        val restoredImg = File(docsRoot, "$docId/pages/$pageId.jpg")
        assertTrue(restoredImg.exists())
        assertEquals(6L, restoredImg.length())
    }

    @Test
    fun aes256Gcm_roundTrip_wrongPassword_and_singleByteTamper_refused() {
        val dir = tmp.newFolder()
        val plain = File(dir, "plain.zip").apply { writeText("SMscanner backup payload 12345") }
        val enc = File(dir, "enc.smbackup")
        val dec = File(dir, "dec.zip")

        BackupCrypto.encryptFile(plain, enc, "StrongPass123!".toCharArray())
        assertTrue(BackupCrypto.isEncrypted(enc))
        assertFalse(BackupCrypto.isEncrypted(plain))

        // Correct password succeeds
        BackupCrypto.decryptFile(enc, dec, "StrongPass123!".toCharArray())
        assertEquals("SMscanner backup payload 12345", dec.readText())

        // Wrong password refused with WrongBackupPasswordException
        try {
            BackupCrypto.decryptFile(enc, File(dir, "dec_wrong.zip"), "WrongPass999!".toCharArray())
            fail("Expected WrongBackupPasswordException")
        } catch (_: WrongBackupPasswordException) {
            // expected
        }

        // Single changed byte in ciphertext fails GCM authentication (S9)
        val tampered = enc.readBytes()
        tampered[tampered.lastIndex - 3] = (tampered[tampered.lastIndex - 3].toInt() xor 0x01).toByte()
        val tamperedFile = File(dir, "tampered.smbackup").apply { writeBytes(tampered) }
        try {
            BackupCrypto.decryptFile(tamperedFile, File(dir, "dec_tampered.zip"), "StrongPass123!".toCharArray())
            fail("Expected WrongBackupPasswordException on tampered ciphertext")
        } catch (_: WrongBackupPasswordException) {
            // expected
        }

        // Single changed byte in header fails AAD authentication (S9)
        val tamperedHeader = enc.readBytes()
        tamperedHeader[12] = (tamperedHeader[12].toInt() xor 0xFF).toByte()
        val tamperedHeaderFile = File(dir, "tampered_hdr.smbackup").apply { writeBytes(tamperedHeader) }
        try {
            BackupCrypto.decryptFile(tamperedHeaderFile, File(dir, "dec_hdr.zip"), "StrongPass123!".toCharArray())
            fail("Expected WrongBackupPasswordException on tampered header")
        } catch (_: WrongBackupPasswordException) {
            // expected
        }
    }

    @Test
    fun craftedBackups_S1_invalidIds_and_traversal_refused() {
        val dir = tmp.newFolder()
        val badIds = listOf("..", "../x", "a/b", "", "a".repeat(300))
        for (badId in badIds) {
            val zip = File(dir, "bad_${badId.hashCode()}.smbackup")
            writeRawZip(
                zip,
                mapOf(
                    "manifest.json" to """{"format":"smscanner-backup","formatVersion":1,"documentCount":1,"pageCount":0,"fileCount":0}""".toByteArray(),
                    "data.json" to """{"documents":[{"id":"$badId","name":"Evil","deletedAt":1000}]}""".toByteArray(),
                ),
            )
            try {
                BackupArchive.inspectZip(zip, maxTotalBytes = 10L * 1024 * 1024)
                fail("Expected S1 refusal for document id '$badId'")
            } catch (_: InvalidBackupException) {
                // expected
            }
        }
    }

    @Test
    fun craftedBackups_S2_unknownEntry_and_zipBomb_refused() {
        val dir = tmp.newFolder()

        // Unknown / traversal zip entry refused
        val traversalZip = File(dir, "traversal.smbackup")
        writeRawZip(
            traversalZip,
            mapOf(
                "manifest.json" to """{"format":"smscanner-backup","formatVersion":1}""".toByteArray(),
                "../../evil.txt" to "pwned".toByteArray(),
            ),
        )
        try {
            BackupArchive.inspectZip(traversalZip, maxTotalBytes = 10L * 1024 * 1024)
            fail("Expected refusal on traversal entry")
        } catch (_: InvalidBackupException) {
            // expected
        }

        // Zip bomb exceeding budget refused
        val docId = UUID.randomUUID().toString()
        val pageId = UUID.randomUUID().toString()
        val bombZip = File(dir, "bomb.smbackup")
        writeRawZip(
            bombZip,
            mapOf(
                "manifest.json" to """{"format":"smscanner-backup","formatVersion":1}""".toByteArray(),
                "data.json" to """{"documents":[]}""".toByteArray(),
                "files/docs/$docId/pages/$pageId.jpg" to ByteArray(256 * 1024),
            ),
        )
        try {
            BackupArchive.inspectZip(bombZip, maxTotalBytes = 64 * 1024L)
            fail("Expected refusal when decompressed size exceeds budget")
        } catch (_: InvalidBackupException) {
            // expected
        }
    }

    @Test
    fun oldAbdulsScannerBackup_imports_and_maps_legacy_fields_while_refusing_crafted_ids() {
        val dir = tmp.newFolder()
        val docId = UUID.randomUUID().toString()
        val pageId = UUID.randomUUID().toString()
        val oldZip = File(dir, "old.zip")
        writeRawZip(
            oldZip,
            mapOf(
                "manifest.json" to """{"format":"abdulsscanner-backup","formatVersion":1,"appVersionCode":200,"createdAt":1762770000000,"documentCount":1,"pageCount":1,"fileCount":1}""".toByteArray(),
                "data.json" to """{"documents":[{"id":"$docId","name":"Old Bill","createdAt":100,"updatedAt":200}],"pages":[{"id":"$pageId","docId":"$docId","position":0,"filter":"ENHANCED","ocrLang":"en","overlays":"[1]"}]}""".toByteArray(),
                "files/docs/$docId/pages/$pageId.jpg" to byteArrayOf(9, 8, 7),
            ),
        )
        val inspected = BackupArchive.inspectZip(oldZip, maxTotalBytes = 10L * 1024 * 1024)
        assertTrue(inspected.isFromOldApp)
        val page = inspected.data.pages.single()
        assertEquals(docId, page.resolvedDocumentId())
        assertEquals("MAGIC_COLOR", page.resolvedFilter())
        assertEquals("en", page.resolvedOcrLangs())
        assertEquals("[1]", page.resolvedMarks())

        // Crafted old backup with ".." doc ID is still refused
        val craftedOld = File(dir, "old_bad.zip")
        writeRawZip(
            craftedOld,
            mapOf(
                "manifest.json" to """{"format":"abdulsscanner-backup","formatVersion":1}""".toByteArray(),
                "data.json" to """{"documents":[{"id":"..","name":"Bad","deletedAt":1}]}""".toByteArray(),
            ),
        )
        try {
            BackupArchive.inspectZip(craftedOld, maxTotalBytes = 10L * 1024 * 1024)
            fail("Expected refusal on crafted old backup")
        } catch (_: InvalidBackupException) {
            // expected
        }
    }

    @Test
    fun autoBackupNameRegex_matches_only_own_automatic_backup_files() {
        assertTrue(AutoBackupWorker.AUTO_BACKUP_NAME_REGEX.matches("SMscanner-backup-2026-11-29-0155.smbackup"))
        assertFalse(AutoBackupWorker.AUTO_BACKUP_NAME_REGEX.matches("SMscanner-backup-2026-11-29.smbackup"))
        assertFalse(AutoBackupWorker.AUTO_BACKUP_NAME_REGEX.matches("my-notes.pdf"))
        assertFalse(AutoBackupWorker.AUTO_BACKUP_NAME_REGEX.matches("../SMscanner-backup-2026-11-29-0155.smbackup"))
    }

    private fun writeRawZip(dest: File, entries: Map<String, ByteArray>) {
        ZipOutputStream(FileOutputStream(dest)).use { zos ->
            for ((name, bytes) in entries) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(bytes)
                zos.closeEntry()
            }
        }
    }
}
