package io.github.syedmsidsm.smscanner.domain.optimize

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.cos.COSBase
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDResources
import com.tom_roush.pdfbox.pdmodel.graphics.form.PDFormXObject
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.util.IdentityHashMap
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * 24.1 Compress PDF engine (SPEC Block 24.1, 08 Board 28).
 * Re-encodes embedded page images in place (leaving vector text sharp) using either a direct
 * quality/resolution preset ("Smallest", "Balanced") or an iterative size-target loop
 * ("Under 5 MB", "Under 2 MB") that lowers quality then resolution until the target is met.
 */
object PdfCompressEngine {

    enum class Preset(val targetBytes: Long?) {
        SMALLEST(null),
        BALANCED(null),
        UNDER_5_MB(5_000_000L),
        UNDER_2_MB(2_000_000L),
    }

    data class SizeEstimate(
        val originalBytes: Long,
        val imageBytes: Long,
        val pageCount: Int,
        val estimatedByPreset: Map<Preset, Long>,
    )

    data class CompressResult(
        val originalBytes: Long,
        val compressedBytes: Long,
        val targetBytes: Long?,
        val reachedTarget: Boolean,
        val imagesReencoded: Int,
        val pageCount: Int,
    )

    private data class PassSpec(val maxSidePx: Int, val jpegQuality: Float)

    private val SMALLEST_PASS = PassSpec(maxSidePx = 1100, jpegQuality = 0.45f)
    private val BALANCED_PASS = PassSpec(maxSidePx = 1654, jpegQuality = 0.72f)
    private val TARGET_LADDER = listOf(
        PassSpec(maxSidePx = 1654, jpegQuality = 0.72f),
        PassSpec(maxSidePx = 1654, jpegQuality = 0.55f),
        PassSpec(maxSidePx = 1240, jpegQuality = 0.48f),
        PassSpec(maxSidePx = 960, jpegQuality = 0.38f),
        PassSpec(maxSidePx = 720, jpegQuality = 0.30f),
        PassSpec(maxSidePx = 560, jpegQuality = 0.24f),
    )

    fun formatBytes(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        return when {
            safe >= 1_000_000L -> String.format(Locale.US, "%.1f MB", safe / 1_000_000.0)
            safe >= 1_000L -> String.format(Locale.US, "%d KB", (safe / 1_000L).coerceAtLeast(1L))
            else -> "$safe B"
        }
    }

    /** Pure estimator so UI & tests can compute realistic preset estimates from PDF byte composition. */
    fun computeEstimates(originalBytes: Long, imageBytes: Long, pageCount: Int): SizeEstimate {
        val orig = originalBytes.coerceAtLeast(1L)
        val img = imageBytes.coerceIn(0L, orig)
        val textOverhead = (orig - img).coerceAtLeast((orig * 0.04).toLong())
        val smallest = (textOverhead + (img * 0.16).toLong()).coerceIn(4_096L, orig)
        val balanced = (textOverhead + (img * 0.42).toLong()).coerceIn(smallest, orig)
        val under5 = minOf(orig, maxOf(smallest, 4_850_000L))
        val under2 = minOf(orig, maxOf(smallest, 1_900_000L))
        return SizeEstimate(
            originalBytes = orig,
            imageBytes = img,
            pageCount = pageCount.coerceAtLeast(1),
            estimatedByPreset = mapOf(
                Preset.SMALLEST to smallest,
                Preset.BALANCED to balanced,
                Preset.UNDER_5_MB to under5,
                Preset.UNDER_2_MB to under2,
            ),
        )
    }

