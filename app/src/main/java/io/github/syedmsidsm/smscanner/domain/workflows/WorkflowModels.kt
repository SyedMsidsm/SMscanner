package io.github.syedmsidsm.smscanner.domain.workflows

import io.github.syedmsidsm.smscanner.data.db.WorkflowEntity
import io.github.syedmsidsm.smscanner.data.settings.OcrLanguage
import io.github.syedmsidsm.smscanner.data.settings.PageFilter
import io.github.syedmsidsm.smscanner.domain.edittools.PageNumbersEngine
import io.github.syedmsidsm.smscanner.domain.optimize.PdfCompressEngine
import io.github.syedmsidsm.smscanner.domain.translate.TranslateLang
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Every step type supported inside a Block 27 Workflow (SPEC Block 27, 08 Boards 37–43).
 * Keep enum names stable because they are persisted inside `workflows.stepsJson`.
 */
@Serializable
enum class WorkflowStepKind(
    val displayName: String,
    val githubOnly: Boolean = false,
) {
    MERGE("Merge"),
    FILTER("Magic Color"),
    MAKE_SEARCHABLE("Make searchable"),
    COMPRESS("Compress"),
    PAGE_NUMBERS("Page numbers"),
    WATERMARK("Watermark"),
    ROTATE("Rotate"),
    PROTECT("Protect"),
    TAG("Tag"),
    RENAME("Name"),
    TO_TEXT("To text"),
    TRANSLATE("Translate", githubOnly = true),
    SAVE_AS_WORD("Save as Word"),
}

/**
 * Single configurable workflow step.
 * Options are stored as flat key/value strings so `stepsJson` stays R8-safe and forward-compatible.
 * Protect passwords are NEVER stored in [options] (SPEC 17.14, S12).
 */
@Serializable
data class WorkflowStep(
    val id: String = UUID.randomUUID().toString(),
    val kind: WorkflowStepKind,
    val options: Map<String, String> = emptyMap(),
)

data class WorkflowDefinition(
    val id: String,
    val name: String,
    val steps: List<WorkflowStep>,
    val builtIn: Boolean,
    val sortOrder: Int,
    val createdAt: Long,
) {
    val requiresProtectPassword: Boolean
        get() = steps.any { it.kind == WorkflowStepKind.PROTECT }

    val requiresTranslate: Boolean
        get() = steps.any { it.kind == WorkflowStepKind.TRANSLATE }

    val includesMerge: Boolean
        get() = steps.any { it.kind == WorkflowStepKind.MERGE }
}

/**
 * Serialization, defaults, summaries, and formatting helpers for Block 27 Workflows.
 */
object WorkflowCodec {
    const val MAX_STEPS = 5

    // Option keys
    const val OPT_COMPRESS_PRESET = "preset"           // SMALLEST | BALANCED | UNDER_5_MB | UNDER_2_MB
    const val OPT_FILTER = "filter"                    // PageFilter name
    const val OPT_OCR_LANGS = "langs"                  // "auto" or comma-separated codes ("en,ar")
    const val OPT_PN_POSITION = "position"             // PageNumbersEngine.Position name
    const val OPT_PN_FORMAT = "format"                 // PageNumbersEngine.NumberFormat name
    const val OPT_PN_SKIP_FIRST = "skipFirst"          // "true" | "false"
    const val OPT_PN_ARABIC = "arabicDigits"           // "true" | "false"
    const val OPT_WM_TEXT = "text"                     // Watermark text
    const val OPT_WM_STRENGTH = "strength"             // 5..60
    const val OPT_WM_DIAGONAL = "diagonal"             // "true" | "false"
    const val OPT_ROTATE_DEGREES = "degrees"           // "90" | "270" | "180"
    const val OPT_PROTECT_BLOCK_PRINT = "blockPrint"   // "true" | "false"
    const val OPT_PROTECT_BLOCK_COPY = "blockCopy"     // "true" | "false"
    const val OPT_TAG_NAME = "tag"                     // Tag label
    const val OPT_NAME_PATTERN = "pattern"             // e.g. "Receipt dd-MM-yyyy"
    const val OPT_TRANSLATE_TARGET = "targetLang"      // TranslateLang code ("en", "ar", "ur", "kn")
    const val OPT_WORD_LAYOUT = "layout"               // "editable" | "image"

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encodeSteps(steps: List<WorkflowStep>): String =
        json.encodeToString(ListSerializer(WorkflowStep.serializer()), steps.take(MAX_STEPS))

