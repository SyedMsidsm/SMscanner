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
        val mlRes = if (mlKit != null && mlKit.isReady(setOf(OcrLanguage.ENGLISH))) {
            runCatching { mlKit.recognize(bitmap, setOf(OcrLanguage.ENGLISH)) }.getOrNull()
        } else {
            null
        }
        if (activeLangs == setOf(OcrLanguage.ENGLISH) && mlRes != null) {
            return mlRes
        }

        val tessRoot = modelStore.ensureModelsExtracted()
        val tess = TesseractOcrEngine(
            id = "tesseract-fast",
            displayName = "Tesseract 5 Fast",
            dataRoot = tessRoot,
        )
        val tessRes = tess.recognize(bitmap, activeLangs)

        // When English is enabled alongside Urdu/Arabic/Kannada, Tesseract multi-lang can hallucinate
        // low-confidence Urdu/Arabic glyphs on pure English pages. Always cross-check against ML Kit Latin.
        if (mlRes != null && shouldPreferMlKitEnglish(mlRes, tessRes)) {
            return mlRes
        }
        return tessRes
    }

    companion object {
        internal fun shouldPreferMlKitEnglish(mlRes: OcrResult, tessRes: OcrResult): Boolean {
            val mlLatinLetters = mlRes.text.count { it in 'A'..'Z' || it in 'a'..'z' }
            val mlRealWords = mlRes.words.count { w ->
                val letters = w.text.count { it in 'A'..'Z' || it in 'a'..'z' }
                letters >= 3 && w.confidence >= 0.65f
            }
            if (mlLatinLetters < 8 || mlRealWords < 2) return false

            val nonLatinChars = tessRes.text.count { ch ->
                ch in '\u0600'..'\u06FF' || ch in '\u0750'..'\u077F' || ch in '\u0C80'..'\u0CFF'
            }
            val nonLatinWords = tessRes.words.filter { w ->
                w.text.any { ch -> ch in '\u0600'..'\u06FF' || ch in '\u0750'..'\u077F' || ch in '\u0C80'..'\u0CFF' }
            }
            val nonLatinConf = if (nonLatinWords.isEmpty()) 0f else nonLatinWords.map { it.confidence }.average().toFloat()

            // Keep Tesseract only when it found substantial, high-confidence non-Latin text
            val genuineHeavyNonLatin = nonLatinChars >= 25 && nonLatinConf >= 0.75f && nonLatinChars > mlLatinLetters
            return !genuineHeavyNonLatin
        }
    }
}
