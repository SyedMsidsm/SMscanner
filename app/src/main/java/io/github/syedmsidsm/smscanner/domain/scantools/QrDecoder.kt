package io.github.syedmsidsm.smscanner.domain.scantools

import android.graphics.Bitmap
import java.nio.ByteBuffer
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer

/**
 * Offline ZXing QR & barcode decoder for both live camera Y-planes and gallery bitmaps
 * (Apache-2.0, identical in GitHub & F-Droid flavors, SPEC Block 19.2).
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
    )

    fun decodeFromYPlane(yBytes: ByteArray, width: Int, height: Int): String? {
        if (width <= 0 || height <= 0 || yBytes.size < width * height) return null
        return runCatching {
            val source = PlanarYUVLuminanceSource(yBytes, width, height, 0, 0, width, height, false)
            val bitmap = BinaryBitmap(HybridBinarizer(source))
            MultiFormatReader().apply { setHints(hints) }.decodeWithState(bitmap).text
        }.getOrNull()
    }

    fun decodeFromRgbaBuffer(rgbaBuffer: ByteBuffer, width: Int, height: Int, rowStride: Int): String? {
        if (width <= 0 || height <= 0) return null
        return runCatching {
            val dup = rgbaBuffer.duplicate().apply { rewind() }
            val step = if (width >= 960) 2 else 1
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
                    luma[rowOut + x] = ((r * 3 + g * 6 + b) / 10).toByte()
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
        return runCatching {
            val source = RGBLuminanceSource(w, h, pixels)
            val bin = BinaryBitmap(HybridBinarizer(source))
            MultiFormatReader().apply { setHints(hints) }.decodeWithState(bin).text
        }.getOrNull()
    }
}
