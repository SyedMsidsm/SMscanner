package io.github.syedmsidsm.smscanner.domain.pdf

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import io.github.syedmsidsm.smscanner.data.settings.FileSizePreset
import io.github.syedmsidsm.smscanner.data.settings.PageSize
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

                for (imgFile in pageFiles) {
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

                        PDPageContentStream(doc, page).use { cs ->
                            cs.drawImage(pdImage, offsetX, offsetY, drawW, drawH)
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
}
