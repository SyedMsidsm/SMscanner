package io.github.syedmsidsm.smscanner.domain.office

import io.github.syedmsidsm.smscanner.domain.ocr.ReadingOrderFormatter
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Minimal, valid OOXML (.docx) writer built purely on java.util.zip (SPEC Block 8 step 8).
 * Writes one section per scanned page with explicit page breaks and <w:bidi/> on RTL (Arabic/Urdu) paragraphs
 * so documents open cleanly in Microsoft Word and Google Docs.
 */
object DocxExporter {

    fun writeDocx(pageTexts: List<String>, output: OutputStream) {
        val docXml = buildDocumentXml(pageTexts)
        ZipOutputStream(output).use { zip ->
            addEntry(zip, "[Content_Types].xml", CONTENT_TYPES_XML)
            addEntry(zip, "_rels/.rels", RELS_XML)
            addEntry(zip, "word/document.xml", docXml)
        }
    }

    internal fun buildDocumentXml(pageTexts: List<String>): String {
        val sb = StringBuilder()
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
        sb.append("<w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\">")
        sb.append("<w:body>")

        pageTexts.forEachIndexed { pageIdx, rawText ->
            if (pageIdx > 0) {
                sb.append("<w:p><w:r><w:br w:type=\"page\"/></w:r></w:p>")
            }
            val lines = rawText.replace("\r\n", "\n").split('\n')
            for (line in lines) {
                val rtl = ReadingOrderFormatter.isRtlText(line)
                sb.append("<w:p>")
                if (rtl) {
                    sb.append("<w:pPr><w:bidi/><w:jc w:val=\"right\"/></w:pPr>")
                }
                if (line.isNotEmpty()) {
                    sb.append("<w:r>")
                    if (rtl) sb.append("<w:rPr><w:rtl/></w:rPr>")
                    sb.append("<w:t xml:space=\"preserve\">")
                    sb.append(escapeXml(line))
                    sb.append("</w:t></w:r>")
                }
                sb.append("</w:p>")
            }
        }

        sb.append("<w:sectPr/></w:body></w:document>")
        return sb.toString()
    }

    private fun addEntry(zip: ZipOutputStream, name: String, content: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun escapeXml(s: String): String = buildString(s.length) {
        for (ch in s) {
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> append(ch)
            }
        }
    }

    private const val CONTENT_TYPES_XML =
        "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">" +
            "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>" +
            "<Default Extension=\"xml\" ContentType=\"application/xml\"/>" +
            "<Override PartName=\"/word/document.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml\"/>" +
            "</Types>"

    private const val RELS_XML =
        "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
            "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"word/document.xml\"/>" +
            "</Relationships>"
}
