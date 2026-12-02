package io.github.syedmsidsm.smscanner.domain.convertfrom

import android.graphics.Bitmap
import io.github.syedmsidsm.smscanner.di.AppContainer
import io.github.syedmsidsm.smscanner.domain.ocr.ReadingOrderFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Block 22.3 PDF to Word (.docx) converter written purely on java.util.zip (zero Apache POI):
 * - EDITABLE_TEXT: paragraphs, Heading1/Heading2 from font size, bullet lists, simple Word <w:tbl> tables,
 *   and right-to-left (<w:bidi/>) for Arabic/Urdu.
 * - TEXT_OVER_IMAGE: embeds each page's crisp JPEG behind the page (<wp:anchor behindDoc="1">)
 *   plus copyable/editable page text.
 */
object PdfToWordConverter {

    enum class WordLayout {
        EDITABLE_TEXT,
        TEXT_OVER_IMAGE,
    }

    private val BULLET_REGEX = Regex("^[•●◦▪▫■□‣⁃\\-*–—·]\\s+(.+)$")

    suspend fun convertToDocx(
        container: AppContainer,
        source: ConvertFromSource,
        pages: List<ExtractedPage>,
        layout: WordLayout,
        output: OutputStream,
    ) = withContext(Dispatchers.IO) {
        val pageImages = ArrayList<Pair<ByteArray, Pair<Int, Int>>>()
        if (layout == WordLayout.TEXT_OVER_IMAGE) {
            for (page in pages) {
                val bmp = PdfPageExtractor.renderPageBitmap(container, source, page.pageIndex, maxSidePx = 1654)
                if (bmp != null) {
                    try {
                        val baos = ByteArrayOutputStream()
                        bmp.compress(Bitmap.CompressFormat.JPEG, 85, baos)
                        pageImages.add(baos.toByteArray() to (bmp.width to bmp.height))
                    } finally {
                        bmp.recycle()
                    }
                } else {
                    pageImages.add(ByteArray(0) to (1 to 1))
                }
            }
        }
        writeDocx(pages, layout, pageImages, output)
    }

    /** Pure-Kotlin DOCX builder (unit-testable without Android Context). */
    fun writeDocx(
        pages: List<ExtractedPage>,
        layout: WordLayout,
        pageImages: List<Pair<ByteArray, Pair<Int, Int>>> = emptyList(),
        output: OutputStream,
    ) {
        val hasImages = layout == WordLayout.TEXT_OVER_IMAGE && pageImages.any { it.first.isNotEmpty() }
        val docXml = buildDocumentXml(pages, layout, pageImages)

        ZipOutputStream(output).use { zip ->
            addTextEntry(zip, "[Content_Types].xml", buildContentTypes(hasImages))
            addTextEntry(zip, "_rels/.rels", ROOT_RELS_XML)
            addTextEntry(zip, "word/_rels/document.xml.rels", buildDocRels(pageImages, hasImages))
            addTextEntry(zip, "word/styles.xml", STYLES_XML)
            addTextEntry(zip, "word/document.xml", docXml)
            if (hasImages) {
                pageImages.forEachIndexed { idx, (bytes, _) ->
                    if (bytes.isNotEmpty()) {
                        zip.putNextEntry(ZipEntry("word/media/page${idx + 1}.jpg"))
                        zip.write(bytes)
                        zip.closeEntry()
                    }
                }
            }
        }
    }

