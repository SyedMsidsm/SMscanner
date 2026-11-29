package io.github.syedmsidsm.smscanner.domain.editor

import io.github.syedmsidsm.smscanner.data.repo.DocumentRepository
import java.util.UUID

/**
 * Pure list operations for Block 15.2 Pages grid (reorder, rotate, duplicate, delete).
 */
object PageListOps {

    fun reorder(
        drafts: List<DocumentRepository.PageEditorDraft>,
        fromIndex: Int,
        toIndex: Int,
    ): List<DocumentRepository.PageEditorDraft> {
        if (fromIndex !in drafts.indices || toIndex !in drafts.indices || fromIndex == toIndex) return drafts
        val mutable = drafts.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        return mutable
    }

    fun rotateSelected(
        drafts: List<DocumentRepository.PageEditorDraft>,
        selectedIds: Set<String>,
    ): List<DocumentRepository.PageEditorDraft> {
        if (selectedIds.isEmpty()) return drafts
        return drafts.map { d ->
            if (d.pageId in selectedIds) d.copy(rotation = (d.rotation + 90) % 360) else d
        }
    }

    fun duplicateSelected(
        drafts: List<DocumentRepository.PageEditorDraft>,
        selectedIds: Set<String>,
        idGenerator: () -> String = { UUID.randomUUID().toString() },
    ): List<DocumentRepository.PageEditorDraft> {
        if (selectedIds.isEmpty()) return drafts
        val out = ArrayList<DocumentRepository.PageEditorDraft>(drafts.size + selectedIds.size)
        for (d in drafts) {
            out += d
            if (d.pageId in selectedIds) {
                out += d.copy(pageId = idGenerator())
            }
        }
        return out
    }

    /**
     * Deletes selected pages, refusing to leave the document with 0 pages.
     */
    fun deleteSelected(
        drafts: List<DocumentRepository.PageEditorDraft>,
        selectedIds: Set<String>,
    ): List<DocumentRepository.PageEditorDraft> {
        if (selectedIds.isEmpty()) return drafts
        val remaining = drafts.filterNot { it.pageId in selectedIds }
        return if (remaining.isEmpty()) drafts else remaining
    }
}
