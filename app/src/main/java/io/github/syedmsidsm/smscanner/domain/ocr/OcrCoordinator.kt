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
        if (activeLangs == setOf(OcrLanguage.ENGLISH)) {
            val mlKit = latinProvider.createOrNull()
            if (mlKit != null && mlKit.isReady(activeLangs)) {
                return mlKit.recognize(bitmap, activeLangs)
            }
        }
        val tessRoot = modelStore.ensureModelsExtracted()
        val tess = TesseractOcrEngine(
            id = "tesseract-fast",
            displayName = "Tesseract 5 Fast",
            dataRoot = tessRoot,
        )
        return tess.recognize(bitmap, activeLangs)
    }
}
