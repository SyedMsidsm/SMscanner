package io.github.syedmsidsm.smscanner

import io.github.syedmsidsm.smscanner.domain.tools.OrganizeOps
import io.github.syedmsidsm.smscanner.domain.tools.ToolCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for Block 18 Organize tools: Split range parsing, out-of-bounds rejection,
 * page grid operations (rotate, blank, duplicate, delete-all guard), and Tools search synonyms.
 */
class Block18OrganizeToolsTest {

    @Test
    fun parseSplitRangesHandlesValidAndRejectsOutOfBounds() {
        val ok = OrganizeOps.parseSplitRanges("1-3, 4-10", 10)
        assertTrue(ok is OrganizeOps.SplitPlanResult.Valid)
        val parts = (ok as OrganizeOps.SplitPlanResult.Valid).parts
        assertEquals(2, parts.size)
        assertEquals(listOf(0, 1, 2), parts[0].zeroBasedIndices)
        assertEquals(listOf(3, 4, 5, 6, 7, 8, 9), parts[1].zeroBasedIndices)

        // Owner test: typing 1-30 on a 10-page doc must be rejected
        val tooHigh = OrganizeOps.parseSplitRanges("1-30", 10)
        assertEquals(OrganizeOps.SplitPlanResult.Invalid(10), tooHigh)

        // Reversed, zero, or garbage ranges rejected
        assertTrue(OrganizeOps.parseSplitRanges("5-2", 10) is OrganizeOps.SplitPlanResult.Invalid)
        assertTrue(OrganizeOps.parseSplitRanges("0-3", 10) is OrganizeOps.SplitPlanResult.Invalid)
        assertTrue(OrganizeOps.parseSplitRanges("abc", 10) is OrganizeOps.SplitPlanResult.Invalid)
        assertTrue(OrganizeOps.parseSplitRanges("", 10) is OrganizeOps.SplitPlanResult.Invalid)
    }

    @Test
    fun everyNAndEveryPageSplitPlansAreExact() {
        val every3 = OrganizeOps.buildEveryNPlan(3, 10) as OrganizeOps.SplitPlanResult.Valid
        assertEquals(4, every3.parts.size)
        assertEquals(listOf(0, 1, 2), every3.parts[0].zeroBasedIndices)
        assertEquals(listOf(9), every3.parts[3].zeroBasedIndices)

        val every1 = OrganizeOps.buildEveryPagePlan(4) as OrganizeOps.SplitPlanResult.Valid
        assertEquals(4, every1.parts.size)
    }

    @Test
    fun organizeGridOperationsPreserveInvariants() {
        val init = OrganizeOps.initialPlan(3)
        val rotated = OrganizeOps.rotateSelected(init, setOf("p_1"), 90)
        assertEquals(0, rotated[0].extraRotationDeg)
        assertEquals(90, rotated[1].extraRotationDeg)

        val withBlank = OrganizeOps.insertBlankAfterSelected(rotated, setOf("p_1"))
        assertEquals(4, withBlank.size)
        assertTrue(withBlank[2].isBlank)

        val duped = OrganizeOps.duplicateSelected(init, setOf("p_0"))
        assertEquals(4, duped.size)
        assertEquals(0, duped[0].sourceIndex)
        assertEquals(0, duped[1].sourceIndex)

        // Refuses deleting every page
        assertNull(OrganizeOps.deleteSelected(init, setOf("p_0", "p_1", "p_2")))
        val removed = OrganizeOps.deleteSelected(init, setOf("p_1"))!!
        assertEquals(listOf(0, 2), removed.map { it.sourceIndex })
    }

    @Test
    fun toolSearchFindsAllFiveOrganizeTools() {
        assertEquals(listOf(ToolCatalog.ToolId.SPLIT), ToolCatalog.search("divide").map { it.id })
        assertEquals(listOf(ToolCatalog.ToolId.REMOVE_PAGES), ToolCatalog.search("drop").map { it.id })
        assertEquals(listOf(ToolCatalog.ToolId.EXTRACT_PAGES), ToolCatalog.search("extract").map { it.id })
        assertEquals(listOf(ToolCatalog.ToolId.ORGANIZE_PAGES), ToolCatalog.search("rearrange").map { it.id })
        assertEquals(listOf(ToolCatalog.ToolId.ROTATE), ToolCatalog.search("sideways").map { it.id })
    }
}
