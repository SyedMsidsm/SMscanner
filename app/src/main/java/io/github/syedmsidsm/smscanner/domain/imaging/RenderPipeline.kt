package io.github.syedmsidsm.smscanner.domain.imaging

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import io.github.syedmsidsm.smscanner.data.settings.PageFilter
import io.github.syedmsidsm.smscanner.domain.scan.CropGeometry
import io.github.syedmsidsm.smscanner.domain.scan.ImageOrientation
import io.github.syedmsidsm.smscanner.domain.scan.PerspectiveWarper
import io.github.syedmsidsm.smscanner.domain.scan.Quad
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Unified page render pipeline (SPEC Block 5 step 2):
 * original photo -> crop (quad) -> rotation -> filter -> brightness/contrast -> Bitmap / JPEG.
 */
object RenderPipeline {

    fun formatDefaultDocName(pattern: String, nowMs: Long = System.currentTimeMillis()): String {
        val date = Date(nowMs)
        // Replace date/time tokens while preserving literal prefix/suffix text (e.g. "New Doc dd-MM-yyyy HH.mm")
        val tokens = listOf("yyyy", "MM", "dd", "HH", "mm")
        var out = pattern
        for (tok in tokens) {
            if (out.contains(tok)) {
                val formatted = SimpleDateFormat(tok, Locale.US).format(date)
                out = out.replace(tok, formatted)
            }
        }
        return out.ifBlank {
            "New Doc " + SimpleDateFormat("dd-MM-yyyy HH.mm", Locale.US).format(date)
        }
    }

    fun rotateBitmap(src: Bitmap, degrees: Int): Bitmap {
        val norm = ((degrees % 360) + 360) % 360
        if (norm == 0) return src
        val m = Matrix().apply { postRotate(norm.toFloat()) }
        return Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
    }

    fun applyFilterToBitmap(
        src: Bitmap,
        filter: PageFilter,
        rotationDeg: Int = 0,
        brightness: Int = 0,
        contrast: Int = 0,
        saturation: Int = 0,
        warmth: Int = 0,
    ): Bitmap {
        val rotated = rotateBitmap(src, rotationDeg)
        val w = rotated.width
        val h = rotated.height
        val pixels = IntArray(w * h)
        rotated.getPixels(pixels, 0, w, 0, 0, w, h)
        if (rotated !== src) rotated.recycle()

        var out = Filters.applyFilter(pixels, w, h, filter)
        if (brightness != 0 || contrast != 0 || saturation != 0 || warmth != 0) {
            out = Filters.adjustBrightnessContrast(out, brightness, contrast, saturation, warmth)
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    /**
     * Generates all 7 live filter strip thumbnails in OKEN order from a small source bitmap (< 250 ms off main thread).
     */
    suspend fun generateFilterThumbnails(
        baseThumb: Bitmap,
        rotationDeg: Int,
    ): Map<PageFilter, Bitmap> = withContext(Dispatchers.Default) {
        val rotated = rotateBitmap(baseThumb, rotationDeg)
        val w = rotated.width
        val h = rotated.height
        val pixels = IntArray(w * h)
        rotated.getPixels(pixels, 0, w, 0, 0, w, h)
        if (rotated !== baseThumb) rotated.recycle()

        val map = LinkedHashMap<PageFilter, Bitmap>(PageFilter.entries.size)
        for (filter in PageFilter.entries) {
            val filtered = Filters.applyFilter(pixels, w, h, filter)
            map[filter] = Bitmap.createBitmap(filtered, w, h, Bitmap.Config.ARGB_8888)
        }
        map
    }

    /**
     * Full-resolution render to JPEG file (atomic temp + rename), keeping origFile untouched.
     * Reuses [croppedFile] when already warped and caps long side to [maxSidePx] (2400 px = ~300 DPI A4)
     * so multi-page Done saves stay fast and OOM-safe on 12-50 MP phone cameras.
     */
    suspend fun renderToFile(
        origFile: File,
        cropQuad: Quad?,
        rotationDeg: Int,
        filter: PageFilter,
        destFile: File,
        croppedFile: File? = null,
        maxSidePx: Int = 2000,
        brightness: Int = 0,
        contrast: Int = 0,
        saturation: Int = 0,
        warmth: Int = 0,
    ): Boolean = withContext(Dispatchers.IO) {
        val tempCropped = File(destFile.parentFile, "${destFile.name}.crop.tmp")
        try {
            val sourceForFilter = when {
                croppedFile != null && croppedFile.exists() -> croppedFile
                cropQuad != null && !CropGeometry.isFullPhoto(cropQuad) && !CropGeometry.isCrossedOrInvalid(cropQuad) -> {
                    val ok = PerspectiveWarper.warpToFile(origFile, tempCropped, cropQuad)
                    if (ok) tempCropped else origFile
                }
                else -> origFile
            }

            val srcBmp = ImageOrientation.decodeThumbnail(sourceForFilter, maxSidePx = maxSidePx)
                ?: BitmapFactory.decodeFile(sourceForFilter.absolutePath)
                ?: return@withContext false
            val hasAdjust = brightness != 0 || contrast != 0 || saturation != 0 || warmth != 0
            val rendered = try {
                val normRot = ((rotationDeg % 360) + 360) % 360
                if (filter == PageFilter.ORIGINAL && normRot == 0 && !hasAdjust) {
                    srcBmp
                } else {
                    applyFilterToBitmap(srcBmp, filter, normRot, brightness, contrast, saturation, warmth)
                }
            } finally {
                if (filter != PageFilter.ORIGINAL || ((rotationDeg % 360) + 360) % 360 != 0 || hasAdjust) {
                    srcBmp.recycle()
                }
            }

            val tmp = File(destFile.parentFile, "${destFile.name}.tmp")
            try {
                tmp.outputStream().use { out ->
                    rendered.compress(Bitmap.CompressFormat.JPEG, 90, out)
                }
                if (!tmp.renameTo(destFile)) {
                    tmp.copyTo(destFile, overwrite = true)
                    tmp.delete()
                }
            } finally {
                rendered.recycle()
            }
            true
        } finally {
            tempCropped.delete()
        }
    }
}
