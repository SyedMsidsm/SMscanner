package io.github.syedmsidsm.smscanner.domain.pdf

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import io.github.syedmsidsm.smscanner.domain.scan.ImageOrientation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

/**
 * Stacks scanned pages vertically into one tall JPEG capped to a safe height/width (SPEC Block 6 step 5).
 */
object LongImageBuilder {
    private const val TARGET_WIDTH = 1080
    private const val MAX_TOTAL_HEIGHT = 14_000
    private const val PAGE_GAP_PX = 12

    suspend fun buildLongImage(pageFiles: List<File>, destFile: File): Boolean = withContext(Dispatchers.IO) {
        val existing = pageFiles.filter { it.exists() }
        if (existing.isEmpty()) return@withContext false
        destFile.parentFile?.mkdirs()

        val decoded = ArrayList<Bitmap>(existing.size)
        try {
            for (f in existing) {
                val bmp = ImageOrientation.decodeThumbnail(f, maxSidePx = TARGET_WIDTH) ?: continue
                decoded.add(bmp)
            }
            if (decoded.isEmpty()) return@withContext false

            val rawHeights = decoded.map { bmp ->
                ((bmp.height.toFloat() / bmp.width.coerceAtLeast(1).toFloat()) * TARGET_WIDTH).roundToInt().coerceAtLeast(1)
            }
            val gapsTotal = PAGE_GAP_PX * (decoded.size - 1)
            val rawTotalH = rawHeights.sum() + gapsTotal
            val scale = if (rawTotalH > MAX_TOTAL_HEIGHT) {
                MAX_TOTAL_HEIGHT.toFloat() / rawTotalH.toFloat()
            } else {
                1f
            }
            val finalW = (TARGET_WIDTH * scale).roundToInt().coerceAtLeast(1)
            val scaledHeights = rawHeights.map { (it * scale).roundToInt().coerceAtLeast(1) }
            val scaledGap = (PAGE_GAP_PX * scale).roundToInt()
            val finalH = (scaledHeights.sum() + scaledGap * (decoded.size - 1)).coerceAtLeast(1)

            val outBmp = Bitmap.createBitmap(finalW, finalH, Bitmap.Config.ARGB_8888)
            try {
                val canvas = Canvas(outBmp)
                canvas.drawColor(Color.WHITE)
                var y = 0
                for (i in decoded.indices) {
                    val bmp = decoded[i]
                    val targetH = scaledHeights[i]
                    val scaled = Bitmap.createScaledBitmap(bmp, finalW, targetH, true)
                    try {
                        canvas.drawBitmap(scaled, 0f, y.toFloat(), null)
                    } finally {
                        if (scaled !== bmp) scaled.recycle()
                    }
                    y += targetH + scaledGap
                }

                val tmp = File(destFile.parentFile, "${destFile.name}.tmp")
                tmp.outputStream().use { out ->
                    outBmp.compress(Bitmap.CompressFormat.JPEG, 88, out)
                }
                if (!tmp.renameTo(destFile)) {
                    tmp.copyTo(destFile, overwrite = true)
                    tmp.delete()
                }
                true
            } finally {
                outBmp.recycle()
            }
        } finally {
            decoded.forEach { it.recycle() }
        }
    }
}
