package io.github.syedmsidsm.smscanner.domain.optimize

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
import com.tom_roush.pdfbox.pdmodel.graphics.state.RenderingMode
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.util.Matrix
import io.github.syedmsidsm.smscanner.R
import io.github.syedmsidsm.smscanner.data.settings.OcrLanguage
import io.github.syedmsidsm.smscanner.di.AppContainer
import io.github.syedmsidsm.smscanner.domain.edittools.EditToolsRunner
import io.github.syedmsidsm.smscanner.domain.ocr.OcrWord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 24.3 Make searchable engine (SPEC Block 24.3, 08 Board 31).
 * Reads image-only pages of any PDF offline and adds an invisible (`RenderingMode.NEITHER`)
 * word-positioned text layer without altering the pictures. Pages that already have text are skipped and counted.
 */
object MakeSearchableEngine {

    data class SearchableResult(
        val totalPages: Int,
        val pagesMadeSearchable: Int,
        val pagesAlreadyHadText: Int,
        val totalWordsEmbedded: Int,
    )

    /** Returns true when a PDF page already carries meaningful searchable text (skip OCR). */
    fun hasMeaningfulEmbeddedText(rawPageText: String): Boolean {
        val alphaNum = rawPageText.count { it.isLetterOrDigit() }
        return alphaNum >= 12
    }

    /**
     * Runs offline OCR on every page of [inputPdf] that lacks embedded text and embeds the invisible
     * text layer onto [outputPdf]. Original pictures and existing text pages remain untouched.
     */
    suspend fun makeSearchable(
        context: Context,
        container: AppContainer,
        inputPdf: File,
        outputPdf: File,
        languages: Set<OcrLanguage>,
        onProgress: (currentPage: Int, totalPages: Int) -> Unit = { _, _ -> },
    ): SearchableResult = withContext(Dispatchers.IO) {
        PDFBoxResourceLoader.init(context.applicationContext)
        val activeLangs = languages.ifEmpty { setOf(OcrLanguage.ENGLISH) }
        makeSearchableWithOcrProvider(
            context = context,
            inputPdf = inputPdf,
            outputPdf = outputPdf,
            onProgress = onProgress,
            recognizePage = { pageIdx ->
                val bmp = EditToolsRunner.renderPdfPagePreview(inputPdf, pageIdx, maxWidthPx = 2000)
                    ?: return@makeSearchableWithOcrProvider null
                try {
                    val res = container.ocrCoordinator.recognize(bmp, activeLangs)
                    Triple(bmp.width, bmp.height, res.words)
                } finally {
                    bmp.recycle()
                }
            },
        )
    }

    /**
     * Core engine with injectable [recognizePage] so JVM unit tests can test skipping already-searchable
     * pages and verifying invisible embedded text via `PDFTextStripper` without Android Bitmaps.
     */
    suspend fun makeSearchableWithOcrProvider(
        context: Context?,
        inputPdf: File,
        outputPdf: File,
        onProgress: (currentPage: Int, totalPages: Int) -> Unit = { _, _ -> },
        recognizePage: suspend (zeroBasedPageIdx: Int) -> Triple<Int, Int, List<OcrWord>>?,
    ): SearchableResult = withContext(Dispatchers.IO) {
        if (context != null) PDFBoxResourceLoader.init(context.applicationContext)
        outputPdf.parentFile?.mkdirs()

        var totalPages = 0
        var addedPages = 0
        var skippedPages = 0
        var totalWords = 0

        PDDocument.load(inputPdf).use { doc ->
            totalPages = doc.numberOfPages
            val latinFont = loadFont(context, doc, R.font.roboto_regular, "roboto_regular.ttf") ?: PDType1Font.HELVETICA
            val arabicFont = loadFont(context, doc, R.font.noto_naskh_arabic_regular, "noto_naskh_arabic_regular.ttf")
            val kannadaFont = loadFont(context, doc, R.font.noto_sans_kannada_regular, "noto_sans_kannada_regular.ttf")

            for (idx in 0 until totalPages) {
                coroutineContext.ensureActive()
                onProgress(idx + 1, totalPages.coerceAtLeast(1))

                val existingText = runCatching {
                    PDFTextStripper().apply {
                        startPage = idx + 1
                        endPage = idx + 1
                    }.getText(doc)
                }.getOrDefault("")

                if (hasMeaningfulEmbeddedText(existingText)) {
                    skippedPages++
                    continue
                }

                val ocr = recognizePage(idx)
                if (ocr != null && ocr.third.isNotEmpty()) {
                    val (imgW, imgH, words) = ocr
                    embedInvisibleWordsOnPage(
                        doc = doc,
                        page = doc.getPage(idx),
                        imgW = imgW,
                        imgH = imgH,
                        words = words,
                        latinFont = latinFont,
                        arabicFont = arabicFont,
                        kannadaFont = kannadaFont,
                    )
                    addedPages++
                    totalWords += words.size
                }
            }
            doc.save(outputPdf)
        }

        SearchableResult(
            totalPages = totalPages,
            pagesMadeSearchable = addedPages,
            pagesAlreadyHadText = skippedPages,
            totalWordsEmbedded = totalWords,
        )
    }

    private fun embedInvisibleWordsOnPage(
        doc: PDDocument,
        page: PDPage,
        imgW: Int,
        imgH: Int,
        words: List<OcrWord>,
        latinFont: PDFont,
        arabicFont: PDFont?,
        kannadaFont: PDFont?,
    ) {
        val box: PDRectangle = page.cropBox ?: page.mediaBox ?: PDRectangle.A4
        val rot = ((page.rotation % 360) + 360) % 360
        val visW = if (rot == 90 || rot == 270) box.height else box.width
        val visH = if (rot == 90 || rot == 270) box.width else box.height
        val safeW = imgW.coerceAtLeast(1).toFloat()
        val safeH = imgH.coerceAtLeast(1).toFloat()

        PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
            cs.saveGraphicsState()
            val upright = when (rot) {
                90 -> Matrix(0f, 1f, -1f, 0f, box.lowerLeftX + box.width, box.lowerLeftY)
                180 -> Matrix(-1f, 0f, 0f, -1f, box.lowerLeftX + box.width, box.lowerLeftY + box.height)
                270 -> Matrix(0f, -1f, 1f, 0f, box.lowerLeftX, box.lowerLeftY + box.height)
                else -> Matrix(1f, 0f, 0f, 1f, box.lowerLeftX, box.lowerLeftY)
            }
            cs.transform(upright)
            cs.setRenderingMode(RenderingMode.NEITHER)

            for (w in words) {
                val clean = w.text.replace(Regex("[\\r\\n\\t]"), " ").trim()
                if (clean.isEmpty()) continue
                val font = pickFont(clean, latinFont, arabicFont, kannadaFont)
                val boxH = ((w.bottom - w.top).coerceAtLeast(4) / safeH) * visH
                val fontSize = (boxH * 0.85f).coerceIn(4f, 72f)
                val pdfX = (w.left / safeW) * visW
                val pdfY = visH - (w.bottom / safeH) * visH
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
