package io.github.syedmsidsm.smscanner.domain.ocr

import android.graphics.Bitmap
import io.github.syedmsidsm.smscanner.data.settings.OcrLanguage

data class OcrWord(
    val text: String,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
    val confidence: Float,
)

data class OcrResult(
    val text: String,
    val words: List<OcrWord>,
    val durationMs: Long,
    val peakMemoryMb: Double,
)

/**
 * Unified text-reading interface implemented by every candidate OCR engine (SPEC Block 1 step 2).
 */
interface OcrEngine {
    val id: String
    val displayName: String
    val supportedLanguages: Set<OcrLanguage>
    fun isReady(languages: Set<OcrLanguage>): Boolean
    suspend fun recognize(bitmap: Bitmap, languages: Set<OcrLanguage>): OcrResult
}

interface LatinOcrProvider {
    fun createOrNull(): OcrEngine?
}
