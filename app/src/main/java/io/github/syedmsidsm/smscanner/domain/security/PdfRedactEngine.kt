package io.github.syedmsidsm.smscanner.domain.security

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDFont
import com.tom_roush.pdfbox.pdmodel.font.PDType0Font
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.tom_roush.pdfbox.pdmodel.graphics.state.RenderingMode
import io.github.syedmsidsm.smscanner.R
import io.github.syedmsidsm.smscanner.domain.convertfrom.ExtractedWord
import io.github.syedmsidsm.smscanner.domain.edittools.EditToolsRunner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * 25.4 Redact engine (SPEC Block 25.4, 08 Boards 34–35).
 * Permanently destroys redacted regions on a copy:
 * - Renders each page containing redactions into pixels, burns solid opaque black boxes into the bitmap,
 *   and replaces the PDF page with a brand-new raster-only page so ZERO original text operators,
 *   hidden vector layers, or pixels survive underneath.
 * - Re-embeds ONLY surviving (non-intersecting) words so unredacted text stays searchable while
 *   redacted words cannot be found or copied in any PDF viewer.
 * - Pages with no redaction boxes are copied verbatim.
 */
object PdfRedactEngine {

    /** Normalized [0..1] upright page coordinates. */
    data class RedactionBox(
        val id: String = UUID.randomUUID().toString(),
        val pageIndex: Int,
        val left: Float,
        val top: Float,
        val right: Float,
        val bottom: Float,
    ) {
        fun normalized(): RedactionBox {
            val l = min(left, right).coerceIn(0f, 1f)
            val r = max(left, right).coerceIn(0f, 1f)
            val t = min(top, bottom).coerceIn(0f, 1f)
            val b = max(top, bottom).coerceIn(0f, 1f)
            return copy(left = l, top = t, right = r, bottom = b)
        }

        fun intersectsNormalized(
            otherLeft: Float,
            otherTop: Float,
            otherRight: Float,
            otherBottom: Float,
            margin: Float = 0.004f,
        ): Boolean {
            val a = normalized()
            return (a.left - margin) < otherRight &&
                (a.right + margin) > otherLeft &&
                (a.top - margin) < otherBottom &&
                (a.bottom + margin) > otherTop
        }
    }

    data class RedactResult(
        val totalPages: Int,
        val redactedPageCount: Int,
        val totalBoxesApplied: Int,
        val removedWordCount: Int,
    )

    /**
     * For MARK TEXT mode: snaps a user drag rectangle (normalized 0..1) to whole words on the page,
     * grouping words on the same line into tight black redaction boxes.
     * Falls back to a direct box over the drag area if the page has no word coordinates under the drag.
     */
    fun snapDragToWordBoxes(
        pageIndex: Int,
        words: List<ExtractedWord>,
        pageWidth: Float,
        pageHeight: Float,
        dragLeft: Float,
        dragTop: Float,
        dragRight: Float,
        dragBottom: Float,
    ): List<RedactionBox> {
        val dl = min(dragLeft, dragRight).coerceIn(0f, 1f)
        val dr = max(dragLeft, dragRight).coerceIn(0f, 1f)
        val dt = min(dragTop, dragBottom).coerceIn(0f, 1f)
        val db = max(dragTop, dragBottom).coerceIn(0f, 1f)

        val safeW = pageWidth.coerceAtLeast(1f)
        val safeH = pageHeight.coerceAtLeast(1f)

        val hit = words.filter { w ->
            val wl = (w.x0 / safeW).coerceIn(0f, 1f)
            val wr = (w.x1 / safeW).coerceIn(0f, 1f)
            val wt = (w.y0 / safeH).coerceIn(0f, 1f)
            val wb = (w.y1 / safeH).coerceIn(0f, 1f)
            dl <= wr + 0.005f && dr >= wl - 0.005f && dt <= wb + 0.005f && db >= wt - 0.005f
        }
        if (hit.isEmpty()) {
            if ((dr - dl) < 0.015f || (db - dt) < 0.01f) return emptyList()
            return listOf(RedactionBox(pageIndex = pageIndex, left = dl, top = dt, right = dr, bottom = db))
        }

        // Cluster hit words by line (vertical center tolerance)
        val sorted = hit.sortedWith(compareBy<ExtractedWord> { it.y0 }.thenBy { it.x0 })
        val lines = mutableListOf<MutableList<ExtractedWord>>()
        for (w in sorted) {
            val wMid = (w.y0 + w.y1) * 0.5f
            val wH = (w.y1 - w.y0).coerceAtLeast(6f)
            val existing = lines.firstOrNull { line ->
                val ref = line.first()
                val refMid = (ref.y0 + ref.y1) * 0.5f
                abs(wMid - refMid) <= max(wH, ref.y1 - ref.y0) * 0.65f
            }
            if (existing != null) existing.add(w) else lines.add(mutableListOf(w))
        }

        val padX = 0.004f
        val padY = 0.003f
        return lines.map { line ->
            val l = (line.minOf { it.x0 } / safeW - padX).coerceIn(0f, 1f)
            val r = (line.maxOf { it.x1 } / safeW + padX).coerceIn(0f, 1f)
            val t = (line.minOf { it.y0 } / safeH - padY).coerceIn(0f, 1f)
            val b = (line.maxOf { it.y1 } / safeH + padY).coerceIn(0f, 1f)
            RedactionBox(pageIndex = pageIndex, left = l, top = t, right = r, bottom = b)
        }
    }

