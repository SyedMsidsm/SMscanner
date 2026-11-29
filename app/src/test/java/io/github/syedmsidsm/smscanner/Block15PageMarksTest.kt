package io.github.syedmsidsm.smscanner

import io.github.syedmsidsm.smscanner.domain.editor.EditorUndoStack
import io.github.syedmsidsm.smscanner.domain.editor.MarkType
import io.github.syedmsidsm.smscanner.domain.editor.PageMark
import io.github.syedmsidsm.smscanner.domain.editor.PageMarkJson
import io.github.syedmsidsm.smscanner.domain.editor.PageMarkOps
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Block15PageMarksTest {

    @Test
    fun addMoveResizeDeleteAndClampMarks() {
        val m1 = PageMark(
            id = "mark-1",
            type = MarkType.TEXT,
            x = 0.2f,
            y = 0.3f,
            width = 0.3f,
            height = 0.1f,
            colorArgb = 0xFF1565C0L,
            content = "Paid in cash",
            whiteBox = true,
        )
        var list = PageMarkOps.add(emptyList(), m1)
        assertEquals(1, list.size)

        // Move within bounds and clamp at edge
        list = PageMarkOps.move(list, "mark-1", dx = 0.1f, dy = -0.05f)
        assertEquals(0.3f, list.first().x, 1e-4f)
        assertEquals(0.25f, list.first().y, 1e-4f)

        list = PageMarkOps.move(list, "mark-1", dx = 5f, dy = -5f)
        assertEquals(0.7f, list.first().x, 1e-4f) // 1f - width(0.3f)
        assertEquals(0.0f, list.first().y, 1e-4f)

        // Resize with clamping
        list = PageMarkOps.resize(list, "mark-1", newWidth = 0.01f, newHeight = 2.0f)
        assertEquals(0.05f, list.first().width, 1e-4f)
        assertEquals(1.0f, list.first().height, 1e-4f)

        // Delete
        list = PageMarkOps.delete(list, "mark-1")
        assertTrue(list.isEmpty())
    }

    @Test
    fun undoStackRestoresPreviousStatesAndRespectsCap() {
        val undo = EditorUndoStack<List<PageMark>>(maxEntries = 3)
        assertFalse(undo.canUndo)

        val s0 = emptyList<PageMark>()
        val m1 = PageMark(id = "a", type = MarkType.SIGNATURE, content = "/sig/a.png")
        val s1 = PageMarkOps.add(s0, m1)
        val s2 = PageMarkOps.move(s1, "a", 0.1f, 0.1f)
        val s3 = PageMarkOps.delete(s2, "a")

        undo.push(s0)
        undo.push(s1)
        undo.push(s2)
        undo.push(s3)
        assertEquals(3, undo.size) // bounded to maxEntries = 3

        assertEquals(s3, undo.pop())
        assertEquals(s2, undo.pop())
        assertEquals(s1, undo.pop())
        assertFalse(undo.canUndo)
    }

    @Test
    fun jsonSaveAndReloadRoundTripsAllMarkFields() {
        val original = listOf(
            PageMark(
                id = "m-text",
                type = MarkType.TEXT,
                x = 0.12f,
                y = 0.44f,
                width = 0.40f,
                height = 0.08f,
                rotationDeg = 0f,
                colorArgb = 0xFFC62828L,
                opacity = 1f,
                content = "فاتورة مدفوعة",
                fontSizeSp = 20f,
                whiteBox = true,
            ),
            PageMark(
                id = "m-water",
                type = MarkType.WATERMARK,
                opacity = 0.25f,
                colorArgb = 0xFF666666L,
                content = "COPY",
                diagonal = true,
            ),
        )
        val encoded = PageMarkJson.encode(original)
        val decoded = PageMarkJson.decode(encoded)
        assertEquals(original, decoded)
        assertTrue(PageMarkJson.decode("not valid json").isEmpty())
        assertTrue(PageMarkJson.decode("[]").isEmpty())
    }
}
