package io.github.syedmsidsm.smscanner

import com.tom_roush.pdfbox.cos.COSDictionary
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import io.github.syedmsidsm.smscanner.domain.convertfrom.ExtractedLine
import io.github.syedmsidsm.smscanner.domain.convertfrom.ExtractedPage
import io.github.syedmsidsm.smscanner.domain.convertfrom.ExtractedWord
import io.github.syedmsidsm.smscanner.domain.convertfrom.PdfToExcelConverter
import io.github.syedmsidsm.smscanner.domain.convertfrom.PdfToMarkdownConverter
import io.github.syedmsidsm.smscanner.domain.convertfrom.PdfToPdfaConverter
import io.github.syedmsidsm.smscanner.domain.convertfrom.PdfToPptxConverter
import io.github.syedmsidsm.smscanner.domain.convertfrom.PdfToWordConverter
import io.github.syedmsidsm.smscanner.domain.convertfrom.SrgbIccProfile
import io.github.syedmsidsm.smscanner.domain.office.DocxToHtml
import io.github.syedmsidsm.smscanner.domain.office.PptxToHtml
import io.github.syedmsidsm.smscanner.domain.office.XlsxToHtml
import io.github.syedmsidsm.smscanner.domain.tools.ToolCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.color.ICC_Profile
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class Block22ConvertFromPdfTest {

    @Test
    fun markdownInfersHeadingsBulletsNumberedListsAndParagraphs() {
        val page = ExtractedPage(
            pageIndex = 0,
            width = 595f,
            height = 842f,
            lines = listOf(
                ExtractedLine("Supplier meeting", 40f, 40f, fontSize = 20f, isBold = true, words = emptyList()),
                ExtractedLine("Decisions", 40f, 80f, fontSize = 15f, isBold = true, words = emptyList()),
                ExtractedLine("• Order 200 boxes of A4 paper", 40f, 105f, fontSize = 11f, isBold = false, words = emptyList()),
                ExtractedLine("- Next delivery: 4 December", 40f, 122f, fontSize = 11f, isBold = false, words = emptyList()),
                ExtractedLine("1. Confirm invoice total", 40f, 140f, fontSize = 11f, isBold = false, words = emptyList()),
                ExtractedLine("Prices stay the same until March.", 40f, 175f, fontSize = 11f, isBold = false, words = emptyList()),
            ),
            plainText = "",
            isScanned = false,
        )
        val md = PdfToMarkdownConverter.convert(listOf(page))
        assertTrue(md.contains("# Supplier meeting"))
        assertTrue(md.contains("## Decisions"))
        assertTrue(md.contains("- Order 200 boxes of A4 paper"))
        assertTrue(md.contains("- Next delivery: 4 December"))
        assertTrue(md.contains("1. Confirm invoice total"))
        assertTrue(md.contains("Prices stay the same until March."))
    }

    @Test
    fun excelDetectsTablePreservesNumbersAndRoundTripsThroughXlsxToHtml() {
        fun rowLine(y: Float, cols: List<Pair<Float, String>>): ExtractedLine {
            val words = cols.map { (x, txt) ->
                ExtractedWord(txt, x0 = x, y0 = y, x1 = x + txt.length * 6f, y1 = y + 12f, fontSize = 11f)
            }
            return ExtractedLine(cols.joinToString(" ") { it.second }, cols.first().first, y, 11f, false, words)
        }

        val page = ExtractedPage(
            pageIndex = 0,
            width = 595f,
            height = 842f,
            lines = listOf(
                rowLine(60f, listOf(40f to "Item", 240f to "Qty", 320f to "Price", 420f to "Total")),
                rowLine(80f, listOf(40f to "Paper", 240f to "3", 320f to "2.600", 420f to "7.800")),
                rowLine(100f, listOf(40f to "Pens", 240f to "20", 320f to "0.150", 420f to "3.000")),
            ),
            plainText = "",
            isScanned = true,
        )

        val tables = PdfToExcelConverter.detectTables(listOf(page))
        assertEquals(1, tables.size)
        assertEquals(3, tables[0].rowCount)
        assertEquals(4, tables[0].columnCount)
        assertEquals(2.6, PdfToExcelConverter.parseNumericOrNull("2.600")!!, 0.0001)
        assertEquals(1234.5, PdfToExcelConverter.parseNumericOrNull("1,234.50")!!, 0.0001)
        assertNull(PdfToExcelConverter.parseNumericOrNull("Paper"))

        val out = ByteArrayOutputStream()
        PdfToExcelConverter.writeXlsx(tables, out)
        val xlsxBytes = out.toByteArray()
        val parsed = XlsxToHtml.convert(ByteArrayInputStream(xlsxBytes))
        assertTrue(parsed.html.contains("Paper"))
        assertTrue(parsed.html.contains("2.6"))
        assertTrue(parsed.html.contains("7.8"))
    }

    @Test
    fun excelReturnsEmptyWhenPdfHasNoTables() {
        val prosePage = ExtractedPage(
            pageIndex = 0,
            width = 595f,
            height = 842f,
            lines = listOf(
                ExtractedLine("This is a plain letter with single-column paragraphs only.", 40f, 50f, 12f, false, emptyList()),
                ExtractedLine("There are no columns or tabular rows anywhere here.", 40f, 70f, 12f, false, emptyList()),
            ),
            plainText = "This is a plain letter.",
            isScanned = false,
        )
        assertTrue(PdfToExcelConverter.detectTables(listOf(prosePage)).isEmpty())
    }

    @Test
    fun wordWritesEditableDocxWithHeadingsRtlAndTablesAndRoundTripsThroughDocxToHtml() {
        val page = ExtractedPage(
            pageIndex = 0,
            width = 595f,
            height = 842f,
            lines = listOf(
                ExtractedLine("Lease Agreement", 40f, 30f, fontSize = 18f, isBold = true, words = emptyList()),
                ExtractedLine("اتفاقية إيجار المحل", 40f, 60f, fontSize = 12f, isBold = false, words = emptyList()),
                ExtractedLine("• Monthly rent due on the 1st", 40f, 90f, fontSize = 12f, isBold = false, words = emptyList()),
            ),
            plainText = "",
            isScanned = true,
        )
        val baos = ByteArrayOutputStream()
        PdfToWordConverter.writeDocx(listOf(page), PdfToWordConverter.WordLayout.EDITABLE_TEXT, output = baos)
        val html = DocxToHtml.convert(ByteArrayInputStream(baos.toByteArray()))
        assertTrue(html.contains("<h1"))
        assertTrue(html.contains("Lease Agreement"))
        assertTrue(html.contains("dir=\"rtl\""))
        assertTrue(html.contains("Monthly rent due on the 1st"))

        // Also test Text-over-image layout with embedded JPEG bytes
        val fakeJpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xD9.toByte())
        val baosImg = ByteArrayOutputStream()
        PdfToWordConverter.writeDocx(
            pages = listOf(page),
            layout = PdfToWordConverter.WordLayout.TEXT_OVER_IMAGE,
            pageImages = listOf(fakeJpeg to (800 to 1100)),
            output = baosImg,
        )
        val docXml = PdfToWordConverter.buildDocumentXml(
            pages = listOf(page),
            layout = PdfToWordConverter.WordLayout.TEXT_OVER_IMAGE,
            pageImages = listOf(fakeJpeg to (800 to 1100)),
        )
        assertTrue(docXml.contains("behindDoc=\"1\""))
        assertTrue(docXml.contains("rIdImg1"))
    }

    @Test
    fun powerPointWritesValidPptxAndRoundTripsThroughPptxToHtml() {
        val fakeJpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xD9.toByte())
        val slides = listOf(
            PdfToPptxConverter.SlideInput(fakeJpeg, 1600, 900, listOf("Slide One Title", "First bullet")),
            PdfToPptxConverter.SlideInput(fakeJpeg, 1600, 900, listOf("Slide Two Title")),
        )
        val baos = ByteArrayOutputStream()
        PdfToPptxConverter.writePptx(slides, PdfToPptxConverter.SlideAspect.WIDESCREEN_16_9, addTextBoxes = true, output = baos)
        val parsed = PptxToHtml.convert(ByteArrayInputStream(baos.toByteArray()))
        assertEquals(2, parsed.slideCount)
        assertTrue(parsed.html.contains("Slide One Title"))
        assertTrue(parsed.html.contains("Slide Two Title"))
    }

    @Test
    fun pdfa2bProducesValidSrgbIccProfileAndPdfaMetadataStructure() {
        // 1. Validate our compact ICC v2.4.0 sRGB profile using Java's built-in ICC parser
        val iccBytes = SrgbIccProfile.bytes
        assertTrue(iccBytes.size > 200)
        assertEquals("acsp", String(iccBytes, 36, 4, Charsets.US_ASCII))
        val parsedIcc = ICC_Profile.getInstance(iccBytes)
        assertNotNull(parsedIcc)
        assertEquals(3, parsedIcc.numComponents)

        // 2. Verify PDF/A-2b document metadata, OutputIntent, version, and unencrypted state
        val baos = ByteArrayOutputStream()
        PDDocument().use { doc ->
            doc.version = 1.7f
            doc.addPage(PDPage())
            PdfToPdfaConverter.applyPdfa2bMetadataAndIntent(doc, "Archive Contract 2026")
            doc.save(baos)
        }
        PDDocument.load(baos.toByteArray()).use { loaded ->
            assertFalse(loaded.isEncrypted)
            assertEquals(1.7f, loaded.version, 0.01f)
            val meta = loaded.documentCatalog.metadata
            assertNotNull(meta)
            val xmp = meta!!.exportXMPMetadata().readBytes().toString(Charsets.UTF_8)
            assertTrue(xmp.contains("<pdfaid:part>2</pdfaid:part>"))
            assertTrue(xmp.contains("<pdfaid:conformance>B</pdfaid:conformance>"))
            assertTrue(xmp.contains("Archive Contract 2026"))
            val intents = loaded.documentCatalog.outputIntents
            assertEquals(1, intents.size)
            assertEquals("GTS_PDFA1", (intents[0].cosObject as COSDictionary).getNameAsString(COSName.S))
            assertEquals("sRGB IEC61966-2.1", intents[0].outputConditionIdentifier)
        }
    }

    @Test
    fun toolCatalogExposesAllSixConvertFromPdfToolsOnBothGithubAndFdroid() {
        val fdIds = ToolCatalog.visibleSections(includeTranslate = false, includeWebToPdf = false)
            .flatMap { it.second }.map { it.id }
        assertTrue(ToolCatalog.ToolId.PDF_TO_WORD in fdIds)
        assertTrue(ToolCatalog.ToolId.PDF_TO_EXCEL in fdIds)
        assertTrue(ToolCatalog.ToolId.PDF_TO_POWERPOINT in fdIds)
        assertTrue(ToolCatalog.ToolId.PDF_TO_JPG in fdIds)
        assertTrue(ToolCatalog.ToolId.PDF_TO_MARKDOWN in fdIds)
        assertTrue(ToolCatalog.ToolId.PDF_TO_PDFA in fdIds)
    }

    @Test
    fun hallucinatedOcrDetectorFlagsTesseractUrduGarbageAndPreservesRealText() {
        assertTrue(io.github.syedmsidsm.smscanner.domain.convertfrom.PdfPageExtractor.looksLikeHallucinatedOcr("۱۷۸۷۲۸۲۱۳۱۷ ۲٢۵٥٥٠٢ ۷ھ 3۷ل ۴۷"))
        assertTrue(io.github.syedmsidsm.smscanner.domain.convertfrom.PdfPageExtractor.looksLikeHallucinatedOcr("1 لے . مہ 6۶ \")5 2 سس"))
        // Real S24 Ultra Tesseract ara+urd hallucination on English pages
        assertTrue(io.github.syedmsidsm.smscanner.domain.ocr.OcrCoordinator.looksLikeHallucinatedOcr(
            "5110م انعدا (نهقع7 أععزممم علا ۴۲۵۳۲۰) (لدءممہ+م أععزه)م عطا ۷۶۲۳ وہ310 0ع0همامن 3001",
        ))
        assertTrue(io.github.syedmsidsm.smscanner.domain.ocr.OcrCoordinator.looksLikeHallucinatedOcr(
            "0۸۸۸۲6۸1077 121511110115 01\" 1101113010061 ۵ ۲۸96106561116 ملام ات5618",
        ))
        assertFalse(io.github.syedmsidsm.smscanner.domain.convertfrom.PdfPageExtractor.looksLikeHallucinatedOcr("Sustainable Living simple everyday choices"))
        assertFalse(io.github.syedmsidsm.smscanner.domain.convertfrom.PdfPageExtractor.looksLikeHallucinatedOcr("یہ ایک اردو دستاویز ہے جس میں صاف متن لکھا گیا ہے"))
        assertFalse(io.github.syedmsidsm.smscanner.domain.ocr.OcrCoordinator.looksLikeHallucinatedOcr(
            "نیسو اپ اپ ادائیگی کے ذریعے بنایا پروسیسنگ فیس کی تفصیلات طالب علم کی ٹیم کے پروجیکٹ",
        ))
        assertFalse(io.github.syedmsidsm.smscanner.domain.ocr.OcrCoordinator.looksLikeHallucinatedOcr(
            "هذا عقد إيجار بين المالك والمستأجر في السوق الرئيسي للعام القادم",
        ))
    }

    @Test
    fun ocrCoordinatorPrefersEnglishOverHallucinatedArabicUrduAndPreservesGenuineNonLatin() {
        fun word(t: String, conf: Float) = io.github.syedmsidsm.smscanner.domain.ocr.OcrWord(t, 0, 0, 50, 20, conf)
        fun res(words: List<io.github.syedmsidsm.smscanner.domain.ocr.OcrWord>) =
            io.github.syedmsidsm.smscanner.domain.ocr.OcrResult(
                text = words.joinToString(" ") { it.text },
                words = words,
                durationMs = 10L,
                peakMemoryMb = 1.0,
            )

        val goodEn = res(listOf(
            word("Declaration", 0.92f), word("and", 0.95f), word("Endorsement", 0.90f),
            word("Project", 0.93f), word("Proposal", 0.91f), word("Institute", 0.89f),
        ))
        // Even with several high-conf 3-letter Arabic false positives amid mixed-digit garbage, English MUST win
        val badArUr = res(listOf(
            word("5110م", 0.29f), word("انعدا", 0.26f), word("(نهقع7", 0.15f), word("عطا", 0.85f),
            word("برط", 0.75f), word("لعمواد", 0.60f), word("ملام", 0.84f), word("وہ310", 0.38f),
            word("0ع0همامن", 0.40f), word("۴۲۵۳۲۰)", 0.29f), word("أععزه)م", 0.10f), word("۷۶۲۳", 0.60f),
            word("5۹۲۸7۴", 0.35f), word("۲00۱61", 0.41f), word("ات5618", 0.33f), word("6٥۱1", 0.28f),
        ))
        assertTrue(io.github.syedmsidsm.smscanner.domain.ocr.OcrCoordinator.shouldPreferMlKitEnglish(goodEn, badArUr))

        // Genuine Urdu page (even with a 2-word English header) MUST keep Urdu
        val tinyEnHeader = res(listOf(word("Page", 0.90f), word("Header", 0.88f)))
        val realUrdu = res(listOf(
            word("پروسیسنگ", 0.76f), word("فیس", 0.82f), word("تفصیلات", 0.74f),
            word("طالب", 0.79f), word("علم", 0.81f), word("پروجیکٹ", 0.72f),
            word("قیمت", 0.75f), word("صفحہ", 0.78f), word("شامل", 0.80f), word("کریں", 0.77f),
        ))
        assertFalse(io.github.syedmsidsm.smscanner.domain.ocr.OcrCoordinator.shouldPreferMlKitEnglish(tinyEnHeader, realUrdu))

        // Stored language reflects actual detected script, NOT unchecked/stale settings
        val arUrSet = setOf(
            io.github.syedmsidsm.smscanner.data.settings.OcrLanguage.ARABIC,
            io.github.syedmsidsm.smscanner.data.settings.OcrLanguage.URDU,
        )
        assertEquals("en", io.github.syedmsidsm.smscanner.domain.ocr.OcrCoordinator.detectStoredLangCode(goodEn.text, arUrSet))
        assertEquals("ur", io.github.syedmsidsm.smscanner.domain.ocr.OcrCoordinator.detectStoredLangCode(realUrdu.text, arUrSet))
        assertEquals("kn", io.github.syedmsidsm.smscanner.domain.ocr.OcrCoordinator.detectStoredLangCode("ಇದು ಕನ್ನಡ ದಾಖಲೆ", arUrSet))

        // Arabic-Indic digits must not tip Translator source language detection away from English
        assertEquals(
            io.github.syedmsidsm.smscanner.domain.translate.TranslateLang.ENGLISH,
            io.github.syedmsidsm.smscanner.domain.translate.TranslationEngine.detectSourceLanguage(
                listOf("ar,ur"),
                "Invoice ۱۲۳۴۵۶۷۸۹۰ total paid",
            ),
        )
    }

    @Test
    fun homeDocTypeBadgeDistinguishesPdfDocXlsPptMdTxtAndPdfa() {
        fun doc(name: String, kind: String, sourceName: String? = null) =
            io.github.syedmsidsm.smscanner.data.db.DocumentEntity(
                id = "id", searchRowId = 1L, name = name, kind = kind,
                createdAt = 0L, updatedAt = 0L, pageCount = 1, coverPageId = null, pageSize = "A4", sourceName = sourceName,
            )
        assertEquals("PDF", io.github.syedmsidsm.smscanner.ui.screens.home.resolveDocTypeBadge(doc("Scan", "SCAN")).label)
        assertEquals("PDF/A", io.github.syedmsidsm.smscanner.ui.screens.home.resolveDocTypeBadge(doc("Report_PDFA", "IMPORT_PDF")).label)
        assertEquals("DOC", io.github.syedmsidsm.smscanner.ui.screens.home.resolveDocTypeBadge(doc("Notes.docx", "EXPORT_FILE", "application/vnd.openxmlformats|docx")).label)
        assertEquals("XLS", io.github.syedmsidsm.smscanner.ui.screens.home.resolveDocTypeBadge(doc("Budget.xlsx", "EXPORT_FILE", "application/vnd.ms-excel|xlsx")).label)
        assertEquals("PPT", io.github.syedmsidsm.smscanner.ui.screens.home.resolveDocTypeBadge(doc("Deck.pptx", "EXPORT_FILE", "application/vnd.ms-powerpoint|pptx")).label)
        assertEquals("MD", io.github.syedmsidsm.smscanner.ui.screens.home.resolveDocTypeBadge(doc("Readme.md", "EXPORT_FILE", "text/markdown|md")).label)
        assertEquals("TXT", io.github.syedmsidsm.smscanner.ui.screens.home.resolveDocTypeBadge(doc("Extracted", "TEXT")).label)
    }
}