    /** Filters out any [ExtractedWord] touched by any redaction box on that page. */
    fun filterSurvivingWords(
        words: List<ExtractedWord>,
        pageWidth: Float,
        pageHeight: Float,
        boxes: List<RedactionBox>,
    ): Pair<List<ExtractedWord>, Int> {
        if (boxes.isEmpty() || words.isEmpty()) return words to 0
        val safeW = pageWidth.coerceAtLeast(1f)
        val safeH = pageHeight.coerceAtLeast(1f)
        val surviving = ArrayList<ExtractedWord>(words.size)
        var removed = 0
        for (w in words) {
            val wl = (w.x0 / safeW).coerceIn(0f, 1f)
            val wr = (w.x1 / safeW).coerceIn(0f, 1f)
            val wt = (w.y0 / safeH).coerceIn(0f, 1f)
            val wb = (w.y1 / safeH).coerceIn(0f, 1f)
            val hit = boxes.any { it.intersectsNormalized(wl, wt, wr, wb, margin = 0.006f) }
            if (hit) removed++ else surviving.add(w)
        }
        return surviving to removed
    }

    /**
     * Permanently redacts [inputPdf] onto [outputPdf].
     * On Android, renders redacted pages via `PdfRenderer` at 2200 px, burns solid black rectangles
     * into the raster pixels, replaces the page with a raster-only page, and optionally re-embeds
     * only the surviving non-redacted words.
     */
    suspend fun redactPdf(
        context: Context,
        inputPdf: File,
        outputPdf: File,
        boxesByPage: Map<Int, List<RedactionBox>>,
        wordsByPage: Map<Int, Triple<Float, Float, List<ExtractedWord>>> = emptyMap(),
        onProgress: (currentPage: Int, totalPages: Int) -> Unit = { _, _ -> },
    ): RedactResult = redactPdfWithRasterizer(
        context = context,
        inputPdf = inputPdf,
        outputPdf = outputPdf,
        boxesByPage = boxesByPage,
        wordsByPage = wordsByPage,
        rasterizeAndBurn = { pageIdx, boxes ->
            val bmp = EditToolsRunner.renderPdfPagePreview(inputPdf, pageIdx, maxWidthPx = 2200)
                ?: error("Could not render page ${pageIdx + 1} for redaction")
            try {
                burnBlackBoxesIntoBitmap(bmp, boxes)
                val baos = ByteArrayOutputStream()
                bmp.compress(Bitmap.CompressFormat.JPEG, 90, baos)
                baos.toByteArray()
            } finally {
                bmp.recycle()
            }
        },
        onProgress = onProgress,
    )

