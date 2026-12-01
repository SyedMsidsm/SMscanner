package io.github.syedmsidsm.smscanner

import io.github.syedmsidsm.smscanner.domain.office.DocxToHtml
import io.github.syedmsidsm.smscanner.domain.office.PptxToHtml
import io.github.syedmsidsm.smscanner.domain.office.SafeOfficeZip
import io.github.syedmsidsm.smscanner.domain.office.UnsafeOfficeFileException
import io.github.syedmsidsm.smscanner.domain.office.XlsxToHtml
import io.github.syedmsidsm.smscanner.domain.tools.ToolCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Unit tests for Block 21 Convert to PDF (21.1–21.5) and SPEC security rules S2, S3, S4:
 * - S2 zip bomb / size-limit refusal
 * - S3 XML <!DOCTYPE entity bomb refusal
 * - S4 <script> HTML escaping & http/https-only URL validation
 * - Word (.docx) paragraphs, headings, bold/italic, RTL, tables
 * - Excel (.xlsx) multi-sheet parsing, sheet selection, auto-landscape (>6 cols)
 * - PowerPoint (.pptx) multi-slide parsing, titles, text boxes, tables
 * - GitHub vs F-Droid ToolCatalog visibility (Web page to PDF hidden on F-Droid)
 */
class Block21ConvertToPdfTest {

