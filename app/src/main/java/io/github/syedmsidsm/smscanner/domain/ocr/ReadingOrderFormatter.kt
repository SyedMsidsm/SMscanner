package io.github.syedmsidsm.smscanner.domain.ocr

import kotlin.math.abs

/**
 * Reading-order reconstruction for LTR, RTL (Arabic/Urdu), and mixed-script lines,
 * broken-line joining, and "Name from this page" suggestion (SPEC Block 8 steps 2 & 10).
 */
object ReadingOrderFormatter {

    const val UNSURE_CONFIDENCE_THRESHOLD = 0.72f

    fun isRtlText(text: String): Boolean {
        var rtl = 0
        var ltr = 0
        for (ch in text) {
            val code = ch.code
            if (code in 0x0600..0x06FF || code in 0x0750..0x077F || code in 0x08A0..0x08FF) {
                rtl++
            } else if (ch.isLetter()) {
                ltr++
            }
        }
        return rtl > ltr
    }

    fun formatWords(words: List<StoredOcrWord>, joinBrokenLines: Boolean): String {
        if (words.isEmpty()) return ""
        val avgHeight = words.map { (it.bottom - it.top).coerceAtLeast(8) }.average().toFloat()
        val lineTol = (avgHeight * 0.55f).coerceAtLeast(8f)

        // Group words into horizontal lines by vertical center
        val lines = mutableListOf<MutableList<StoredOcrWord>>()
        for (w in words.sortedBy { (it.top + it.bottom) * 0.5f }) {
            val cy = (w.top + w.bottom) * 0.5f
            val target = lines.firstOrNull { line ->
                val lcy = line.map { (it.top + it.bottom) * 0.5f }.average().toFloat()
                abs(lcy - cy) <= lineTol
            }
            if (target != null) target.add(w) else lines.add(mutableListOf(w))
        }

        val orderedLines = lines.map { line ->
            val combined = line.joinToString(" ") { it.text }
            val rtlLine = isRtlText(combined)
            val sorted = if (rtlLine) {
                line.sortedByDescending { it.right }
            } else {
                line.sortedBy { it.left }
            }
            sorted.joinToString(" ") { it.text }.trim()
        }.filter { it.isNotEmpty() }

        if (!joinBrokenLines || orderedLines.size <= 1) {
            return orderedLines.joinToString("\n")
        }

        // Join soft-wrapped lines while preserving paragraph breaks (sentence endings or short headings)
        val out = StringBuilder()
        for (i in orderedLines.indices) {
            val cur = orderedLines[i]
            if (i == 0) {
                out.append(cur)
                continue
            }
            val prev = orderedLines[i - 1]
            val prevEndsSentence = prev.endsWith('.') || prev.endsWith('!') || prev.endsWith('?') ||
                prev.endsWith('۔') || prev.endsWith('؟') || prev.endsWith(':')
            val prevLooksLikeHeading = prev.length < 32
            if (prevEndsSentence || prevLooksLikeHeading) {
                out.append('\n').append(cur)
            } else {
                out.append(' ').append(cur)
            }
        }
        return out.toString()
    }

    /**
     * Suggests a clean document name from the largest text line near the top 35% of page 1 (<= 60 chars, SPEC Block 8 step 10).
     */
    fun suggestNameFromPage(words: List<StoredOcrWord>, imageHeight: Int): String? {
        if (words.isEmpty() || imageHeight <= 0) return null
        val topCutoff = (imageHeight * 0.38f).toInt()
        val topWords = words.filter { it.top <= topCutoff && it.text.any { ch -> ch.isLetterOrDigit() } }
        if (topWords.isEmpty()) return null

        val avgH = topWords.map { (it.bottom - it.top).coerceAtLeast(8) }.average().toFloat()
        val lineTol = (avgH * 0.6f).coerceAtLeast(10f)
        val lines = mutableListOf<MutableList<StoredOcrWord>>()
        for (w in topWords.sortedBy { it.top }) {
            val cy = (w.top + w.bottom) * 0.5f
            val match = lines.firstOrNull { line ->
                val lcy = line.map { (it.top + it.bottom) * 0.5f }.average().toFloat()
                abs(lcy - cy) <= lineTol
            }
            if (match != null) match.add(w) else lines.add(mutableListOf(w))
        }

        val bestLine = lines
            .filter { line -> line.sumOf { it.text.length } >= 4 }
            .maxByOrNull { line ->
                val meanH = line.map { (it.bottom - it.top).coerceAtLeast(1) }.average()
                val topBonus = 1.0 - (line.minOf { it.top }.toDouble() / topCutoff.coerceAtLeast(1)) * 0.25
                meanH * topBonus
            } ?: return null

        val text = bestLine.joinToString(" ") { it.text }
        val sorted = if (isRtlText(text)) bestLine.sortedByDescending { it.right } else bestLine.sortedBy { it.left }
        val candidate = sorted.joinToString(" ") { it.text }
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(60)
            .trim()
        return candidate.takeIf { it.length >= 3 }
    }

    /**
     * A positioned OCR text block (e.g. from ML Kit) used to reconstruct natural top-to-bottom,
     * left-to-right reading order and drop low-confidence single-word visual noise (reflections, QR edges).
     */
    data class PositionedBlock(
        val text: String,
        val left: Int,
        val top: Int,
        val right: Int,
        val bottom: Int,
        val avgConfidence: Float,
    )

    fun formatBlocksInReadingOrder(blocks: List<PositionedBlock>): String {
        if (blocks.isEmpty()) return ""
        val cleaned = blocks.filter { b ->
            val trimmed = b.text.trim()
            if (trimmed.isEmpty()) return@filter false
            // Drop low-confidence tiny visual noise (e.g., machine reflections or QR-code artifacts)
            val isTinyNoise = trimmed.length <= 4 && b.avgConfidence < 0.50f
            val isSingleCharNoise = trimmed.length == 1 && !trimmed[0].isDigit() && b.avgConfidence < 0.75f
            !isTinyNoise && !isSingleCharNoise
        }
        if (cleaned.isEmpty()) return ""

        // Sort strictly top-to-bottom, breaking near-horizontal ties left-to-right
        val sorted = cleaned.sortedWith { a, b ->
            val aHeight = (a.bottom - a.top).coerceAtLeast(16)
            val bHeight = (b.bottom - b.top).coerceAtLeast(16)
            val sameRowTol = minOf(aHeight, bHeight) * 0.45f
            if (abs(a.top - b.top) <= sameRowTol) {
                a.left.compareTo(b.left)
            } else {
                a.top.compareTo(b.top)
            }
        }
        return sorted.joinToString("\n\n") { it.text.trim() }
    }
}