    internal fun buildDocumentXml(
        pages: List<ExtractedPage>,
        layout: WordLayout,
        pageImages: List<Pair<ByteArray, Pair<Int, Int>>> = emptyList(),
    ): String {
        val allSizes = pages.flatMap { it.lines }.map { it.fontSize }.filter { it > 0f }.sorted()
        val medianSize = if (allSizes.isEmpty()) 12f else allSizes[allSizes.size / 2]

        val sb = StringBuilder()
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
        sb.append("<w:document ")
        sb.append("xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\" ")
        sb.append("xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\" ")
        sb.append("xmlns:wp=\"http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing\" ")
        sb.append("xmlns:a=\"http://schemas.openxmlformats.org/drawingml/2006/main\" ")
        sb.append("xmlns:pic=\"http://schemas.openxmlformats.org/drawingml/2006/picture\">")
        sb.append("<w:body>")

        var docPrId = 1
        pages.forEachIndexed { pageIdx, page ->
            if (pageIdx > 0) {
                sb.append("<w:p><w:r><w:br w:type=\"page\"/></w:r></w:p>")
            }

            if (layout == WordLayout.TEXT_OVER_IMAGE) {
                val imgInfo = pageImages.getOrNull(pageIdx)
                if (imgInfo != null && imgInfo.first.isNotEmpty()) {
                    val (wPx, hPx) = imgInfo.second
                    // A4 content box in EMUs (~6.5 in wide x 9.5 in tall -> 5943600 x 8686800)
                    val maxW = 5_943_600L
                    val maxH = 8_500_000L
                    val scale = minOf(maxW.toDouble() / wPx.coerceAtLeast(1), maxH.toDouble() / hPx.coerceAtLeast(1))
                    val cx = (wPx * scale).toLong().coerceAtLeast(914_400L)
                    val cy = (hPx * scale).toLong().coerceAtLeast(914_400L)
                    val rId = "rIdImg${pageIdx + 1}"
                    sb.append(buildBehindDocImageParagraph(rId, docPrId++, cx, cy))
                }
                appendLinesAsParagraphs(sb, page, medianSize, includeTables = false)
            } else {
                appendLinesAsParagraphs(sb, page, medianSize, includeTables = true)
            }
        }

        // Standard A4 section with clean 0.75-inch margins
        sb.append("<w:sectPr>")
        sb.append("<w:pgSz w:w=\"11906\" w:h=\"16838\"/>")
        sb.append("<w:pgMar w:top=\"1080\" w:right=\"1080\" w:bottom=\"1080\" w:left=\"1080\"/>")
        sb.append("</w:sectPr></w:body></w:document>")
        return sb.toString()
    }

    private fun appendLinesAsParagraphs(
        sb: StringBuilder,
        page: ExtractedPage,
        medianSize: Float,
        includeTables: Boolean,
    ) {
        val tables = if (includeTables) PdfToExcelConverter.detectTables(listOf(page)) else emptyList()
        val tableRowTexts = tables.flatMap { t -> t.rows.map { r -> r.joinToString(" ").trim() } }.toSet()
        var emittedTables = false

        if (page.lines.isEmpty()) {
            val rawLines = page.plainText.replace("\r\n", "\n").split('\n')
            for (raw in rawLines) {
                appendStyledParagraph(sb, raw, styleId = null, bold = false)
            }
            return
        }

        for ((idx, line) in page.lines.withIndex()) {
            val text = line.text.trim()
            if (text.isEmpty()) continue

            if (includeTables && tables.isNotEmpty() && text in tableRowTexts) {
                if (!emittedTables) {
                    emittedTables = true
                    for (t in tables) appendWordTable(sb, t)
                }
                continue
            }

            val bulletMatch = BULLET_REGEX.matchEntire(text)
            val isH1 = (line.fontSize >= medianSize * 1.42f && text.length <= 90) ||
                (page.pageIndex == 0 && idx == 0 && line.isBold && text.length <= 70 && !text.endsWith('.'))
            val isH2 = !isH1 && (line.fontSize >= medianSize * 1.18f && text.length <= 90)

            when {
                isH1 -> appendStyledParagraph(sb, text, styleId = "Heading1", bold = true)
                isH2 -> appendStyledParagraph(sb, text, styleId = "Heading2", bold = true)
                bulletMatch != null -> appendStyledParagraph(sb, "• ${bulletMatch.groupValues[1].trim()}", styleId = null, bold = false)
                else -> appendStyledParagraph(sb, text, styleId = null, bold = line.isBold)
            }
        }
    }

    private fun appendStyledParagraph(
        sb: StringBuilder,
        text: String,
        styleId: String?,
        bold: Boolean,
    ) {
        val rtl = ReadingOrderFormatter.isRtlText(text)
        sb.append("<w:p>")
        if (styleId != null || rtl) {
            sb.append("<w:pPr>")
            if (styleId != null) sb.append("<w:pStyle w:val=\"$styleId\"/>")
            if (rtl) sb.append("<w:bidi/><w:jc w:val=\"right\"/>")
            sb.append("</w:pPr>")
        }
        if (text.isNotEmpty()) {
            sb.append("<w:r>")
            if (bold || rtl) {
                sb.append("<w:rPr>")
                if (bold) sb.append("<w:b/>")
                if (rtl) sb.append("<w:rtl/>")
                sb.append("</w:rPr>")
            }
            sb.append("<w:t xml:space=\"preserve\">${PdfPageExtractor.escapeXml(text)}</w:t></w:r>")
        }
        sb.append("</w:p>")
    }

