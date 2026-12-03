package io.github.syedmsidsm.smscanner

import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDTrueTypeFont
import com.tom_roush.pdfbox.pdmodel.font.encoding.WinAnsiEncoding
import com.tom_roush.pdfbox.text.PDFTextStripper
import io.github.syedmsidsm.smscanner.domain.ocr.OcrWord
import io.github.syedmsidsm.smscanner.domain.optimize.MakeSearchableEngine
import io.github.syedmsidsm.smscanner.domain.optimize.PdfCompressEngine
import io.github.syedmsidsm.smscanner.domain.optimize.PdfRepairEngine
import io.github.syedmsidsm.smscanner.domain.tools.ToolCatalog
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * Unit & PdfBox round-trip tests for Block 24 — Optimize tools (24.1–24.3):
 * - 24.1 Compress (estimates, byte formatting, already-under-target fast path)
 * - 24.2 Repair (corrupted PDF missing xref/EOF rebuilt cleanly without altering original)
 * - 24.3 Make searchable (skips pages that already have text, embeds invisible OCR words on scanned pages)
 * - ToolCatalog registration & synonym search on both GitHub & F-Droid
 */
class Block24OptimizeToolsTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun loadTestFont(doc: PDDocument): PDTrueTypeFont {
        val f = listOf(File("src/main/res/font/roboto_regular.ttf"), File("app/src/main/res/font/roboto_regular.ttf"))
            .first { it.exists() }
        return PDTrueTypeFont.load(doc, f, WinAnsiEncoding.INSTANCE)
    }

    private fun createTextPdf(file: File, pageTexts: List<String?>): File {
        PDDocument().use { doc ->
            val font = loadTestFont(doc)
            for (txt in pageTexts) {
                val page = PDPage(PDRectangle.A4)
                doc.addPage(page)
                if (!txt.isNullOrBlank()) {
                    PDPageContentStream(doc, page).use { cs ->
                        cs.beginText()
                        cs.setFont(font, 12f)
                        cs.newLineAtOffset(60f, 720f)
                        cs.showText(txt)
                        cs.endText()
                    }
                }
            }
            doc.save(file)
        }
        return file
    }

    @Test
    fun compressEngineEstimatesAndHandlesAlreadyUnderTargetPdf() = runBlocking {
        val est = PdfCompressEngine.computeEstimates(
            originalBytes = 20_400_000L,
            imageBytes = 19_600_000L,
            pageCount = 24,
        )
        val smallest = est.estimatedByPreset.getValue(PdfCompressEngine.Preset.SMALLEST)
        val balanced = est.estimatedByPreset.getValue(PdfCompressEngine.Preset.BALANCED)
        val under5 = est.estimatedByPreset.getValue(PdfCompressEngine.Preset.UNDER_5_MB)
        val under2 = est.estimatedByPreset.getValue(PdfCompressEngine.Preset.UNDER_2_MB)
        assertTrue(smallest < balanced)
        assertTrue(balanced < est.originalBytes)
        assertTrue(under5 <= 5_000_000L)
        assertTrue(under2 <= 5_000_000L)
        assertEquals("20.4 MB", PdfCompressEngine.formatBytes(20_400_000L))
        assertEquals("240 KB", PdfCompressEngine.formatBytes(240_000L))

        val smallPdf = createTextPdf(tmp.newFile("small.pdf"), listOf("Quarterly report summary", "Page two details"))
        val probed = PdfCompressEngine.estimatePdf(null, smallPdf)
        assertEquals(2, probed.pageCount)
        assertEquals(smallPdf.length(), probed.originalBytes)

        val outPdf = File(tmp.root, "small_compressed.pdf")
        val res = PdfCompressEngine.compressPdf(null, smallPdf, outPdf, PdfCompressEngine.Preset.UNDER_5_MB)
        assertTrue(res.reachedTarget)
        assertTrue(outPdf.exists() && outPdf.length() > 0L)
    }

    @Test
    fun repairEngineRecoversDamagedPdfMissingXrefAndEofWithoutModifyingOriginal() = runBlocking {
        val clean = createTextPdf(
            tmp.newFile("orig.pdf"),
            listOf("Contract clause one", "Contract clause two", "Contract clause three"),
        )
        val cleanBytes = clean.readBytes()
        val rawStr = String(cleanBytes, Charsets.ISO_8859_1)
        val xrefIdx = rawStr.lastIndexOf("xref")
        assertTrue("Clean PDF must have xref", xrefIdx > 100)

        // Corrupt the PDF by truncating its entire xref table, trailer, and %%EOF marker
        val damaged = tmp.newFile("damaged.pdf")
        val truncatedBytes = cleanBytes.copyOfRange(0, xrefIdx)
        damaged.writeBytes(truncatedBytes)
        val damagedLenBefore = damaged.length()

        val repaired = File(tmp.root, "repaired.pdf")
        val res = PdfRepairEngine.repairPdf(null, damaged, repaired)

        assertTrue("Repair should recover the damaged PDF", res.succeeded)
        assertEquals(3, res.totalPages)
        assertEquals(3, res.recoveredPages)
        assertTrue(res.unrecoverablePages.isEmpty())
        assertEquals("Original damaged file must never be modified", damagedLenBefore, damaged.length())

        PDDocument.load(repaired).use { doc ->
            assertEquals(3, doc.numberOfPages)
            val txt = PDFTextStripper().getText(doc)
            assertTrue(txt.contains("Contract clause one"))
            assertTrue(txt.contains("Contract clause three"))
        }

        assertEquals("", PdfRepairEngine.formatUnrecoverablePages(emptyList()))
        assertEquals("Page 7 was too damaged to read.", PdfRepairEngine.formatUnrecoverablePages(listOf(7)))
        assertEquals("Pages 3 and 7 were too damaged to read.", PdfRepairEngine.formatUnrecoverablePages(listOf(7, 3)))
        assertEquals("Pages 2, 5 and 9 were too damaged to read.", PdfRepairEngine.formatUnrecoverablePages(listOf(9, 2, 5)))
    }

    @Test
    fun makeSearchableSkipsExistingTextPagesAndEmbedsInvisibleOcrLayer() = runBlocking {
        assertTrue(MakeSearchableEngine.hasMeaningfulEmbeddedText("This page already has searchable text."))
        assertFalse(MakeSearchableEngine.hasMeaningfulEmbeddedText("   12 "))

        // Page 1 has text; pages 2 and 3 have no text (simulating scanned image-only pages)
        val input = createTextPdf(
            tmp.newFile("mixed_scan.pdf"),
            listOf("Page one already has searchable vector text.", null, null),
        )
        val output = File(tmp.root, "mixed_searchable.pdf")
        val ocrCalls = mutableListOf<Int>()

        val res = MakeSearchableEngine.makeSearchableWithOcrProvider(
            context = null,
            inputPdf = input,
            outputPdf = output,
            recognizePage = { idx ->
                ocrCalls += idx
                when (idx) {
                    1 -> Triple(
                        1000,
                        1400,
                        listOf(
                            OcrWord("Invoice", 100, 120, 260, 160, 0.95f),
                            OcrWord("Total", 280, 120, 400, 160, 0.94f),
                        ),
                    )
                    2 -> Triple(
                        1000,
                        1400,
                        listOf(OcrWord("Approved", 120, 200, 320, 240, 0.96f)),
                    )
                    else -> null
                }
            },
        )

        assertEquals(3, res.totalPages)
        assertEquals(1, res.pagesAlreadyHadText)
        assertEquals(2, res.pagesMadeSearchable)
        assertEquals(3, res.totalWordsEmbedded)
        assertEquals(listOf(1, 2), ocrCalls)

        PDDocument.load(output).use { doc ->
            assertEquals(3, doc.numberOfPages)
            val p1 = PDFTextStripper().apply { startPage = 1; endPage = 1 }.getText(doc)
            val p2 = PDFTextStripper().apply { startPage = 2; endPage = 2 }.getText(doc)
            val p3 = PDFTextStripper().apply { startPage = 3; endPage = 3 }.getText(doc)
            assertTrue(p1.contains("searchable vector text"))
            assertTrue("Page 2 must contain embedded invisible OCR text", p2.contains("Invoice") && p2.contains("Total"))
            assertTrue("Page 3 must contain embedded invisible OCR text", p3.contains("Approved"))
        }
    }

    @Test
    fun toolCatalogExposesAllThreeOptimizeToolsOnBothGithubAndFdroid() {
        val fdIds = ToolCatalog.visibleSections(includeTranslate = false, includeWebToPdf = false)
            .flatMap { it.second }.map { it.id }
        assertTrue(ToolCatalog.ToolId.COMPRESS in fdIds)
        assertTrue(ToolCatalog.ToolId.REPAIR in fdIds)
        assertTrue(ToolCatalog.ToolId.MAKE_SEARCHABLE in fdIds)

        assertTrue(ToolCatalog.search("shrink").any { it.id == ToolCatalog.ToolId.COMPRESS })
        assertTrue(ToolCatalog.search("corrupt").any { it.id == ToolCatalog.ToolId.REPAIR })
        assertTrue(ToolCatalog.search("searchable").any { it.id == ToolCatalog.ToolId.MAKE_SEARCHABLE })
    }

    @Test
    fun ocrCoordinatorRejectsNonLatinHallucinationOverCleanEnglish() {
        val mlWords = listOf(
            "SMscanner", "Receipt", "Customer", "Order", "Number", "Wireless",
            "Mechanical", "Keyboard", "Braided", "Cable", "Total", "Paid", "Warranty", "Purchase",
        ).map { OcrWord(it, 0, 0, 80, 20, 0.92f) }
        val mlRes = io.github.syedmsidsm.smscanner.domain.ocr.OcrResult(
            text = mlWords.joinToString(" ") { it.text },
            words = mlWords,
            durationMs = 60L,
            peakMemoryMb = 12.0,
        )
        // Simulated Tesseract ara+urd hallucination: 10 pure-Arabic-letter tokens with 0 English words
        val fakeArWords = listOf("سم", "سكانر", "رسيت", "كسمر", "اوردر", "نمبر", "توتل", "بيد", "كيبورد", "سعر")
            .map { OcrWord(it, 0, 0, 60, 20, 0.72f) }
        val tessHallucination = io.github.syedmsidsm.smscanner.domain.ocr.OcrResult(
            text = fakeArWords.joinToString(" ") { it.text },
            words = fakeArWords,
            durationMs = 400L,
            peakMemoryMb = 36.0,
        )
        assertTrue(
            "ML Kit English must win over ara+urd-only hallucination when ML Kit has more clean English words",
            io.github.syedmsidsm.smscanner.domain.ocr.OcrCoordinator.shouldPreferMlKitEnglish(mlRes, tessHallucination),
        )
    }
}
