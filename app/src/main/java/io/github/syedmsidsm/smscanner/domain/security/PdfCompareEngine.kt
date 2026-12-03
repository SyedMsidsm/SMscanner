package io.github.syedmsidsm.smscanner.domain.security

import io.github.syedmsidsm.smscanner.domain.convertfrom.ExtractedLine
import io.github.syedmsidsm.smscanner.domain.convertfrom.ExtractedPage
import kotlin.math.max
import kotlin.math.min

/**
 * 25.5 Compare engine (SPEC Block 25.5, 08 Board 36).
 * Diffs two documents page by page using LCS line alignment, classifying differences as
 * CHANGED (amber), REMOVED (red), or ADDED (green) with normalized highlight bounding boxes
 * for side-by-side preview rendering and Previous / Next change navigation.
 */
object PdfCompareEngine {

    enum class ChangeKind {
        CHANGED,
        ADDED,
        REMOVED,
    }

    data class NormRect(
        val left: Float,
        val top: Float,
        val right: Float,
        val bottom: Float,
    )

    data class DiffChange(
        val globalIndex: Int,
        val pageIndex: Int,
        val kind: ChangeKind,
        val title: String,
        val detail: String,
        val leftRect: NormRect?,
        val rightRect: NormRect?,
    )

    data class PageDiff(
        val pageIndex: Int,
        val changes: List<DiffChange>,
    )

    data class CompareReport(
        val leftName: String,
        val rightName: String,
        val leftPageCount: Int,
        val rightPageCount: Int,
        val totalPages: Int,
        val pages: List<PageDiff>,
        val allChanges: List<DiffChange>,
    )

    fun comparePages(
        leftName: String,
        rightName: String,
        leftPages: List<ExtractedPage>,
        rightPages: List<ExtractedPage>,
    ): CompareReport {
        val totalPages = max(leftPages.size, rightPages.size).coerceAtLeast(1)
        val pageDiffs = ArrayList<PageDiff>(totalPages)
        val allChanges = ArrayList<DiffChange>()

        for (pIdx in 0 until totalPages) {
            val lp = leftPages.getOrNull(pIdx)
            val rp = rightPages.getOrNull(pIdx)
            val pageChanges = diffSinglePage(
                pageIndex = pIdx,
                leftPage = lp,
                rightPage = rp,
                startGlobalIdx = allChanges.size,
            )
            allChanges.addAll(pageChanges)
            pageDiffs.add(PageDiff(pageIndex = pIdx, changes = pageChanges))
        }

        return CompareReport(
            leftName = leftName,
            rightName = rightName,
            leftPageCount = leftPages.size,
            rightPageCount = rightPages.size,
            totalPages = totalPages,
            pages = pageDiffs,
            allChanges = allChanges,
        )
    }

    private fun diffSinglePage(
        pageIndex: Int,
        leftPage: ExtractedPage?,
        rightPage: ExtractedPage?,
        startGlobalIdx: Int,
    ): List<DiffChange> {
        val leftLines = leftPage?.lines?.filter { it.text.isNotBlank() }.orEmpty()
        val rightLines = rightPage?.lines?.filter { it.text.isNotBlank() }.orEmpty()

        val lNorm = leftLines.map { normalizeLine(it.text) }
        val rNorm = rightLines.map { normalizeLine(it.text) }

        if (lNorm == rNorm) return emptyList()

        // LCS DP table on normalized lines
        val m = lNorm.size
        val n = rNorm.size
        val dp = Array(m + 1) { IntArray(n + 1) }
        for (i in m - 1 downTo 0) {
            for (j in n - 1 downTo 0) {
                dp[i][j] = if (lNorm[i] == rNorm[j]) {
                    dp[i + 1][j + 1] + 1
                } else {
                    max(dp[i + 1][j], dp[i][j + 1])
                }
            }
        }

        // Walk LCS into contiguous hunks of (removed indices, added indices)
        val rawRem = mutableListOf<Int>()
        val rawAdd = mutableListOf<Int>()
        val result = mutableListOf<DiffChange>()
        var nextGlobal = startGlobalIdx

        fun flushHunk() {
            if (rawRem.isEmpty() && rawAdd.isEmpty()) return
            val paired = min(rawRem.size, rawAdd.size)
            for (k in 0 until paired) {
                val li = rawRem[k]
                val ri = rawAdd[k]
                val lLine = leftLines[li]
                val rLine = rightLines[ri]
                val (headline, detail) = summarizeChange(lLine.text.trim(), rLine.text.trim())
                result.add(
                    DiffChange(
                        globalIndex = nextGlobal++,
                        pageIndex = pageIndex,
                        kind = ChangeKind.CHANGED,
                        title = "Changed: $headline",
                        detail = detail,
                        leftRect = lineNormRect(lLine, leftPage, li, leftLines.size),
                        rightRect = lineNormRect(rLine, rightPage, ri, rightLines.size),
                    ),
                )
            }
            for (k in paired until rawAdd.size) {
                val ri = rawAdd[k]
                val rLine = rightLines[ri]
                result.add(
                    DiffChange(
                        globalIndex = nextGlobal++,
                        pageIndex = pageIndex,
                        kind = ChangeKind.ADDED,
                        title = "Added: ${abbreviate(rLine.text.trim(), 42)}",
                        detail = "Line ${ri + 1}",
                        leftRect = null,
                        rightRect = lineNormRect(rLine, rightPage, ri, rightLines.size),
                    ),
                )
            }
            for (k in paired until rawRem.size) {
                val li = rawRem[k]
                val lLine = leftLines[li]
                result.add(
                    DiffChange(
                        globalIndex = nextGlobal++,
                        pageIndex = pageIndex,
                        kind = ChangeKind.REMOVED,
                        title = "Removed: ${abbreviate(lLine.text.trim(), 42)}",
                        detail = "Line ${li + 1}",
                        leftRect = lineNormRect(lLine, leftPage, li, leftLines.size),
                        rightRect = null,
                    ),
                )
            }
            rawRem.clear()
            rawAdd.clear()
        }

        var i = 0
        var j = 0
        while (i < m && j < n) {
            when {
                lNorm[i] == rNorm[j] -> {
                    flushHunk()
                    i++
                    j++
                }
                dp[i + 1][j] >= dp[i][j + 1] -> {
                    rawRem.add(i)
                    i++
                }
                else -> {
                    rawAdd.add(j)
                    j++
                }
            }
        }
        while (i < m) { rawRem.add(i); i++ }
        while (j < n) { rawAdd.add(j); j++ }
        flushHunk()

        return result
    }