    /** Inspects embedded image streams in [pdfFile] to produce honest preset size estimates. */
    suspend fun estimatePdf(
        context: Context?,
        pdfFile: File,
    ): SizeEstimate = withContext(Dispatchers.IO) {
        if (context != null) PDFBoxResourceLoader.init(context.applicationContext)
        val origBytes = pdfFile.length().coerceAtLeast(1L)
        var imageBytes = 0L
        var pageCount = 1
        runCatching {
            PDDocument.load(pdfFile).use { doc ->
                pageCount = doc.numberOfPages.coerceAtLeast(1)
                val seen = IdentityHashMap<COSBase, Boolean>()
                for (i in 0 until doc.numberOfPages) {
                    coroutineContext.ensureActive()
                    imageBytes += sumImageBytes(doc.getPage(i).resources, seen, depth = 0)
                }
            }
        }
        // If no XObject images were measured (e.g. pure vector or unusual stream), assume modest 20% compressible share
        val effectiveImg = if (imageBytes > 0L) imageBytes else (origBytes * 0.20).toLong()
        computeEstimates(origBytes, effectiveImg, pageCount)
    }

    private fun sumImageBytes(resources: PDResources?, seen: IdentityHashMap<COSBase, Boolean>, depth: Int): Long {
        if (resources == null || depth > 4) return 0L
        var total = 0L
        for (name in resources.xObjectNames) {
            val xo = runCatching { resources.getXObject(name) }.getOrNull() ?: continue
            val cos = xo.cosObject ?: continue
            if (seen.put(cos, true) != null) continue
            when (xo) {
                is PDImageXObject -> total += xo.cosObject.length.coerceAtLeast(0L)
                is PDFormXObject -> total += sumImageBytes(xo.resources, seen, depth + 1)
            }
        }
        return total
    }

    /**
     * Compresses [inputPdf] to [outputPdf] according to [preset].
     * Never modifies [inputPdf]. Vector text stays crisp; only embedded raster images are re-encoded.
     */
    suspend fun compressPdf(
        context: Context?,
        inputPdf: File,
        outputPdf: File,
        preset: Preset,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ): CompressResult = withContext(Dispatchers.IO) {
        if (context != null) PDFBoxResourceLoader.init(context.applicationContext)
        outputPdf.parentFile?.mkdirs()
        val origBytes = inputPdf.length()
        val targetBytes = preset.targetBytes

        // If the input already meets a target preset, copy cleanly without degrading pictures unnecessarily
        if (targetBytes != null && origBytes <= targetBytes) {
            inputPdf.copyTo(outputPdf, overwrite = true)
            val pages = runCatching { PDDocument.load(inputPdf).use { it.numberOfPages } }.getOrDefault(1)
            onProgress(pages, pages)
            return@withContext CompressResult(
                originalBytes = origBytes,
                compressedBytes = outputPdf.length(),
                targetBytes = targetBytes,
                reachedTarget = true,
                imagesReencoded = 0,
                pageCount = pages,
            )
        }

        val passes = when (preset) {
            Preset.SMALLEST -> listOf(SMALLEST_PASS)
            Preset.BALANCED -> listOf(BALANCED_PASS)
            Preset.UNDER_5_MB, Preset.UNDER_2_MB -> TARGET_LADDER
        }

        var bestFile: File? = null
        var bestBytes = Long.MAX_VALUE
        var bestImages = 0
        var pageCount = 1

        try {
            for ((passIdx, pass) in passes.withIndex()) {
                coroutineContext.ensureActive()
                val attemptFile = File(outputPdf.parentFile, "${outputPdf.name}.pass$passIdx.tmp")
                val (reencoded, pages) = runSinglePass(inputPdf, attemptFile, pass) { done, total ->
                    onProgress(done, total)
                }
                pageCount = pages
                val size = attemptFile.length()
                if (size in 1L until bestBytes) {
                    bestFile?.delete()
                    bestFile = attemptFile
                    bestBytes = size
                    bestImages = reencoded
                } else {
                    attemptFile.delete()
                }
                if (targetBytes != null && bestBytes <= targetBytes) {
                    break
                }
            }

            if (bestFile != null && bestBytes < origBytes) {
                bestFile.copyTo(outputPdf, overwrite = true)
                bestFile.delete()
            } else {
                bestFile?.delete()
                inputPdf.copyTo(outputPdf, overwrite = true)
                bestBytes = outputPdf.length()
            }
        } finally {
            bestFile?.takeIf { it.exists() }?.delete()
        }

        val finalSize = outputPdf.length()
        val reached = targetBytes == null || finalSize <= targetBytes
        CompressResult(
            originalBytes = origBytes,
            compressedBytes = finalSize,
            targetBytes = targetBytes,
            reachedTarget = reached,
            imagesReencoded = bestImages,
            pageCount = pageCount,
        )
    }

