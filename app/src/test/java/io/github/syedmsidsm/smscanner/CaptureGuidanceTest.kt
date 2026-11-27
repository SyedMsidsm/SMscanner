package io.github.syedmsidsm.smscanner

import io.github.syedmsidsm.smscanner.domain.scan.CaptureGuidance
import io.github.syedmsidsm.smscanner.domain.scan.FrameQuality
import io.github.syedmsidsm.smscanner.domain.scan.GuidanceHint
import io.github.syedmsidsm.smscanner.domain.scan.GuidanceState
import io.github.syedmsidsm.smscanner.domain.scan.Quad
import io.github.syedmsidsm.smscanner.domain.scan.QuadPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CaptureGuidanceTest {

    private fun rectQuad(x0: Float, y0: Float, x1: Float, y1: Float) = Quad(
        tl = QuadPoint(x0, y0),
        tr = QuadPoint(x1, y0),
        br = QuadPoint(x1, y1),
        bl = QuadPoint(x0, y1),
    )

    @Test
    fun fourLostFramesReturnToSearching() {
        var s = GuidanceState(hint = GuidanceHint.HOLD_STILL)
        for (i in 1..3) {
            val d = CaptureGuidance.update(s, null, 1000, 1000, nowMs = i * 100L)
            s = d.state
            assertEquals(GuidanceHint.HOLD_STILL, s.hint)
            assertFalse(d.shouldCapture)
        }
        val d4 = CaptureGuidance.update(s, null, 1000, 1000, nowMs = 400L)
        assertEquals(GuidanceHint.SEARCHING, d4.state.hint)
        assertFalse(d4.shouldCapture)
    }

    @Test
    fun smallAndOversizedQuadsEmitMoveHints() {
        val tiny = rectQuad(0f, 0f, 300f, 300f) // 9% < 25%
        val d1 = CaptureGuidance.update(GuidanceState(), tiny, 1000, 1000, nowMs = 100L)
        assertEquals(GuidanceHint.MOVE_CLOSER, d1.state.hint)

        val huge = rectQuad(0f, 0f, 980f, 980f) // 96% > 92%
        val d2 = CaptureGuidance.update(GuidanceState(), huge, 1000, 1000, nowMs = 200L)
        assertEquals(GuidanceHint.MOVE_FARTHER, d2.state.hint)
    }

    @Test
    fun steadyGoodQuadTriggersAutoCaptureAfter800MsAndEntersCooldown() {
        val good = rectQuad(100f, 100f, 800f, 800f) // 49%
        var d = CaptureGuidance.update(GuidanceState(), good, 1000, 1000, nowMs = 1_000L)
        assertEquals(GuidanceHint.HOLD_STILL, d.state.hint)
        assertFalse(d.shouldCapture)

        d = CaptureGuidance.update(d.state, good, 1000, 1000, nowMs = 1_400L)
        assertEquals(GuidanceHint.HOLD_STILL, d.state.hint)
        assertFalse(d.shouldCapture)
        assertTrue(d.steadyProgress in 0.4f..0.6f)

        d = CaptureGuidance.update(d.state, good, 1000, 1000, nowMs = 1_850L)
        assertEquals(GuidanceHint.CAPTURING, d.state.hint)
        assertTrue(d.shouldCapture)

        // During 1.5s cooldown it must not re-fire
        d = CaptureGuidance.update(d.state, good, 1000, 1000, nowMs = 2_800L)
        assertFalse(d.shouldCapture)
    }

    @Test
    fun autoShutterOffShowsHintsWithoutCapturing() {
        val good = rectQuad(100f, 100f, 800f, 800f)
        var d = CaptureGuidance.update(GuidanceState(), good, 1000, 1000, nowMs = 1_000L, autoShutterEnabled = false)
        d = CaptureGuidance.update(d.state, good, 1000, 1000, nowMs = 3_000L, autoShutterEnabled = false)
        assertEquals(GuidanceHint.HOLD_STILL, d.state.hint)
        assertFalse(d.shouldCapture)
    }

    @Test
    fun qualityOnlyDetectsDarkGlareAndBlur() {
        assertEquals(GuidanceHint.TOO_DARK, CaptureGuidance.evaluateQualityOnly(FrameQuality(20f, 0f, 200f)))
        assertEquals(GuidanceHint.GLARE, CaptureGuidance.evaluateQualityOnly(FrameQuality(180f, 0.45f, 200f)))
        assertEquals(GuidanceHint.BLURRY, CaptureGuidance.evaluateQualityOnly(FrameQuality(120f, 0.05f, 25f)))
        assertEquals(GuidanceHint.NONE, CaptureGuidance.evaluateQualityOnly(FrameQuality(130f, 0.05f, 180f)))
    }

    @Test
    fun samePageDoesNotRecaptureUntilPageMovesOrLeaves() {
        val good = rectQuad(100f, 100f, 800f, 800f)
        var d = CaptureGuidance.update(GuidanceState(), good, 1000, 1000, nowMs = 1_000L)
        d = CaptureGuidance.update(d.state, good, 1000, 1000, nowMs = 1_850L)
        assertTrue(d.shouldCapture)

        // Even well past 1.5s cooldown, holding the exact same page must NOT fire again
        d = CaptureGuidance.update(d.state, good, 1000, 1000, nowMs = 5_000L)
        assertFalse(d.shouldCapture)
        d = CaptureGuidance.update(d.state, good, 1000, 1000, nowMs = 7_000L)
        assertFalse(d.shouldCapture)

        // Once the page leaves (null), returning a page and holding steady 0.8s captures again
        d = CaptureGuidance.update(d.state, null, 1000, 1000, nowMs = 7_200L)
        d = CaptureGuidance.update(d.state, good, 1000, 1000, nowMs = 7_500L)
        assertFalse(d.shouldCapture)
        d = CaptureGuidance.update(d.state, good, 1000, 1000, nowMs = 8_350L)
        assertTrue(d.shouldCapture)
    }

    @Test
    fun lowConfidenceNeverTriggersAutoCapture() {
        val good = rectQuad(100f, 100f, 800f, 800f)
        var d = CaptureGuidance.update(GuidanceState(), good, 1000, 1000, nowMs = 1_000L, confidence = 0.25f)
        d = CaptureGuidance.update(d.state, good, 1000, 1000, nowMs = 2_500L, confidence = 0.25f)
        assertFalse(d.shouldCapture)
        assertEquals(0f, d.steadyProgress, 1e-6f)
    }
}
