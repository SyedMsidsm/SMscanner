package io.github.syedmsidsm.smscanner

import io.github.syedmsidsm.smscanner.data.repo.DocumentRepository
import io.github.syedmsidsm.smscanner.data.settings.PageFilter
import io.github.syedmsidsm.smscanner.domain.editor.EditorAnnotateOps
import io.github.syedmsidsm.smscanner.domain.editor.MarkType
import io.github.syedmsidsm.smscanner.domain.editor.PageMark
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Block15DrawWatermarkTest {

    @Test
    fun eraserRemovesOnlyIntersectingDrawAndHighlightMarks() {
        val penNear = PageMark(
            id = "pen-near",
            type = MarkType.DRAW,
            content = EditorAnnotateOps.serializeStroke(listOf(0.20f to 0.30f, 0.25f to 0.32f)),
        )
        val penFar = PageMark(
            id = "pen-far",
            type = MarkType.DRAW,
            content = EditorAnnotateOps.serializeStroke(listOf(0.80f to 0.85f, 0.85f to 0.88f)),
        )
        val highlightNear = PageMark(
            id = "hl-near",
            type = MarkType.HIGHLIGHT,
            content = EditorAnnotateOps.serializeStroke(listOf(0.21f to 0.31f, 0.35f to 0.31f)),
        )
        val textAtSameSpot = PageMark(
            id = "text-safe",
            type = MarkType.TEXT,
            x = 0.20f,
            y = 0.30f,
            content = "Paid in cash",
        )
        val sigAtSameSpot = PageMark(
            id = "sig-safe",
            type = MarkType.SIGNATURE,
            x = 0.20f,
            y = 0.30f,
            content = "/sig/1.png",
        )

        val remaining = EditorAnnotateOps.eraseIntersectingStrokes(
            marks = listOf(penNear, penFar, highlightNear, textAtSameSpot, sigAtSameSpot),
            nx = 0.21f,
            ny = 0.31f,
            radiusNorm = 0.04f,
        )
        assertEquals(listOf("pen-far", "text-safe", "sig-safe"), remaining.map { it.id })
    }

    @Test
    fun watermarkAppliesToSingleOrAllPagesAndClearsWhenBlank() {
        fun draft(id: String) = DocumentRepository.PageEditorDraft(
            pageId = id,
            sourcePageId = id,
            filter = PageFilter.ORIGINAL,
            rotation = 0,
            brightness = 0,
            contrast = 0,
            cropQuad = null,
            marks = emptyList(),
        )

        val initial = listOf(draft("p1"), draft("p2"), draft("p3"))

        // Single page only
        val single = EditorAnnotateOps.applyWatermark(initial, currentIndex = 1, text = "DRAFT", strengthPct = 20, diagonal = false, allPages = false)
        assertTrue(single[0].marks.isEmpty())
        assertEquals(1, single[1].marks.size)
        assertEquals("DRAFT", single[1].marks.first().content)
        assertEquals(false, single[1].marks.first().diagonal)
        assertTrue(single[2].marks.isEmpty())

        // All pages replaces previous watermark cleanly
        val all = EditorAnnotateOps.applyWatermark(single, currentIndex = 0, text = "COPY", strengthPct = 15, diagonal = true, allPages = true)
        for (d in all) {
            assertEquals(1, d.marks.size)
            assertEquals("COPY", d.marks.first().content)
            assertEquals(0.15f, d.marks.first().opacity, 1e-4f)
            assertTrue(d.marks.first().diagonal)
        }

        // Blank text clears watermark
        val cleared = EditorAnnotateOps.applyWatermark(all, currentIndex = 0, text = "   ", strengthPct = 15, diagonal = true, allPages = true)
        assertTrue(cleared.all { it.marks.isEmpty() })
    }
}
