package io.github.syedmsidsm.smscanner.domain.office

import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.InputStream
import java.util.Base64

/**
 * Hardened Word (.docx) to HTML converter (SPEC Block 21.2, S2, S3, S4).
 * Supports paragraphs, headings, bold/italic/underline/size, lists, tables, embedded images,
 * and right-to-left (Arabic/Urdu) paragraphs.
 */
object DocxToHtml {

    fun convert(docxInputStream: InputStream, pageCssSize: String = "A4"): String {
        val zipEntries = SafeOfficeZip.readEntries(
            docxInputStream,
            allowedPrefixes = listOf("word/document.xml", "word/_rels/document.xml.rels", "word/media/"),
        )
        val relsMap = parseRelationships(zipEntries["word/_rels/document.xml.rels"])
        val documentBytes = zipEntries["word/document.xml"]
            ?: return wrapHtml("<p>No document body found.</p>", pageCssSize)
        val bodyHtml = parseDocumentXml(documentBytes, relsMap, zipEntries)
        return wrapHtml(bodyHtml, pageCssSize)
    }

    private fun wrapHtml(body: String, pageCssSize: String): String = """
        <!DOCTYPE html>
        <html>
        <head>
        <meta charset="utf-8">
        <style>
          @page { size: $pageCssSize; margin: 18mm; }
          body { font-family: sans-serif; font-size: 11pt; line-height: 1.5; color: #111; margin: 18px; }
          p { margin: 0 0 8pt 0; }
          h1 { font-size: 20pt; margin: 12pt 0 6pt 0; }
          h2 { font-size: 16pt; margin: 10pt 0 5pt 0; }
          h3 { font-size: 14pt; margin: 8pt 0 4pt 0; }
          h4 { font-size: 12.5pt; margin: 6pt 0 3pt 0; }
          h5, h6 { font-size: 11pt; margin: 4pt 0 2pt 0; font-weight: bold; }
          table { border-collapse: collapse; width: 100%; margin: 8pt 0; }
          td, th { border: 1px solid #777; padding: 5pt 7pt; vertical-align: top; }
          ul, ol { margin: 0 0 8pt 20pt; padding: 0; }
          li { margin-bottom: 4pt; }
          img { max-width: 100%; height: auto; display: block; margin: 8pt auto; }
        </style>
        </head>
        <body>
        $body
        </body>
        </html>
    """.trimIndent()

    private fun parseRelationships(relsBytes: ByteArray?): Map<String, String> {
        if (relsBytes == null) return emptyMap()
        val rels = mutableMapOf<String, String>()
        val doc = SafeOfficeZip.parseXmlSafely(relsBytes)
        val list = doc.getElementsByTagName("Relationship")
        for (i in 0 until list.length) {
            val elem = list.item(i) as? Element ?: continue
            val id = elem.getAttribute("Id")
            val target = elem.getAttribute("Target")
            if (id.isNotEmpty() && target.isNotEmpty()) rels[id] = target
        }
        return rels
    }

    private fun parseDocumentXml(
        docBytes: ByteArray,
        relsMap: Map<String, String>,
        zipEntries: Map<String, ByteArray>,
    ): String {
        val out = StringBuilder()
        val doc = SafeOfficeZip.parseXmlSafely(docBytes)
        val bodyList = doc.getElementsByTagNameNS("*", "body")
        val body = if (bodyList.length > 0) bodyList.item(0) as? Element else doc.documentElement
        if (body == null) return ""

        var inList = false
        fun closeListIfOpen() {
            if (inList) {
                out.append("</ul>\n")
                inList = false
            }
        }

        var child = body.firstChild
        while (child != null) {
            if (child.nodeType == Node.ELEMENT_NODE) {
                val elem = child as Element
                val localName = elem.localName ?: elem.nodeName.substringAfterLast(':')
                when (localName) {
                    "p" -> {
                        val pr = parseParagraph(elem, relsMap, zipEntries)
                        if (pr != null) {
                            if (pr.isListItem) {
                                val listDir = if (pr.isRtl) " dir=\"rtl\"" else " dir=\"auto\""
                                if (!inList) {
                                    out.append("<ul$listDir>\n")
                                    inList = true
                                }
                                out.append("  <li$listDir>${pr.content}</li>\n")
                            } else {
                                closeListIfOpen()
                                val dir = if (pr.isRtl) " dir=\"rtl\"" else " dir=\"auto\""
                                if (pr.headingLevel in 1..6) {
                                    out.append("<h${pr.headingLevel}$dir>${pr.content}</h${pr.headingLevel}>\n")
                                } else {
                                    out.append("<p$dir>${pr.content}</p>\n")
                                }
                            }
                        }
                    }
                    "tbl" -> {
                        closeListIfOpen()
                        out.append(parseTable(elem, relsMap, zipEntries))
                    }
                }
            }
            child = child.nextSibling
        }
        closeListIfOpen()
        return out.toString()
    }

