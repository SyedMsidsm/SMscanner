package io.github.syedmsidsm.smscanner.domain.edittools

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDFont
import com.tom_roush.pdfbox.pdmodel.font.PDType0Font
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState
import com.tom_roush.pdfbox.util.Matrix
import io.github.syedmsidsm.smscanner.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.PI

/**
 * 23.2 Watermark tool engine (SPEC Block 23.2, 08 Board 25).
 * Applies TEXT or PICTURE watermarks across one or several PDFs at once with adjustable strength (5–60%),
 * picture size (20–90%), diagonal or straight angle, and all or chosen pages.
 */
object WatermarkToolEngine {

    enum class Kind { TEXT, PICTURE }

    data class Config(
        val kind: Kind = Kind.TEXT,
        val text: String = "COPY",
        val strengthPercent: Int = 15,      // 5..60
        val pictureSizePercent: Int = 55,   // 20..90 of page width
        val diagonal: Boolean = true,       // -35 deg vs 0 deg
        val selectedPages: Set<Int> = emptySet(), // empty = all pages (0-based indices)
    )

    @SuppressLint("ResourceType")
    private fun loadFontForText(context: Context?, doc: PDDocument, text: String): PDFont {
        val hasKannada = text.any { it.code in 0x0C80..0x0CFF }
        val hasUrdu = text.any { it in "\u0679\u0688\u0691\u06BA\u06C1\u06D2\u067E\u0686\u06AF" }
        val hasArabic = text.any { it.code in 0x0600..0x06FF || it.code in 0x0750..0x077F }
        if (context != null) {
            val resId = when {
                hasKannada -> R.font.noto_sans_kannada_regular
                hasUrdu -> R.font.noto_nastaliq_urdu_regular
                hasArabic -> R.font.noto_naskh_arabic_regular
                else -> R.font.roboto_regular
            }
            val loaded = runCatching {
                context.resources.openRawResource(resId).use { PDType0Font.load(doc, it, true) }
            }.getOrNull()
            if (loaded != null) return loaded
        } else {
            val fileName = when {
                hasKannada -> "noto_sans_kannada_regular.ttf"
                hasUrdu -> "noto_nastaliq_urdu_regular.ttf"
                hasArabic -> "noto_naskh_arabic_regular.ttf"
                else -> "roboto_regular.ttf"
            }
            val f = listOf(File("src/main/res/font/$fileName"), File("app/src/main/res/font/$fileName"))
                .firstOrNull { it.exists() }
            if (f != null) {
                val loaded = runCatching {
                    com.tom_roush.pdfbox.pdmodel.font.PDTrueTypeFont.load(
                        doc,
                        f,
                        com.tom_roush.pdfbox.pdmodel.font.encoding.WinAnsiEncoding.INSTANCE,
                    )
                }.getOrNull()
                if (loaded != null) return loaded
            }
        }
        return PDType1Font.HELVETICA_BOLD
    }

    suspend fun applyToPdfFile(
        context: Context?,
        inputPdf: File,
        outputPdf: File,
        config: Config,
        pictureBitmap: Bitmap? = null,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ): Int = withContext(Dispatchers.IO) {
        if (context != null) PDFBoxResourceLoader.init(context.applicationContext)
        outputPdf.parentFile?.mkdirs()

        val opacity = (config.strengthPercent.coerceIn(5, 60) / 100f)
        val cleanText = config.text.trim()
        var stamped = 0

        PDDocument.load(inputPdf).use { doc ->
            val total = doc.numberOfPages
            val font = if (config.kind == Kind.TEXT && cleanText.isNotEmpty()) {
                loadFontForText(context, doc, cleanText)
            } else {
                null
            }
            val pdImage: PDImageXObject? = if (config.kind == Kind.PICTURE && pictureBitmap != null) {
                LosslessFactory.createFromImage(doc, pictureBitmap)
            } else {
                null
            }

            for (idx in 0 until total) {
                coroutineContext.ensureActive()
                val include = config.selectedPages.isEmpty() || idx in config.selectedPages
                if (include) {
                    val page = doc.getPage(idx)
                    when (config.kind) {
                        Kind.TEXT -> if (font != null && cleanText.isNotEmpty()) {
                            stampTextWatermark(doc, page, font, cleanText, opacity, config.diagonal)
                            stamped++
                        }
                        Kind.PICTURE -> if (pdImage != null) {
                            stampImageWatermark(
                                doc = doc,
                                page = page,
                                image = pdImage,
                                opacity = opacity,
                                sizeFraction = config.pictureSizePercent.coerceIn(20, 90) / 100f,
                                diagonal = config.diagonal,
                            )
                            stamped++
                        }
                    }
                }
                onProgress(idx + 1, total.coerceAtLeast(1))
            }
            doc.save(outputPdf)
        }
        stamped
    }

