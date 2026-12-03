package io.github.syedmsidsm.smscanner

import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.text.PDFTextStripper
import io.github.syedmsidsm.smscanner.domain.convertfrom.ExtractedLine
import io.github.syedmsidsm.smscanner.domain.convertfrom.ExtractedPage
import io.github.syedmsidsm.smscanner.domain.convertfrom.ExtractedWord
import io.github.syedmsidsm.smscanner.domain.security.PdfCompareEngine
import io.github.syedmsidsm.smscanner.domain.security.PdfRedactEngine
import io.github.syedmsidsm.smscanner.domain.security.PdfSecurityEngine
import io.github.syedmsidsm.smscanner.domain.security.PdfSignEngine
import io.github.syedmsidsm.smscanner.domain.tools.ToolCatalog
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.File
import javax.imageio.ImageIO
import java.awt.Color
import java.awt.image.BufferedImage

class Block25SecurityToolsTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun createTextPdf(name: String, pageTexts: List<String>): File {
        val file = File(tmp.root, name)
        PDDocument().use { doc ->
            for (text in pageTexts) {
                val page = PDPage(PDRectangle.A4)
                doc.addPage(page)
                PDPageContentStream(doc, page).use { cs ->
                    cs.beginText()
                    cs.setFont(PDType1Font.HELVETICA, 12f)
                    cs.newLineAtOffset(60f, 750f)
                    cs.showText(text)
                    cs.endText()
                }
            }
            doc.save(file)
        }
        return file
    }

    private fun createTinySigImage(name: String): File {
        val f = File(tmp.root, name)
        val img = BufferedImage(40, 20, BufferedImage.TYPE_INT_RGB)
        val g = img.createGraphics()
        g.color = Color.WHITE
        g.fillRect(0, 0, 40, 20)
        g.color = Color.BLACK
        g.fillRect(4, 8, 32, 4)
        g.dispose()
        ImageIO.write(img, "jpg", f)
        return f
    }

    private fun createTinyJpegBytes(): ByteArray {
        val img = BufferedImage(80, 110, BufferedImage.TYPE_INT_RGB)
        val g = img.createGraphics()
        g.color = Color.WHITE
        g.fillRect(0, 0, 80, 110)
        g.color = Color.BLACK
        g.fillRect(10, 20, 40, 12)
        g.dispose()
        val baos = ByteArrayOutputStream()
        ImageIO.write(img, "jpg", baos)
        return baos.toByteArray()
    }

    @Test
    fun signEngineStampsSignatureOntoPdfAndPreservesOriginalText() = runBlocking {
        val input = createTextPdf("contract.pdf", listOf("Contract Agreement Page One", "Signature Page Two"))
        val sigImg = createTinySigImage("sig.jpg")
        val output = File(tmp.root, "contract_signed.pdf")

        val stamped = PdfSignEngine.stampSignatures(
            context = null,
            inputPdf = input,
            outputPdf = output,
            placements = listOf(
                PdfSignEngine.SignaturePlacement(
                    id = "s1",
                    pageIndex = 1,
                    pngPath = sigImg.absolutePath,
                    centerX = 0.65f,
                    centerY = 0.80f,
                    widthFrac = 0.30f,
                    heightFrac = 0.10f,
                    inkArgb = 0xFF111111L,
                ),
            ),
        )

        assertEquals(1, stamped)
        assertTrue(output.exists() && output.length() > input.length())
        PDDocument.load(output).use { doc ->
            assertEquals(2, doc.numberOfPages)
            val txt = PDFTextStripper().getText(doc)
            assertTrue(txt.contains("Contract Agreement Page One"))
            assertTrue(txt.contains("Signature Page Two"))
            assertTrue(doc.getPage(1).resources.xObjectNames.iterator().hasNext())
        }
    }

    @Test
    fun protectAndUnlockRoundTripWithAes256AndPermissions() = runBlocking {
        val input = createTextPdf("salary.pdf", listOf("Salary Certificate 2026 Confidential"))
        val protectedFile = File(tmp.root, "salary_protected.pdf")
        val unlockedFile = File(tmp.root, "salary_unlocked.pdf")

        val res = PdfSecurityEngine.protectPdf(
            context = null,
            inputPdf = input,
            outputPdf = protectedFile,
            password = "familyscan",
            blockPrinting = true,
            blockCopying = true,
        )
        assertEquals(1, res.pageCount)
        assertEquals(PdfSecurityEngine.PdfLockStatus.ENCRYPTED, PdfSecurityEngine.inspectLockStatus(null, protectedFile))

        // Wrong password must fail cleanly
        val wrong = PdfSecurityEngine.unlockPdf(null, protectedFile, unlockedFile, "wrongpass")
        assertTrue(wrong is PdfSecurityEngine.UnlockOutcome.WrongPassword)

        // Verify AES-256 permissions on the encrypted PDF
        PDDocument.load(protectedFile, "familyscan").use { encDoc ->
            assertTrue(encDoc.isEncrypted)
            assertFalse(encDoc.currentAccessPermission.canPrint())
            assertFalse(encDoc.currentAccessPermission.canExtractContent())
        }

        // Right password removes encryption cleanly
        val ok = PdfSecurityEngine.unlockPdf(null, protectedFile, unlockedFile, "familyscan")
        assertTrue(ok is PdfSecurityEngine.UnlockOutcome.Success)
        assertEquals(PdfSecurityEngine.PdfLockStatus.UNLOCKED, PdfSecurityEngine.inspectLockStatus(null, unlockedFile))
        PDDocument.load(unlockedFile).use { doc ->
            assertFalse(doc.isEncrypted)
            assertTrue(PDFTextStripper().getText(doc).contains("Salary Certificate 2026 Confidential"))
        }
    }

    @Test
    fun redactEnginePermanentlyRemovesRedactedWordsFromPdfTextAndBytes() = runBlocking {
        val secretAcct = "4829-9104-7731"
        val input = createTextPdf("bank_statement.pdf", listOf("Customer: Ali Account: $secretAcct"))
        val output = File(tmp.root, "bank_redacted.pdf")

        val words = listOf(
            ExtractedWord("Customer:", 60f, 80f, 150f, 100f),
            ExtractedWord("Ali", 160f, 80f, 200f, 100f),
            ExtractedWord("Account:", 210f, 80f, 300f, 100f),
            ExtractedWord(secretAcct, 310f, 80f, 470f, 100f),
        )
        val snapped = PdfRedactEngine.snapDragToWordBoxes(
            pageIndex = 0,
            words = words,
            pageWidth = 595f,
            pageHeight = 842f,
            dragLeft = 305f / 595f,
            dragTop = 78f / 842f,
            dragRight = 475f / 595f,
            dragBottom = 102f / 842f,
        )
        assertEquals(1, snapped.size)

        val jpgBytes = createTinyJpegBytes()
        val res = PdfRedactEngine.redactPdfWithRasterizer(
            context = null,
            inputPdf = input,
            outputPdf = output,
            boxesByPage = mapOf(0 to snapped),
            wordsByPage = mapOf(0 to Triple(595f, 842f, words)),
            rasterizeAndBurn = { _, _ -> jpgBytes },
        )

        assertEquals(1, res.redactedPageCount)
        assertEquals(1, res.totalBoxesApplied)
        assertEquals(1, res.removedWordCount)

        // Verify redacted secret is completely gone from PDFTextStripper AND raw bytes!
        PDDocument.load(output).use { doc ->
            val extracted = PDFTextStripper().getText(doc)
            assertTrue("Unredacted text must remain searchable", extracted.contains("Customer") && extracted.contains("Ali"))
            assertFalse("Redacted account number must be completely gone", extracted.contains(secretAcct) || extracted.contains("4829"))
        }
        val rawString = String(output.readBytes(), Charsets.ISO_8859_1)
        assertFalse("Raw PDF bytes must not leak redacted string", rawString.contains(secretAcct))
    }

    @Test
    fun compareEngineClassifiesChangedAddedAndRemovedLinesAccurately() {
        fun makePage(lines: List<String>): ExtractedPage {
            val exLines = lines.mapIndexed { i, text ->
                val y0 = 100f + i * 30f
                val w = ExtractedWord(text, 60f, y0, 480f, y0 + 18f)
                ExtractedLine(text, 60f, y0, 12f, false, listOf(w))
            }
            return ExtractedPage(0, 595f, 842f, exLines, lines.joinToString("\n"), false)
        }

        val doc2025 = listOf(
            makePage(
                listOf(
                    "Rent Agreement",
                    "Monthly rent: BD 230",
                    "Utilities paid by tenant",
                    "Old deposit rule applies",
                ),
            ),
        )
        val doc2026 = listOf(
            makePage(
                listOf(
                    "Rent Agreement",
                    "Monthly rent: BD 250",
                    "Utilities paid by tenant",
                    "Parking clause: one covered bay included",
                ),
            ),
        )

        val report = PdfCompareEngine.comparePages("Rent 2025", "Rent 2026", doc2025, doc2026)
        assertEquals(1, report.totalPages)
        assertTrue(report.allChanges.any { it.kind == PdfCompareEngine.ChangeKind.CHANGED && it.detail.contains("230") && it.detail.contains("250") })
        assertTrue(report.allChanges.size >= 2)
        assertTrue(report.allChanges.all { it.leftRect != null || it.rightRect != null })
    }

    @Test
    fun toolCatalogExposesAllFiveSecurityToolsOnBothGithubAndFdroid() {
        val fdIds = ToolCatalog.visibleSections(includeTranslate = false, includeWebToPdf = false)
            .flatMap { it.second }.map { it.id }
        assertTrue(ToolCatalog.ToolId.SIGN in fdIds)
        assertTrue(ToolCatalog.ToolId.PROTECT in fdIds)
        assertTrue(ToolCatalog.ToolId.UNLOCK in fdIds)
        assertTrue(ToolCatalog.ToolId.REDACT in fdIds)
        assertTrue(ToolCatalog.ToolId.COMPARE in fdIds)

        assertTrue(ToolCatalog.search("password").any { it.id == ToolCatalog.ToolId.PROTECT })
        assertTrue(ToolCatalog.search("decrypt").any { it.id == ToolCatalog.ToolId.UNLOCK })
        assertTrue(ToolCatalog.search("blackout").any { it.id == ToolCatalog.ToolId.REDACT })
        assertTrue(ToolCatalog.search("diff").any { it.id == ToolCatalog.ToolId.COMPARE })
        assertTrue(ToolCatalog.search("signature").any { it.id == ToolCatalog.ToolId.SIGN })
    }
}
