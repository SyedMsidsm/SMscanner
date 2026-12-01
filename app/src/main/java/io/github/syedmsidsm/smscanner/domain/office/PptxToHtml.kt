package io.github.syedmsidsm.smscanner.domain.office

import org.w3c.dom.Element
import java.io.InputStream
import java.util.Base64

data class PptxResult(
    val html: String,
    val slideCount: Int,
)

/**
 * Hardened PowerPoint (.pptx) to HTML converter (SPEC Block 21.4, S2, S3, S4).
 * Extracts each slide's text boxes, titles, simple tables, and embedded pictures,
 * rendering one landscape slide per page. Notes, animations, and complex effects are not kept.
 */
object PptxToHtml {

    fun countSlides(pptxInputStream: InputStream): Int {
        val entries = SafeOfficeZip.readEntries(pptxInputStream, listOf("ppt/slides/slide"))
        return entries.keys.count { it.matches(Regex("^ppt/slides/slide\\d+\\.xml$", RegexOption.IGNORE_CASE)) }
    }

    fun convert(pptxInputStream: InputStream): PptxResult {
        val entries = SafeOfficeZip.readEntries(
            pptxInputStream,
            allowedPrefixes = listOf(
                "ppt/presentation.xml",
                "ppt/_rels/presentation.xml.rels",
                "ppt/slides/",
                "ppt/media/",
            ),
        )
        val slidePaths = resolveSlideOrder(entries)
        val slidesHtml = StringBuilder()

        for ((idx, slidePath) in slidePaths.withIndex()) {
            val slideBytes = entries[slidePath] ?: continue
            val slideName = slidePath.substringAfterLast('/')
            val relsPath = "ppt/slides/_rels/$slideName.rels"
            val rels = parseRels(entries[relsPath])
            val slideContent = parseSlide(slideBytes, rels, entries, idx + 1)
            slidesHtml.append(slideContent)
        }

        val css = """
            <!DOCTYPE html>
            <html>
            <head>
            <meta charset="utf-8">
            <style>
              @page { size: A4 landscape; margin: 0; }
              html, body { font-family: sans-serif; color: #111; margin: 0; padding: 0; background: #fff; width: 1123px; }
              .slide {
                box-sizing: border-box;
                width: 1123px;
                height: 794px;
                max-height: 794px;
                overflow: hidden;
                padding: 36px 48px;
                background: #fff;
                page-break-after: always;
              }
              .slide:last-child { page-break-after: auto; }
              .slide-num { font-size: 11px; color: #777; margin-bottom: 12px; }
              .slide-title { font-size: 28px; font-weight: bold; margin: 0 0 16px 0; color: #111; line-height: 1.25; }
              .slide-p { font-size: 17px; line-height: 1.45; margin: 0 0 10px 0; }
              table { border-collapse: collapse; width: 100%; margin: 12px 0; }
              td { border: 1px solid #888; padding: 6px 10px; font-size: 14px; }
              img { max-width: 90%; max-height: 460px; display: block; margin: 12px auto; object-fit: contain; }
            </style>
            </head>
            <body>
        """.trimIndent()

        return PptxResult(
            html = "$css\n$slidesHtml\n</body>\n</html>",
            slideCount = slidePaths.size,
        )
    }

    private fun resolveSlideOrder(entries: Map<String, ByteArray>): List<String> {
        val presBytes = entries["ppt/presentation.xml"]
        val rels = parseRels(entries["ppt/_rels/presentation.xml.rels"])
        val ordered = mutableListOf<String>()

        if (presBytes != null) {
            val doc = SafeOfficeZip.parseXmlSafely(presBytes)
            val sldIds = doc.getElementsByTagNameNS("*", "sldId")
            for (i in 0 until sldIds.length) {
                val el = sldIds.item(i) as? Element ?: continue
                val rId = el.getAttributeNS("http://schemas.openxmlformats.org/officeDocument/2006/relationships", "id")
                    .ifEmpty { el.getAttribute("r:id") }
                    .ifEmpty { el.getAttribute("id") }
                val target = rels[rId] ?: continue
                val full = when {
                    target.startsWith("ppt/") -> target
                    target.startsWith("/") -> target.removePrefix("/")
                    else -> "ppt/$target"
                }
                if (entries.containsKey(full)) ordered.add(full)
            }
        }
        if (ordered.isNotEmpty()) return ordered

        // Fallback: sort slide1.xml, slide2.xml, ... numerically
        return entries.keys
            .filter { it.matches(Regex("^ppt/slides/slide\\d+\\.xml$", RegexOption.IGNORE_CASE)) }
            .sortedBy { Regex("\\d+").find(it)?.value?.toIntOrNull() ?: 0 }
    }

    private fun parseRels(bytes: ByteArray?): Map<String, String> {
        if (bytes == null) return emptyMap()
        val map = mutableMapOf<String, String>()
        val doc = SafeOfficeZip.parseXmlSafely(bytes)
        val rels = doc.getElementsByTagName("Relationship")
        for (i in 0 until rels.length) {
            val el = rels.item(i) as? Element ?: continue
            val id = el.getAttribute("Id")
            val target = el.getAttribute("Target")
            if (id.isNotEmpty() && target.isNotEmpty()) map[id] = target
        }
        return map
    }