    private fun pageUprightTransform(page: PDPage): Triple<Matrix, Float, Float> {
        val box: PDRectangle = page.cropBox ?: page.mediaBox ?: PDRectangle.A4
        val rot = ((page.rotation % 360) + 360) % 360
        val visW = if (rot == 90 || rot == 270) box.height else box.width
        val visH = if (rot == 90 || rot == 270) box.width else box.height
        val m = when (rot) {
            90 -> Matrix(0f, 1f, -1f, 0f, box.lowerLeftX + box.width, box.lowerLeftY)
            180 -> Matrix(-1f, 0f, 0f, -1f, box.lowerLeftX + box.width, box.lowerLeftY + box.height)
            270 -> Matrix(0f, -1f, 1f, 0f, box.lowerLeftX, box.lowerLeftY + box.height)
            else -> Matrix(1f, 0f, 0f, 1f, box.lowerLeftX, box.lowerLeftY)
        }
        return Triple(m, visW, visH)
    }

    private fun stampTextWatermark(
        doc: PDDocument,
        page: PDPage,
        font: PDFont,
        text: String,
        opacity: Float,
        diagonal: Boolean,
    ) {
        val (upright, visW, visH) = pageUprightTransform(page)
        val unitWidth = runCatching { font.getStringWidth(text) / 1000f }
            .getOrDefault(text.length * 0.6f)
            .coerceAtLeast(1f)
        val targetWidth = visW * (if (diagonal) 0.72f else 0.76f)
        val fontSize = (targetWidth / unitWidth).coerceIn(18f, visW * 0.22f)
        val actualWidth = unitWidth * fontSize
        val angleRad = if (diagonal) (35.0 * PI / 180.0) else 0.0

        val gs = PDExtendedGraphicsState().apply {
            nonStrokingAlphaConstant = opacity
            strokingAlphaConstant = opacity
        }

        PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
            cs.saveGraphicsState()
            cs.setGraphicsStateParameters(gs)
            cs.transform(upright)
            cs.transform(Matrix.getTranslateInstance(visW / 2f, visH / 2f))
            if (diagonal) {
                cs.transform(Matrix.getRotateInstance(angleRad, 0f, 0f))
            }
            cs.setNonStrokingColor(0f, 0f, 0f)
            cs.beginText()
            cs.setFont(font, fontSize)
            cs.newLineAtOffset(-actualWidth / 2f, -fontSize * 0.34f)
            cs.showText(text)
            cs.endText()
            cs.restoreGraphicsState()
        }
    }

    private fun stampImageWatermark(
        doc: PDDocument,
        page: PDPage,
        image: PDImageXObject,
        opacity: Float,
        sizeFraction: Float,
        diagonal: Boolean,
    ) {
        val (upright, visW, visH) = pageUprightTransform(page)
        val aspect = image.height.coerceAtLeast(1).toFloat() / image.width.coerceAtLeast(1).toFloat()
        var drawW = visW * sizeFraction
        var drawH = drawW * aspect
        val maxH = visH * 0.80f
        if (drawH > maxH) {
            drawH = maxH
            drawW = drawH / aspect
        }
        val angleRad = if (diagonal) (35.0 * PI / 180.0) else 0.0

        val gs = PDExtendedGraphicsState().apply {
            nonStrokingAlphaConstant = opacity
            strokingAlphaConstant = opacity
        }

        PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
            cs.saveGraphicsState()
            cs.setGraphicsStateParameters(gs)
            cs.transform(upright)
            cs.transform(Matrix.getTranslateInstance(visW / 2f, visH / 2f))
            if (diagonal) {
                cs.transform(Matrix.getRotateInstance(angleRad, 0f, 0f))
            }
            cs.drawImage(image, -drawW / 2f, -drawH / 2f, drawW, drawH)
            cs.restoreGraphicsState()
        }
    }
}