    fun decodeSteps(raw: String): List<WorkflowStep> = runCatching {
        json.decodeFromString(ListSerializer(WorkflowStep.serializer()), raw)
    }.getOrDefault(emptyList())

    fun toEntity(def: WorkflowDefinition): WorkflowEntity = WorkflowEntity(
        id = def.id,
        name = def.name.trim().ifBlank { "Untitled workflow" },
        stepsJson = encodeSteps(def.steps),
        builtIn = if (def.builtIn) 1 else 0,
        sortOrder = def.sortOrder,
        createdAt = def.createdAt,
    )

    fun fromEntity(entity: WorkflowEntity): WorkflowDefinition = WorkflowDefinition(
        id = entity.id,
        name = entity.name,
        steps = decodeSteps(entity.stepsJson),
        builtIn = entity.builtIn != 0,
        sortOrder = entity.sortOrder,
        createdAt = entity.createdAt,
    )

    fun defaultStep(kind: WorkflowStepKind): WorkflowStep = when (kind) {
        WorkflowStepKind.MERGE -> WorkflowStep(kind = kind)
        WorkflowStepKind.FILTER -> WorkflowStep(
            kind = kind,
            options = mapOf(OPT_FILTER to PageFilter.MAGIC_COLOR.name),
        )
        WorkflowStepKind.MAKE_SEARCHABLE -> WorkflowStep(
            kind = kind,
            options = mapOf(OPT_OCR_LANGS to "auto"),
        )
        WorkflowStepKind.COMPRESS -> WorkflowStep(
            kind = kind,
            options = mapOf(OPT_COMPRESS_PRESET to PdfCompressEngine.Preset.UNDER_5_MB.name),
        )
        WorkflowStepKind.PAGE_NUMBERS -> WorkflowStep(
            kind = kind,
            options = mapOf(
                OPT_PN_POSITION to PageNumbersEngine.Position.BOTTOM_CENTER.name,
                OPT_PN_FORMAT to PageNumbersEngine.NumberFormat.PAGE_X_OF_N.name,
                OPT_PN_SKIP_FIRST to "false",
                OPT_PN_ARABIC to "false",
            ),
        )
        WorkflowStepKind.WATERMARK -> WorkflowStep(
            kind = kind,
            options = mapOf(
                OPT_WM_TEXT to "COPY",
                OPT_WM_STRENGTH to "15",
                OPT_WM_DIAGONAL to "true",
            ),
        )
        WorkflowStepKind.ROTATE -> WorkflowStep(
            kind = kind,
            options = mapOf(OPT_ROTATE_DEGREES to "90"),
        )
        WorkflowStepKind.PROTECT -> WorkflowStep(
            kind = kind,
            options = mapOf(
                OPT_PROTECT_BLOCK_PRINT to "false",
                OPT_PROTECT_BLOCK_COPY to "false",
            ),
        )
        WorkflowStepKind.TAG -> WorkflowStep(
            kind = kind,
            options = mapOf(OPT_TAG_NAME to "Receipts"),
        )
        WorkflowStepKind.RENAME -> WorkflowStep(
            kind = kind,
            options = mapOf(OPT_NAME_PATTERN to "Receipt dd-MM-yyyy"),
        )
        WorkflowStepKind.TO_TEXT -> WorkflowStep(kind = kind)
        WorkflowStepKind.TRANSLATE -> WorkflowStep(
            kind = kind,
            options = mapOf(OPT_TRANSLATE_TARGET to TranslateLang.ENGLISH.code),
        )
        WorkflowStepKind.SAVE_AS_WORD -> WorkflowStep(
            kind = kind,
            options = mapOf(OPT_WORD_LAYOUT to "editable"),
        )
    }

