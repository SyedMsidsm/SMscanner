package io.github.syedmsidsm.smscanner.domain.ocr

import android.content.Context
import android.graphics.Bitmap
import io.github.syedmsidsm.smscanner.data.settings.OcrLanguage

/**
 * Selects the winning D26 offline OCR engine (SPEC Block 1 decision D26):
 * - English-only on GitHub flavor -> ML Kit Latin (fast, highest English accuracy)
 * - F-Droid flavor, mixed pages, Arabic, Urdu, Kannada -> Tesseract 5 tessdata_fast
 */
class OcrCoordinator(context: Context) {
    private val appContext = context.applicationContext
    private val modelStore = OcrModelStore(appContext)
    private val latinProvider: LatinOcrProvider = PlatformLatinOcrProvider()

    suspend fun recognize(bitmap: Bitmap, languages: Set<OcrLanguage>): OcrResult {
        val activeLangs = languages.ifEmpty { setOf(OcrLanguage.ENGLISH) }
        val mlKit = if (OcrLanguage.ENGLISH in activeLangs) latinProvider.createOrNull() else null
        if (activeLangs == setOf(OcrLanguage.ENGLISH) && mlKit != null && mlKit.isReady(activeLangs)) {
            return mlKit.recognize(bitmap, activeLangs)
        }
        val tessRoot = modelStore.ensureModelsExtracted()
        val tess = TesseractOcrEngine(
            id = "tesseract-fast",
            displayName = "Tesseract 5 Fast",
            dataRoot = tessRoot,
        )
        val tessRes = tess.recognize(bitmap, activeLangs)

        // When English is enabled alongside Urdu/Arabic/Kannada, Tesseract multi-lang can hallucinate
        // non-Latin glyphs on pure English pages. Cross-check with ML Kit Latin when available.
        if (mlKit != null && mlKit.isReady(setOf(OcrLanguage.ENGLISH))) {
            val nonLatinCount = tessRes.text.count { ch ->
                ch in '\u0600'..'\u06FF' || ch in '\u0750'..'\u077F' || ch in '\u0C80'..'\u0CFF'
            }
            val tessLatinCount = tessRes.text.count { it in 'A'..'Z' || it in 'a'..'z' }
            if (tessLatinCount >= nonLatinCount) {
                val mlRes = runCatching { mlKit.recognize(bitmap, setOf(OcrLanguage.ENGLISH)) }.getOrNull()
                if (mlRes != null && mlRes.text.count { it in 'A'..'Z' || it in 'a'..'z' } >= tessLatinCount) {
                    return mlRes
                }
            }
        }
        return tessRes
    }
}