    /**
     * Core destructive redaction engine with injectable [rasterizeAndBurn] so JVM tests can
     * verify that redacted pages contain ZERO surviving hidden text operators from the original PDF.
     */
    suspend fun redactPdfWithRasterizer(
        context: Context?,
        inputPdf: File,
        outputPdf: File,
        boxesByPage: Map<Int, List<RedactionBox>>,
        wordsByPage: Map<Int, Triple<Float, Float, List<ExtractedWord>>> = emptyMap(),
        rasterizeAndBurn: suspend (pageIdx: Int, boxes: List<RedactionBox>) -> ByteArray,
        onProgress: (currentPage: Int, totalPages: Int) -> Unit = { _, _ -> },
    ): RedactResult = withContext(Dispatchers.IO) {
        if (context != null) PDFBoxResourceLoader.init(context.applicationContext)
        outputPdf.parentFile?.mkdirs()

        var totalPages = 0
        var redactedPages = 0
        var totalBoxes = 0
        var removedWords = 0

        PDDocument.load(inputPdf).use { src ->
            totalPages = src.numberOfPages
            PDDocument().use { dst ->
                val latinFont = loadFont(context, dst, R.font.roboto_regular, "roboto_regular.ttf") ?: PDType1Font.HELVETICA
                val arabicFont = loadFont(context, dst, R.font.noto_naskh_arabic_regular, "noto_naskh_arabic_regular.ttf")
                val kannadaFont = loadFont(context, dst, R.font.noto_sans_kannada_regular, "noto_sans_kannada_regular.ttf")

                for (idx in 0 until src.numberOfPages) {
                    coroutineContext.ensureActive()
                    onProgress(idx + 1, totalPages.coerceAtLeast(1))

                    val boxes = boxesByPage[idx].orEmpty().map { it.normalized() }
                        .filter { (it.right - it.left) > 0.002f && (it.bottom - it.top) > 0.002f }
                    val srcPage = src.getPage(idx)

                    if (boxes.isEmpty()) {
                        dst.importPage(srcPage)
                        continue
                    }

                    // Truly destructive path: replace the entire PDF page with burned pixels ONLY
                    val crop = srcPage.cropBox ?: srcPage.mediaBox ?: PDRectangle.A4
                    val rot = ((srcPage.rotation % 360) + 360) % 360
                    val visW = if (rot == 90 || rot == 270) crop.height else crop.width
                    val visH = if (rot == 90 || rot == 270) crop.width else crop.height

                    val burnedBytes = rasterizeAndBurn(idx, boxes)
                    val newPage = PDPage(PDRectangle(visW, visH))
                    dst.addPage(newPage)

                    val pdImg = PDImageXObject.createFromByteArray(dst, burnedBytes, "redacted_p$idx.jpg")
                    PDPageContentStream(dst, newPage).use { cs ->
                        cs.drawImage(pdImg, 0f, 0f, visW, visH)

                        // Re-embed ONLY words that were NOT touched by any redaction box
                        val pageWordTriple = wordsByPage[idx]
                        if (pageWordTriple != null && pageWordTriple.third.isNotEmpty()) {
                            val (pw, ph, allWords) = pageWordTriple
                            val (surviving, removed) = filterSurvivingWords(allWords, pw, ph, boxes)
                            removedWords += removed
                            val safeW = pw.coerceAtLeast(1f)
                            val safeH = ph.coerceAtLeast(1f)
                            if (surviving.isNotEmpty()) {
                                cs.saveGraphicsState()
                                cs.setRenderingMode(RenderingMode.NEITHER)
                                for (w in surviving) {
                                    val clean = w.text.replace(Regex("[\\r\\n\\t]"), " ").trim()
                                    if (clean.isEmpty()) continue
                                    val font = pickFont(clean, latinFont, arabicFont, kannadaFont)
                                    val boxH = ((w.y1 - w.y0).coerceAtLeast(4f) / safeH) * visH
                                    val fontSize = (boxH * 0.85f).coerceIn(4f, 72f)
                                    val pdfX = (w.x0 / safeW) * visW
                                    val pdfY = visH - (w.y1 / safeH) * visH
                                    runCatching {
                                        cs.beginText()
                                        cs.setFont(font, fontSize)
                                        cs.newLineAtOffset(pdfX, pdfY)
                                        cs.showText("$clean ")
                                        cs.endText()
                                    }
                                }
                                cs.restoreGraphicsState()
                            }
                        }
                    }

                    redactedPages++
                    totalBoxes += boxes.size
                }
                dst.save(outputPdf)
            }
        }

        RedactResult(
            totalPages = totalPages,
            redactedPageCount = redactedPages,
            totalBoxesApplied = totalBoxes,
            removedWordCount = removedWords,
        )
    }

    /** Burns opaque black boxes directly into [bitmap] pixels (mutates in place). */
    fun burnBlackBoxesIntoBitmap(bitmap: Bitmap, boxes: List<RedactionBox>) {
        val canvas = Canvas(bitmap)
        val paint = Paint().apply {
            color = Color.BLACK
            style = Paint.Style.FILL
            isAntiAlias = false
        }
        val w = bitmap.width.toFloat()
        val h = bitmap.height.toFloat()
        for (raw in boxes) {
            val b = raw.normalized()
            val l = (b.left * w - 2f).coerceIn(0f, w)
            val t = (b.top * h - 2f).coerceIn(0f, h)
            val r = (b.right * w + 2f).coerceIn(0f, w)
            val bt = (b.bottom * h + 2f).coerceIn(0f, h)
            canvas.drawRect(l, t, r, bt, paint)
        }
    }

    @SuppressLint("ResourceType")
    private fun loadFont(context: Context?, doc: PDDocument, fontRes: Int, jvmFileName: String): PDFont? {
        if (context != null) {
            return runCatching {
                context.resources.openRawResource(fontRes).use { PDType0Font.load(doc, it, true) }
            }.getOrNull()
        }
        val f = listOf(File("src/main/res/font/$jvmFileName"), File("app/src/main/res/font/$jvmFileName"))
            .firstOrNull { it.exists() } ?: return null
        return runCatching {
            com.tom_roush.pdfbox.pdmodel.font.PDTrueTypeFont.load(
                doc,
                f,
                com.tom_roush.pdfbox.pdmodel.font.encoding.WinAnsiEncoding.INSTANCE,
            )
        }.getOrNull()
    }

    private fun pickFont(word: String, latin: PDFont, arabic: PDFont?, kannada: PDFont?): PDFont {
        for (ch in word) {
            val code = ch.code
            if (code in 0x0C80..0x0CFF && kannada != null) return kannada
            if ((code in 0x0600..0x06FF || code in 0x0750..0x077F) && arabic != null) return arabic
        }
        return latin
    }
}
