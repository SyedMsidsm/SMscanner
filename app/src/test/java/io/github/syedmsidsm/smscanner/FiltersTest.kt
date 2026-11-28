package io.github.syedmsidsm.smscanner

import io.github.syedmsidsm.smscanner.data.settings.PageFilter
import io.github.syedmsidsm.smscanner.domain.imaging.Filters
import io.github.syedmsidsm.smscanner.domain.imaging.RenderPipeline
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class FiltersTest {

    @Test
    fun testFindPercentilesMapping() {
        val pixels = IntArray(1000) { idx ->
            val v = (idx * 255 / 999)
            (0xFF shl 24) or (v shl 16) or (v shl 8) or v
        }
        val (low, high) = Filters.findPercentiles(pixels, 0.02f, 0.98f)
        assertTrue("Low percentile should be near 5", low in 0..15)
        assertTrue("High percentile should be near 250", high in 240..255)
    }

    @Test
    fun testGrayscaleLuminanceFormula() {
        val redPixel = intArrayOf(0xFFFF0000.toInt())
        val gray = Filters.applyGrayscale(redPixel, 1, 1)
        val r = (gray[0] shr 16) and 0xFF
        val g = (gray[0] shr 8) and 0xFF
        val b = gray[0] and 0xFF
        assertEquals(r, g)
        assertEquals(g, b)
    }

    @Test
    fun testBrightnessContrastAdjustment() {
        val original = intArrayOf(0xFF808080.toInt())
        val brightened = Filters.adjustBrightnessContrast(original, brightness = 10, contrast = 0)
        val r = (brightened[0] shr 16) and 0xFF
        assertTrue("Brightness should increase channel value", r > 128)
    }

    @Test
    fun allSevenFiltersRunCleanlyAndPreserveSize() {
        val w = 32
        val h = 32
        val pixels = IntArray(w * h) { i ->
            val x = i % w
            val y = i / w
            if (x in 8..24 && y in 8..24) 0xFF222222.toInt() else 0xFFE8E2D5.toInt()
        }
        for (filter in PageFilter.entries) {
            val out = Filters.applyFilter(pixels, w, h, filter)
            assertEquals("Filter $filter must preserve pixel count", pixels.size, out.size)
        }
        // B&W must output strictly black (0) or white (255) channels
        val bw = Filters.applyFilter(pixels, w, h, PageFilter.BW)
        assertTrue(bw.all { p -> val v = p and 0xFF; v == 0 || v == 255 })
    }

    @Test
    fun defaultDocNameFormatsPatternTokens() {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 28, 7, 45, 0)
        }
        val name = RenderPipeline.formatDefaultDocName("New Doc dd-MM-yyyy HH.mm", cal.timeInMillis)
        assertEquals("New Doc 28-11-2026 07.45", name)
    }
}
