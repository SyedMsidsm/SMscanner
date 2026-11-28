package io.github.syedmsidsm.smscanner.domain.pdf

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDFont
import com.tom_roush.pdfbox.pdmodel.font.PDType0Font
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.state.RenderingMode
import io.github.syedmsidsm.smscanner.R
import io.github.syedmsidsm.smscanner.data.settings.FileSizePreset
import io.github.syedmsidsm.smscanner.data.settings.PageSize
import io.github.syedmsidsm.smscanner.domain.ocr.PageOcrData
import io.github.syedmsidsm.smscanner.domain.scan.ImageOrientation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Builds a multi-page PDF from rendered page JPEGs using PdfBox-Android (SPEC Block 6 step 2).
 * Supports A4 / Letter / Auto page sizes and Small / Balanced / Best file-size presets.
 */
object PdfBuilder {

    private val fileLocks = ConcurrentHashMap<String, Mutex>()

    data class QualitySpec(
        val maxSidePx: Int,
        val jpegQuality: Float, // 0f..1f for PdfBox JPEGFactory
    )

    fun specFor(preset: FileSizePreset): QualitySpec = when (preset) {
        FileSizePreset.SMALL -> QualitySpec(maxSidePx = 1240, jpegQuality = 0.60f)
        FileSizePreset.BALANCED -> QualitySpec(maxSidePx = 1754, jpegQuality = 0.78f)
        FileSizePreset.BEST -> QualitySpec(maxSidePx = 2480, jpegQuality = 0.90f)
    }

    fun pageRectFor(pageSize: PageSize, imgWidth: Int, imgHeight: Int): PDRectangle {
        val w = imgWidth.coerceAtLeast(1).toFloat()
        val h = imgHeight.coerceAtLeast(1).toFloat()
        val isLandscape = w > h
        fun oriented(base: PDRectangle): PDRectangle =
            if (isLandscape) PDRectangle(base.height, base.width) else base

        return when (pageSize) {
            PageSize.A4 -> oriented(PDRectangle.A4)
            PageSize.A3 -> oriented(PDRectangle.A3)
            PageSize.A5 -> oriented(PDRectangle.A5)
            PageSize.B5 -> oriented(PDRectangle(498.9f, 708.66f)) // 176 x 250 mm
            PageSize.LETTER -> oriented(PDRectangle.LETTER)
            PageSize.LEGAL -> oriented(PDRectangle.LEGAL)
            PageSize.BUSINESS_CARD -> oriented(PDRectangle(155.9f, 240.94f)) // 55 x 85 mm
            PageSize.AUTO -> {
                val targetW = PDRectangle.A4.width
                val targetH = (targetW * (h / w)).coerceIn(200f, 1600f)
                PDRectangle(targetW, targetH)
            }
        }
    }