    private data class ParagraphResult(
        val content: String,
        val isListItem: Boolean,
        val headingLevel: Int,
        val isRtl: Boolean,
    )

    private fun parseParagraph(
        pElem: Element,
        relsMap: Map<String, String>,
        zipEntries: Map<String, ByteArray>,
    ): ParagraphResult? {
        var isListItem = false
        var headingLevel = 0
        var isRtl = false

        var pChild = pElem.firstChild
        while (pChild != null) {
            if (pChild.nodeType == Node.ELEMENT_NODE) {
                val elem = pChild as Element
                val name = elem.localName ?: elem.nodeName.substringAfterLast(':')
                if (name == "pPr") {
                    var prChild = elem.firstChild
                    while (prChild != null) {
                        if (prChild.nodeType == Node.ELEMENT_NODE) {
                            val prElem = prChild as Element
                            val prName = prElem.localName ?: prElem.nodeName.substringAfterLast(':')
                            when (prName) {
                                "pStyle" -> {
                                    val styleVal = attrVal(prElem)
                                    headingLevel = when {
                                        styleVal.equals("Title", true) || styleVal.equals("Heading1", true) -> 1
                                        styleVal.equals("Heading2", true) -> 2
                                        styleVal.equals("Heading3", true) -> 3
                                        styleVal.equals("Heading4", true) -> 4
                                        styleVal.equals("Heading5", true) -> 5
                                        styleVal.equals("Heading6", true) -> 6
                                        else -> headingLevel
                                    }
                                }
                                "numPr" -> isListItem = true
                                "bidi", "rtl" -> isRtl = true
                            }
                        }
                        prChild = prChild.nextSibling
                    }
                }
            }
            pChild = pChild.nextSibling
        }

        val content = StringBuilder()
        pChild = pElem.firstChild
        while (pChild != null) {
            if (pChild.nodeType == Node.ELEMENT_NODE) {
                val elem = pChild as Element
                val name = elem.localName ?: elem.nodeName.substringAfterLast(':')
                when (name) {
                    "r" -> content.append(parseRun(elem, relsMap, zipEntries))
                    "drawing" -> content.append(parseDrawing(elem, relsMap, zipEntries))
                }
            }
            pChild = pChild.nextSibling
        }

        val trimmed = content.toString().trim()
        if (trimmed.isEmpty()) return null
        return ParagraphResult(trimmed, isListItem, headingLevel, isRtl)
    }

