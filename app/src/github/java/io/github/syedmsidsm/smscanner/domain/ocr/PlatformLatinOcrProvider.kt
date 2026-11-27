package io.github.syedmsidsm.smscanner.domain.ocr

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import io.github.syedmsidsm.smscanner.data.settings.OcrLanguage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class PlatformLatinOcrProvider : LatinOcrProvider {
    override fun createOrNull(): OcrEngine = MlKitLatinOcrEngine()
}

/**
 * Google ML Kit Text Recognition (Latin / English only, GitHub flavor only — SPEC 5.4, Block 1 step 2).
 */
class MlKitLatinOcrEngine : OcrEngine {
    override val id: String = "mlkit_latin"
    override val displayName: String = "ML Kit Latin (English)"
    override val supportedLanguages: Set<OcrLanguage> = setOf(OcrLanguage.ENGLISH)

    override fun isReady(languages: Set<OcrLanguage>): Boolean =
        languages.all { it in supportedLanguages }

    override suspend fun recognize(bitmap: Bitmap, languages: Set<OcrLanguage>): OcrResult =
        withContext(Dispatchers.Default) {
            val startNs = System.nanoTime()
            val runtime = Runtime.getRuntime()
            val memBefore = (runtime.totalMemory() - runtime.freeMemory()) / (1024.0 * 1024.0)

            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            try {
                val image = InputImage.fromBitmap(bitmap, 0)
                val visionText = suspendCancellableCoroutine { cont ->
                    recognizer.process(image)
                        .addOnSuccessListener { if (cont.isActive) cont.resume(it) }
                        .addOnFailureListener { if (cont.isActive) cont.resumeWithException(it) }
                }
                val words = buildList {
                    for (block in visionText.textBlocks) {
                        for (line in block.lines) {
                            for (el in line.elements) {
                                val box = el.boundingBox ?: continue
                                add(
                                    OcrWord(
                                        text = el.text,
                                        left = box.left,
                                        top = box.top,
                                        right = box.right,
                                        bottom = box.bottom,
                                        confidence = el.confidence ?: 1f,
                                    ),
                                )
                            }
                        }
                    }
                }
                val memAfter = (runtime.totalMemory() - runtime.freeMemory()) / (1024.0 * 1024.0)
                OcrResult(
                    text = visionText.text,
                    words = words,
                    durationMs = (System.nanoTime() - startNs) / 1_000_000L,
                    peakMemoryMb = maxOf(memBefore, memAfter),
                )
            } catch (e: CancellationException) {
                throw e
            } finally {
                recognizer.close()
            }
        }
}
