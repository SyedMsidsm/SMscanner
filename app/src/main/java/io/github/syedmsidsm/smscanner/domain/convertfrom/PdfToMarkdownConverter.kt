package io.github.syedmsidsm.smscanner.domain.convertfrom

import java.io.OutputStream

/**
 * Block 22.2 PDF to Markdown converter:
 * Infers headings (#, ##), bullet/numbered lists, and paragraphs from extracted line font sizes & layout,
 * producing clean UTF-8 Markdown (.md).
 */
object PdfToMarkdownConverter {

    private val BULLET_REGEX = Regex("^[•●◦▪▫■□‣⁃\\-*–—·]\\s+(.+)$")
    private val NUMBERED_REGEX = Regex("^(\\d{1,3})[.)]\\s+(.+)$")

    fun convert(pages: List<ExtractedPage>): String {
        if (pages.isEmpty()) return ""
        val allSizes = pages.flatMap { it.lines }.map { it.fontSize }.filter { it > 0f }.sorted()
        val medianSize = if (allSizes.isEmpty()) 12f else allSizes[allSizes.size / 2]

        val out = StringBuilder()
        pages.forEachIndexed { idx, page ->
            if (idx > 0 && out.isNotEmpty()) {
                out.append("\n---\n\n")
            }
            val lines = page.lines
            if (lines.isEmpty()) {
                val fallback = page.plainText.trim()
                if (fallback.isNotEmpty()) out.append(fallback).append("\n\n")
                return@forEachIndexed
            }

            var prevY = Float.NaN
            var prevWasList = false
            for ((lineIdx, line) in lines.withIndex()) {
                val text = line.text.trim()
                if (text.isEmpty()) continue

                val gapY = if (prevY.isNaN()) 0f else (line.y0 - prevY).coerceAtLeast(0f)
                val isNewParagraph = !prevY.isNaN() && gapY > line.fontSize * 1.65f

                val bulletMatch = BULLET_REGEX.matchEntire(text)
                val numMatch = NUMBERED_REGEX.matchEntire(text)

                val isH1 = (line.fontSize >= medianSize * 1.42f && text.length <= 90) ||
                    (idx == 0 && lineIdx == 0 && line.isBold && text.length <= 70 && !text.endsWith('.'))
                val isH2 = !isH1 && (
                    (line.fontSize >= medianSize * 1.18f && text.length <= 90) ||
                        (line.isBold && text.length <= 65 && !text.endsWith('.') && bulletMatch == null && numMatch == null)
                    )

                when {
                    isH1 -> {
                        ensureBlankLine(out)
                        out.append("# ").append(text).append("\n\n")
                        prevWasList = false
                    }
                    isH2 -> {
                        ensureBlankLine(out)
                        out.append("## ").append(text).append("\n\n")
                        prevWasList = false
                    }
                    bulletMatch != null -> {
                        if (!prevWasList && out.isNotEmpty() && !out.endsWith("\n\n")) out.append("\n")
                        out.append("- ").append(bulletMatch.groupValues[1].trim()).append("\n")
                        prevWasList = true
                    }
                    numMatch != null -> {
                        if (!prevWasList && out.isNotEmpty() && !out.endsWith("\n\n")) out.append("\n")
                        out.append(numMatch.groupValues[1]).append(". ").append(numMatch.groupValues[2].trim()).append("\n")
                        prevWasList = true
                    }
                    else -> {
                        if (prevWasList) {
                            out.append("\n")
                        } else if (isNewParagraph && out.isNotEmpty() && !out.endsWith("\n\n")) {
                            out.append("\n")
                        }
                        out.append(text).append("\n")
                        prevWasList = false
                    }
                }
                prevY = line.y0 + line.fontSize
            }
        }
        return out.toString().trim() + "\n"
    }

    fun writeMarkdown(pages: List<ExtractedPage>, output: OutputStream) {
        val md = convert(pages)
        output.write(md.toByteArray(Charsets.UTF_8))
    }

    private fun ensureBlankLine(sb: StringBuilder) {
        if (sb.isEmpty()) return
        if (!sb.endsWith("\n")) sb.append("\n")
        if (!sb.endsWith("\n\n")) sb.append("\n")
    }
}
