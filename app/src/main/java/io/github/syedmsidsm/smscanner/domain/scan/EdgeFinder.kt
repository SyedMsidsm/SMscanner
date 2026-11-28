package io.github.syedmsidsm.smscanner.domain.scan

import android.graphics.Bitmap

data class EdgeResult(
    val quad: Quad?,
    val confidence: Float, // 0..1
    val elapsedMs: Long,
    val frameWidth: Int = 0,
    val frameHeight: Int = 0,
) {
    val isUnsure: Boolean get() = quad == null || confidence < UNSURE_CONFIDENCE_THRESHOLD

    companion object {
        /** Below this confidence the crop screen opens in "Only when unsure" mode (SPEC Block 3 step 7, D9). */
        const val UNSURE_CONFIDENCE_THRESHOLD = 0.55f
        /** Minimum confidence required before auto-shutter can fire (SPEC Block 3 step 6). */
        const val AUTO_SHUTTER_CONFIDENCE_THRESHOLD = 0.45f
    }
}

interface EdgeFinder {
    val name: String
    fun findEdges(bitmap: Bitmap, workLongSide: Int = 1000): EdgeResult
}
