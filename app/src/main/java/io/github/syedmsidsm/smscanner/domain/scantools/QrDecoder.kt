package io.github.syedmsidsm.smscanner.domain.scantools

import android.graphics.Bitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.LuminanceSource
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer
import java.nio.ByteBuffer

/**
 * Offline ZXing QR & barcode decoder for both live camera frames and gallery bitmaps
 * (Apache-2.0, identical in GitHub & F-Droid flavors, SPEC Block 19.2).
 * Tries HybridBinarizer, GlobalHistogramBinarizer, and inverted polarity so both printed
 * and dark-mode screen QR codes decode reliably.
 */
object QrDecoder {

    private val hints: Map<DecodeHintType, Any> = mapOf(
        DecodeHintType.POSSIBLE_FORMATS to listOf(
            BarcodeFormat.QR_CODE,
            BarcodeFormat.DATA_MATRIX,
            BarcodeFormat.AZTEC,
            BarcodeFormat.PDF_417,
        ),
        DecodeHintType.TRY_HARDER to true,
        DecodeHintType.ALSO_INVERTED to true,
    )

    private fun decodeSource(source: LuminanceSource): String? {
        val reader = MultiFormatReader().apply { setHints(hints) }
        val candidates = listOf(
            BinaryBitmap(HybridBinarizer(source)),
            BinaryBitmap(GlobalHistogramBinarizer(source)),
            BinaryBitmap(HybridBinarizer(source.invert())),
        )
        for (bin in candidates) {
            val res = runCatching { reader.decodeWithState(bin).text }.getOrNull()
            if (!res.isNullOrBlank()) return res
            reader.reset()
        }
        return null
    }

    fun decodeFromYPlane(yBytes: ByteArray, width: Int, height: Int): String? {
        if (width <= 0 || height <= 0 || yBytes.size < width * height) return null
        val full = PlanarYUVLuminanceSource(yBytes, width, height, 0, 0, width, height, false)
        decodeSource(full)?.let { return it }
        // Try center 70% crop (matches the on-screen QR square) for small or distant QR codes
        val cw = (width * 0.72f).toInt().coerceAtLeast(32)
        val ch = (height * 0.72f).toInt().coerceAtLeast(32)
        val cl = ((width - cw) / 2).coerceAtLeast(0)
        val ct = ((height - ch) / 2).coerceAtLeast(0)
        val center = PlanarYUVLuminanceSource(yBytes, width, height, cl, ct, cw, ch, false)
        return decodeSource(center)
    }

    fun decodeFromRgbaBuffer(rgbaBuffer: ByteBuffer, width: Int, height: Int, rowStride: Int): String? {
        if (width <= 0 || height <= 0) return null
        return runCatching {
            val dup = rgbaBuffer.duplicate().apply { rewind() }
            val step = if (width >= 1600) 2 else 1
            val sw = width / step
            val sh = height / step
            val luma = ByteArray(sw * sh)
            val rowBytes = ByteArray(rowStride)
            for (y in 0 until sh) {
                dup.position(y * step * rowStride)
                dup.get(rowBytes, 0, minOf(rowStride, dup.remaining()))
                val rowOut = y * sw
                for (x in 0 until sw) {
                    val off = x * step * 4
                    val r = rowBytes[off].toInt() and 0xFF
                    val g = rowBytes[off + 1].toInt() and 0xFF
                    val b = rowBytes[off + 2].toInt() and 0xFF
                    luma[rowOut + x] = ((r * 77 + g * 150 + b * 29) shr 8).toByte()
                }
            }
            decodeFromYPlane(luma, sw, sh)
        }.getOrNull()
    }

    fun decodeFromBitmap(bitmap: Bitmap): String? {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0) return null
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        return decodeSource(RGBLuminanceSource(w, h, pixels))
    }
}
