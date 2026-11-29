package io.github.syedmsidsm.smscanner.domain.tools

import java.util.UUID

/**
 * Pure page-range parsing and page-grid plan operations for Block 18 Organize tools
 * (Split, Remove pages, Extract pages, Organize pages, Rotate).
 */
object OrganizeOps {

    data class PageRangePart(
        val label: String,
        val zeroBasedIndices: List<Int>,
    )

    sealed class SplitPlanResult {
        data class Valid(val parts: List<PageRangePart>) : SplitPlanResult()
        data class Invalid(val maxPage: Int) : SplitPlanResult()
    }

    data class OrganizePageItem(
        val uid: String,
        val sourceIndex: Int?,
        val extraRotationDeg: Int = 0,
        val isBlank: Boolean = false,
    )

    /**
     * Parses human page ranges like "1-3, 4-10" or "1, 3-5" against [totalPages].
     * Any syntax error, reversed range, or page outside 1..totalPages returns [SplitPlanResult.Invalid].
     */
    fun parseSplitRanges(raw: String, totalPages: Int): SplitPlanResult {
        if (totalPages <= 0) return SplitPlanResult.Invalid(0)
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return SplitPlanResult.Invalid(totalPages)

        val chunks = trimmed.split(',', ';').map { it.trim() }
        if (chunks.any { it.isEmpty() }) return SplitPlanResult.Invalid(totalPages)

        val parts = ArrayList<PageRangePart>(chunks.size)
        for (chunk in chunks) {
            if (chunk.contains('-')) {
                val bounds = chunk.split('-')
                if (bounds.size != 2) return SplitPlanResult.Invalid(totalPages)
                val start = bounds[0].trim().toIntOrNull() ?: return SplitPlanResult.Invalid(totalPages)
                val end = bounds[1].trim().toIntOrNull() ?: return SplitPlanResult.Invalid(totalPages)
                if (start < 1 || end > totalPages || start > end) {
                    return SplitPlanResult.Invalid(totalPages)
                }
                val indices = (start - 1 until end).toList()
                val label = if (start == end) "Page $start" else "Pages $start–$end"
                parts.add(PageRangePart(label = label, zeroBasedIndices = indices))
            } else {
                val page = chunk.toIntOrNull() ?: return SplitPlanResult.Invalid(totalPages)
                if (page < 1 || page > totalPages) return SplitPlanResult.Invalid(totalPages)
                parts.add(PageRangePart(label = "Page $page", zeroBasedIndices = listOf(page - 1)))
            }
        }
        return if (parts.isEmpty()) SplitPlanResult.Invalid(totalPages) else SplitPlanResult.Valid(parts)
    }

    fun buildEveryNPlan(everyN: Int, totalPages: Int): SplitPlanResult {
        if (totalPages <= 0 || everyN < 1 || everyN > totalPages) {
            return SplitPlanResult.Invalid(totalPages.coerceAtLeast(1))
        }
        val parts = ArrayList<PageRangePart>()
        var start = 0
        while (start < totalPages) {
            val endExclusive = minOf(start + everyN, totalPages)
            val indices = (start until endExclusive).toList()
            val label = if (endExclusive - start == 1) {
                "Page ${start + 1}"
            } else {
                "Pages ${start + 1}–$endExclusive"
            }
            parts.add(PageRangePart(label = label, zeroBasedIndices = indices))
            start = endExclusive
        }
        return SplitPlanResult.Valid(parts)
    }

    fun buildEveryPagePlan(totalPages: Int): SplitPlanResult = buildEveryNPlan(1, totalPages)

    fun initialPlan(pageCount: Int): List<OrganizePageItem> =
        (0 until pageCount).map { idx ->
            OrganizePageItem(uid = "p_$idx", sourceIndex = idx, extraRotationDeg = 0, isBlank = false)
        }

    fun rotateSelected(
        items: List<OrganizePageItem>,
        selectedUids: Set<String>,
        deltaDeg: Int = 90,
    ): List<OrganizePageItem> = items.map { item ->
        if (item.uid in selectedUids) {
            item.copy(extraRotationDeg = ((item.extraRotationDeg + deltaDeg) % 360 + 360) % 360)
        } else {
            item
        }
    }

    fun insertBlankAfterSelected(
        items: List<OrganizePageItem>,
        selectedUids: Set<String>,
    ): List<OrganizePageItem> {
        val out = ArrayList<OrganizePageItem>(items.size + 1)
        val lastSelIdx = items.indexOfLast { it.uid in selectedUids }
        if (lastSelIdx < 0) {
            out.addAll(items)
            out.add(OrganizePageItem(uid = "blank_${UUID.randomUUID()}", sourceIndex = null, isBlank = true))
        } else {
            for ((i, item) in items.withIndex()) {
                out.add(item)
                if (i == lastSelIdx) {
                    out.add(OrganizePageItem(uid = "blank_${UUID.randomUUID()}", sourceIndex = null, isBlank = true))
                }
            }
        }
        return out
    }

    fun duplicateSelected(
        items: List<OrganizePageItem>,
        selectedUids: Set<String>,
    ): List<OrganizePageItem> {
        if (selectedUids.isEmpty()) return items
        val out = ArrayList<OrganizePageItem>(items.size + selectedUids.size)
        for (item in items) {
            out.add(item)
            if (item.uid in selectedUids) {
                out.add(item.copy(uid = "dup_${UUID.randomUUID()}"))
            }
        }
        return out
    }

    /** Returns null if deleting [selectedUids] would leave zero pages (refused per SPEC 17.14). */
    fun deleteSelected(
        items: List<OrganizePageItem>,
        selectedUids: Set<String>,
    ): List<OrganizePageItem>? {
        val remaining = items.filterNot { it.uid in selectedUids }
        return if (remaining.isEmpty()) null else remaining
    }
}
