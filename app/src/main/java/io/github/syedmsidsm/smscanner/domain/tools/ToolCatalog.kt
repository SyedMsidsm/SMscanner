package io.github.syedmsidsm.smscanner.domain.tools

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Registry of built tools and synonym search (SPEC Block 17 steps 1–2).
 * Only built tools are registered here; empty sections are never shown.
 */
object ToolCatalog {

    enum class ToolSection {
        SCAN,
        ORGANIZE,
        EDIT,
        CONVERT_TO_PDF,
        CONVERT_FROM_PDF,
        OPTIMIZE,
        SECURITY,
    }

    enum class ToolId {
        SCAN_TO_PDF,
        MERGE,
        EDIT_PDF,
    }

    data class ToolSpec(
        val id: ToolId,
        val section: ToolSection,
        val name: String,
        val sectionLabel: String,
        val keywords: List<String>,
    )

    val builtTools: List<ToolSpec> = listOf(
        ToolSpec(
            id = ToolId.SCAN_TO_PDF,
            section = ToolSection.SCAN,
            name = "Scan to PDF",
            sectionLabel = "Scan",
            keywords = listOf("scan", "camera", "photo", "capture", "pdf", "document", "page", "shoot"),
        ),
        ToolSpec(
            id = ToolId.MERGE,
            section = ToolSection.ORGANIZE,
            name = "Merge",
            sectionLabel = "Organize",
            keywords = listOf("merge", "combine", "join", "stitch", "append", "unite", "concat", "pdf", "together"),
        ),
        ToolSpec(
            id = ToolId.EDIT_PDF,
            section = ToolSection.EDIT,
            name = "Edit PDF",
            sectionLabel = "Edit",
            keywords = listOf(
                "edit", "crop", "rotate", "filter", "adjust", "sign", "signature",
                "text", "draw", "highlight", "watermark", "pages", "annotate", "pdf",
            ),
        ),
    )

    /** Returns only sections that have at least one built tool, in board order. */
    fun visibleSections(): List<Pair<ToolSection, List<ToolSpec>>> {
        val grouped = builtTools.groupBy { it.section }
        return ToolSection.entries.mapNotNull { sec ->
            val items = grouped[sec]
            if (items.isNullOrEmpty()) null else sec to items
        }
    }

    /**
     * Searches built tools by display name, section label, and user synonym keywords
     * (e.g. "combine" -> Merge). Every whitespace-separated token must match.
     */
    fun search(rawQuery: String): List<ToolSpec> {
        val q = rawQuery.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) return builtTools
        val tokens = q.split(Regex("\\s+")).filter { it.isNotEmpty() }
        return builtTools.filter { tool ->
            val haystackName = tool.name.lowercase(Locale.ROOT)
            val haystackSection = tool.sectionLabel.lowercase(Locale.ROOT)
            tokens.all { token ->
                haystackName.contains(token) ||
                    haystackSection.contains(token) ||
                    tool.keywords.any { kw -> kw.contains(token) }
            }
        }
    }

    fun formatMergedDocName(epochMs: Long = System.currentTimeMillis()): String {
        val fmt = SimpleDateFormat("dd-MM-yyyy", Locale.US)
        return "Merged ${fmt.format(Date(epochMs))}"
    }

    fun <T> reorderItems(items: List<T>, fromIndex: Int, toIndex: Int): List<T> {
        if (fromIndex == toIndex) return items
        if (fromIndex !in items.indices || toIndex !in items.indices) return items
        val mutable = items.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        return mutable
    }
}
