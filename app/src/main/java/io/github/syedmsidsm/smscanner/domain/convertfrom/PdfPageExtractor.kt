package io.github.syedmsidsm.smscanner.domain.convertfrom

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import io.github.syedmsidsm.smscanner.di.AppContainer
import io.github.syedmsidsm.smscanner.domain.ocr.OcrWordStore
import io.github.syedmsidsm.smscanner.domain.scan.ImageOrientation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Shared input source for all Block 22 Convert-from-PDF tools:
 * either an SMscanner document (Room pages + OCR text/word boxes) or an unlocked phone PDF file.
 */
sealed class ConvertFromSource {
    abstract val displayName: String
    abstract val pageCount: Int
    abstract val sizeBytes: Long
    abstract val isScanned: Boolean

    data class SmscannerDoc(
        val docId: String,
        override val displayName: String,
        override val pageCount: Int,
        override val sizeBytes: Long,
        val languageHint: String? = null,
    ) : ConvertFromSource() {
        override val isScanned: Boolean = true
    }

    data class PhonePdf(
        val pdfFile: File,
        override val displayName: String,
        override val pageCount: Int,
        override val sizeBytes: Long,
    ) : ConvertFromSource() {
        override val isScanned: Boolean = false
    }
}

data class ExtractedWord(
    val text: String,
    val x0: Float,
    val y0: Float,
    val x1: Float,
    val y1: Float,
    val fontSize: Float = 12f,
    val isBold: Boolean = false,
)

data class ExtractedLine(
    val text: String,
    val x0: Float,
    val y0: Float,
    val fontSize: Float,
    val isBold: Boolean,
    val words: List<ExtractedWord>,
)

data class ExtractedPage(
    val pageIndex: Int,
    val width: Float,
    val height: Float,
    val lines: List<ExtractedLine>,
    val plainText: String,
    val isScanned: Boolean,
)

/**
 * Extracts text lines, word coordinates, font sizes, and rendered bitmaps uniformly
 * from SMscanner documents and phone PDF files (SPEC Block 22).
 */
object PdfPageExtractor {

    /**
     * Extracts structured lines + word boxes for [selectedPages] (0-based; empty = all pages).
     * For SMscanner docs, reads saved OCR text/word boxes (running offline OCR on the fly if missing).
     * For phone PDFs, extracts native PDF text + font sizes/coordinates with PdfBox, falling back
     * to offline OCR if a page has no embedded text layer.
     */
    suspend fun extractPages(
        context: Context,
        container: AppContainer,
        source: ConvertFromSource,
        selectedPages: Set<Int> = emptySet(),
        runOcrIfMissing: Boolean = true,
    ): List<ExtractedPage> = withContext(Dispatchers.IO) {
        when (source) {
            is ConvertFromSource.SmscannerDoc -> extractFromSmscannerDoc(context, container, source, selectedPages, runOcrIfMissing)
            is ConvertFromSource.PhonePdf -> extractFromPhonePdf(context, container, source, selectedPages, runOcrIfMissing)
        }
    }

    /** Renders a single 0-based page to an RGB Bitmap at [maxSidePx]. Caller must recycle. */
    suspend fun renderPageBitmap(
        container: AppContainer,
        source: ConvertFromSource,
        pageIndex: Int,
        maxSidePx: Int,
    ): Bitmap? = withContext(Dispatchers.IO) {
        when (source) {
            is ConvertFromSource.SmscannerDoc -> {
                val pages = container.database.pageDao().getPages(source.docId)
                val p = pages.getOrNull(pageIndex) ?: return@withContext null
                val f = container.fileStore.resolve(p.renderedPath)
                if (!f.exists()) return@withContext null
                ImageOrientation.decodeThumbnail(f, maxSidePx = maxSidePx)
            }
            is ConvertFromSource.PhonePdf -> renderPdfPageBitmap(source.pdfFile, pageIndex, maxSidePx)
        }
    }