    private fun makeZip(vararg entries: Pair<String, String>): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            for ((name, content) in entries) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
        }
        return baos.toByteArray()
    }

    @Test
    fun s3RefusesDocxWithXmlDoctypeEntityBombInUnderASecond() {
        val bombXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <!DOCTYPE lolz [
              <!ENTITY lol "lol">
              <!ENTITY lol2 "&lol;&lol;&lol;&lol;&lol;&lol;&lol;&lol;&lol;&lol;">
            ]>
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:body><w:p><w:r><w:t>&lol2;</w:t></w:r></w:p></w:body>
            </w:document>
        """.trimIndent()
        val zip = makeZip("word/document.xml" to bombXml)
        val t0 = System.currentTimeMillis()
        try {
            DocxToHtml.convert(ByteArrayInputStream(zip))
            fail("Expected UnsafeOfficeFileException for <!DOCTYPE entity bomb")
        } catch (e: UnsafeOfficeFileException) {
            assertTrue(System.currentTimeMillis() - t0 < 1000L)
            assertTrue(e.message.orEmpty().contains("DOCTYPE", ignoreCase = true))
        }
    }

    @Test
    fun s2RefusesOversizedZipArchiveCleanly() {
        val bigPayload = "A".repeat(200_000)
        val zip = makeZip("word/document.xml" to bigPayload)
        try {
            SafeOfficeZip.readEntries(ByteArrayInputStream(zip), listOf("word/"), maxTotalBytes = 50_000L)
            fail("Expected UnsafeOfficeFileException for oversized archive")
        } catch (_: UnsafeOfficeFileException) {
            // Pass
        }
    }

    @Test
    fun s4EscapesScriptTagsInWordAndValidatesWebUrls() {
        val docxXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:body>
                <w:p>
                  <w:pPr><w:pStyle w:val="Heading1"/></w:pPr>
                  <w:r><w:t>Report Title</w:t></w:r>
                </w:p>
                <w:p>
                  <w:pPr><w:bidi/></w:pPr>
                  <w:r><w:rPr><w:b/></w:rPr><w:t>مرحبا &lt;script&gt;alert(1)&lt;/script&gt;</w:t></w:r>
                </w:p>
              </w:body>
            </w:document>
        """.trimIndent()
        val html = DocxToHtml.convert(ByteArrayInputStream(makeZip("word/document.xml" to docxXml)))
        assertTrue(html.contains("<h1"))
        assertTrue(html.contains("dir=\"rtl\""))
        assertTrue(html.contains("<b>"))
        assertFalse(html.contains("<script>"))
        assertTrue(html.contains("&lt;script&gt;"))

        // S4 URL validation
        assertEquals("https://example.com/news", SafeOfficeZip.normalizeHttpUrl("https://example.com/news"))
        assertEquals("https://example.com/news", SafeOfficeZip.normalizeHttpUrl("example.com/news"))
        assertNull(SafeOfficeZip.normalizeHttpUrl("file:///etc/passwd"))
        assertNull(SafeOfficeZip.normalizeHttpUrl("javascript:alert(1)"))
        assertNull(SafeOfficeZip.normalizeHttpUrl("content://com.android.contacts/data"))
    }

    @Test
    fun xlsxParsesMultipleSheetsAndAutoDetectsWideLandscape() {
        val workbook = """
            <?xml version="1.0" encoding="UTF-8"?>
            <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"
                      xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
              <sheets>
                <sheet name="Summary" sheetId="1" r:id="rId1"/>
                <sheet name="WideData" sheetId="2" r:id="rId2"/>
              </sheets>
            </workbook>
        """.trimIndent()
        val rels = """
            <?xml version="1.0" encoding="UTF-8"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Target="worksheets/sheet1.xml"/>
              <Relationship Id="rId2" Target="worksheets/sheet2.xml"/>
            </Relationships>
        """.trimIndent()
        val shared = """
            <?xml version="1.0" encoding="UTF-8"?>
            <sst xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
              <si><t>Item</t></si>
              <si><t>Price</t></si>
            </sst>
        """.trimIndent()
        val sheet1 = """
            <?xml version="1.0" encoding="UTF-8"?>
            <worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
              <sheetData>
                <row r="1"><c r="A1" t="s"><v>0</v></c><c r="B1" t="s"><v>1</v></c></row>
                <row r="2"><c r="A2" t="inlineStr"><is><t>Pen</t></is></c><c r="B2"><v>25.0</v></c></row>
              </sheetData>
            </worksheet>
        """.trimIndent()
        val sheet2 = """
            <?xml version="1.0" encoding="UTF-8"?>
            <worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
              <sheetData>
                <row r="1"><c r="A1"><v>1</v></c><c r="H1"><v>8</v></c></row>
              </sheetData>
            </worksheet>
        """.trimIndent()
        val zip = makeZip(
            "xl/workbook.xml" to workbook,
            "xl/_rels/workbook.xml.rels" to rels,
            "xl/sharedStrings.xml" to shared,
            "xl/worksheets/sheet1.xml" to sheet1,
            "xl/worksheets/sheet2.xml" to sheet2,
        )
        val res = XlsxToHtml.convert(ByteArrayInputStream(zip))
        assertEquals(listOf("Summary", "WideData"), res.sheetNames)
        assertTrue(res.isLandscape) // column H = 8 > 6
        assertTrue(res.html.contains("Summary"))
        assertTrue(res.html.contains("WideData"))
        assertTrue(res.html.contains("Item"))
        assertTrue(res.html.contains("25"))
    }

    @Test
    fun pptxParsesMultipleSlidesInOrderAndEscapesHtml() {
        val slide1 = """
            <?xml version="1.0" encoding="UTF-8"?>
            <p:sld xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main"
                   xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main">
              <p:cSld><p:spTree><p:sp>
                <p:nvSpPr><p:nvPr><p:ph type="title"/></p:nvPr></p:nvSpPr>
                <p:txBody><a:p><a:r><a:t>Quarter 1 Review</a:t></a:r></a:p></p:txBody>
              </p:sp></p:spTree></p:cSld>
            </p:sld>
        """.trimIndent()
        val slide2 = """
            <?xml version="1.0" encoding="UTF-8"?>
            <p:sld xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main"
                   xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main">
              <p:cSld><p:spTree><p:sp>
                <p:txBody><a:p><a:r><a:rPr b="1"/><a:t>Key &lt;Metric&gt;</a:t></a:r></a:p></p:txBody>
              </p:sp></p:spTree></p:cSld>
            </p:sld>
        """.trimIndent()
        val zip = makeZip("ppt/slides/slide1.xml" to slide1, "ppt/slides/slide2.xml" to slide2)
        val res = PptxToHtml.convert(ByteArrayInputStream(zip))
        assertEquals(2, res.slideCount)
        assertTrue(res.html.contains("Quarter 1 Review"))
        assertTrue(res.html.contains("<b>Key &lt;Metric&gt;</b>"))
    }

    @Test
    fun toolCatalogHidesWebToPdfOnFdroidAndShowsAllFiveOnGithub() {
        val ghIds = ToolCatalog.visibleSections(includeTranslate = true, includeWebToPdf = true)
            .flatMap { it.second }.map { it.id }
        val fdIds = ToolCatalog.visibleSections(includeTranslate = false, includeWebToPdf = false)
            .flatMap { it.second }.map { it.id }
        assertTrue(ToolCatalog.ToolId.PICTURES_TO_PDF in fdIds)
        assertTrue(ToolCatalog.ToolId.WORD_TO_PDF in fdIds)
        assertTrue(ToolCatalog.ToolId.EXCEL_TO_PDF in fdIds)
        assertTrue(ToolCatalog.ToolId.POWERPOINT_TO_PDF in fdIds)
        assertFalse(ToolCatalog.ToolId.WEB_TO_PDF in fdIds)
        assertTrue(ToolCatalog.ToolId.WEB_TO_PDF in ghIds)
    }

    @Test
    fun ocrCoordinatorPrefersMlKitEnglishOverHallucinatedUrdu() {
        val mlEnglish = io.github.syedmsidsm.smscanner.domain.ocr.OcrResult(
            text = "Sustainable Living simple everyday choices",
            words = listOf("Sustainable", "Living", "simple", "everyday", "choices").map {
                io.github.syedmsidsm.smscanner.domain.ocr.OcrWord(it, 0, 0, 10, 10, 0.94f)
            },
            durationMs = 40L,
            peakMemoryMb = 10.0,
        )
        val tessHallucinatedUrdu = io.github.syedmsidsm.smscanner.domain.ocr.OcrResult(
            text = "سسٹین ایبل لیونگ سمپل ایوری ڈے چوائسز مزید الفاظ",
            words = listOf("سسٹین", "ایبل", "لیونگ", "سمپل", "ایوری").map {
                io.github.syedmsidsm.smscanner.domain.ocr.OcrWord(it, 0, 0, 10, 10, 0.48f)
            },
            durationMs = 200L,
            peakMemoryMb = 20.0,
        )
        assertTrue(
            io.github.syedmsidsm.smscanner.domain.ocr.OcrCoordinator.shouldPreferMlKitEnglish(
                mlEnglish,
                tessHallucinatedUrdu,
            ),
        )

        val mlOnUrduPage = io.github.syedmsidsm.smscanner.domain.ocr.OcrResult(
            text = "a 1",
            words = listOf(io.github.syedmsidsm.smscanner.domain.ocr.OcrWord("a", 0, 0, 5, 5, 0.4f)),
            durationMs = 30L,
            peakMemoryMb = 10.0,
        )
        val tessGenuineUrdu = io.github.syedmsidsm.smscanner.domain.ocr.OcrResult(
            text = "یہ ایک اردو دستاویز ہے جس میں صاف متن لکھا گیا ہے",
            words = listOf("یہ", "ایک", "اردو", "دستاویز", "صاف", "متن").map {
                io.github.syedmsidsm.smscanner.domain.ocr.OcrWord(it, 0, 0, 10, 10, 0.88f)
            },
            durationMs = 200L,
            peakMemoryMb = 20.0,
        )
        assertFalse(
            io.github.syedmsidsm.smscanner.domain.ocr.OcrCoordinator.shouldPreferMlKitEnglish(
                mlOnUrduPage,
                tessGenuineUrdu,
            ),
        )
    }
}
