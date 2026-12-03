package io.github.syedmsidsm.smscanner

import androidx.compose.ui.graphics.Color
import com.tom_roush.pdfbox.multipdf.PDFMergerUtility
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import io.github.syedmsidsm.smscanner.domain.backup.BackupArchive
import io.github.syedmsidsm.smscanner.domain.backup.BackupArchiveFile
import io.github.syedmsidsm.smscanner.domain.backup.BackupDataDto
import io.github.syedmsidsm.smscanner.domain.backup.BackupDocumentDto
import io.github.syedmsidsm.smscanner.domain.backup.BackupManifestDto
import io.github.syedmsidsm.smscanner.domain.backup.BackupPageDto
import io.github.syedmsidsm.smscanner.domain.editor.SignatureStore
import io.github.syedmsidsm.smscanner.domain.search.SearchNormalizer
import io.github.syedmsidsm.smscanner.ui.holo.HoloDarkColors
import io.github.syedmsidsm.smscanner.ui.holo.HoloLightColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.UUID
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

class Block28ReleaseReadinessTest {

    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun `big-library stress test handles 300 documents including a 150-page doc across search, backup, inspect, and merge`() {
        val sampleJpg = tmp.newFile("tiny_page.jpg").apply {
            // Minimal valid-header placeholder payload (2 KB) representing a page image
            writeBytes(ByteArray(2048) { idx -> (idx and 0xFF).toByte() })
        }

        val docs = ArrayList<BackupDocumentDto>(300)
        val pages = ArrayList<BackupPageDto>(450)
        val files = ArrayList<BackupArchiveFile>(450)
        val now = System.currentTimeMillis()

        for (dIdx in 0 until 300) {
            val docId = UUID.randomUUID().toString()
            val pageCount = if (dIdx == 0) 150 else 1
            var coverPageId: String? = null
            for (pIdx in 0 until pageCount) {
                val pageId = UUID.randomUUID().toString()
                if (pIdx == 0) coverPageId = pageId
                val ocrText = when {
                    dIdx == 0 && pIdx == 149 -> "Final page invoice رقم ١٥٠ needle-token-150"
                    dIdx == 245 -> "Annual tax summary 2026 document 245"
                    else -> "Document $dIdx page ${pIdx + 1} sample text"
                }
                pages += BackupPageDto(
                    id = pageId,
                    documentId = docId,
                    position = pIdx,
                    widthPx = 1240,
                    heightPx = 1754,
                    ocrText = ocrText,
                    ocrStatus = "DONE",
                    createdAt = now,
                )
                files += BackupArchiveFile(
                    entryName = "files/docs/$docId/pages/$pageId.jpg",
                    sourceFile = sampleJpg,
                    stored = true,
                )
            }
            docs += BackupDocumentDto(
                id = docId,
                name = "Library Doc ${dIdx + 1}",
                kind = "SCAN",
                createdAt = now,
                updatedAt = now,
                pageCount = pageCount,
                coverPageId = coverPageId,
            )
        }

        assertEquals(300, docs.size)
        assertEquals(449, pages.size)

        // 1. Search across all 300 docs / 449 pages using SearchNormalizer
        val q = SearchNormalizer.normalize("needle-token-150")
        val hits = pages.filter { SearchNormalizer.normalize(it.ocrText.orEmpty()).contains(q) }
        assertEquals(1, hits.size)
        assertEquals(docs[0].id, hits.first().documentId)

        // 2. Backup & inspect round-trip of the full 300-doc / 150-page archive
        val manifest = BackupManifestDto(
            format = BackupManifestDto.FORMAT_SMSCANNER,
            formatVersion = BackupManifestDto.CURRENT_VERSION,
            appVersionName = "1.0.0",
            appVersionCode = 64L,
            createdAt = now,
            documentCount = docs.size,
            pageCount = pages.size,
            fileCount = files.size,
        )
        val zipFile = File(tmp.root, "big_library.smbackup")
        BackupArchive.writeZip(
            destZip = zipFile,
            manifest = manifest,
            data = BackupDataDto(documents = docs, pages = pages),
            files = files,
        )
        assertTrue(zipFile.exists() && zipFile.length() > 0L)

        val inspected = BackupArchive.inspectZip(zipFile, maxTotalBytes = 4L * 1024L * 1024L * 1024L)
        assertEquals(300, inspected.manifest.documentCount)
        assertEquals(449, inspected.manifest.pageCount)
        assertEquals(449, inspected.data.pages.size)

        // 3. Real 150-page + 10-page PDF merge without OOM
        val pdf150 = File(tmp.root, "doc_150.pdf")
        PDDocument().use { d ->
            repeat(150) { d.addPage(PDPage(PDRectangle.A4)) }
            d.save(pdf150)
        }
        val pdf10 = File(tmp.root, "doc_10.pdf")
        PDDocument().use { d ->
            repeat(10) { d.addPage(PDPage(PDRectangle.A4)) }
            d.save(pdf10)
        }
        val mergedPdf = File(tmp.root, "merged_160.pdf")
        PDFMergerUtility().apply {
            addSource(pdf150)
            addSource(pdf10)
            destinationFileName = mergedPdf.absolutePath
            mergeDocuments(null)
        }
        PDDocument.load(mergedPdf).use { merged ->
            assertEquals(160, merged.numberOfPages)
        }
    }

