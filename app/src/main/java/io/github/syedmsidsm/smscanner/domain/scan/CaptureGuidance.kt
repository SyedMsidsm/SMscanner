package io.github.syedmsidsm.smscanner.domain.scan

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max

enum class GuidanceHint {
    NONE,
    SEARCHING,
    MOVE_CLOSER,
    MOVE_FARTHER,
    HOLD_STILL,
    CAPTURING,
    TOO_DARK,
    GLARE,
    BLURRY,
}

data class QuadPoint(val x: Float, val y: Float)

data class Quad(
    val tl: QuadPoint,
    val tr: QuadPoint,
    val br: QuadPoint,
    val bl: QuadPoint,
) {
    fun points(): List<QuadPoint> = listOf(tl, tr, br, bl)

    fun area(): Float {
        val pts = points()
        var sum = 0f
        for (i in pts.indices) {
            val a = pts[i]
            val b = pts[(i + 1) % pts.size]
            sum += a.x * b.y - b.x * a.y
        }
        return abs(sum) * 0.5f
    }
}

data class FrameQuality(
    val meanLuma: Float,          // 0..255
    val brightPixelRatio: Float,  // 0..1 (pixels >= 245)
    val sharpness: Float,         // Laplacian variance
)

data class GuidanceState(
    val hint: GuidanceHint = GuidanceHint.NONE,
    val quad: Quad? = null,
    val steadySinceMs: Long? = null,
    val lastCaptureMs: Long = -1_000_000_000L,
    val lostFrames: Int = 0,
    val prevQuad: Quad? = null,
    val waitingForPageChange: Boolean = false,
    val capturedQuad: Quad? = null,
)

data class GuidanceDecision(
    val state: GuidanceState,
    val shouldCapture: Boolean,
    val steadyProgress: Float, // 0..1 fill ring around shutter during 0.8 s steady window
)

/**
 * Pure-Kotlin port of docs/reference/old-app/guidance/reference_guidance.py (SPEC Block 2 step 7, Block 3 step 8).
 */
object CaptureGuidance {
    const val TOO_FAR = 0.25f
    const val TOO_CLOSE = 0.92f
    const val STEADY_MS = 800L       // SPEC 17.4: about 0.8 s steady
    const val MOVE_TOL = 0.02f
    const val PAGE_CHANGE_TOL = 0.08f
    const val COOLDOWN_MS = 1_500L
    const val LOST_FRAMES = 4

    const val DARK_LUMA_THRESHOLD = 30f
    const val GLARE_RATIO_THRESHOLD = 0.35f
    const val BLUR_SHARPNESS_THRESHOLD = 55f

    fun evaluateQualityOnly(quality: FrameQuality): GuidanceHint = when {
        quality.meanLuma < DARK_LUMA_THRESHOLD -> GuidanceHint.TOO_DARK
        quality.brightPixelRatio > GLARE_RATIO_THRESHOLD -> GuidanceHint.GLARE
        quality.sharpness < BLUR_SHARPNESS_THRESHOLD -> GuidanceHint.BLURRY
        else -> GuidanceHint.NONE
    }

