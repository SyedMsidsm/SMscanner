package io.github.syedmsidsm.smscanner

import io.github.syedmsidsm.smscanner.domain.scan.EdgeMetrics
import io.github.syedmsidsm.smscanner.domain.scan.Quad
import io.github.syedmsidsm.smscanner.domain.scan.QuadPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EdgeMetricsTest {

    private val expected = Quad(
        tl = QuadPoint(100f, 100f),
        tr = QuadPoint(900f, 100f),
        br = QuadPoint(900f, 1300f),
        bl = QuadPoint(100f, 1300f),
    )

    @Test
    fun exactMatchPassesWithZeroError() {
        val s = EdgeMetrics.score(expected, expected, 1000, 1400)
        assertTrue(s.passed)
        assertEquals(0.0, s.avgCornerErrorPct, 1e-6)
        assertEquals(0.0, s.maxCornerErrorPct, 1e-6)
    }

    @Test
    fun bothNullNoPagePasses() {
        val s = EdgeMetrics.score(null, null, 1000, 1400)
        assertTrue(s.passed)
        assertEquals(0.0, s.maxCornerErrorPct, 1e-6)
    }

    @Test
    fun falsePositiveOrMissFails() {
        assertFalse(EdgeMetrics.score(null, expected, 1000, 1400).passed)
        assertFalse(EdgeMetrics.score(expected, null, 1000, 1400).passed)
    }

    @Test
    fun withinTwoPercentDiagonalPasses() {
        // Diagonal of 1000x1000 is 1414.21; 2% is 28.28 px; 20 px offset is 1.41%
        val shifted = Quad(
            tl = QuadPoint(120f, 100f),
            tr = QuadPoint(900f, 100f),
            br = QuadPoint(900f, 1300f),
            bl = QuadPoint(100f, 1300f),
        )
        val s = EdgeMetrics.score(expected, shifted, 1000, 1000)
        assertTrue(s.passed)
        assertTrue(s.maxCornerErrorPct < 2.0)
    }

    @Test
    fun singleCornerOverTwoPercentFails() {
        // 50 px on 1000x1000 (diag 1414.2) is 3.54% > 2.0%
        val shifted = Quad(
            tl = QuadPoint(150f, 100f),
            tr = QuadPoint(900f, 100f),
            br = QuadPoint(900f, 1300f),
            bl = QuadPoint(100f, 1300f),
        )
        val s = EdgeMetrics.score(expected, shifted, 1000, 1000)
        assertFalse(s.passed)
        assertTrue(s.maxCornerErrorPct > 3.5)
    }
}