    /** Short subtitle shown under a step in the Edit screen (Board 38). */
    fun stepSubtitle(step: WorkflowStep): String = when (step.kind) {
        WorkflowStepKind.MERGE -> "In the order you pick the documents"
        WorkflowStepKind.FILTER -> filterLabel(parseFilter(step))
        WorkflowStepKind.MAKE_SEARCHABLE -> {
            val raw = step.options[OPT_OCR_LANGS].orEmpty()
            if (raw.isBlank() || raw == "auto") {
                "Auto-detect languages"
            } else {
                parseOcrLanguages(step).joinToString(", ") { ocrLanguageLabel(it) }
            }
        }
        WorkflowStepKind.COMPRESS -> compressPresetLabel(parseCompressPreset(step))
        WorkflowStepKind.PAGE_NUMBERS -> {
            val pos = when (parsePageNumberPosition(step)) {
                PageNumbersEngine.Position.TOP_LEFT -> "Top left"
                PageNumbersEngine.Position.TOP_CENTER -> "Top center"
                PageNumbersEngine.Position.TOP_RIGHT -> "Top right"
                PageNumbersEngine.Position.BOTTOM_LEFT -> "Bottom left"
                PageNumbersEngine.Position.BOTTOM_CENTER -> "Bottom center"
                PageNumbersEngine.Position.BOTTOM_RIGHT -> "Bottom right"
            }
            val fmt = when (parsePageNumberFormat(step)) {
                PageNumbersEngine.NumberFormat.PLAIN -> "1"
                PageNumbersEngine.NumberFormat.PAGE_X_OF_N -> "Page 1 of N"
                PageNumbersEngine.NumberFormat.X_SLASH_N -> "1 / N"
            }
            "$pos · $fmt"
        }
        WorkflowStepKind.WATERMARK -> {
            val text = step.options[OPT_WM_TEXT].orEmpty().ifBlank { "COPY" }
            val angle = if (step.options[OPT_WM_DIAGONAL] != "false") "Diagonal" else "Straight"
            "“$text” · $angle"
        }
        WorkflowStepKind.ROTATE -> when (parseRotateDegrees(step)) {
            270 -> "Left 90°"
            180 -> "180°"
            else -> "Right 90°"
        }
        WorkflowStepKind.PROTECT -> "Password asked each time it runs"
        WorkflowStepKind.TAG -> "Tag “${step.options[OPT_TAG_NAME].orEmpty().ifBlank { "Receipts" }}”"
        WorkflowStepKind.RENAME -> step.options[OPT_NAME_PATTERN].orEmpty().ifBlank { "Receipt dd-MM-yyyy" }
        WorkflowStepKind.TO_TEXT -> "Read text offline"
        WorkflowStepKind.TRANSLATE -> "To ${parseTranslateTarget(step).displayName}"
        WorkflowStepKind.SAVE_AS_WORD ->
            if (step.options[OPT_WORD_LAYOUT] == "image") "Word (.docx) · Text over picture" else "Word (.docx)"
    }

    /** Compact step label inside a workflow's chain summary (`A → B → C`, Board 37). */
    fun stepChainLabel(step: WorkflowStep): String = when (step.kind) {
        WorkflowStepKind.MERGE -> "Merge"
        WorkflowStepKind.FILTER -> filterLabel(parseFilter(step))
        WorkflowStepKind.MAKE_SEARCHABLE -> "Make searchable"
        WorkflowStepKind.COMPRESS -> "Compress (${compressPresetLabel(parseCompressPreset(step)).lowercase(Locale.US)})"
        WorkflowStepKind.PAGE_NUMBERS -> "Page numbers"
        WorkflowStepKind.WATERMARK -> "Watermark “${step.options[OPT_WM_TEXT].orEmpty().ifBlank { "COPY" }}”"
        WorkflowStepKind.ROTATE -> "Rotate (${stepSubtitle(step)})"
        WorkflowStepKind.PROTECT -> "Protect"
        WorkflowStepKind.TAG -> "Tag “${step.options[OPT_TAG_NAME].orEmpty().ifBlank { "Receipts" }}”"
        WorkflowStepKind.RENAME -> "Name with the date"
        WorkflowStepKind.TO_TEXT -> "To text"
        WorkflowStepKind.TRANSLATE -> "Translate to ${parseTranslateTarget(step).displayName}"
        WorkflowStepKind.SAVE_AS_WORD -> "Save as Word"
    }

    fun chainSummary(steps: List<WorkflowStep>): String =
        if (steps.isEmpty()) "No steps yet" else steps.joinToString(" → ") { stepChainLabel(it) }

    fun stepDisplayTitle(step: WorkflowStep): String =
        if (step.kind == WorkflowStepKind.FILTER) filterLabel(parseFilter(step)) else step.kind.displayName

    fun parseCompressPreset(step: WorkflowStep): PdfCompressEngine.Preset =
        runCatching { PdfCompressEngine.Preset.valueOf(step.options[OPT_COMPRESS_PRESET].orEmpty()) }
            .getOrDefault(PdfCompressEngine.Preset.UNDER_5_MB)

    fun parseFilter(step: WorkflowStep): PageFilter =
        runCatching { PageFilter.valueOf(step.options[OPT_FILTER].orEmpty()) }
            .getOrDefault(PageFilter.MAGIC_COLOR)

