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
        AUTOMATE,
        MORE,
    }

    enum class ToolId {
        SCAN_TO_PDF,
        ID_CARD,
        BOOK,
        QR_CODE,
        TO_TEXT,
        COLLAGE,
        PICTURES_TO_PDF,
        WORD_TO_PDF,
        EXCEL_TO_PDF,
        POWERPOINT_TO_PDF,
        WEB_TO_PDF,
        PDF_TO_WORD,
        PDF_TO_EXCEL,
        PDF_TO_POWERPOINT,
        PDF_TO_JPG,
        PDF_TO_MARKDOWN,
        PDF_TO_PDFA,
        MERGE,
        SPLIT,
        REMOVE_PAGES,
        EXTRACT_PAGES,
        ORGANIZE_PAGES,
        ROTATE,
        EDIT_PDF,
        PAGE_NUMBERS,
        WATERMARK,
        CROP_PAGES,
        FORMS,
        COMPRESS,
        REPAIR,
        MAKE_SEARCHABLE,
        SIGN,
        PROTECT,
        UNLOCK,
        REDACT,
        COMPARE,
        WORKFLOWS,
        TRANSLATE,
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
            id = ToolId.ID_CARD,
            section = ToolSection.SCAN,
            name = "ID card",
            sectionLabel = "Scan",
            keywords = listOf("id", "card", "license", "passport", "cpr", "aadhaar", "front", "back"),
        ),
        ToolSpec(
            id = ToolId.BOOK,
            section = ToolSection.SCAN,
            name = "Book",
            sectionLabel = "Scan",
            keywords = listOf("book", "spread", "fold", "two pages", "open book", "scan"),
        ),
        ToolSpec(
            id = ToolId.QR_CODE,
            section = ToolSection.SCAN,
            name = "QR code",
            sectionLabel = "Scan",
            keywords = listOf("qr", "barcode", "code", "wifi", "link", "scan"),
        ),
        ToolSpec(
            id = ToolId.TO_TEXT,
            section = ToolSection.SCAN,
            name = "To text",
            sectionLabel = "Scan",
            keywords = listOf("ocr", "text", "read", "words", "recognize", "copy text", "scan"),
        ),
        ToolSpec(
            id = ToolId.COLLAGE,
            section = ToolSection.SCAN,
            name = "Collage",
            sectionLabel = "Scan",
            keywords = listOf("collage", "grid", "multiple", "pictures", "layout", "photos", "sheet"),
        ),
        ToolSpec(
            id = ToolId.PICTURES_TO_PDF,
            section = ToolSection.CONVERT_TO_PDF,
            name = "Pictures to PDF",
            sectionLabel = "Convert to PDF",
            keywords = listOf("pictures", "images", "photos", "jpg", "png", "gallery", "pdf", "convert"),
        ),
        ToolSpec(
            id = ToolId.WORD_TO_PDF,
            section = ToolSection.CONVERT_TO_PDF,
            name = "Word to PDF",
            sectionLabel = "Convert to PDF",
            keywords = listOf("word", "docx", "doc", "office", "pdf", "convert"),
        ),
        ToolSpec(
            id = ToolId.EXCEL_TO_PDF,
            section = ToolSection.CONVERT_TO_PDF,
            name = "Excel to PDF",
            sectionLabel = "Convert to PDF",
            keywords = listOf("excel", "xlsx", "xls", "spreadsheet", "table", "sheets", "pdf", "convert"),
        ),
        ToolSpec(
            id = ToolId.POWERPOINT_TO_PDF,
            section = ToolSection.CONVERT_TO_PDF,
            name = "PowerPoint to PDF",
            sectionLabel = "Convert to PDF",
            keywords = listOf("powerpoint", "pptx", "ppt", "slides", "presentation", "pdf", "convert"),
        ),
        ToolSpec(
            id = ToolId.WEB_TO_PDF,
            section = ToolSection.CONVERT_TO_PDF,
            name = "Web page to PDF",
            sectionLabel = "Convert to PDF",
            keywords = listOf("web", "webpage", "html", "url", "website", "article", "browser", "pdf", "convert"),
        ),
        ToolSpec(
            id = ToolId.PDF_TO_WORD,
            section = ToolSection.CONVERT_FROM_PDF,
            name = "PDF to Word",
            sectionLabel = "Convert from PDF",
            keywords = listOf("word", "docx", "doc", "editable", "pdf", "export", "convert"),
        ),
        ToolSpec(
            id = ToolId.PDF_TO_EXCEL,
            section = ToolSection.CONVERT_FROM_PDF,
            name = "PDF to Excel",
            sectionLabel = "Convert from PDF",
            keywords = listOf("excel", "xlsx", "spreadsheet", "tables", "csv", "pdf", "export", "convert"),
        ),
        ToolSpec(
            id = ToolId.PDF_TO_POWERPOINT,
            section = ToolSection.CONVERT_FROM_PDF,
            name = "PDF to PowerPoint",
            sectionLabel = "Convert from PDF",
            keywords = listOf("powerpoint", "pptx", "slides", "presentation", "pdf", "export", "convert"),
        ),
        ToolSpec(
            id = ToolId.PDF_TO_JPG,
            section = ToolSection.CONVERT_FROM_PDF,
            name = "PDF to JPG",
            sectionLabel = "Convert from PDF",
            keywords = listOf("jpg", "jpeg", "image", "picture", "gallery", "photo", "pdf", "export", "convert"),
        ),
        ToolSpec(
            id = ToolId.PDF_TO_MARKDOWN,
            section = ToolSection.CONVERT_FROM_PDF,
            name = "PDF to Markdown",
            sectionLabel = "Convert from PDF",
            keywords = listOf("markdown", "md", "notes", "plain", "text", "pdf", "export", "convert"),
        ),
        ToolSpec(
            id = ToolId.PDF_TO_PDFA,
            section = ToolSection.CONVERT_FROM_PDF,
            name = "PDF to PDF/A",
            sectionLabel = "Convert from PDF",
            keywords = listOf("pdfa", "pdf/a", "archive", "long-term", "iso", "2b", "pdf", "convert"),
        ),
        ToolSpec(
            id = ToolId.MERGE,
            section = ToolSection.ORGANIZE,
            name = "Merge",
            sectionLabel = "Organize",
            keywords = listOf("merge", "combine", "join", "stitch", "append", "unite", "concat", "pdf", "together"),
        ),
        ToolSpec(
            id = ToolId.SPLIT,
            section = ToolSection.ORGANIZE,
            name = "Split",
            sectionLabel = "Organize",
            keywords = listOf("split", "divide", "separate", "break", "cut", "range", "ranges", "pdf"),
        ),
        ToolSpec(
            id = ToolId.REMOVE_PAGES,
            section = ToolSection.ORGANIZE,
            name = "Remove pages",
            sectionLabel = "Organize",
            keywords = listOf("remove", "delete", "drop", "erase", "pages", "pdf"),
        ),
        ToolSpec(
            id = ToolId.EXTRACT_PAGES,
            section = ToolSection.ORGANIZE,
            name = "Extract pages",
            sectionLabel = "Organize",
            keywords = listOf("extract", "copy", "pull", "export", "pages", "pdf"),
        ),
        ToolSpec(
            id = ToolId.ORGANIZE_PAGES,
            section = ToolSection.ORGANIZE,
            name = "Organize pages",
            sectionLabel = "Organize",
            keywords = listOf("organize", "reorder", "rearrange", "sort", "blank", "duplicate", "pages", "pdf"),
        ),
        ToolSpec(
            id = ToolId.ROTATE,
            section = ToolSection.ORGANIZE,
            name = "Rotate",
            sectionLabel = "Organize",
            keywords = listOf("rotate", "turn", "flip", "sideways", "orientation", "90", "180", "pdf"),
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
        ToolSpec(
            id = ToolId.PAGE_NUMBERS,
            section = ToolSection.EDIT,
            name = "Page numbers",
            sectionLabel = "Edit",
            keywords = listOf("page", "numbers", "number", "numbering", "footer", "header", "count", "arabic", "digits", "pdf"),
        ),
        ToolSpec(
            id = ToolId.WATERMARK,
            section = ToolSection.EDIT,
            name = "Watermark",
            sectionLabel = "Edit",
            keywords = listOf("watermark", "stamp", "copy", "draft", "confidential", "logo", "overlay", "batch", "pdf"),
        ),
        ToolSpec(
            id = ToolId.CROP_PAGES,
            section = ToolSection.EDIT,
            name = "Crop pages",
            sectionLabel = "Edit",
            keywords = listOf("crop", "margins", "trim", "border", "whitespace", "cut", "pages", "pdf"),
        ),
        ToolSpec(
            id = ToolId.FORMS,
            section = ToolSection.EDIT,
            name = "Forms",
            sectionLabel = "Edit",
            keywords = listOf("forms", "form", "fill", "fields", "acroform", "checkbox", "flatten", "application", "pdf"),
        ),
        ToolSpec(
            id = ToolId.COMPRESS,
            section = ToolSection.OPTIMIZE,
            name = "Compress",
            sectionLabel = "Optimize",
            keywords = listOf("compress", "shrink", "smaller", "size", "mb", "email", "reduce", "optimize", "pdf"),
        ),
        ToolSpec(
            id = ToolId.REPAIR,
            section = ToolSection.OPTIMIZE,
            name = "Repair",
            sectionLabel = "Optimize",
            keywords = listOf("repair", "fix", "damaged", "corrupt", "broken", "recover", "rebuild", "optimize", "pdf"),
        ),
        ToolSpec(
            id = ToolId.MAKE_SEARCHABLE,
            section = ToolSection.OPTIMIZE,
            name = "Make searchable",
            sectionLabel = "Optimize",
            keywords = listOf("searchable", "ocr", "text", "invisible", "find", "copy", "scan", "optimize", "pdf"),
        ),
        ToolSpec(
            id = ToolId.SIGN,
            section = ToolSection.SECURITY,
            name = "Sign",
            sectionLabel = "Security",
            keywords = listOf("sign", "signature", "autograph", "initials", "approve", "security", "pdf"),
        ),
        ToolSpec(
            id = ToolId.PROTECT,
            section = ToolSection.SECURITY,
            name = "Protect",
            sectionLabel = "Security",
            keywords = listOf("protect", "password", "lock", "encrypt", "aes", "secure", "private", "security", "pdf"),
        ),
        ToolSpec(
            id = ToolId.UNLOCK,
            section = ToolSection.SECURITY,
            name = "Unlock",
            sectionLabel = "Security",
            keywords = listOf("unlock", "decrypt", "remove password", "unprotect", "open", "security", "pdf"),
        ),
        ToolSpec(
            id = ToolId.REDACT,
            section = ToolSection.SECURITY,
            name = "Redact",
            sectionLabel = "Security",
            keywords = listOf("redact", "hide", "blackout", "censor", "private", "sensitive", "account", "mask", "security", "pdf"),
        ),
        ToolSpec(
            id = ToolId.COMPARE,
            section = ToolSection.SECURITY,
            name = "Compare",
            sectionLabel = "Security",
            keywords = listOf("compare", "diff", "differences", "changes", "versions", "side by side", "contract", "security", "pdf"),
        ),
        ToolSpec(
            id = ToolId.WORKFLOWS,
            section = ToolSection.AUTOMATE,
            name = "Workflows",
            sectionLabel = "Automate",
            keywords = listOf("workflow", "workflows", "automate", "chain", "macro", "batch", "routine", "pipeline", "steps"),
        ),
        ToolSpec(
            id = ToolId.TRANSLATE,
            section = ToolSection.MORE,
            name = "Translate",
            sectionLabel = "More",
            keywords = listOf("translate", "translation", "language", "english", "arabic", "urdu", "kannada"),
        ),
    )

    /** Returns only sections that have at least one built tool, in board order. */
    fun visibleSections(
        includeTranslate: Boolean = true,
        includeWebToPdf: Boolean = true,
    ): List<Pair<ToolSection, List<ToolSpec>>> {
        val allowed = builtTools.filter {
            (includeTranslate || it.id != ToolId.TRANSLATE) &&
                (includeWebToPdf || it.id != ToolId.WEB_TO_PDF)
        }
        val grouped = allowed.groupBy { it.section }
        return ToolSection.entries.mapNotNull { sec ->
            val items = grouped[sec]
            if (items.isNullOrEmpty()) null else sec to items
        }
    }

    /**
     * Searches built tools by display name, section label, and user synonym keywords
     * (e.g. "combine" -> Merge). Every whitespace-separated token must match.
     */
    fun search(
        rawQuery: String,
        includeTranslate: Boolean = true,
        includeWebToPdf: Boolean = true,
    ): List<ToolSpec> {
        val pool = builtTools.filter {
            (includeTranslate || it.id != ToolId.TRANSLATE) &&
                (includeWebToPdf || it.id != ToolId.WEB_TO_PDF)
        }
        val q = rawQuery.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) return pool
        val tokens = q.split(Regex("\\s+")).filter { it.isNotEmpty() }
        return pool.filter { tool ->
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
