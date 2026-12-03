package io.github.syedmsidsm.smscanner.domain.editor

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import io.github.syedmsidsm.smscanner.data.files.SafePaths
import java.io.File
import java.util.UUID
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * Manages saved transparent-PNG signatures under private `filesDir/signatures/` (SPEC Block 15.3).
 * Keeps up to 5 saved signatures for reuse; one-off signatures live under `signatures/once/`.
 */
object SignatureStore {

    const val MAX_SAVED_SIGNATURES = 5
    const val INK_BLACK: Long = 0xFF111111L
    const val INK_BLUE: Long = 0xFF1F3A93L

    fun savedDir(filesDir: File): File = SafePaths.child(filesDir, "signatures").apply { mkdirs() }

    fun onceDir(filesDir: File): File = SafePaths.child(filesDir, "signatures", "once").apply { mkdirs() }

    fun listSaved(filesDir: File): List<File> {
        val dir = savedDir(filesDir)
        return dir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".png", ignoreCase = true) }
            ?.sortedByDescending { it.lastModified() }
            ?.take(MAX_SAVED_SIGNATURES)
            ?: emptyList()
    }

    fun enforceCap(filesDir: File, maxCount: Int = MAX_SAVED_SIGNATURES) {
        val dir = savedDir(filesDir)
        val sorted = dir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".png", ignoreCase = true) }
            ?.sortedByDescending { it.lastModified() }
            ?: return
        if (sorted.size > maxCount) {
            sorted.drop(maxCount).forEach { it.delete() }
        }
    }

    /** Deletes a saved signature file strictly inside `filesDir/signatures/` (SPEC S1). */
    fun deleteSaved(filesDir: File, file: File): Boolean {
        val root = savedDir(filesDir).canonicalFile
        val target = runCatching { file.canonicalFile }.getOrNull() ?: return false
        val prefix = root.path.trimEnd(File.separatorChar) + File.separatorChar
        if (!target.path.startsWith(prefix) || !target.isFile) return false
        return target.delete()
    }

    data class StrokeBounds(val minX: Float, val minY: Float, val maxX: Float, val maxY: Float)

    fun computeBounds(strokes: List<List<Pair<Float, Float>>>): StrokeBounds? {
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        var any = false
        for (stroke in strokes) {
            for ((x, y) in stroke) {
                any = true
                minX = min(minX, x)
                minY = min(minY, y)
                maxX = max(maxX, x)
                maxY = max(maxY, y)
            }
        }
        return if (any) StrokeBounds(minX, minY, maxX, maxY) else null
    }

    /**
     * Renders finger strokes onto a tightly cropped transparent PNG and saves it atomically.
     */
    fun saveTransparentPng(
        filesDir: File,
        strokes: List<List<Pair<Float, Float>>>,
        inkArgb: Long,
        keepForNextTime: Boolean,
        strokeWidthPx: Float = 8f,
    ): File? {
        val bounds = computeBounds(strokes) ?: return null
        val pad = strokeWidthPx * 2.2f
        val left = floor((bounds.minX - pad).toDouble()).toFloat()
        val top = floor((bounds.minY - pad).toDouble()).toFloat()
        val rawW = ceil((bounds.maxX - bounds.minX + pad * 2f).toDouble()).toInt().coerceAtLeast(64)
        val rawH = ceil((bounds.maxY - bounds.minY + pad * 2f).toDouble()).toInt().coerceAtLeast(36)

        // Scale to crisp 600 px max width for clean PDF export
        val scale = (600f / rawW.toFloat()).coerceIn(0.5f, 2.5f)
        val outW = (rawW * scale).toInt().coerceAtLeast(64)
        val outH = (rawH * scale).toInt().coerceAtLeast(36)

        val bmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.TRANSPARENT)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkArgb.toInt()
            style = Paint.Style.STROKE
            strokeWidth = strokeWidthPx * scale
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkArgb.toInt()
            style = Paint.Style.FILL
        }

        for (stroke in strokes) {
            if (stroke.isEmpty()) continue
            if (stroke.size == 1) {
                val (x, y) = stroke[0]
                canvas.drawCircle((x - left) * scale, (y - top) * scale, strokeWidthPx * scale * 0.5f, dotPaint)
            } else {
                val path = Path().apply {
                    moveTo((stroke[0].first - left) * scale, (stroke[0].second - top) * scale)
                    for (i in 1 until stroke.size) {
                        val prev = stroke[i - 1]
                        val curr = stroke[i]
                        val midX = ((prev.first + curr.first) * 0.5f - left) * scale
                        val midY = ((prev.second + curr.second) * 0.5f - top) * scale
                        quadTo((prev.first - left) * scale, (prev.second - top) * scale, midX, midY)
                    }
                    val last = stroke.last()
                    lineTo((last.first - left) * scale, (last.second - top) * scale)
                }
                canvas.drawPath(path, paint)
            }
        }

        val targetDir = if (keepForNextTime) savedDir(filesDir) else onceDir(filesDir)
        val outFile = SafePaths.child(targetDir, "sig_${UUID.randomUUID()}.png")
        val tmpFile = SafePaths.child(targetDir, "${outFile.name}.tmp")
        return try {
            tmpFile.outputStream().use { out ->
                bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            if (!tmpFile.renameTo(outFile)) {
                tmpFile.copyTo(outFile, overwrite = true)
                tmpFile.delete()
            }
            if (keepForNextTime) enforceCap(filesDir)
            outFile
        } finally {
            bmp.recycle()
        }
    }
}
