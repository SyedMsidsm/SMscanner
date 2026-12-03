package io.github.syedmsidsm.smscanner.domain.optimize

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

/**
 * 24.2 Repair PDF engine (SPEC Block 24.2, 08 Boards 29–30).
 * Opens damaged PDFs with lenient parsing, rebuilds a clean structure into a new copy without
 * touching the damaged file, and reports exactly how many pages were recovered and which failed.
 */
object PdfRepairEngine {

    data class RepairResult(
        val totalPages: Int,
        val recoveredPages: Int,
        val unrecoverablePages: List<Int>, // 1-based page numbers that could not be recovered
        val outputSizeBytes: Long,
        val method: String,
    ) {
        val succeeded: Boolean get() = recoveredPages > 0 && outputSizeBytes > 0L
    }

    /** Formats unrecoverable page numbers in plain English (e.g. "Page 7" or "Pages 3, 7 and 9"). */
    fun formatUnrecoverablePages(pages: List<Int>): String {
        val sorted = pages.distinct().sorted()
        return when (sorted.size) {
            0 -> ""
            1 -> "Page ${sorted[0]} was too damaged to read."
            2 -> "Pages ${sorted[0]} and ${sorted[1]} were too damaged to read."
            else -> "Pages ${sorted.dropLast(1).joinToString(", ")} and ${sorted.last()} were too damaged to read."
        }
    }

    /**
     * Attempts lenient PDF repair into [outputPdf] without modifying [damagedPdf]:
     * 1. Lenient PdfBox structure rebuild (fixes broken xref, missing %%EOF, truncated trailer, bad page refs)
     * 2. Android PdfRenderer (PDFium) page-by-page raster rescue
     * 3. Embedded JPEG stream salvage for severely truncated scan PDFs
     */
    suspend fun repairPdf(
        context: Context?,
        damagedPdf: File,
        outputPdf: File,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ): RepairResult = withContext(Dispatchers.IO) {
        if (context != null) PDFBoxResourceLoader.init(context.applicationContext)
        outputPdf.parentFile?.mkdirs()
        if (!damagedPdf.exists() || damagedPdf.length() == 0L) {
            return@withContext RepairResult(0, 0, emptyList(), 0L, "empty")
        }

        // Stage 1: Lenient PdfBox rebuild (handles missing %%EOF, bad xref offsets, bad trailers, partial page trees)
        val stage1 = tryLenientPdfBoxRepair(damagedPdf, outputPdf, onProgress)
        if (stage1 != null && stage1.succeeded) {
            return@withContext stage1
        }

        // Stage 2: Android PdfRenderer (PDFium) page-by-page rescue
        if (context != null) {
            val stage2 = tryPdfRendererRescue(damagedPdf, outputPdf, onProgress)
            if (stage2 != null && stage2.succeeded) {
                return@withContext stage2
            }
        }

        // Stage 3: Raw embedded JPEG salvage (for severely truncated scan PDFs whose image payloads survived)
        val stage3 = tryRawJpegSalvage(damagedPdf, outputPdf, onProgress)
        if (stage3 != null && stage3.succeeded) {
            return@withContext stage3
        }

        RepairResult(0, 0, emptyList(), 0L, "unrecoverable")
    }

    private suspend fun tryLenientPdfBoxRepair(
        damagedPdf: File,
        outputPdf: File,
        onProgress: (done: Int, total: Int) -> Unit,
    ): RepairResult? {
        val loaded = runCatching {
            PDDocument.load(damagedPdf, MemoryUsageSetting.setupTempFileOnly())
        }.getOrNull() ?: return null

        return loaded.use { src ->
            val total = src.numberOfPages
            if (total <= 0) return@use null
            val failed = ArrayList<Int>()
            var recovered = 0

            PDDocument().use { rebuilt ->
                for (i in 0 until total) {
                    kotlinx.coroutines.currentCoroutineContext().ensureActive()
                    val ok = runCatching {
                        val page = src.getPage(i)
                        // Verify page dictionary and content stream readability before importing
                        val box = page.mediaBox ?: PDRectangle.A4
                        if (box.width <= 1f || box.height <= 1f) {
                            page.mediaBox = PDRectangle.A4
                        }
                        // Touch content streams to surface corrupt Flate/stream errors per page
                        val streamIt = page.contentStreams
                        while (streamIt.hasNext()) {
                            val cs = streamIt.next()
                            cs.createInputStream().use { ins ->
                                val buf = ByteArray(1024)
                                while (ins.read(buf) >= 0) {
                                    // drain to verify decompression
                                }
                            }
                        }
                        rebuilt.importPage(page)
                        true
                    }.getOrDefault(false)
                    if (ok) {
                        recovered++
                    } else {
                        failed.add(i + 1)
                    }
                    onProgress(i + 1, total)
                }
                if (recovered > 0) {
                    rebuilt.save(outputPdf)
                }
            }

            if (recovered > 0 && outputPdf.exists() && outputPdf.length() > 0L) {
                RepairResult(
                    totalPages = total,
                    recoveredPages = recovered,
                    unrecoverablePages = failed,
                    outputSizeBytes = outputPdf.length(),
                    method = "pdfbox-lenient",
                )
            } else {
                null
            }
        }
    }

