package io.github.syedmsidsm.smscanner

import io.github.syedmsidsm.smscanner.domain.tools.ToolCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

/**
 * Unit tests for Block 17 Tools catalog, synonym search, reorder helper, and default merged naming
 * (SPEC Block 17 steps 1–4).
 */
class Block17ToolsMergeTest {

    @Test
    fun visibleSectionsContainOnlyBuiltTools() {
        val sections = ToolCatalog.visibleSections()
        val allVisibleIds = sections.flatMap { it.second }.map { it.id }.toSet()
        assertEquals(ToolCatalog.builtTools.map { it.id }.toSet(), allVisibleIds)
        assertTrue(ToolCatalog.ToolId.MERGE in allVisibleIds)
        assertTrue(ToolCatalog.ToolId.SCAN_TO_PDF in allVisibleIds)
        assertTrue(ToolCatalog.ToolId.EDIT_PDF in allVisibleIds)
        assertTrue(sections.all { it.second.isNotEmpty() })
    }

    @Test
    fun searchMatchesNamesAndSynonyms() {
        val combine = ToolCatalog.search("combine")
        assertEquals(listOf(ToolCatalog.ToolId.MERGE), combine.map { it.id })

        val join = ToolCatalog.search("join pdf")
        assertEquals(listOf(ToolCatalog.ToolId.MERGE), join.map { it.id })

        val watermark = ToolCatalog.search("watermark")
        assertEquals(listOf(ToolCatalog.ToolId.EDIT_PDF, ToolCatalog.ToolId.WATERMARK), watermark.map { it.id })

        val camera = ToolCatalog.search("camera")
        assertEquals(listOf(ToolCatalog.ToolId.SCAN_TO_PDF), camera.map { it.id })

        assertTrue(ToolCatalog.search("video editor").isEmpty())
    }

    @Test
    fun reorderItemsMovesElementCleanly() {
        val orig = listOf("A", "B", "C")
        assertEquals(listOf("B", "C", "A"), ToolCatalog.reorderItems(orig, 0, 2))
        assertEquals(listOf("C", "A", "B"), ToolCatalog.reorderItems(orig, 2, 0))
        assertEquals(orig, ToolCatalog.reorderItems(orig, -1, 2))
    }

    @Test
    fun formatMergedDocNameMatchesSpecPattern() {
        val cal = Calendar.getInstance(TimeZone.getDefault()).apply {
            set(2026, Calendar.NOVEMBER, 29, 12, 0, 0)
        }
        assertEquals("Merged 29-11-2026", ToolCatalog.formatMergedDocName(cal.timeInMillis))
    }
}
