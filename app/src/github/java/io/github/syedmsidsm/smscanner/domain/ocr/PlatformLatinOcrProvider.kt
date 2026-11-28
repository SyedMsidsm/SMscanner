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
                val positionedBlocks = mutableListOf<ReadingOrderFormatter.PositionedBlock>()
                val words = buildList {
                    for (block in visionText.textBlocks) {
                        val bBox = block.boundingBox
                        val blockConfs = mutableListOf<Float>()
                        val sortedLines = block.lines.sortedBy { it.boundingBox?.top ?: 0 }
                        val lineTexts = mutableListOf<String>()
                        for (line in sortedLines) {
                            val lineWords = mutableListOf<String>()
                            for (el in line.elements) {
                                val box = el.boundingBox ?: continue
                                val conf = el.confidence ?: 1f
                                // Skip stray low-confidence 1-char artifacts (e.g. QR code edge "F")
                                if (el.text.length == 1 && !el.text[0].isDigit() && conf < 0.65f) continue
                                blockConfs += conf
                                lineWords += el.text
                                add(
                                    OcrWord(
                                        text = el.text,
                                        left = box.left,
                                        top = box.top,
                                        right = box.right,
                                        bottom = box.bottom,
                                        confidence = conf,
                                    ),
                                )
                            }
                            if (lineWords.isNotEmpty()) {
                                lineTexts += lineWords.joinToString(" ")
                            }
                        }
                        if (bBox != null && lineTexts.isNotEmpty()) {
                            val avgConf = if (blockConfs.isEmpty()) 1f else blockConfs.average().toFloat()
                            positionedBlocks += ReadingOrderFormatter.PositionedBlock(
                                text = lineTexts.joinToString("\n"),
                                left = bBox.left,
                                top = bBox.top,
                                right = bBox.right,
                                bottom = bBox.bottom,
                                avgConfidence = avgConf,
                            )
                        }
                    }
                }
                val orderedText = ReadingOrderFormatter.formatBlocksInReadingOrder(positionedBlocks)
                    .ifBlank { visionText.text }
                val memAfter = (runtime.totalMemory() - runtime.freeMemory()) / (1024.0 * 1024.0)
                OcrResult(
                    text = orderedText,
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
