package io.github.syedmsidsm.smscanner.domain.scan

import kotlin.math.hypot

data class EdgeScore(
    val passed: Boolean,
    val avgCornerErrorPct: Double,
    val maxCornerErrorPct: Double,
)

/**
 * Pure-Kotlin corner accuracy scorer (SPEC Block 3 step 2).
 * Pass = every corner within 2.0% of the image diagonal, or "no page" correctly reported (both null).
 */
object EdgeMetrics {
    const val PASS_THRESHOLD_PCT = 2.0

    fun score(
        expected: Quad?,
        actual: Quad?,
        imageWidth: Int,
        imageHeight: Int,
        thresholdPct: Double = PASS_THRESHOLD_PCT,
    ): EdgeScore {
        if (expected == null && actual == null) {
            return EdgeScore(passed = true, avgCornerErrorPct = 0.0, maxCornerErrorPct = 0.0)
        }
        if (expected == null || actual == null) {
            return EdgeScore(passed = false, avgCornerErrorPct = 100.0, maxCornerErrorPct = 100.0)
        }
        val diag = hypot(imageWidth.toDouble(), imageHeight.toDouble()).coerceAtLeast(1.0)
        val expPts = expected.points()
        val actPts = actual.points()
        var sumPct = 0.0
        var maxPct = 0.0
        for (i in 0 until 4) {
            val dist = hypot(
                (actPts[i].x - expPts[i].x).toDouble(),
                (actPts[i].y - expPts[i].y).toDouble(),
            )
            val pct = (dist / diag) * 100.0
            sumPct += pct
            if (pct > maxPct) maxPct = pct
        }
        val avgPct = sumPct / 4.0
        return EdgeScore(
            passed = maxPct <= thresholdPct,
            avgCornerErrorPct = avgPct,
            maxCornerErrorPct = maxPct,
        )
    }
}