    private fun appendWordTable(sb: StringBuilder, table: PdfToExcelConverter.DetectedTable) {
        sb.append("<w:tbl><w:tblPr>")
        sb.append("<w:tblW w:w=\"9746\" w:type=\"dxa\"/>")
        sb.append("<w:tblBorders>")
        for (edge in listOf("top", "left", "bottom", "right", "insideH", "insideV")) {
            sb.append("<w:$edge w:val=\"single\" w:sz=\"4\" w:space=\"0\" w:color=\"888888\"/>")
        }
        sb.append("</w:tblBorders></w:tblPr>")
        table.rows.forEachIndexed { rIdx, row ->
            sb.append("<w:tr>")
            for (cell in row) {
                sb.append("<w:tc>")
                appendStyledParagraph(sb, cell, styleId = null, bold = rIdx == 0)
                sb.append("</w:tc>")
            }
            sb.append("</w:tr>")
        }
        sb.append("</w:tbl><w:p/>")
    }

    private fun buildBehindDocImageParagraph(rId: String, id: Int, cx: Long, cy: Long): String =
        "<w:p><w:r><w:drawing>" +
            "<wp:anchor distT=\"0\" distB=\"0\" distL=\"0\" distR=\"0\" simplePos=\"0\" relativeHeight=\"251658240\" behindDoc=\"1\" locked=\"0\" layoutInCell=\"1\" allowOverlap=\"1\">" +
            "<wp:simplePos x=\"0\" y=\"0\"/>" +
            "<wp:positionH relativeFrom=\"margin\"><wp:posOffset>0</wp:posOffset></wp:positionH>" +
            "<wp:positionV relativeFrom=\"margin\"><wp:posOffset>0</wp:posOffset></wp:positionV>" +
            "<wp:extent cx=\"$cx\" cy=\"$cy\"/>" +
            "<wp:wrapNone/>" +
            "<wp:docPr id=\"$id\" name=\"PageImage$id\"/>" +
            "<a:graphic><a:graphicData uri=\"http://schemas.openxmlformats.org/drawingml/2006/picture\">" +
            "<pic:pic><pic:nvPicPr><pic:cNvPr id=\"$id\" name=\"page$id.jpg\"/><pic:cNvPicPr/></pic:nvPicPr>" +
            "<pic:blipFill><a:blip r:embed=\"$rId\"/><a:stretch><a:fillRect/></a:stretch></pic:blipFill>" +
            "<pic:spPr><a:xfrm><a:off x=\"0\" y=\"0\"/><a:ext cx=\"$cx\" cy=\"$cy\"/></a:xfrm><a:prstGeom prst=\"rect\"><a:avLst/></a:prstGeom></pic:spPr>" +
            "</pic:pic></a:graphicData></a:graphic></wp:anchor></w:drawing></w:r></w:p>"

    private fun buildContentTypes(hasImages: Boolean): String = buildString {
        append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
        append("<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">")
        append("<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>")
        append("<Default Extension=\"xml\" ContentType=\"application/xml\"/>")
        if (hasImages) append("<Default Extension=\"jpg\" ContentType=\"image/jpeg\"/>")
        append("<Override PartName=\"/word/document.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml\"/>")
        append("<Override PartName=\"/word/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml\"/>")
        append("</Types>")
    }

    private fun buildDocRels(pageImages: List<Pair<ByteArray, Pair<Int, Int>>>, hasImages: Boolean): String = buildString {
        append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
        append("<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">")
        append("<Relationship Id=\"rIdStyles\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/>")
        if (hasImages) {
            pageImages.forEachIndexed { idx, (bytes, _) ->
                if (bytes.isNotEmpty()) {
                    append("<Relationship Id=\"rIdImg${idx + 1}\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/image\" Target=\"media/page${idx + 1}.jpg\"/>")
                }
            }
        }
        append("</Relationships>")
    }

    private fun addTextEntry(zip: ZipOutputStream, name: String, content: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private const val ROOT_RELS_XML =
        "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
            "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"word/document.xml\"/>" +
            "</Relationships>"

    private const val STYLES_XML =
        "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<w:styles xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\">" +
            "<w:style w:type=\"paragraph\" w:default=\"1\" w:styleId=\"Normal\"><w:name w:val=\"Normal\"/><w:rPr><w:sz w:val=\"22\"/></w:rPr></w:style>" +
            "<w:style w:type=\"paragraph\" w:styleId=\"Heading1\"><w:name w:val=\"heading 1\"/><w:pPr><w:spacing w:before=\"240\" w:after=\"120\"/></w:pPr><w:rPr><w:b/><w:sz w:val=\"36\"/></w:rPr></w:style>" +
            "<w:style w:type=\"paragraph\" w:styleId=\"Heading2\"><w:name w:val=\"heading 2\"/><w:pPr><w:spacing w:before=\"180\" w:after=\"80\"/></w:pPr><w:rPr><w:b/><w:sz w:val=\"28\"/></w:rPr></w:style>" +
            "</w:styles>"
}
