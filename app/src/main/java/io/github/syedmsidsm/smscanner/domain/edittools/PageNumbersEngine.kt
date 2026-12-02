package io.github.syedmsidsm.smscanner.domain.edittools

import android.annotation.SuppressLint
import android.content.Context
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDFont
import com.tom_roush.pdfbox.pdmodel.font.PDType0Font
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.util.Matrix
import io.github.syedmsidsm.smscanner.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 23.1 Page numbers engine (SPEC Block 23.1, 08 Board 24).
 * Stamps page numbers onto any PDF in 6 positions, 3 formats, custom start number,
 * skip-first-page option, Arabic-Indic digits option, and 8–20 pt font size.
 */
object PageNumbersEngine {

    enum class Position {
        TOP_LEFT,
        TOP_CENTER,
        TOP_RIGHT,
        BOTTOM_LEFT,
        BOTTOM_CENTER,
        BOTTOM_RIGHT,
    }

    enum class NumberFormat {
        PLAIN,        // "1"
        PAGE_X_OF_N,  // "Page 1 of 9"
        X_SLASH_N,    // "1 / 9"
    }

    data class Config(
        val position: Position = Position.BOTTOM_CENTER,
        val format: NumberFormat = NumberFormat.PAGE_X_OF_N,
        val startNumber: Int = 1,
        val skipFirstPage: Boolean = true,
        val arabicIndicDigits: Boolean = false,
        val fontSizePt: Int = 11,
    )

    fun toArabicIndicDigits(text: String): String = buildString(text.length) {
        for (ch in text) {
            if (ch in '0'..'9') {
                append((0x0660 + (ch - '0')).toChar())
            } else {
                append(ch)
            }
        }
    }

    /**
     * Computes the visible label for [zeroBasedPageIdx] in a [totalPages]-page document,
     * or returns `null` when that page is skipped.
     */
    fun formatLabel(zeroBasedPageIdx: Int, totalPages: Int, config: Config): String? {
        if (totalPages <= 0 || zeroBasedPageIdx !in 0 until totalPages) return null
        if (config.skipFirstPage && zeroBasedPageIdx == 0) return null
        val start = config.startNumber.coerceAtLeast(1)
        val offset = if (config.skipFirstPage) zeroBasedPageIdx - 1 else zeroBasedPageIdx
        val currentNum = start + offset
        val totalDisplay = if (start == 1) totalPages else (totalPages - (if (config.skipFirstPage) 1 else 0) + start - 1).coerceAtLeast(currentNum)
        val raw = when (config.format) {
            NumberFormat.PLAIN -> "$currentNum"
            NumberFormat.PAGE_X_OF_N -> "Page $currentNum of $totalDisplay"
            NumberFormat.X_SLASH_N -> "$currentNum / $totalDisplay"
        }
        return if (config.arabicIndicDigits) toArabicIndicDigits(raw) else raw
    }

    @SuppressLint("ResourceType")
    private fun loadFont(context: Context?, doc: PDDocument, arabicDigits: Boolean): PDFont {
        if (context != null) {
            val resId = if (arabicDigits) R.font.noto_naskh_arabic_regular else R.font.roboto_regular
            val loaded = runCatching {
                context.resources.openRawResource(resId).use { PDType0Font.load(doc, it, true) }
            }.getOrNull()
            if (loaded != null) return loaded
        } else {
            val fileName = if (arabicDigits) "noto_naskh_arabic_regular.ttf" else "roboto_regular.ttf"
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
        return PDType1Font.HELVETICA
    }

    suspend fun applyToPdfFile(
        context: Context?,
        inputPdf: File,
        outputPdf: File,
        config: Config,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ): Int = withContext(Dispatchers.IO) {
        if (context != null) PDFBoxResourceLoader.init(context.applicationContext)
        outputPdf.parentFile?.mkdirs()
        var numberedCount = 0
        PDDocument.load(inputPdf).use { doc ->
            val total = doc.numberOfPages
            val font = loadFont(context, doc, config.arabicIndicDigits)
            val fontSize = config.fontSizePt.coerceIn(8, 20).toFloat()

            for (idx in 0 until total) {
                coroutineContext.ensureActive()
                val label = formatLabel(idx, total, config)
                if (label != null) {
                    val page = doc.getPage(idx)
                    stampLabelOnPage(doc, page, font, fontSize, label, config.position)
                    numberedCount++
                }
                onProgress(idx + 1, total.coerceAtLeast(1))
            }
            doc.save(outputPdf)
        }
        numberedCount
    }

    private fun stampLabelOnPage(
        doc: PDDocument,
        page: PDPage,
        font: PDFont,
        fontSize: Float,
        label: String,
        position: Position,
    ) {
        val box: PDRectangle = page.cropBox ?: page.mediaBox ?: PDRectangle.A4
        val rot = ((page.rotation % 360) + 360) % 360
        val visW = if (rot == 90 || rot == 270) box.height else box.width
        val visH = if (rot == 90 || rot == 270) box.width else box.height
        val marginX = (visW * 0.06f).coerceIn(20f, 44f)
        val marginY = (visH * 0.045f).coerceIn(16f, 36f)
        val textWidth = runCatching { font.getStringWidth(label) / 1000f * fontSize }
            .getOrDefault(label.length * fontSize * 0.55f)

        // Compute coordinates in upright visual space (origin bottom-left of visible page)
        val vx = when (position) {
            Position.TOP_LEFT, Position.BOTTOM_LEFT -> marginX
            Position.TOP_CENTER, Position.BOTTOM_CENTER -> ((visW - textWidth) / 2f).coerceAtLeast(marginX)
            Position.TOP_RIGHT, Position.BOTTOM_RIGHT -> (visW - marginX - textWidth).coerceAtLeast(marginX)
        }
        val vy = when (position) {
            Position.TOP_LEFT, Position.TOP_CENTER, Position.TOP_RIGHT -> (visH - marginY - fontSize).coerceAtLeast(marginY)
            Position.BOTTOM_LEFT, Position.BOTTOM_CENTER, Position.BOTTOM_RIGHT -> marginY
        }

        PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
            cs.saveGraphicsState()
            // Map upright visual coordinates onto the page's cropBox respecting /Rotate
            val m = when (rot) {
                90 -> Matrix(0f, 1f, -1f, 0f, box.lowerLeftX + box.width, box.lowerLeftY)
                180 -> Matrix(-1f, 0f, 0f, -1f, box.lowerLeftX + box.width, box.lowerLeftY + box.height)
                270 -> Matrix(0f, -1f, 1f, 0f, box.lowerLeftX, box.lowerLeftY + box.height)
                else -> Matrix(1f, 0f, 0f, 1f, box.lowerLeftX, box.lowerLeftY)
            }
            cs.transform(m)
            cs.setNonStrokingColor(30f / 255f, 30f / 255f, 30f / 255f)
            cs.beginText()
            cs.setFont(font, fontSize)
            cs.newLineAtOffset(vx, vy)
            cs.showText(label)
            cs.endText()
            cs.restoreGraphicsState()
        }
    }
}
