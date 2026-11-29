package io.github.syedmsidsm.smscanner

import io.github.syedmsidsm.smscanner.data.repo.DocumentRepository
import io.github.syedmsidsm.smscanner.data.settings.PageFilter
import io.github.syedmsidsm.smscanner.domain.editor.EditorUndoStack
import io.github.syedmsidsm.smscanner.domain.editor.PageListOps
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class Block15PagesTest {

    private fun draft(id: String, rot: Int = 0) = DocumentRepository.PageEditorDraft(
        pageId = id,
        sourcePageId = id,
        filter = PageFilter.ORIGINAL,
        rotation = rot,
        brightness = 0,
        contrast = 0,
        cropQuad = null,
        marks = emptyList(),
    )

    @Test
    fun reorderRotateDuplicateDeleteAndUndoWorkCorrectly() {
        val initial = listOf(draft("p1"), draft("p2"), draft("p3"))
        val undo = EditorUndoStack<List<DocumentRepository.PageEditorDraft>>()

        // 1. Reorder p3 -> index 0
        undo.push(initial)
        val reordered = PageListOps.reorder(initial, fromIndex = 2, toIndex = 0)
        assertEquals(listOf("p3", "p1", "p2"), reordered.map { it.pageId })

        // 2. Rotate p1 & p2
        undo.push(reordered)
        val rotated = PageListOps.rotateSelected(reordered, setOf("p1", "p2"))
        assertEquals(0, rotated[0].rotation)
        assertEquals(90, rotated[1].rotation)
        assertEquals(90, rotated[2].rotation)

        // 3. Duplicate p1
        undo.push(rotated)
        var seq = 0
        val duplicated = PageListOps.duplicateSelected(rotated, setOf("p1")) { "dup-${++seq}" }
        assertEquals(4, duplicated.size)
        assertEquals("p1", duplicated[1].pageId)
        assertEquals("dup-1", duplicated[2].pageId)
        assertEquals("p1", duplicated[2].sourcePageId)
        assertNotEquals(duplicated[1].pageId, duplicated[2].pageId)

        // 4. Delete p2
        undo.push(duplicated)
        val deleted = PageListOps.deleteSelected(duplicated, setOf("p2"))
        assertEquals(listOf("p3", "p1", "dup-1"), deleted.map { it.pageId })

        // 5. Guard against deleting all remaining pages
        val guarded = PageListOps.deleteSelected(deleted, setOf("p3", "p1", "dup-1"))
        assertEquals(deleted, guarded)

        // 6. Undo restores duplicated state
        assertEquals(duplicated, undo.pop())
    }
}