    @Test
    fun `deleteSaved removes saved signature and refuses paths outside signatures directory`() {
        val filesDir = tmp.newFolder("app_files")
        val sigDir = SignatureStore.savedDir(filesDir)
        val savedSig = File(sigDir, "sig_1.png").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }
        val outsideFile = File(filesDir, "important.txt").apply { writeText("keep me") }

        assertEquals(1, SignatureStore.listSaved(filesDir).size)
        assertTrue(SignatureStore.deleteSaved(filesDir, savedSig))
        assertFalse(savedSig.exists())
        assertEquals(0, SignatureStore.listSaved(filesDir).size)

        // S1: must refuse deleting files outside filesDir/signatures/
        assertFalse(SignatureStore.deleteSaved(filesDir, outsideFile))
        assertFalse(SignatureStore.deleteSaved(filesDir, File(sigDir, "../important.txt")))
        assertTrue("Outside file must remain untouched", outsideFile.exists())
    }

    @Test
    fun `Dark and Light Holo themes meet WCAG AA contrast ratios`() {
        fun channel(v: Float): Double =
            if (v <= 0.03928f) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)

        fun luminance(c: Color): Double =
            0.2126 * channel(c.red) + 0.7152 * channel(c.green) + 0.0722 * channel(c.blue)

        fun contrastRatio(a: Color, b: Color): Double {
            val l1 = luminance(a)
            val l2 = luminance(b)
            return (max(l1, l2) + 0.05) / (min(l1, l2) + 0.05)
        }

        for ((label, palette) in listOf("Dark" to HoloDarkColors, "Light" to HoloLightColors)) {
            assertTrue("$label textStrong/page < 4.5", contrastRatio(palette.textStrong, palette.page) >= 4.5)
            assertTrue("$label text/page < 4.5", contrastRatio(palette.text, palette.page) >= 4.5)
            assertTrue("$label secondaryText/page < 4.5", contrastRatio(palette.secondaryText, palette.page) >= 4.5)
            assertTrue("$label accent/page < 4.5", contrastRatio(palette.accent, palette.page) >= 4.5)
            assertTrue("$label error/page < 4.5", contrastRatio(palette.error, palette.page) >= 4.5)
            assertTrue("$label textOnGreen/accent < 4.5", contrastRatio(palette.textOnGreen, palette.accent) >= 4.5)
        }
    }

    @Test
    fun `main manifest enforces allowBackup=false, usesCleartextTraffic=false, and non-exported FileProvider`() {
        val manifest = listOf(
            File("src/main/AndroidManifest.xml"),
            File("app/src/main/AndroidManifest.xml"),
        ).first { it.exists() }.readText(Charsets.UTF_8)

        assertTrue(manifest.contains("""android:allowBackup="false""""))
        assertTrue(manifest.contains("""android:usesCleartextTraffic="false""""))
        assertTrue(manifest.contains("""android:name="androidx.core.content.FileProvider""""))
        assertTrue(manifest.contains("""android:exported="false""""))
        assertTrue(manifest.contains("""WAKE_LOCK" tools:node="remove""""))
        assertTrue(manifest.contains("""RECEIVE_BOOT_COMPLETED" tools:node="remove""""))
        assertTrue(manifest.contains("""FOREGROUND_SERVICE" tools:node="remove""""))
    }
}