    private fun parseRun(
        rElem: Element,
        relsMap: Map<String, String>,
        zipEntries: Map<String, ByteArray>,
    ): String {
        var isBold = false
        var isItalic = false
        var isUnderline = false
        var fontSizePt: Float? = null
        var isRtl = false

        val sb = StringBuilder()
        var child = rElem.firstChild
        while (child != null) {
            if (child.nodeType == Node.ELEMENT_NODE) {
                val elem = child as Element
                val name = elem.localName ?: elem.nodeName.substringAfterLast(':')
                when (name) {
                    "rPr" -> {
                        var prChild = elem.firstChild
                        while (prChild != null) {
                            if (prChild.nodeType == Node.ELEMENT_NODE) {
                                val prElem = prChild as Element
                                val prName = prElem.localName ?: prElem.nodeName.substringAfterLast(':')
                                when (prName) {
                                    "b" -> {
                                        val v = attrVal(prElem)
                                        isBold = v.isEmpty() || (v != "0" && v != "false")
                                    }
                                    "i" -> {
                                        val v = attrVal(prElem)
                                        isItalic = v.isEmpty() || (v != "0" && v != "false")
                                    }
                                    "u" -> {
                                        val v = attrVal(prElem)
                                        isUnderline = v.isEmpty() || v != "none"
                                    }
                                    "sz" -> attrVal(prElem).toIntOrNull()?.let { fontSizePt = it / 2f }
                                    "rtl", "bidi" -> isRtl = true
                                }
                            }
                            prChild = prChild.nextSibling
                        }
                    }
                    "t" -> {
                        val text = elem.textContent
                        if (text.isNotEmpty()) {
                            var formatted = SafeOfficeZip.escapeHtml(text)
                            if (fontSizePt != null) formatted = "<span style=\"font-size:${fontSizePt}pt\">$formatted</span>"
                            if (isUnderline) formatted = "<u>$formatted</u>"
                            if (isItalic) formatted = "<i>$formatted</i>"
                            if (isBold) formatted = "<b>$formatted</b>"
                            if (isRtl) formatted = "<span dir=\"rtl\">$formatted</span>"
                            sb.append(formatted)
                        }
                    }
                    "tab" -> sb.append("&emsp;")
                    "br" -> sb.append("<br>")
                    "drawing" -> sb.append(parseDrawing(elem, relsMap, zipEntries))
                }
            }
            child = child.nextSibling
        }
        return sb.toString()
    }

    private fun parseDrawing(
        drawingElem: Element,
        relsMap: Map<String, String>,
        zipEntries: Map<String, ByteArray>,
    ): String {
        val blipList = drawingElem.getElementsByTagNameNS("*", "blip")
        if (blipList.length == 0) return ""
        val blip = blipList.item(0) as? Element ?: return ""
        val embedId = blip.getAttributeNS("http://schemas.openxmlformats.org/officeDocument/2006/relationships", "embed")
            .ifEmpty { blip.getAttribute("r:embed") }
            .ifEmpty { blip.getAttribute("embed") }
        if (embedId.isEmpty()) return ""
        val target = relsMap[embedId] ?: return ""
        val imagePath = when {
            target.startsWith("media/") -> "word/$target"
            target.startsWith("/") -> target.removePrefix("/")
            else -> "word/$target"
        }
        val bytes = zipEntries[imagePath] ?: return ""
        val mime = when {
            imagePath.endsWith(".png", true) -> "image/png"
            imagePath.endsWith(".gif", true) -> "image/gif"
            else -> "image/jpeg"
        }
        val b64 = Base64.getEncoder().encodeToString(bytes)
        return "<img src=\"data:$mime;base64,$b64\">"
    }

    private fun parseTable(
        tblElem: Element,
        relsMap: Map<String, String>,
        zipEntries: Map<String, ByteArray>,
    ): String {
        val sb = StringBuilder("<table>\n")
        var tr = tblElem.firstChild
        while (tr != null) {
            if (tr.nodeType == Node.ELEMENT_NODE) {
                val trElem = tr as Element
                if ((trElem.localName ?: trElem.nodeName.substringAfterLast(':')) == "tr") {
                    sb.append("<tr>\n")
                    var tc = trElem.firstChild
                    while (tc != null) {
                        if (tc.nodeType == Node.ELEMENT_NODE) {
                            val tcElem = tc as Element
                            if ((tcElem.localName ?: tcElem.nodeName.substringAfterLast(':')) == "tc") {
                                sb.append("<td dir=\"auto\">")
                                var p = tcElem.firstChild
                                while (p != null) {
                                    if (p.nodeType == Node.ELEMENT_NODE) {
                                        val pElem = p as Element
                                        if ((pElem.localName ?: pElem.nodeName.substringAfterLast(':')) == "p") {
                                            parseParagraph(pElem, relsMap, zipEntries)?.let { sb.append(it.content) }
                                        }
                                    }
                                    p = p.nextSibling
                                }
                                sb.append("</td>\n")
                            }
                        }
                        tc = tc.nextSibling
                    }
                    sb.append("</tr>\n")
                }
            }
            tr = tr.nextSibling
        }
        sb.append("</table>\n")
        return sb.toString()
    }

    private fun attrVal(elem: Element): String =
        elem.getAttributeNS("*", "val").ifEmpty { elem.getAttribute("w:val") }.ifEmpty { elem.getAttribute("val") }
}
