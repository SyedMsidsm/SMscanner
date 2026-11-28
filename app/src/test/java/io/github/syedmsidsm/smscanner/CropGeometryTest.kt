package io.github.syedmsidsm.smscanner

import io.github.syedmsidsm.smscanner.domain.scan.CropGeometry
import io.github.syedmsidsm.smscanner.domain.scan.CropHandle
import io.github.syedmsidsm.smscanner.domain.scan.Quad
import io.github.syedmsidsm.smscanner.domain.scan.QuadPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CropGeometryTest {

    private val box = Quad(
        tl = QuadPoint(0.2f, 0.2f),
        tr = QuadPoint(0.8f, 0.2f),
        br = QuadPoint(0.8f, 0.8f),
        bl = QuadPoint(0.2f, 0.8f),
    )

    @Test
    fun draggingCornerMovesOnlyThatCornerAndClamps() {
        val moved = CropGeometry.dragHandle(box, CropHandle.TL, deltaX = -0.5f, deltaY = -0.1f)
        assertEquals(0f, moved.tl.x, 1e-5f)
        assertEquals(0.1f, moved.tl.y, 1e-5f)
        assertEquals(box.tr, moved.tr)
        assertEquals(box.br, moved.br)
        assertEquals(box.bl, moved.bl)
    }

    @Test
    fun draggingEdgeMiddleTranslatesWholeEdgeParallel() {
        val moved = CropGeometry.dragHandle(box, CropHandle.TOP, deltaX = 0.05f, deltaY = -0.1f)
        assertEquals(0.25f, moved.tl.x, 1e-5f)
        assertEquals(0.10f, moved.tl.y, 1e-5f)
        assertEquals(0.85f, moved.tr.x, 1e-5f)
        assertEquals(0.10f, moved.tr.y, 1e-5f)
        assertEquals(box.br, moved.br)
        assertEquals(box.bl, moved.bl)
    }

    @Test
    fun cornerSnapsWhenWithinSnapRadius() {
        val target = Quad(
            tl = QuadPoint(0.15f, 0.15f),
            tr = QuadPoint(0.85f, 0.15f),
            br = QuadPoint(0.85f, 0.85f),
            bl = QuadPoint(0.15f, 0.85f),
        )
        // Moving TL by (-0.045, -0.045) lands at (0.155, 0.155), within 0.02 of (0.15, 0.15)
        val snapped = CropGeometry.dragHandle(box, CropHandle.TL, -0.045f, -0.045f, snapTarget = target, snapRadius = 0.02f)
        assertEquals(0.15f, snapped.tl.x, 1e-5f)
        assertEquals(0.15f, snapped.tl.y, 1e-5f)
    }

    @Test
    fun detectsCrossedAndConcaveQuads() {
        assertFalse(CropGeometry.isCrossedOrInvalid(box))
        assertFalse(CropGeometry.isCrossedOrInvalid(CropGeometry.FULL_PHOTO_QUAD))

        // Swap TR and BR -> bowtie crossing
        val bowtie = box.copy(tr = box.br, br = box.tr)
        assertTrue(CropGeometry.isCrossedOrInvalid(bowtie))

        // Pull BR inside triangle TL-TR-BL -> concave
        val concave = box.copy(br = QuadPoint(0.35f, 0.35f))
        assertTrue(CropGeometry.isCrossedOrInvalid(concave))
    }

    @Test
    fun warpSizePreservesAspectRatioAndCapsAtMaxLongSide() {
        val (w, h) = CropGeometry.computeWarpSize(box, srcWidth = 3000, srcHeight = 4000, maxLongSide = 3508)
        assertEquals(1800, w)
        assertEquals(2400, h)

        val (cw, ch) = CropGeometry.computeWarpSize(CropGeometry.FULL_PHOTO_QUAD, srcWidth = 6000, srcHeight = 8000, maxLongSide = 3508)
        assertEquals(3508, ch)
        assertEquals(2631, cw)
    }
}