    fun parseOcrLanguages(step: WorkflowStep): Set<OcrLanguage> {
        val raw = step.options[OPT_OCR_LANGS].orEmpty()
        if (raw.isBlank() || raw == "auto") return emptySet()
        return raw.split(',')
            .mapNotNull { code -> OcrLanguage.entries.firstOrNull { it.code == code.trim() } }
            .toSet()
    }

    fun parsePageNumberPosition(step: WorkflowStep): PageNumbersEngine.Position =
        runCatching { PageNumbersEngine.Position.valueOf(step.options[OPT_PN_POSITION].orEmpty()) }
            .getOrDefault(PageNumbersEngine.Position.BOTTOM_CENTER)

    fun parsePageNumberFormat(step: WorkflowStep): PageNumbersEngine.NumberFormat =
        runCatching { PageNumbersEngine.NumberFormat.valueOf(step.options[OPT_PN_FORMAT].orEmpty()) }
            .getOrDefault(PageNumbersEngine.NumberFormat.PAGE_X_OF_N)

    fun parseRotateDegrees(step: WorkflowStep): Int = when (step.options[OPT_ROTATE_DEGREES]?.toIntOrNull()) {
        270 -> 270
        180 -> 180
        else -> 90
    }

    fun parseTranslateTarget(step: WorkflowStep): TranslateLang =
        TranslateLang.fromCodeOrName(step.options[OPT_TRANSLATE_TARGET]) ?: TranslateLang.ENGLISH

    fun compressPresetLabel(preset: PdfCompressEngine.Preset): String = when (preset) {
        PdfCompressEngine.Preset.SMALLEST -> "Smallest"
        PdfCompressEngine.Preset.BALANCED -> "Balanced"
        PdfCompressEngine.Preset.UNDER_5_MB -> "Under 5 MB"
        PdfCompressEngine.Preset.UNDER_2_MB -> "Under 2 MB"
    }

    fun filterLabel(filter: PageFilter): String = when (filter) {
        PageFilter.MAGIC_COLOR -> "Magic Color"
        PageFilter.NO_SHADOW -> "No shadow"
        PageFilter.LIGHTEN -> "Lighten"
        PageFilter.GRAYSCALE -> "Grayscale"
        PageFilter.BW -> "Black & white"
        PageFilter.ECO -> "Eco"
        PageFilter.ORIGINAL -> "Original"
    }

    fun ocrLanguageLabel(lang: OcrLanguage): String = when (lang) {
        OcrLanguage.ENGLISH -> "English"
        OcrLanguage.ARABIC -> "Arabic"
        OcrLanguage.URDU -> "Urdu"
        OcrLanguage.KANNADA -> "Kannada"
    }

    /** Formats a Rename step pattern such as `"Receipt dd-MM-yyyy"` or `"{orig} dd-MM-yyyy"`. */
    fun formatOutputName(
        pattern: String,
        originalName: String,
        epochMs: Long = System.currentTimeMillis(),
    ): String {
        val raw = pattern.trim().ifBlank { "Receipt dd-MM-yyyy" }
        val d = Date(epochMs)
        val ddMMyyyy = SimpleDateFormat("dd-MM-yyyy", Locale.US).format(d)
        val yyyyMMdd = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(d)
        val hhmm = SimpleDateFormat("HH.mm", Locale.US).format(d)
        return raw
            .replace("{orig}", originalName)
            .replace("dd-MM-yyyy", ddMMyyyy)
            .replace("yyyy-MM-dd", yyyyMMdd)
            .replace("HH.mm", hhmm)
            .trim()
            .ifBlank { originalName }
    }

    /** Lists the step kinds users can add in the "Add a step" dialog (Board 39). */
    fun availableStepKinds(includeTranslate: Boolean): List<WorkflowStepKind> =
        WorkflowStepKind.entries.filter { includeTranslate || !it.githubOnly }
}

/**
 * The four ready-made workflows from SPEC Block 27 step 3 & 08 Board 37.
 * Fixed valid UUID v4 IDs ensure full compatibility with `.smbackup` S1 validation.
 */
object ReadyMadeWorkflows {
    const val ID_EMAIL_READY = "11111111-1111-4111-8111-111111111101"
    const val ID_OFFICE_COPY = "11111111-1111-4111-8111-111111111102"
    const val ID_RECEIPT = "11111111-1111-4111-8111-111111111103"
    const val ID_READ_IN_ENGLISH = "11111111-1111-4111-8111-111111111104"

