package io.github.syedmsidsm.smscanner.domain.ocr

import android.graphics.BitmapFactory
import io.github.syedmsidsm.smscanner.data.settings.OcrLanguage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

data class BenchmarkRow(
    val engineId: String,
    val pageName: String,
    val languages: String,
    val cer: Double,
    val wer: Double,
    val seconds: Double,
    val peakMemoryMb: Double,
    val status: String,
)

/**
 * Runs every ready candidate OcrEngine against a folder of (image + .txt ground truth) pages
 * and exports a CSV report (SPEC Block 1 step 3).
 */
class BenchmarkRunner(private val engines: List<OcrEngine>) {

    suspend fun runFolder(
        inputDir: File,
        onProgress: (String) -> Unit,
    ): List<BenchmarkRow> = withContext(Dispatchers.Default) {
        val images = inputDir.listFiles { f ->
            f.isFile && f.extension.lowercase(Locale.ROOT) in setOf("png", "jpg", "jpeg")
        }?.sortedBy { it.name } ?: emptyList()

        val rows = mutableListOf<BenchmarkRow>()
        for (imgFile in images) {
            val gtFile = File(imgFile.parentFile, "${imgFile.nameWithoutExtension}.txt")
            if (!gtFile.exists()) continue
            val groundTruth = gtFile.readText(Charsets.UTF_8)
            val langs = inferLanguages(imgFile.nameWithoutExtension)
            val bitmap = BitmapFactory.decodeFile(imgFile.absolutePath) ?: continue
            try {
                for (engine in engines) {
                    if (!engine.isReady(langs)) continue
                    onProgress("${engine.displayName}: ${imgFile.name}")
                    try {
                        val res = engine.recognize(bitmap, langs)
                        val score = OcrMetrics.score(groundTruth, res.text)
                        rows += BenchmarkRow(
                            engineId = engine.id,
                            pageName = imgFile.nameWithoutExtension,
                            languages = langs.joinToString("+") { it.code },
                            cer = score.cer,
                            wer = score.wer,
                            seconds = res.durationMs / 1000.0,
                            peakMemoryMb = res.peakMemoryMb,
                            status = "OK",
                        )
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        rows += BenchmarkRow(
                            engineId = engine.id,
                            pageName = imgFile.nameWithoutExtension,
                            languages = langs.joinToString("+") { it.code },
                            cer = 1.0,
                            wer = 1.0,
                            seconds = 0.0,
                            peakMemoryMb = 0.0,
                            status = "ERR: ${e.javaClass.simpleName}",
                        )
                    }
                }
            } finally {
                bitmap.recycle()
            }
        }
        rows
    }

    companion object {
        fun inferLanguages(baseName: String): Set<OcrLanguage> {
            val lower = baseName.lowercase(Locale.ROOT)
            val langs = linkedSetOf<OcrLanguage>()
            when {
                lower.startsWith("ar_") -> langs += OcrLanguage.ARABIC
                lower.startsWith("ur_") -> langs += OcrLanguage.URDU
                lower.startsWith("kn_") -> langs += OcrLanguage.KANNADA
                else -> langs += OcrLanguage.ENGLISH
            }
            if (lower.contains("_mixed_en")) {
                langs += OcrLanguage.ENGLISH
            }
            return langs
        }

        fun toCsv(rows: List<BenchmarkRow>): String = buildString {
            appendLine("engine,page,languages,cer_pct,wer_pct,seconds,peak_mem_mb,status")
            for (r in rows) {
                appendLine(
                    String.format(
                        Locale.US,
                        "%s,%s,%s,%.2f,%.2f,%.2f,%.1f,%s",
                        r.engineId,
                        r.pageName,
                        r.languages,
                        r.cer * 100.0,
                        r.wer * 100.0,
                        r.seconds,
                        r.peakMemoryMb,
                        r.status.replace(",", ";"),
                    ),
                )
            }
        }
    }
}