    private suspend fun runSinglePass(
        inputPdf: File,
        destFile: File,
        spec: PassSpec,
        onPageProgress: (done: Int, total: Int) -> Unit,
    ): Pair<Int, Int> {
        var reencodedCount = 0
        var totalPages = 1
        PDDocument.load(inputPdf).use { doc ->
            totalPages = doc.numberOfPages.coerceAtLeast(1)
            val cache = IdentityHashMap<COSBase, PDImageXObject>()
            for (idx in 0 until doc.numberOfPages) {
                kotlinx.coroutines.currentCoroutineContext().ensureActive()
                reencodedCount += compressResources(doc, doc.getPage(idx).resources, spec, cache, depth = 0)
                onPageProgress(idx + 1, totalPages)
            }
            doc.save(destFile)
        }
        return reencodedCount to totalPages
    }

    private fun compressResources(
        doc: PDDocument,
        resources: PDResources?,
        spec: PassSpec,
        cache: IdentityHashMap<COSBase, PDImageXObject>,
        depth: Int,
    ): Int {
        if (resources == null || depth > 4) return 0
        var count = 0
        val names: List<COSName> = resources.xObjectNames.toList()
        for (name in names) {
            val xo = runCatching { resources.getXObject(name) }.getOrNull() ?: continue
            when (xo) {
                is PDFormXObject -> {
                    count += compressResources(doc, xo.resources, spec, cache, depth + 1)
                }
                is PDImageXObject -> {
                    if (xo.isStencil || xo.width <= 64 || xo.height <= 64) continue
                    val cos = xo.cosObject ?: continue
                    val cached = cache[cos]
                    if (cached != null) {
                        resources.put(name, cached)
                        continue
                    }
                    val origLen = cos.length
                    val replacement = reencodeImage(doc, xo, spec, origLen)
                    if (replacement != null) {
                        cache[cos] = replacement
                        resources.put(name, replacement)
                        count++
                    }
                }
            }
        }
        return count
    }

    private fun reencodeImage(
        doc: PDDocument,
        img: PDImageXObject,
        spec: PassSpec,
        origStreamLen: Long,
    ): PDImageXObject? {
        val rawBmp: Bitmap = runCatching { img.image }.getOrNull() ?: return null
        var working: Bitmap = rawBmp
        try {
            val maxDim = max(rawBmp.width, rawBmp.height)
            if (maxDim > spec.maxSidePx) {
                val scale = spec.maxSidePx.toFloat() / maxDim.toFloat()
                val nw = (rawBmp.width * scale).roundToInt().coerceAtLeast(32)
                val nh = (rawBmp.height * scale).roundToInt().coerceAtLeast(32)
                working = Bitmap.createScaledBitmap(rawBmp, nw, nh, true)
            }
            // Flatten alpha onto white so JPEG never renders transparent regions black
            val opaque = if (working.hasAlpha()) {
                val flat = Bitmap.createBitmap(working.width, working.height, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(flat)
                canvas.drawColor(Color.WHITE)
                canvas.drawBitmap(working, 0f, 0f, null)
                if (working !== rawBmp) working.recycle()
                working = flat
                flat
            } else {
                working
            }
            val newImg = runCatching { JPEGFactory.createFromImage(doc, opaque, spec.jpegQuality) }.getOrNull()
                ?: return null
            // Keep replacement only when it actually saves bytes (or when stream size was unknown)
            if (origStreamLen > 0L && newImg.cosObject.length >= origStreamLen) {
                return null
            }
            return newImg
        } finally {
            if (working !== rawBmp && !working.isRecycled) working.recycle()
            if (!rawBmp.isRecycled) rawBmp.recycle()
        }
    }
}