    private fun normalizeLine(raw: String): String =
        raw.trim().replace(Regex("\\s+"), " ").lowercase()

    private fun summarizeChange(oldLine: String, newLine: String): Pair<String, String> {
        val oldTokens = oldLine.split(Regex("\\s+")).filter { it.isNotEmpty() }
        val newTokens = newLine.split(Regex("\\s+")).filter { it.isNotEmpty() }
        var prefix = 0
        while (prefix < oldTokens.size && prefix < newTokens.size &&
            oldTokens[prefix].equals(newTokens[prefix], ignoreCase = true)
        ) {
            prefix++
        }
        var suffix = 0
        while (suffix < (oldTokens.size - prefix) && suffix < (newTokens.size - prefix) &&
            oldTokens[oldTokens.size - 1 - suffix].equals(newTokens[newTokens.size - 1 - suffix], ignoreCase = true)
        ) {
            suffix++
        }
        val oldDiff = oldTokens.subList(prefix, (oldTokens.size - suffix).coerceAtLeast(prefix)).joinToString(" ")
        val newDiff = newTokens.subList(prefix, (newTokens.size - suffix).coerceAtLeast(prefix)).joinToString(" ")
        val context = oldTokens.take(prefix).joinToString(" ").trimEnd(':', '-', '—', ',')
        val headline = if (context.isNotBlank()) abbreviate(context, 36) else abbreviate(newLine, 36)
        val detail = if (oldDiff.isNotBlank() && newDiff.isNotBlank()) {
            "${abbreviate(oldDiff, 26)} → ${abbreviate(newDiff, 26)}"
        } else {
            "${abbreviate(oldLine, 26)} → ${abbreviate(newLine, 26)}"
        }
        return headline to detail
    }

    private fun lineNormRect(
        line: ExtractedLine,
        page: ExtractedPage?,
        lineIndex: Int,
        totalLines: Int,
    ): NormRect {
        if (page != null && page.width > 1f && page.height > 1f && line.words.isNotEmpty()) {
            val l = (line.words.minOf { it.x0 } / page.width).coerceIn(0.02f, 0.96f)
            val r = (line.words.maxOf { it.x1 } / page.width).coerceIn((l + 0.04f).coerceAtMost(0.98f), 0.98f)
            val t = (line.words.minOf { it.y0 } / page.height).coerceIn(0.02f, 0.95f)
            val b = (line.words.maxOf { it.y1 } / page.height).coerceIn((t + 0.02f).coerceAtMost(0.98f), 0.98f)
            return NormRect(l, t, r, b)
        }
        // Fallback band when a page had plain text without word boxes
        val n = totalLines.coerceAtLeast(1)
        val top = (0.08f + (lineIndex.toFloat() / n.toFloat()) * 0.80f).coerceIn(0.05f, 0.92f)
        val h = (0.80f / n.toFloat()).coerceIn(0.025f, 0.06f)
        return NormRect(0.08f, top, 0.92f, (top + h).coerceAtMost(0.96f))
    }

    private fun abbreviate(text: String, maxChars: Int): String {
        val clean = text.replace(Regex("\\s+"), " ").trim()
        return if (clean.length <= maxChars) clean else clean.take(maxChars - 1).trimEnd() + "…"
    }
}