    private fun parseSlide(
        slideBytes: ByteArray,
        rels: Map<String, String>,
        entries: Map<String, ByteArray>,
        slideNumber: Int,
    ): String {
        val doc = SafeOfficeZip.parseXmlSafely(slideBytes)
        val sb = StringBuilder()
        sb.append("<div class=\"slide\">\n")
        sb.append("  <div class=\"slide-num\">Slide $slideNumber</div>\n")

        // 1. Extract text boxes (<p:sp>)
        val shapes = doc.getElementsByTagNameNS("*", "sp")
        var firstTextSeen = false
        for (i in 0 until shapes.length) {
            val sp = shapes.item(i) as? Element ?: continue
            val phList = sp.getElementsByTagNameNS("*", "ph")
            val phType = if (phList.length > 0) (phList.item(0) as? Element)?.getAttribute("type").orEmpty() else ""
            val isTitle = phType.equals("title", true) || phType.equals("ctrTitle", true)

            val paras = sp.getElementsByTagNameNS("*", "p")
            for (pIdx in 0 until paras.length) {
                val pElem = paras.item(pIdx) as? Element ?: continue
                val line = extractParagraphHtml(pElem)
                if (line.isBlank()) continue
                val cssClass = if (isTitle || (!firstTextSeen && pIdx == 0)) "slide-title" else "slide-p"
                firstTextSeen = true
                sb.append("  <div class=\"$cssClass\" dir=\"auto\">$line</div>\n")
            }
        }

        // Fallback: if slide had text outside <p:sp> (e.g. SmartArt / graphicFrame), grab <a:p> blocks
        if (!firstTextSeen) {
            val allParas = doc.getElementsByTagNameNS("*", "p")
            for (pIdx in 0 until allParas.length) {
                val pElem = allParas.item(pIdx) as? Element ?: continue
                val line = extractParagraphHtml(pElem)
                if (line.isBlank()) continue
                val cssClass = if (!firstTextSeen) "slide-title" else "slide-p"
                firstTextSeen = true
                sb.append("  <div class=\"$cssClass\" dir=\"auto\">$line</div>\n")
            }
        }

        // 2. Extract simple tables (<a:tbl>)
        val tables = doc.getElementsByTagNameNS("*", "tbl")
        for (t in 0 until tables.length) {
            val tbl = tables.item(t) as? Element ?: continue
            sb.append("  <table>\n")
            val rows = tbl.getElementsByTagNameNS("*", "tr")
            for (r in 0 until rows.length) {
                val tr = rows.item(r) as? Element ?: continue
                sb.append("    <tr>")
                val cells = tr.getElementsByTagNameNS("*", "tc")
                for (c in 0 until cells.length) {
                    val tc = cells.item(c) as? Element ?: continue
                    val cellText = tc.getElementsByTagNameNS("*", "t").let { list ->
                        buildString {
                            for (k in 0 until list.length) append(list.item(k).textContent)
                        }
                    }
                    sb.append("<td dir=\"auto\">").append(SafeOfficeZip.escapeHtml(cellText.trim())).append("</td>")
                }
                sb.append("</tr>\n")
            }
            sb.append("  </table>\n")
        }

        // 3. Extract embedded pictures (<p:pic> -> <a:blip>)
        val blips = doc.getElementsByTagNameNS("*", "blip")
        for (b in 0 until blips.length) {
            val blip = blips.item(b) as? Element ?: continue
            val embedId = blip.getAttributeNS("http://schemas.openxmlformats.org/officeDocument/2006/relationships", "embed")
                .ifEmpty { blip.getAttribute("r:embed") }
                .ifEmpty { blip.getAttribute("embed") }
            val target = rels[embedId] ?: continue
            val resolved = target.replace("../", "ppt/").let { p ->
                when {
                    p.startsWith("ppt/") -> p
                    p.startsWith("/") -> p.removePrefix("/")
                    else -> "ppt/slides/$p"
                }
            }
            val bytes = entries[resolved] ?: continue
            val mime = when {
                resolved.endsWith(".png", true) -> "image/png"
                resolved.endsWith(".gif", true) -> "image/gif"
                else -> "image/jpeg"
            }
            val b64 = Base64.getEncoder().encodeToString(bytes)
            sb.append("  <img src=\"data:$mime;base64,$b64\">\n")
        }

        sb.append("</div>\n")
        return sb.toString()
    }

    private fun extractParagraphHtml(pElem: Element): String {
        val runs = pElem.getElementsByTagNameNS("*", "r")
        val sb = StringBuilder()
        for (i in 0 until runs.length) {
            val r = runs.item(i) as? Element ?: continue
            val rPr = r.getElementsByTagNameNS("*", "rPr").let { if (it.length > 0) it.item(0) as? Element else null }
            val bold = rPr?.getAttribute("b") == "1"
            val italic = rPr?.getAttribute("i") == "1"
            val tList = r.getElementsByTagNameNS("*", "t")
            for (k in 0 until tList.length) {
                var text = SafeOfficeZip.escapeHtml(tList.item(k).textContent.orEmpty())
                if (italic) text = "<i>$text</i>"
                if (bold) text = "<b>$text</b>"
                sb.append(text)
            }
        }
        return sb.toString().trim()
    }
}
