package io.github.syedmsidsm.smscanner.domain.scan

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Image upright baking (EXIF) and fast Y-plane brightness/glare/sharpness analysis (SPEC Block 2 steps 2 & 7).
 */
object ImageOrientation {

    private const val MAX_LONG_SIDE_PX = 3508 // A4 at 300 dpi (SPEC 5.3)

    suspend fun bakeUprightJpeg(file: File, extraRotationDegrees: Int = 0) = withContext(Dispatchers.IO) {
        val exifDeg = runCatching {
            when (ExifInterface(file.absolutePath).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
        }.getOrDefault(0)

        val totalRot = (exifDeg + extraRotationDegrees) % 360
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        val longSide = max(bounds.outWidth, bounds.outHeight)
        if (totalRot == 0 && longSide <= MAX_LONG_SIDE_PX) return@withContext

        val sample = computeInSampleSize(bounds.outWidth, bounds.outHeight, MAX_LONG_SIDE_PX)
        val decoded = BitmapFactory.decodeFile(
            file.absolutePath,
            BitmapFactory.Options().apply { inSampleSize = sample },
        ) ?: return@withContext

        val matrix = Matrix().apply {
            if (totalRot != 0) postRotate(totalRot.toFloat())
            val curLong = max(decoded.width, decoded.height)
            if (curLong > MAX_LONG_SIDE_PX) {
                val scale = MAX_LONG_SIDE_PX.toFloat() / curLong.toFloat()
                postScale(scale, scale)
            }
        }
        val transformed = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        if (transformed !== decoded) decoded.recycle()

        val tmp = File(file.parentFile, "${file.name}.tmp")
        try {
            tmp.outputStream().use { out ->
                transformed.compress(Bitmap.CompressFormat.JPEG, 90, out)
            }
            if (!tmp.renameTo(file)) {
                tmp.copyTo(file, overwrite = true)
                tmp.delete()
            }
        } finally {
            transformed.recycle()
        }
    }

    suspend fun copyUriToUprightJpeg(
        resolver: ContentResolver,
        uri: Uri,
        destFile: File,
    ): Boolean = withContext(Dispatchers.IO) {
        val tmp = File(destFile.parentFile, "${destFile.name}.tmp")
        val copied = resolver.openInputStream(uri)?.use { input ->
            tmp.outputStream().use { output -> input.copyTo(output) }
            true
        } ?: false
        if (!copied) return@withContext false
        if (!tmp.renameTo(destFile)) {
            tmp.copyTo(destFile, overwrite = true)
            tmp.delete()
        }
        bakeUprightJpeg(destFile)
        true
    }

    fun decodeThumbnail(file: File, maxSidePx: Int = 360): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val sample = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxSidePx)
        val decoded = BitmapFactory.decodeFile(
            file.absolutePath,
            BitmapFactory.Options().apply { inSampleSize = sample },
        ) ?: return null
        val curLong = max(decoded.width, decoded.height)
        if (curLong <= maxSidePx) return decoded
        val scale = maxSidePx.toFloat() / curLong.toFloat()
        val targetW = (decoded.width * scale).roundToInt().coerceAtLeast(1)
        val targetH = (decoded.height * scale).roundToInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(decoded, targetW, targetH, true)
        if (scaled !== decoded) decoded.recycle()
        return scaled
    }

    /**
     * Computes mean luma, bright-pixel glare ratio, and Laplacian variance sharpness
     * directly on a subsampled CameraX Y plane (runs in < 2 ms off main thread).
     */
    fun analyzeYPlane(
        buffer: ByteBuffer,
        width: Int,
        height: Int,
        rowStride: Int,
    ): FrameQuality {
        val step = max(2, max(width, height) / 160)
        var lumaSum = 0.0
        var brightCount = 0
        var sampleCount = 0
        var lapSum = 0.0
        var lapSqSum = 0.0
        var lapCount = 0

        val limit = buffer.limit()
        fun lumaAt(x: Int, y: Int): Int {
            val idx = y * rowStride + x
            return if (idx in 0 until limit) buffer.get(idx).toInt() and 0xFF else 0
        }

        var y = step
        while (y < height - step) {
            var x = step
            while (x < width - step) {
                val c = lumaAt(x, y)
                lumaSum += c
                if (c >= 245) brightCount++
                sampleCount++

                val lap = (4 * c - lumaAt(x - step, y) - lumaAt(x + step, y) - lumaAt(x, y - step) - lumaAt(x, y + step)).toDouble()
                lapSum += lap
                lapSqSum += lap * lap
                lapCount++
                x += step
            }
            y += step
        }

        val meanLuma = if (sampleCount > 0) (lumaSum / sampleCount).toFloat() else 128f
        val glareRatio = if (sampleCount > 0) brightCount.toFloat() / sampleCount.toFloat() else 0f
        val variance = if (lapCount > 1) {
            val meanLap = lapSum / lapCount
            (lapSqSum / lapCount - meanLap * meanLap).coerceAtLeast(0.0).toFloat()
        } else {
            100f
        }
        return FrameQuality(meanLuma = meanLuma, brightPixelRatio = glareRatio, sharpness = variance)
    }

    private fun computeInSampleSize(width: Int, height: Int, maxSide: Int): Int {
        var sample = 1
        var cur = max(width, height)
        while (cur / 2 >= maxSide) {
            cur = (cur / 2f).roundToInt()
            sample *= 2
        }
        return sample
    }
}
