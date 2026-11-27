package io.github.syedmsidsm.smscanner.domain.ocr

import android.graphics.Bitmap
import com.googlecode.tesseract.android.TessBaseAPI
import io.github.syedmsidsm.smscanner.data.settings.OcrLanguage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Tesseract 5 OCR engine backed by Tesseract4Android (SPEC Block 1 step 2).
 * Supports both tessdata_fast and tessdata_best model sets stored under [dataRoot]/tessdata/.
 */
class TesseractOcrEngine(
    override val id: String,
    override val displayName: String,
    private val dataRoot: File,
) : OcrEngine {

    override val supportedLanguages: Set<OcrLanguage> = OcrLanguage.entries.toSet()

    private fun tessCode(lang: OcrLanguage): String = when (lang) {
        OcrLanguage.ENGLISH -> "eng"
        OcrLanguage.ARABIC -> "ara"
        OcrLanguage.URDU -> "urd"
        OcrLanguage.KANNADA -> "kan"
    }

    override fun isReady(languages: Set<OcrLanguage>): Boolean {
        val tessDir = File(dataRoot, "tessdata")
        return languages.isNotEmpty() && languages.all { lang ->
            File(tessDir, "${tessCode(lang)}.traineddata").let { it.exists() && it.length() > 0L }
        }
    }

    override suspend fun recognize(bitmap: Bitmap, languages: Set<OcrLanguage>): OcrResult =
        withContext(Dispatchers.Default) {
            require(languages.isNotEmpty()) { "At least one OCR language is required." }
            val startNs = System.nanoTime()
            val runtime = Runtime.getRuntime()
            val memBefore = (runtime.totalMemory() - runtime.freeMemory()) / (1024.0 * 1024.0)

            val langSpec = languages.joinToString("+") { tessCode(it) }
            val api = TessBaseAPI()
            try {
                check(api.init(dataRoot.absolutePath, langSpec)) {
                    "Tesseract init failed for $langSpec in ${dataRoot.absolutePath}"
                }
                api.pageSegMode = TessBaseAPI.PageSegMode.PSM_AUTO
                api.setImage(bitmap)
                val fullText = api.utF8Text ?: ""
                val words = mutableListOf<OcrWord>()
                val iterator = api.resultIterator
                if (iterator != null) {
                    iterator.begin()
                    do {
                        val word = iterator.getUTF8Text(TessBaseAPI.PageIteratorLevel.RIL_WORD)?.trim()
                        val box = iterator.getBoundingBox(TessBaseAPI.PageIteratorLevel.RIL_WORD)
                        val conf = iterator.confidence(TessBaseAPI.PageIteratorLevel.RIL_WORD) / 100f
                        if (!word.isNullOrEmpty() && box != null && box.size == 4) {
                            words += OcrWord(
                                text = word,
                                left = box[0],
                                top = box[1],
                                right = box[2],
                                bottom = box[3],
                                confidence = conf.coerceIn(0f, 1f),
                            )
                        }
                    } while (iterator.next(TessBaseAPI.PageIteratorLevel.RIL_WORD))
                    iterator.delete()
                }
                val memAfter = (runtime.totalMemory() - runtime.freeMemory()) / (1024.0 * 1024.0)
                OcrResult(
                    text = fullText,
                    words = words,
                    durationMs = (System.nanoTime() - startNs) / 1_000_000L,
                    peakMemoryMb = maxOf(memBefore, memAfter),
                )
            } catch (e: CancellationException) {
                throw e
            } finally {
                api.recycle()
            }
        }
}