    fun update(
        state: GuidanceState,
        quad: Quad?,
        frameW: Int,
        frameH: Int,
        nowMs: Long,
        autoShutterEnabled: Boolean = true,
        quality: FrameQuality? = null,
        confidence: Float = 1f,
    ): GuidanceDecision {
        // Lighting/glare warnings take precedence when severe, while still keeping any detected outline visible
        if (quality != null) {
            if (quality.meanLuma < DARK_LUMA_THRESHOLD) {
                return GuidanceDecision(
                    state = state.copy(hint = GuidanceHint.TOO_DARK, quad = quad, steadySinceMs = null, prevQuad = quad),
                    shouldCapture = false,
                    steadyProgress = 0f,
                )
            }
            if (quality.brightPixelRatio > GLARE_RATIO_THRESHOLD) {
                return GuidanceDecision(
                    state = state.copy(hint = GuidanceHint.GLARE, quad = quad, steadySinceMs = null, prevQuad = quad),
                    shouldCapture = false,
                    steadyProgress = 0f,
                )
            }
        }

        val diag = hypot(frameW.toDouble(), frameH.toDouble()).toFloat().coerceAtLeast(1f)

        // After a photo, wait for the page to leave or move noticeably so the same page is never captured twice (SPEC Block 3 step 8)
        var workingState = state
        if (workingState.waitingForPageChange) {
            val pageLeft = quad == null
            val pageMoved = quad != null && maxCornerMove(quad, workingState.capturedQuad, diag) >= PAGE_CHANGE_TOL
            if (pageLeft || pageMoved) {
                workingState = workingState.copy(waitingForPageChange = false, capturedQuad = null, steadySinceMs = null)
            } else {
                val hint = if (nowMs - workingState.lastCaptureMs < COOLDOWN_MS) GuidanceHint.CAPTURING else GuidanceHint.NONE
                return GuidanceDecision(
                    state = workingState.copy(hint = hint, quad = quad, prevQuad = quad, steadySinceMs = null),
                    shouldCapture = false,
                    steadyProgress = 0f,
                )
            }
        }

        if (nowMs - workingState.lastCaptureMs < COOLDOWN_MS) {
            val cooldownHint = if (quad != null) GuidanceHint.HOLD_STILL else GuidanceHint.SEARCHING
            return GuidanceDecision(
                state = workingState.copy(hint = cooldownHint, quad = quad, prevQuad = quad),
                shouldCapture = false,
                steadyProgress = 0f,
            )
        }

        if (quad == null) {
            val lost = workingState.lostFrames + 1
            val next = if (lost >= LOST_FRAMES) {
                workingState.copy(
                    hint = GuidanceHint.SEARCHING,
                    quad = null,
                    steadySinceMs = null,
                    lostFrames = lost,
                    prevQuad = null,
                )
            } else {
                workingState.copy(lostFrames = lost, prevQuad = null)
            }
            return GuidanceDecision(state = next, shouldCapture = false, steadyProgress = 0f)
        }

        val frameArea = (frameW * frameH).coerceAtLeast(1).toFloat()
        val areaFrac = quad.area() / frameArea
        if (areaFrac < TOO_FAR) {
            return GuidanceDecision(
                state = workingState.copy(
                    hint = GuidanceHint.MOVE_CLOSER,
                    quad = quad,
                    steadySinceMs = null,
                    lostFrames = 0,
                    prevQuad = quad,
                ),
                shouldCapture = false,
                steadyProgress = 0f,
            )
        }
        if (areaFrac > TOO_CLOSE) {
            return GuidanceDecision(
                state = workingState.copy(
                    hint = GuidanceHint.MOVE_FARTHER,
                    quad = quad,
                    steadySinceMs = null,
                    lostFrames = 0,
                    prevQuad = quad,
                ),
                shouldCapture = false,
                steadyProgress = 0f,
            )
        }

        val moved = maxCornerMove(quad, workingState.prevQuad, diag)
        if (moved > MOVE_TOL) {
            return GuidanceDecision(
                state = workingState.copy(
                    hint = GuidanceHint.HOLD_STILL,
                    quad = quad,
                    steadySinceMs = nowMs,
                    lostFrames = 0,
                    prevQuad = quad,
                ),
                shouldCapture = false,
                steadyProgress = 0f,
            )
        }

        val steadyStart = workingState.steadySinceMs ?: nowMs
        val elapsed = (nowMs - steadyStart).coerceAtLeast(0L)
        val isSharp = quality == null || quality.sharpness >= BLUR_SHARPNESS_THRESHOLD
        val confident = confidence >= EdgeResult.AUTO_SHUTTER_CONFIDENCE_THRESHOLD
        val canAuto = autoShutterEnabled && isSharp && confident
        val progress = if (canAuto) {
            (elapsed.toFloat() / STEADY_MS.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

        if (canAuto && elapsed >= STEADY_MS) {
            return GuidanceDecision(
                state = workingState.copy(
                    hint = GuidanceHint.CAPTURING,
                    quad = quad,
                    steadySinceMs = null,
                    lastCaptureMs = nowMs,
                    lostFrames = 0,
                    prevQuad = quad,
                    waitingForPageChange = true,
                    capturedQuad = quad,
                ),
                shouldCapture = true,
                steadyProgress = 1f,
            )
        }

        return GuidanceDecision(
            state = workingState.copy(
                hint = if (isSharp) GuidanceHint.HOLD_STILL else GuidanceHint.BLURRY,
                quad = quad,
                steadySinceMs = if (isSharp && confident) steadyStart else null,
                lostFrames = 0,
                prevQuad = quad,
            ),
            shouldCapture = false,
            steadyProgress = progress,
        )
    }

    private fun maxCornerMove(a: Quad, b: Quad?, diag: Float): Float {
        if (b == null) return Float.MAX_VALUE
        val pa = a.points()
        val pb = b.points()
        var maxDist = 0f
        for (i in pa.indices) {
            val d = hypot((pa[i].x - pb[i].x).toDouble(), (pa[i].y - pb[i].y).toDouble()).toFloat()
            maxDist = max(maxDist, d)
        }
        return maxDist / diag
    }
}
