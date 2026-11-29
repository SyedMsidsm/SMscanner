package io.github.syedmsidsm.smscanner.domain.editor

import io.github.syedmsidsm.smscanner.data.repo.DocumentRepository
import kotlin.math.hypot

/**
 * Pure helpers for Block 15.5 (Draw eraser) and Block 15.6 (Watermark apply/clear).
 */
object EditorAnnotateOps {

    fun serializeStroke(points: List<Pair<Float, Float>>): String =
        points.joinToString(";") { (x, y) ->
            val cx = x.coerceIn(0f, 1f)
            val cy = y.coerceIn(0f, 1f)
            "%.4f,%.4f".format(java.util.Locale.US, cx, cy)
        }

    fun parseStroke(raw: String): List<Pair<Float, Float>> {
        if (raw.isBlank()) return emptyList()
        return raw.split(';').mapNotNull { token ->
            val parts = token.split(',')
            if (parts.size != 2) return@mapNotNull null
            val x = parts[0].toFloatOrNull() ?: return@mapNotNull null
            val y = parts[1].toFloatOrNull() ?: return@mapNotNull null
            x to y
        }
    }

    /**
     * Removes only DRAW and HIGHLIGHT marks that have any point within [radiusNorm] of ([nx], [ny]).
     * Never touches SIGNATURE, TEXT, or WATERMARK marks (SPEC Block 15.5).
     */
    fun eraseIntersectingStrokes(
        marks: List<PageMark>,
        nx: Float,
        ny: Float,
        radiusNorm: Float = 0.045f,
    ): List<PageMark> = marks.filterNot { m ->
        if (m.type != MarkType.DRAW && m.type != MarkType.HIGHLIGHT) {
            false
        } else {
            parseStroke(m.content).any { (px, py) -> hypot(px - nx, py - ny) <= radiusNorm }
        }
    }

    /**
     * Sets or removes the WATERMARK mark on either the current page or all pages (SPEC Block 15.6).
     */
    fun applyWatermark(
        drafts: List<DocumentRepository.PageEditorDraft>,
        currentIndex: Int,
        text: String,
        strengthPct: Int,
        diagonal: Boolean,
        allPages: Boolean,
    ): List<DocumentRepository.PageEditorDraft> {
        val cleanText = text.trim()
        val opacity = (strengthPct.coerceIn(0, 100) / 100f)
        return drafts.mapIndexed { idx, draft ->
            if (!allPages && idx != currentIndex) {
                draft
            } else {
                val withoutOld = draft.marks.filterNot { it.type == MarkType.WATERMARK }
                val updatedMarks = if (cleanText.isEmpty() || strengthPct <= 0) {
                    withoutOld
                } else {
                    withoutOld + PageMark(
                        type = MarkType.WATERMARK,
                        x = 0.05f,
                        y = 0.30f,
                        width = 0.90f,
                        height = 0.40f,
                        colorArgb = 0xFF1E1E1EL,
                        opacity = opacity,
                        content = cleanText,
                        fontSizeSp = 28f,
                        diagonal = diagonal,
                    )
                }
                draft.copy(marks = updatedMarks)
            }
        }
    }
}
