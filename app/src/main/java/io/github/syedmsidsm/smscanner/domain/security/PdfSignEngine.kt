package io.github.syedmsidsm.smscanner.domain.security

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.tom_roush.pdfbox.util.Matrix
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 25.1 Sign engine (SPEC Block 25.1):
 * Stamps transparent signature PNGs directly onto an existing PDF without importing it first,
 * keeping all original vector text and pages intact and honoring page CropBox + /Rotate.
 */
object PdfSignEngine {

    data class SignaturePlacement(
        val id: String,
        val pageIndex: Int,
        val pngPath: String,
        val centerX: Float,
        val centerY: Float,
        val widthFrac: Float,
        val heightFrac: Float,
        val inkArgb: Long,
    )

    suspend fun stampSignatures(
        context: Context?,
        inputPdf: File,
        outputPdf: File,
        placements: List<SignaturePlacement>,
        onProgress: (currentPage: Int, totalPages: Int) -> Unit = { _, _ -> },
    ): Int = withContext(Dispatchers.IO) {
        if (context != null) PDFBoxResourceLoader.init(context.applicationContext)
        outputPdf.parentFile?.mkdirs()

        val byPage = placements.groupBy { it.pageIndex }
        var stampedCount = 0

        PDDocument.load(inputPdf).use { doc ->
            val total = doc.numberOfPages.coerceAtLeast(1)
            for (idx in 0 until doc.numberOfPages) {
                coroutineContext.ensureActive()
                onProgress(idx + 1, total)

                val pageItems = byPage[idx].orEmpty()
                if (pageItems.isEmpty()) continue

                val page = doc.getPage(idx)
                val box: PDRectangle = page.cropBox ?: page.mediaBox ?: PDRectangle.A4
                val rot = ((page.rotation % 360) + 360) % 360
                val visW = if (rot == 90 || rot == 270) box.height else box.width
                val visH = if (rot == 90 || rot == 270) box.width else box.height

                PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                    cs.saveGraphicsState()
                    val upright = when (rot) {
                        90 -> Matrix(0f, 1f, -1f, 0f, box.lowerLeftX + box.width, box.lowerLeftY)
                        180 -> Matrix(-1f, 0f, 0f, -1f, box.lowerLeftX + box.width, box.lowerLeftY + box.height)
                        270 -> Matrix(0f, -1f, 1f, 0f, box.lowerLeftX, box.lowerLeftY + box.height)
                        else -> Matrix(1f, 0f, 0f, 1f, box.lowerLeftX, box.lowerLeftY)
                    }
                    cs.transform(upright)

                    for (item in pageItems) {
                        val pngFile = File(item.pngPath)
                        if (!pngFile.exists() || pngFile.length() == 0L) continue
                        val pdImage = loadTintedSignatureImage(doc, pngFile, item.inkArgb, isAndroid = context != null)
                            ?: continue
                        val drawW = (item.widthFrac.coerceIn(0.05f, 0.95f) * visW)
                        val drawH = (item.heightFrac.coerceIn(0.03f, 0.85f) * visH)
                        val pdfX = (item.centerX.coerceIn(0f, 1f) * visW) - drawW * 0.5f
                        val pdfY = visH - (item.centerY.coerceIn(0f, 1f) * visH) - drawH * 0.5f
                        cs.drawImage(pdImage, pdfX, pdfY, drawW, drawH)
                        stampedCount++
                    }
                    cs.restoreGraphicsState()
                }
            }
            doc.save(outputPdf)
        }
        stampedCount
    }

    private fun loadTintedSignatureImage(
        doc: PDDocument,
        pngFile: File,
        inkArgb: Long,
        isAndroid: Boolean,
    ): PDImageXObject? {
        if (!isAndroid) {
            return runCatching {
                PDImageXObject.createFromByteArray(doc, pngFile.readBytes(), pngFile.name)
            }.getOrNull()
        }
        val raw = BitmapFactory.decodeFile(pngFile.absolutePath) ?: return null
        return try {
            val tinted = Bitmap.createBitmap(raw.width, raw.height, Bitmap.Config.ARGB_8888)
            try {
                val canvas = Canvas(tinted)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    colorFilter = PorterDuffColorFilter(inkArgb.toInt(), PorterDuff.Mode.SRC_IN)
                }
                canvas.drawBitmap(raw, 0f, 0f, paint)
                LosslessFactory.createFromImage(doc, tinted)
            } finally {
                tinted.recycle()
            }
        } finally {
            raw.recycle()
        }
    }
}