    suspend fun buildPdf(
        pageFiles: List<File>,
        destPdf: File,
        title: String,
        pageSize: PageSize,
        fileSize: FileSizePreset,
        appContext: Context? = null,
        pageOcrList: List<PageOcrData?> = emptyList(),
    ): Boolean = withContext(Dispatchers.IO) {
        if (pageFiles.isEmpty()) return@withContext false
        destPdf.parentFile?.mkdirs()
        val mutex = fileLocks.computeIfAbsent(destPdf.canonicalPath) { Mutex() }
        mutex.withLock {
            val tmp = File(destPdf.parentFile, "${destPdf.name}.${UUID.randomUUID()}.tmp")
            val spec = specFor(fileSize)

            val doc = PDDocument()
            try {
                doc.documentInformation.title = title
                doc.documentInformation.creator = "SMscanner"

                val hasAnyOcr = pageOcrList.any { it != null && it.words.isNotEmpty() }
                val latinFont: PDFont? = if (hasAnyOcr && appContext != null) {
                    loadBundledFont(doc, appContext, R.font.roboto_regular) ?: PDType1Font.HELVETICA
                } else {
                    null
                }
                val arabicFont: PDFont? = if (hasAnyOcr && appContext != null) {
                    loadBundledFont(doc, appContext, R.font.noto_naskh_arabic_regular)
                } else {
                    null
                }
                val kannadaFont: PDFont? = if (hasAnyOcr && appContext != null) {
                    loadBundledFont(doc, appContext, R.font.noto_sans_kannada_regular)
                } else {
                    null
                }

                for ((index, imgFile) in pageFiles.withIndex()) {
                    if (!imgFile.exists()) continue
                    val bmp = ImageOrientation.decodeThumbnail(imgFile, maxSidePx = spec.maxSidePx)
                        ?: BitmapFactory.decodeFile(imgFile.absolutePath)
                        ?: continue
                    try {
                        val rect = pageRectFor(pageSize, bmp.width, bmp.height)
                        val page = PDPage(rect)
                        doc.addPage(page)

                        val pdImage = JPEGFactory.createFromImage(doc, bmp, spec.jpegQuality)
                        val scale = minOf(rect.width / bmp.width.toFloat(), rect.height / bmp.height.toFloat())
                        val drawW = bmp.width * scale
                        val drawH = bmp.height * scale
                        val offsetX = (rect.width - drawW) * 0.5f
                        val offsetY = (rect.height - drawH) * 0.5f

                        val ocrData = pageOcrList.getOrNull(index)
                        PDPageContentStream(doc, page).use { cs ->
                            cs.drawImage(pdImage, offsetX, offsetY, drawW, drawH)
                            if (ocrData != null && ocrData.words.isNotEmpty() && latinFont != null) {
                                drawInvisibleTextLayer(
                                    cs = cs,
                                    ocr = ocrData,
                                    offsetX = offsetX,
                                    offsetY = offsetY,
                                    drawW = drawW,
                                    drawH = drawH,
                                    latinFont = latinFont,
                                    arabicFont = arabicFont,
                                    kannadaFont = kannadaFont,
                                )
                            }
                        }
                    } finally {
                        bmp.recycle()
                    }
                }

                if (doc.numberOfPages == 0) return@withLock false
                doc.save(tmp)
                if (!tmp.renameTo(destPdf)) {
                    tmp.copyTo(destPdf, overwrite = true)
                    tmp.delete()
                }
                true
            } finally {
                doc.close()
                if (tmp.exists()) tmp.delete()
            }
        }
    }

    /**
     * Embeds an invisible (RenderingMode.NEITHER = PDF Tr 3) searchable text layer positioned at each OCR word box.
     */
    private fun drawInvisibleTextLayer(
        cs: PDPageContentStream,
        ocr: PageOcrData,
        offsetX: Float,
        offsetY: Float,
        drawW: Float,
        drawH: Float,
        latinFont: PDFont,
        arabicFont: PDFont?,
        kannadaFont: PDFont?,
    ) {
        val imgW = ocr.imageWidth.coerceAtLeast(1).toFloat()
        val imgH = ocr.imageHeight.coerceAtLeast(1).toFloat()
        cs.setRenderingMode(RenderingMode.NEITHER)
        for (w in ocr.words) {
            val clean = w.text.replace(Regex("[\\r\\n\\t]"), " ").trim()
            if (clean.isEmpty()) continue
            val font = pickFontForWord(clean, latinFont, arabicFont, kannadaFont)
            val boxH = ((w.bottom - w.top).coerceAtLeast(4) / imgH) * drawH
            val fontSize = (boxH * 0.85f).coerceIn(4f, 72f)
            val pdfX = offsetX + (w.left / imgW) * drawW
            // PDF origin is bottom-left; image origin is top-left
            val pdfY = offsetY + drawH - (w.bottom / imgH) * drawH
            runCatching {
                cs.beginText()
                cs.setFont(font, fontSize)
                cs.newLineAtOffset(pdfX, pdfY)
                cs.showText("$clean ")
                cs.endText()
            }
        }
    }

    @SuppressLint("ResourceType")
    private fun loadBundledFont(doc: PDDocument, context: Context, fontRes: Int): PDFont? =
        runCatching { context.resources.openRawResource(fontRes).use { PDType0Font.load(doc, it) } }.getOrNull()

    private fun pickFontForWord(
        word: String,
        latinFont: PDFont,
        arabicFont: PDFont?,
        kannadaFont: PDFont?,
    ): PDFont {
        for (ch in word) {
            val code = ch.code
            if (code in 0x0C80..0x0CFF && kannadaFont != null) return kannadaFont
            if ((code in 0x0600..0x06FF || code in 0x0750..0x077F) && arabicFont != null) return arabicFont
        }
        return latinFont
    }
}