    fun all(includeTranslate: Boolean = true): List<WorkflowDefinition> {
        val list = mutableListOf(
            WorkflowDefinition(
                id = ID_EMAIL_READY,
                name = "Email-ready",
                steps = listOf(
                    WorkflowStep(
                        id = "s-email-1",
                        kind = WorkflowStepKind.MAKE_SEARCHABLE,
                        options = mapOf(WorkflowCodec.OPT_OCR_LANGS to "auto"),
                    ),
                    WorkflowStep(
                        id = "s-email-2",
                        kind = WorkflowStepKind.COMPRESS,
                        options = mapOf(WorkflowCodec.OPT_COMPRESS_PRESET to PdfCompressEngine.Preset.UNDER_5_MB.name),
                    ),
                ),
                builtIn = true,
                sortOrder = 0,
                createdAt = 1L,
            ),
            WorkflowDefinition(
                id = ID_OFFICE_COPY,
                name = "Office copy",
                steps = listOf(
                    WorkflowStep(
                        id = "s-office-1",
                        kind = WorkflowStepKind.PAGE_NUMBERS,
                        options = mapOf(
                            WorkflowCodec.OPT_PN_POSITION to PageNumbersEngine.Position.BOTTOM_CENTER.name,
                            WorkflowCodec.OPT_PN_FORMAT to PageNumbersEngine.NumberFormat.PAGE_X_OF_N.name,
                            WorkflowCodec.OPT_PN_SKIP_FIRST to "false",
                            WorkflowCodec.OPT_PN_ARABIC to "false",
                        ),
                    ),
                    WorkflowStep(
                        id = "s-office-2",
                        kind = WorkflowStepKind.WATERMARK,
                        options = mapOf(
                            WorkflowCodec.OPT_WM_TEXT to "COPY",
                            WorkflowCodec.OPT_WM_STRENGTH to "15",
                            WorkflowCodec.OPT_WM_DIAGONAL to "true",
                        ),
                    ),
                    WorkflowStep(
                        id = "s-office-3",
                        kind = WorkflowStepKind.PROTECT,
                        options = mapOf(
                            WorkflowCodec.OPT_PROTECT_BLOCK_PRINT to "false",
                            WorkflowCodec.OPT_PROTECT_BLOCK_COPY to "false",
                        ),
                    ),
                ),
                builtIn = true,
                sortOrder = 1,
                createdAt = 2L,
            ),
            WorkflowDefinition(
                id = ID_RECEIPT,
                name = "Receipt",
                steps = listOf(
                    WorkflowStep(
                        id = "s-receipt-1",
                        kind = WorkflowStepKind.FILTER,
                        options = mapOf(WorkflowCodec.OPT_FILTER to PageFilter.MAGIC_COLOR.name),
                    ),
                    WorkflowStep(
                        id = "s-receipt-2",
                        kind = WorkflowStepKind.MAKE_SEARCHABLE,
                        options = mapOf(WorkflowCodec.OPT_OCR_LANGS to "auto"),
                    ),
                    WorkflowStep(
                        id = "s-receipt-3",
                        kind = WorkflowStepKind.TAG,
                        options = mapOf(WorkflowCodec.OPT_TAG_NAME to "Receipts"),
                    ),
                    WorkflowStep(
                        id = "s-receipt-4",
                        kind = WorkflowStepKind.RENAME,
                        options = mapOf(WorkflowCodec.OPT_NAME_PATTERN to "Receipt dd-MM-yyyy"),
                    ),
                ),
                builtIn = true,
                sortOrder = 2,
                createdAt = 3L,
            ),
        )
        if (includeTranslate) {
            list += WorkflowDefinition(
                id = ID_READ_IN_ENGLISH,
                name = "Read in English",
                steps = listOf(
                    WorkflowStep(id = "s-read-1", kind = WorkflowStepKind.TO_TEXT),
                    WorkflowStep(
                        id = "s-read-2",
                        kind = WorkflowStepKind.TRANSLATE,
                        options = mapOf(WorkflowCodec.OPT_TRANSLATE_TARGET to TranslateLang.ENGLISH.code),
                    ),
                    WorkflowStep(
                        id = "s-read-3",
                        kind = WorkflowStepKind.SAVE_AS_WORD,
                        options = mapOf(WorkflowCodec.OPT_WORD_LAYOUT to "editable"),
                    ),
                ),
                builtIn = true,
                sortOrder = 3,
                createdAt = 4L,
            )
        }
        return list
    }
}