    fun renderPdfPageBitmap(pdfFile: File, pageIndex: Int, maxSidePx: Int): Bitmap? {
        if (!pdfFile.exists() || pdfFile.length() == 0L) return null
        return runCatching {
            ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (pageIndex !in 0 until renderer.pageCount) return@runCatching null
                    renderer.openPage(pageIndex).use { page ->
                        val scale = (maxSidePx.toFloat() / maxOf(page.width, page.height).coerceAtLeast(1))
                            .coerceIn(0.5f, 4f)
                        val bw = (page.width * scale).roundToInt().coerceAtLeast(100)
                        val bh = (page.height * scale).roundToInt().coerceAtLeast(100)
                        val bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
                        Canvas(bmp).drawColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bmp
                    }
                }
            }
        }.getOrNull()
    }

    private suspend fun extractFromSmscannerDoc(
        context: Context,
        container: AppContainer,
        source: ConvertFromSource.SmscannerDoc,
        selectedPages: Set<Int>,
        runOcrIfMissing: Boolean,
    ): List<ExtractedPage> {
        // 1. For imported/converted PDFs (kind == IMPORT_PDF), prefer the crisp native embedded text layer
        // inside fileStore.pdfFile(docId) before falling back to OCR, so text is 100% exact and never garbled!
        val docEntity = container.database.documentDao().getById(source.docId)
        val storedPdf = container.fileStore.pdfFile(source.docId)
        if (docEntity?.kind == "IMPORT_PDF" && storedPdf.exists() && storedPdf.length() > 0L) {
            val nativePages = runCatching {
                extractFromPhonePdf(
                    context = context,
                    container = container,
                    source = ConvertFromSource.PhonePdf(
                        pdfFile = storedPdf,
                        displayName = source.displayName,
                        pageCount = source.pageCount,
                        sizeBytes = storedPdf.length(),
                    ),
                    selectedPages = selectedPages,
                    runOcrIfMissing = false,
                )
            }.getOrNull()
            if (nativePages != null && nativePages.any { it.plainText.isNotBlank() && !looksLikeHallucinatedOcr(it.plainText) }) {
                return nativePages
            }
        }

        val pages = container.database.pageDao().getPages(source.docId)
        val settings = container.settingsRepository.settings.first()
        val result = ArrayList<ExtractedPage>()
        for ((idx, page) in pages.withIndex()) {
            if (selectedPages.isNotEmpty() && idx !in selectedPages) continue
            val wordsFile = page.ocrWordsPath?.let { container.fileStore.resolve(it) }
            val ocrData = wordsFile?.let { OcrWordStore.load(it) }

            var words = ocrData?.words?.map { w ->
                ExtractedWord(
                    text = w.text,
                    x0 = w.left.toFloat(),
                    y0 = w.top.toFloat(),
                    x1 = w.right.toFloat(),
                    y1 = w.bottom.toFloat(),
                    fontSize = (w.bottom - w.top).coerceAtLeast(8).toFloat(),
                )
            }.orEmpty()
            var pageW = (ocrData?.imageWidth ?: page.widthPx).coerceAtLeast(100).toFloat()
            var pageH = (ocrData?.imageHeight ?: page.heightPx).coerceAtLeast(100).toFloat()
            var plainText = page.ocrText.orEmpty().trim()

            // Re-run OCR if text is missing OR looks like stale Tesseract Arabic/Urdu digit hallucination
            val needsFreshOcr = (plainText.isEmpty() && words.isEmpty()) || looksLikeHallucinatedOcr(plainText)
            if (needsFreshOcr && runOcrIfMissing) {
                val rf = container.fileStore.resolve(page.renderedPath)
                val bmp = if (rf.exists()) ImageOrientation.decodeThumbnail(rf, 2000) else null
                if (bmp != null) {
                    try {
                        pageW = bmp.width.toFloat()
                        pageH = bmp.height.toFloat()
                        // Always include English in cross-check so English scans never turn into Urdu garbage
                        val langs = settings.ocrLanguages + io.github.syedmsidsm.smscanner.data.settings.OcrLanguage.ENGLISH
                        val res = runCatching {
                            container.ocrCoordinator.recognize(bmp, langs)
                        }.getOrNull()
                        if (res != null && res.text.isNotBlank()) {
                            plainText = res.text.trim()
                            words = res.words.map { w ->
                                ExtractedWord(
                                    text = w.text,
                                    x0 = w.left.toFloat(),
                                    y0 = w.top.toFloat(),
                                    x1 = w.right.toFloat(),
                                    y1 = w.bottom.toFloat(),
                                    fontSize = (w.bottom - w.top).coerceAtLeast(8).toFloat(),
                                )
                            }
                        }
                    } finally {
                        bmp.recycle()
                    }
                }
            }

            val lines = if (words.isNotEmpty()) {
                clusterWordsIntoLines(words)
            } else {
                linesFromPlainText(plainText)
            }
            if (plainText.isEmpty() && lines.isNotEmpty()) {
                plainText = lines.joinToString("\n") { it.text }
            }
            result.add(
                ExtractedPage(
                    pageIndex = idx,
                    width = pageW,
                    height = pageH,
                    lines = lines,
                    plainText = plainText,
                    isScanned = true,
                ),
            )
        }
        return result
    }

    /** Delegates to [io.github.syedmsidsm.smscanner.domain.ocr.OcrCoordinator.looksLikeHallucinatedOcr]. */
    internal fun looksLikeHallucinatedOcr(text: String): Boolean =
        io.github.syedmsidsm.smscanner.domain.ocr.OcrCoordinator.looksLikeHallucinatedOcr(text)

    private suspend fun extractFromPhonePdf(
        context: Context,
        container: AppContainer,
        source: ConvertFromSource.PhonePdf,
        selectedPages: Set<Int>,
        runOcrIfMissing: Boolean,
    ): List<ExtractedPage> {
        val settings = container.settingsRepository.settings.first()
        val result = ArrayList<ExtractedPage>()
        PDDocument.load(source.pdfFile).use { doc ->
            val total = doc.numberOfPages
            for (idx in 0 until total) {
                if (selectedPages.isNotEmpty() && idx !in selectedPages) continue
                val pdPage = doc.getPage(idx)
                val mediaBox = pdPage.mediaBox
                val pageW = (mediaBox?.width ?: 595f).coerceAtLeast(100f)
                val pageH = (mediaBox?.height ?: 842f).coerceAtLeast(100f)

                val capturedWords = mutableListOf<ExtractedWord>()
                val stripper = object : PDFTextStripper() {
                    override fun writeString(text: String?, textPositions: MutableList<TextPosition>?) {
                        if (textPositions.isNullOrEmpty()) return
                        // Split runs into word tokens by whitespace while preserving exact glyph bounds
                        var cur = StringBuilder()
                        var wx0 = Float.MAX_VALUE
                        var wy0 = Float.MAX_VALUE
                        var wx1 = Float.MIN_VALUE
                        var wy1 = Float.MIN_VALUE
                        var fontSizeSum = 0f
                        var count = 0
                        var bold = false

                        fun flush() {
                            val token = cur.toString().trim()
                            if (token.isNotEmpty() && count > 0) {
                                capturedWords.add(
                                    ExtractedWord(
                                        text = token,
                                        x0 = wx0,
                                        y0 = wy0,
                                        x1 = wx1,
                                        y1 = wy1,
                                        fontSize = (fontSizeSum / count).coerceAtLeast(6f),
                                        isBold = bold,
                                    ),
                                )
                            }
                            cur = StringBuilder()
                            wx0 = Float.MAX_VALUE
                            wy0 = Float.MAX_VALUE
                            wx1 = Float.MIN_VALUE
                            wy1 = Float.MIN_VALUE
                            fontSizeSum = 0f
                            count = 0
                            bold = false
                        }

                        var prevEndX = Float.NaN
                        for (tp in textPositions) {
                            val ch = tp.unicode.orEmpty()
                            if (ch.isBlank()) {
                                flush()
                                prevEndX = Float.NaN
                                continue
                            }
                            val x = tp.xDirAdj
                            val y = tp.yDirAdj
                            val w = tp.widthDirAdj.coerceAtLeast(1f)
                            val h = tp.heightDir.coerceAtLeast(tp.fontSizeInPt.coerceAtLeast(6f))
                            // Large horizontal gap inside one writeString chunk starts a new word/cell
                            if (!prevEndX.isNaN() && x - prevEndX > (tp.widthOfSpace.takeIf { it > 0f } ?: (h * 0.35f)) * 0.85f) {
                                flush()
                            }
                            cur.append(ch)
                            if (x < wx0) wx0 = x
                            if (y - h < wy0) wy0 = (y - h).coerceAtLeast(0f)
                            if (x + w > wx1) wx1 = x + w
                            if (y > wy1) wy1 = y
                            fontSizeSum += tp.fontSizeInPt.takeIf { it > 1f } ?: h
                            count++
                            val fontName = tp.font?.name.orEmpty()
                            if (fontName.contains("Bold", ignoreCase = true) || fontName.contains("Heavy", ignoreCase = true)) {
                                bold = true
                            }
                            prevEndX = x + w
                        }
                        flush()
                    }
                }
                stripper.sortByPosition = true
                stripper.startPage = idx + 1
                stripper.endPage = idx + 1
                val rawStrip = runCatching { stripper.getText(doc) }.getOrDefault("").trim()

                var words: List<ExtractedWord> = capturedWords
                var plainText = rawStrip
                var scannedPage = false

                if (words.isEmpty() && plainText.isBlank() && runOcrIfMissing) {
                    scannedPage = true
                    val bmp = renderPdfPageBitmap(source.pdfFile, idx, 2000)
                    if (bmp != null) {
                        try {
                            val res = runCatching {
                                container.ocrCoordinator.recognize(bmp, settings.ocrLanguages)
                            }.getOrNull()
                            if (res != null) {
                                plainText = res.text.trim()
                                words = res.words.map { w ->
                                    ExtractedWord(
                                        text = w.text,
                                        x0 = w.left.toFloat(),
                                        y0 = w.top.toFloat(),
                                        x1 = w.right.toFloat(),
                                        y1 = w.bottom.toFloat(),
                                        fontSize = (w.bottom - w.top).coerceAtLeast(8).toFloat(),
                                    )
                                }
                            }
                        } finally {
                            bmp.recycle()
                        }
                    }
                }

                val lines = if (words.isNotEmpty()) {
                    clusterWordsIntoLines(words)
                } else {
                    linesFromPlainText(plainText)
                }
                if (plainText.isEmpty() && lines.isNotEmpty()) {
                    plainText = lines.joinToString("\n") { it.text }
                }
                result.add(
                    ExtractedPage(
                        pageIndex = idx,
                        width = pageW,
                        height = pageH,
                        lines = lines,
                        plainText = plainText,
                        isScanned = scannedPage,
                    ),
                )
            }
        }
        return result
    }

    /** Groups positioned words into reading-order horizontal lines by Y proximity. */
    fun clusterWordsIntoLines(words: List<ExtractedWord>): List<ExtractedLine> {
        if (words.isEmpty()) return emptyList()
        val sorted = words.sortedWith(compareBy<ExtractedWord> { (it.y0 + it.y1) * 0.5f }.thenBy { it.x0 })
        val groups = mutableListOf<MutableList<ExtractedWord>>()
        val groupMidY = mutableListOf<Float>()
        val groupHeight = mutableListOf<Float>()

        for (w in sorted) {
            val midY = (w.y0 + w.y1) * 0.5f
            val h = (w.y1 - w.y0).coerceAtLeast(w.fontSize).coerceAtLeast(6f)
            var matched = -1
            for (i in groups.indices.reversed()) {
                val tol = maxOf(groupHeight[i], h) * 0.55f
                if (abs(midY - groupMidY[i]) <= tol) {
                    matched = i
                    break
                }
                if (midY - groupMidY[i] > tol * 3f) break
            }
            if (matched >= 0) {
                groups[matched].add(w)
                val g = groups[matched]
                groupMidY[matched] = g.map { (it.y0 + it.y1) * 0.5f }.average().toFloat()
                groupHeight[matched] = maxOf(groupHeight[matched], h)
            } else {
                groups.add(mutableListOf(w))
                groupMidY.add(midY)
                groupHeight.add(h)
            }
        }

        return groups.map { lineWords ->
            val ordered = lineWords.sortedBy { it.x0 }
            val text = ordered.joinToString(" ") { it.text }.trim()
            val avgFont = ordered.map { it.fontSize }.average().toFloat()
            val bold = ordered.count { it.isBold } > ordered.size / 2
            ExtractedLine(
                text = text,
                x0 = ordered.minOf { it.x0 },
                y0 = ordered.minOf { it.y0 },
                fontSize = avgFont,
                isBold = bold,
                words = ordered,
            )
        }.filter { it.text.isNotEmpty() }.sortedBy { it.y0 }
    }

    fun linesFromPlainText(text: String): List<ExtractedLine> {
        val rawLines = text.replace("\r\n", "\n").split('\n')
        var y = 20f
        return rawLines.mapNotNull { raw ->
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) {
                y += 16f
                null
            } else {
                val line = ExtractedLine(
                    text = trimmed,
                    x0 = 20f,
                    y0 = y,
                    fontSize = 12f,
                    isBold = false,
                    words = emptyList(),
                )
                y += 18f
                line
            }
        }
    }

    /** Saves an exported file copy into Documents/SMscanner/ via MediaStore (API 29+) and returns its display name. */
    fun saveToDocumentsFolder(
        context: Context,
        srcFile: File,
        baseName: String,
        extension: String,
        mimeType: String,
    ): Pair<String, Uri?> {
        val cleanExt = extension.trimStart('.')
        val safeBase = baseName.replace(Regex("[^a-zA-Z0-9._\\- ]"), "_").trim().ifEmpty { "SMscanner_Export" }
        val fileName = "${safeBase}_${System.currentTimeMillis() % 100_000}.$cleanExt"
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS), "SMscanner")
            dir.mkdirs()
            val out = File(dir, fileName)
            srcFile.copyTo(out, overwrite = true)
            return fileName to null
        }
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOCUMENTS}/SMscanner")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = context.contentResolver.insert(MediaStore.Files.getContentUri("external"), values)
        if (uri != null) {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                srcFile.inputStream().use { it.copyTo(out) }
            }
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            context.contentResolver.update(uri, values, null, null)
        }
        return fileName to uri
    }

    /** Saves a JPEG image into Pictures/SMscanner/ (Gallery) via MediaStore. */
    fun saveJpgToGallery(context: Context, jpgFile: File, fileName: String): Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "SMscanner")
            dir.mkdirs()
            val out = File(dir, fileName)
            jpgFile.copyTo(out, overwrite = true)
            return Uri.fromFile(out)
        }
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/SMscanner")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
        context.contentResolver.openOutputStream(uri)?.use { out ->
            jpgFile.inputStream().use { it.copyTo(out) }
        }
        values.clear()
        values.put(MediaStore.Images.Media.IS_PENDING, 0)
        context.contentResolver.update(uri, values, null, null)
        return uri
    }

    fun copyToShareCache(container: AppContainer, srcFile: File, displayName: String): File =
        container.fileStore.copyToShareCache(srcFile, displayName)

    /**
     * Registers an exported Office/Markdown file (.docx, .xlsx, .pptx, .md) in SMscanner's DOCS tab
     * (kind = "EXPORT_FILE") so it appears right at the top of Docs with a crisp preview thumbnail
     * and opens directly when tapped.
     */
    suspend fun registerExportedFileInDocs(
        container: AppContainer,
        source: ConvertFromSource,
        exportedFile: File,
        displayName: String,
        mimeType: String,
        pageCount: Int,
        markdownText: String? = null,
    ): String = withContext(Dispatchers.IO) {
        val docId = java.util.UUID.randomUUID().toString()
        val pageId = java.util.UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val docDir = container.fileStore.docDir(docId)
        val ext = displayName.substringAfterLast('.', "bin").lowercase(java.util.Locale.ROOT)
        val storedFile = io.github.syedmsidsm.smscanner.data.files.SafePaths.child(docDir, "export.$ext")
        exportedFile.copyTo(storedFile, overwrite = true)

        // Generate cover thumbnail from page 1 of the source document so the Docs card has a crisp preview
        val thumbRel = container.fileStore.thumbRelPath(docId, pageId)
        val renderedRel = container.fileStore.renderedRelPath(docId, pageId)
        val srcRel = container.fileStore.srcRelPath(docId, pageId)
        var wPx = 595
        var hPx = 842
        val coverBmp = renderPageBitmap(container, source, 0, maxSidePx = 720)
        if (coverBmp != null) {
            try {
                wPx = coverBmp.width
                hPx = coverBmp.height
                val thumbFile = container.fileStore.resolve(thumbRel)
                val renderedFile = container.fileStore.resolve(renderedRel)
                thumbFile.parentFile?.mkdirs()
                renderedFile.parentFile?.mkdirs()
                FileOutputStream(thumbFile).use { coverBmp.compress(Bitmap.CompressFormat.JPEG, 85, it) }
                thumbFile.copyTo(renderedFile, overwrite = true)
            } finally {
                coverBmp.recycle()
            }
        }

        val searchRowId = container.database.documentDao().nextSearchRowId()
        val docEntity = io.github.syedmsidsm.smscanner.data.db.DocumentEntity(
            id = docId,
            searchRowId = searchRowId,
            name = displayName,
            kind = "EXPORT_FILE",
            createdAt = now,
            updatedAt = now,
            pageCount = pageCount.coerceAtLeast(1),
            coverPageId = pageId,
            pageSize = "A4",
            sourceName = "$mimeType|$ext",
        )
        val pageEntity = io.github.syedmsidsm.smscanner.data.db.PageEntity(
            id = pageId,
            documentId = docId,
            position = 0,
            sourcePath = srcRel,
            renderedPath = renderedRel,
            thumbPath = thumbRel,
            widthPx = wPx,
            heightPx = hPx,
            ocrText = markdownText,
            ocrStatus = if (markdownText != null) "DONE" else "NONE",
            createdAt = now,
        )
        container.database.documentDao().upsert(docEntity)
        container.database.pageDao().insertAll(listOf(pageEntity))
        container.documentRepository.rebuildSearchIndex(docId)
        docId
    }

    /** Opens a stored EXPORT_FILE document via Android ACTION_VIEW (or Share chooser if no app handles it). */
    fun openExportedDocInExternalApp(
        context: Context,
        container: AppContainer,
        doc: io.github.syedmsidsm.smscanner.data.db.DocumentEntity,
    ): Boolean {
        val parts = doc.sourceName.orEmpty().split('|')
        val mime = parts.getOrNull(0)?.takeIf { it.isNotBlank() } ?: "*/*"
        val ext = parts.getOrNull(1)?.takeIf { it.isNotBlank() } ?: doc.name.substringAfterLast('.', "bin")
        val stored = io.github.syedmsidsm.smscanner.data.files.SafePaths.child(container.fileStore.docDir(doc.id), "export.$ext")
        if (!stored.exists()) return false
        val shareCopy = container.fileStore.copyToShareCache(stored, if (doc.name.endsWith(".$ext", ignoreCase = true)) doc.name else "${doc.name}.$ext")
        val uri = androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", shareCopy)
        val viewIntent = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return runCatching {
            if (mime == "application/pdf") {
                context.startActivity(
                    android.content.Intent.createChooser(viewIntent, doc.name).apply {
                        addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    },
                )
            } else {
                context.startActivity(viewIntent)
            }
            true
        }.getOrElse {
            val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                type = mime
                putExtra(android.content.Intent.EXTRA_STREAM, uri)
                addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            runCatching { context.startActivity(android.content.Intent.createChooser(shareIntent, null)); true }.getOrDefault(false)
        }
    }

    fun escapeXml(s: String): String = buildString(s.length) {
        for (ch in s) {
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> {
                    // Strip illegal XML 1.0 control characters
                    if (ch == '\t' || ch == '\n' || ch == '\r' || ch.code >= 0x20) append(ch)
                }
            }
        }
    }
}