    private suspend fun tryPdfRendererRescue(
        damagedPdf: File,
        outputPdf: File,
        onProgress: (done: Int, total: Int) -> Unit,
    ): RepairResult? {
        val pfd = runCatching { ParcelFileDescriptor.open(damagedPdf, ParcelFileDescriptor.MODE_READ_ONLY) }.getOrNull()
            ?: return null
        return pfd.use { fd ->
            val renderer = runCatching { PdfRenderer(fd) }.getOrNull() ?: return@use null
            renderer.use { r ->
                val total = r.pageCount
                if (total <= 0) return@use null
                val failed = ArrayList<Int>()
                var recovered = 0
                PDDocument().use { rebuilt ->
                    for (i in 0 until total) {
                        kotlinx.coroutines.currentCoroutineContext().ensureActive()
                        val ok = runCatching {
                            r.openPage(i).use { p ->
                                val wPt = p.width.coerceAtLeast(72).toFloat()
                                val hPt = p.height.coerceAtLeast(72).toFloat()
                                val scale = (1654f / maxOf(wPt, hPt)).coerceIn(1f, 3f)
                                val bw = (wPt * scale).roundToInt().coerceIn(72, 2400)
                                val bh = (hPt * scale).roundToInt().coerceIn(72, 3200)
                                val bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
                                try {
                                    Canvas(bmp).drawColor(Color.WHITE)
                                    p.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                                    val pdPage = PDPage(PDRectangle(wPt, hPt))
                                    rebuilt.addPage(pdPage)
                                    val img = JPEGFactory.createFromImage(rebuilt, bmp, 0.85f)
                                    PDPageContentStream(rebuilt, pdPage).use { cs ->
                                        cs.drawImage(img, 0f, 0f, wPt, hPt)
                                    }
                                } finally {
                                    bmp.recycle()
                                }
                            }
                            true
                        }.getOrDefault(false)
                        if (ok) recovered++ else failed.add(i + 1)
                        onProgress(i + 1, total)
                    }
                    if (recovered > 0) rebuilt.save(outputPdf)
                }
                if (recovered > 0 && outputPdf.exists() && outputPdf.length() > 0L) {
                    RepairResult(total, recovered, failed, outputPdf.length(), "pdfium-render")
                } else {
                    null
                }
            }
        }
    }

    private suspend fun tryRawJpegSalvage(
        damagedPdf: File,
        outputPdf: File,
        onProgress: (done: Int, total: Int) -> Unit,
    ): RepairResult? {
        // Limit raw scan to 40 MB to stay safe on memory
        if (damagedPdf.length() > 40L * 1024L * 1024L) return null
        val bytes = runCatching { damagedPdf.readBytes() }.getOrNull() ?: return null
        val jpegs = extractEmbeddedJpegs(bytes)
        if (jpegs.isEmpty()) return null

        var recovered = 0
        PDDocument().use { rebuilt ->
            for ((idx, chunk) in jpegs.withIndex()) {
                kotlinx.coroutines.currentCoroutineContext().ensureActive()
                val bmp = runCatching { BitmapFactory.decodeByteArray(chunk, 0, chunk.size) }.getOrNull()
                if (bmp != null) {
                    try {
                        val rect = if (bmp.width > bmp.height) {
                            PDRectangle(PDRectangle.A4.height, PDRectangle.A4.width)
                        } else {
                            PDRectangle.A4
                        }
                        val page = PDPage(rect)
                        rebuilt.addPage(page)
                        val img = JPEGFactory.createFromImage(rebuilt, bmp, 0.85f)
                        val scale = minOf(rect.width / bmp.width.toFloat(), rect.height / bmp.height.toFloat())
                        val dw = bmp.width * scale
                        val dh = bmp.height * scale
                        PDPageContentStream(rebuilt, page).use { cs ->
                            cs.drawImage(img, (rect.width - dw) / 2f, (rect.height - dh) / 2f, dw, dh)
                        }
                        recovered++
                    } finally {
                        bmp.recycle()
                    }
                }
                onProgress(idx + 1, jpegs.size)
            }
            if (recovered > 0) rebuilt.save(outputPdf)
        }
        return if (recovered > 0 && outputPdf.exists() && outputPdf.length() > 0L) {
            RepairResult(jpegs.size, recovered, emptyList(), outputPdf.length(), "jpeg-salvage")
        } else {
            null
        }
    }

    internal fun extractEmbeddedJpegs(data: ByteArray): List<ByteArray> {
        val out = ArrayList<ByteArray>()
        var i = 0
        val n = data.size
        while (i + 3 < n) {
            if (data[i] == 0xFF.toByte() && data[i + 1] == 0xD8.toByte() && data[i + 2] == 0xFF.toByte()) {
                var j = i + 3
                var end = -1
                while (j + 1 < n) {
                    if (data[j] == 0xFF.toByte() && data[j + 1] == 0xD9.toByte()) {
                        end = j + 2
                        break
                    }
                    j++
                }
                if (end > i + 4096) {
                    out.add(data.copyOfRange(i, end))
                    i = end
                    continue
                }
            }
            i++
        }
        return out
    }
}
