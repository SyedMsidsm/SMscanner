package io.github.syedmsidsm.smscanner.domain.viewer

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import io.github.syedmsidsm.smscanner.di.AppContainer
import io.github.syedmsidsm.smscanner.data.files.ScanSessionPage
import io.github.syedmsidsm.smscanner.data.settings.PageFilter
import io.github.syedmsidsm.smscanner.domain.scan.ImageOrientation
import io.github.syedmsidsm.smscanner.work.PdfRebuildWorker
import io.github.syedmsidsm.smscanner.work.ReadTextWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Manages an external PDF or image(s) opened via "Open with" or Share (SPEC Block 16, S5, S14).
 * Uses Android's built-in PdfRenderer for rendering and PdfBox-Android for password unlocking,
 * metadata, and text-box extraction, with automatic fallback to offline OCR for scanned PDFs.
 */
class ExternalFileSession private constructor(
    private val tempDir: File,
    val displayName: String,
    val sourceAppLabel: String?,
    val totalBytes: Long,
    val kind: IncomingFileValidator.IncomingKind,
    val pageCount: Int,
    val creator: String?,
    val hasEmbeddedText: Boolean,
    private val originalFiles: List<File>,
    private val pfd: ParcelFileDescriptor?,
    private val pdfRenderer: PdfRenderer?,
    private val renderPdfFile: File?,
) : Closeable {

    private val renderMutex = Mutex()
    @Volatile
    private var cachedWords: List<IncomingFileValidator.IndexedWord>? = null

    sealed class OpenResult {
        data class Ready(val session: ExternalFileSession) : OpenResult()
        data class PasswordRequired(
            val tempDir: File,
            val stagedFile: File,
            val displayName: String,
            val sourceAppLabel: String?,
            val totalBytes: Long,
        ) : OpenResult()
        data object WrongPassword : OpenResult()
        data class Failed(val displayName: String, val reason: String) : OpenResult()
    }

    /** Renders a single page (0-based) into an RGB_565/ARGB_8888 bitmap off the main thread. */
    suspend fun renderPage(pageIndex: Int, targetWidthPx: Int = 1440): Bitmap? = withContext(Dispatchers.IO) {
        if (pageIndex !in 0 until pageCount) return@withContext null
        when (kind) {
            IncomingFileValidator.IncomingKind.PDF -> renderMutex.withLock {
                val renderer = pdfRenderer ?: return@withLock null
                runCatching {
                    renderer.openPage(pageIndex).use { page ->
                        val pw = page.width.coerceAtLeast(1)
                        val ph = page.height.coerceAtLeast(1)
                        val clampedW = targetWidthPx.coerceIn(480, IncomingFileValidator.MAX_IMAGE_SIDE_PX)
                        val scale = clampedW.toFloat() / pw.toFloat()
                        val outW = (pw * scale).roundToInt().coerceIn(1, IncomingFileValidator.MAX_IMAGE_SIDE_PX)
                        val outH = (ph * scale).roundToInt().coerceIn(1, IncomingFileValidator.MAX_IMAGE_SIDE_PX)
                        val bmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
                        Canvas(bmp).drawColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bmp
                    }
                }.getOrNull()
            }
            IncomingFileValidator.IncomingKind.IMAGE -> {
                val file = originalFiles.getOrNull(pageIndex) ?: return@withContext null
                decodeBoundedUprightBitmap(file, targetWidthPx.coerceAtMost(IncomingFileValidator.MAX_IMAGE_SIDE_PX))
            }
        }
    }

    /**
     * Returns indexed words for Find-in-page.
     * - For text PDFs: extracts word bounding boxes directly via PdfBox-Android.
     * - For scanned PDFs or images: runs SMscanner's offline OCR engine with progress callbacks.
     */
    suspend fun loadSearchableWords(
        container: AppContainer,
        onOcrProgress: (currentPage: Int, totalPages: Int) -> Unit,
    ): List<IncomingFileValidator.IndexedWord> = withContext(Dispatchers.IO) {
        cachedWords?.let { return@withContext it }

        if (kind == IncomingFileValidator.IncomingKind.PDF && hasEmbeddedText && renderPdfFile != null) {
            val extracted = extractPdfWordsWithBoxes(renderPdfFile)
            if (extracted.isNotEmpty()) {
                cachedWords = extracted
                return@withContext extracted
            }
        }

        // Scanned PDF or image(s): run offline OCR page-by-page
        val settings = container.settingsRepository.settings.first()
        val langs = settings.ocrLanguages.ifEmpty { setOf(io.github.syedmsidsm.smscanner.data.settings.OcrLanguage.ENGLISH) }
        val allWords = ArrayList<IncomingFileValidator.IndexedWord>()
        for (i in 0 until pageCount) {
            onOcrProgress(i + 1, pageCount)
            val bmp = renderPage(i, targetWidthPx = 1600) ?: continue
            try {
                val res = runCatching { container.ocrCoordinator.recognize(bmp, langs) }.getOrNull()
                if (res != null) {
                    val bw = bmp.width.coerceAtLeast(1).toFloat()
                    val bh = bmp.height.coerceAtLeast(1).toFloat()
                    for (w in res.words) {
                        if (w.text.isBlank()) continue
                        allWords.add(
                            IncomingFileValidator.IndexedWord(
                                pageIndex = i,
                                text = w.text,
                                left = (w.left / bw).coerceIn(0f, 1f),
                                top = (w.top / bh).coerceIn(0f, 1f),
                                right = (w.right / bw).coerceIn(0f, 1f),
                                bottom = (w.bottom / bh).coerceIn(0f, 1f),
                            ),
                        )
                    }
                }
            } finally {
                bmp.recycle()
            }
        }
        cachedWords = allWords
        allWords
    }

    /**
     * Imports this external PDF or image set into SMscanner Docs via AddPagesUseCase
     * (SPEC Block 16 step 5: IMPORT_PDF / IMPORT_IMAGES, preserving sourceName).
     */
    suspend fun addToSmscanner(
        context: Context,
        container: AppContainer,
    ): String = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val settings = container.settingsRepository.settings.first()
        val docTitle = IncomingFileValidator.stripExtension(displayName)
        var session = container.scanSessionStore.createNewSession(now).copy(docName = docTitle)
        val pages = ArrayList<ScanSessionPage>(pageCount)

        try {
            for (i in 0 until pageCount) {
                val (pageId, destFile) = container.scanSessionStore.newPageFile(session.sessionId)
                val bmp = renderPage(i, targetWidthPx = 2048)
                    ?: error("Failed to render page ${i + 1}")
                try {
                    FileOutputStream(destFile).use { fos ->
                        bmp.compress(Bitmap.CompressFormat.JPEG, 92, fos)
                    }
                } finally {
                    bmp.recycle()
                }
                pages.add(
                    ScanSessionPage(
                        id = pageId,
                        fileName = destFile.name,
                        capturedAt = now,
                        blurry = false,
                        corners = null,
                        edgeConfidence = 1f,
                        unsure = false,
                        croppedFileName = null,
                        rotationDeg = 0,
                        filter = PageFilter.ORIGINAL,
                        blurryDismissed = true,
                    ),
                )
            }
            session = session.copy(pages = pages)
            container.scanSessionStore.saveSession(session)

            val docKind = if (kind == IncomingFileValidator.IncomingKind.PDF) "IMPORT_PDF" else "IMPORT_IMAGES"
            val docId = container.addPagesUseCase.saveSession(
                session = session,
                settings = settings,
                kind = docKind,
                sourceName = displayName,
            )
            container.scanSessionStore.discardSession(session.sessionId)
            PdfRebuildWorker.enqueue(context.applicationContext, docId)
            if (settings.readText) {
                ReadTextWorker.enqueue(context.applicationContext, docId)
            }
            docId
        } catch (t: Throwable) {
            container.scanSessionStore.discardSession(session.sessionId)
            throw t
        }
    }

    /** Copies the original file unchanged into cacheDir/share/ for read-only sharing (SPEC S5). */
    suspend fun prepareShareUri(context: Context): Uri? = withContext(Dispatchers.IO) {
        val src = originalFiles.firstOrNull() ?: return@withContext null
        val shareDir = File(context.cacheDir, "share").apply { mkdirs() }
        val safeName = IncomingFileValidator.sanitizeDisplayName(displayName, "document")
        val dest = File(shareDir, safeName)
        runCatching {
            src.copyTo(dest, overwrite = true)
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", dest)
        }.getOrNull()
    }

    fun shareMimeType(): String =
        if (kind == IncomingFileValidator.IncomingKind.PDF) "application/pdf" else "image/*"

    override fun close() {
        runCatching { pdfRenderer?.close() }
        runCatching { pfd?.close() }
        runCatching { tempDir.deleteRecursively() }
    }

    companion object {
        /**
         * Opens one or more incoming Uris safely off the main thread with S5/S14 validation.
         */
        suspend fun openUris(
            context: Context,
            uris: List<Uri>,
            sourceAppLabel: String?,
        ): OpenResult = withContext(Dispatchers.IO) {
            PDFBoxResourceLoader.init(context.applicationContext)
            if (uris.isEmpty()) {
                return@withContext OpenResult.Failed("File", "No file provided")
            }

            val tempDir = File(context.cacheDir, "viewer_tmp/${UUID.randomUUID()}").apply { mkdirs() }
            val staged = ArrayList<File>(uris.size)
            var totalBytes = 0L
            var firstDisplayName = "Document"
            var detectedKind: IncomingFileValidator.IncomingKind? = null

            try {
                for ((idx, uri) in uris.withIndex()) {
                    val rawName = queryDisplayName(context, uri)
                    val safeName = IncomingFileValidator.sanitizeDisplayName(rawName, "File_${idx + 1}")
                    if (idx == 0) firstDisplayName = safeName

                    val dest = File(tempDir, "in_$idx")
                    val copied = copyStreamBounded(context, uri, dest, IncomingFileValidator.MAX_FILE_BYTES)
                    if (copied <= 0L) {
                        tempDir.deleteRecursively()
                        return@withContext OpenResult.Failed(firstDisplayName, "File empty or exceeds 100 MB")
                    }
                    totalBytes += copied
                    if (totalBytes > IncomingFileValidator.MAX_FILE_BYTES) {
                        tempDir.deleteRecursively()
                        return@withContext OpenResult.Failed(firstDisplayName, "Total size exceeds 100 MB")
                    }

                    val header = readHeaderBytes(dest, 1024)
                    val check = IncomingFileValidator.validateMagicAndSize(header, copied)
                    if (check !is IncomingFileValidator.ValidationResult.Valid) {
                        tempDir.deleteRecursively()
                        val msg = (check as IncomingFileValidator.ValidationResult.Rejected).reason
                        return@withContext OpenResult.Failed(firstDisplayName, msg)
                    }
                    if (detectedKind == null) {
                        detectedKind = check.kind
                    } else if (detectedKind != check.kind) {
                        // Mixed types: only keep matching kind
                        dest.delete()
                        continue
                    }
                    staged.add(dest)
                    // Only 1 PDF at a time in the viewer
                    if (detectedKind == IncomingFileValidator.IncomingKind.PDF) break
                }

                if (staged.isEmpty() || detectedKind == null) {
                    tempDir.deleteRecursively()
                    return@withContext OpenResult.Failed(firstDisplayName, "No supported files")
                }

                when (detectedKind) {
                    IncomingFileValidator.IncomingKind.PDF -> {
                        openStagedPdf(
                            tempDir = tempDir,
                            stagedFile = staged.first(),
                            displayName = firstDisplayName,
                            sourceAppLabel = sourceAppLabel,
                            totalBytes = totalBytes,
                            password = null,
                        )
                    }
                    IncomingFileValidator.IncomingKind.IMAGE -> {
                        if (staged.size > IncomingFileValidator.MAX_PAGES) {
                            tempDir.deleteRecursively()
                            return@withContext OpenResult.Failed(firstDisplayName, "Too many pages")
                        }
                        // Verify first image actually decodes so damaged images show Board 39
                        val probe = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeFile(staged.first().absolutePath, probe)
                        if (probe.outWidth <= 0 || probe.outHeight <= 0) {
                            tempDir.deleteRecursively()
                            return@withContext OpenResult.Failed(firstDisplayName, "Damaged image")
                        }
                        OpenResult.Ready(
                            ExternalFileSession(
                                tempDir = tempDir,
                                displayName = firstDisplayName,
                                sourceAppLabel = sourceAppLabel,
                                totalBytes = totalBytes,
                                kind = IncomingFileValidator.IncomingKind.IMAGE,
                                pageCount = staged.size,
                                creator = null,
                                hasEmbeddedText = false,
                                originalFiles = staged,
                                pfd = null,
                                pdfRenderer = null,
                                renderPdfFile = null,
                            ),
                        )
                    }
                }
            } catch (t: Throwable) {
                tempDir.deleteRecursively()
                OpenResult.Failed(firstDisplayName, t.message ?: "Could not open file")
            }
        }

        /** Unlocks a previously staged password-protected PDF with [password]. */
        suspend fun unlockStagedPdf(
            pending: OpenResult.PasswordRequired,
            password: String,
        ): OpenResult = withContext(Dispatchers.IO) {
            openStagedPdf(
                tempDir = pending.tempDir,
                stagedFile = pending.stagedFile,
                displayName = pending.displayName,
                sourceAppLabel = pending.sourceAppLabel,
                totalBytes = pending.totalBytes,
                password = password,
            )
        }

        private fun openStagedPdf(
            tempDir: File,
            stagedFile: File,
            displayName: String,
            sourceAppLabel: String?,
            totalBytes: Long,
            password: String?,
        ): OpenResult {
            var pdDoc: PDDocument? = null
            try {
                pdDoc = PDDocument.load(stagedFile, password ?: "")
                val pages = pdDoc.numberOfPages
                if (pages <= 0 || pages > IncomingFileValidator.MAX_PAGES) {
                    pdDoc.close()
                    tempDir.deleteRecursively()
                    return OpenResult.Failed(displayName, "PDF page count ($pages) out of supported range")
                }
                val creator = pdDoc.documentInformation?.creator?.takeIf { it.isNotBlank() }
                    ?: pdDoc.documentInformation?.producer?.takeIf { it.isNotBlank() }

                // Quick probe on up to first 3 pages to see if embedded text exists
                val hasText = runCatching {
                    val stripper = PDFTextStripper().apply {
                        startPage = 1
                        endPage = minOf(pages, 3)
                    }
                    stripper.getText(pdDoc).trim().length >= 3
                }.getOrDefault(false)

                val renderFile = if (pdDoc.isEncrypted) {
                    val unlocked = File(tempDir, "unlocked.pdf")
                    pdDoc.isAllSecurityToBeRemoved = true
                    pdDoc.save(unlocked)
                    unlocked
                } else {
                    stagedFile
                }
                pdDoc.close()
                pdDoc = null

                val pfd = ParcelFileDescriptor.open(renderFile, ParcelFileDescriptor.MODE_READ_ONLY)
                val renderer = try {
                    PdfRenderer(pfd)
                } catch (t: Throwable) {
                    runCatching { pfd.close() }
                    tempDir.deleteRecursively()
                    return OpenResult.Failed(displayName, t.message ?: "PdfRenderer failed")
                }

                return OpenResult.Ready(
                    ExternalFileSession(
                        tempDir = tempDir,
                        displayName = displayName,
                        sourceAppLabel = sourceAppLabel,
                        totalBytes = totalBytes,
                        kind = IncomingFileValidator.IncomingKind.PDF,
                        pageCount = renderer.pageCount.coerceAtMost(IncomingFileValidator.MAX_PAGES),
                        creator = creator,
                        hasEmbeddedText = hasText,
                        originalFiles = listOf(stagedFile),
                        pfd = pfd,
                        pdfRenderer = renderer,
                        renderPdfFile = renderFile,
                    ),
                )
            } catch (_: InvalidPasswordException) {
                runCatching { pdDoc?.close() }
                return if (password == null) {
                    OpenResult.PasswordRequired(tempDir, stagedFile, displayName, sourceAppLabel, totalBytes)
                } else {
                    OpenResult.WrongPassword
                }
            } catch (t: Throwable) {
                runCatching { pdDoc?.close() }
                tempDir.deleteRecursively()
                return OpenResult.Failed(displayName, t.message ?: "Damaged PDF")
            }
        }

        private fun extractPdfWordsWithBoxes(pdfFile: File): List<IncomingFileValidator.IndexedWord> {
            val out = ArrayList<IncomingFileValidator.IndexedWord>()
            runCatching {
                PDDocument.load(pdfFile).use { doc ->
                    val pageCount = doc.numberOfPages.coerceAtMost(IncomingFileValidator.MAX_PAGES)
                    for (p in 0 until pageCount) {
                        val page = doc.getPage(p)
                        val box = page.cropBox ?: page.mediaBox
                        val pw = box.width.coerceAtLeast(1f)
                        val ph = box.height.coerceAtLeast(1f)
                        val stripper = object : PDFTextStripper() {
                            override fun writeString(text: String?, textPositions: MutableList<TextPosition>?) {
                                if (text.isNullOrBlank() || textPositions.isNullOrEmpty()) return
                                var start = 0
                                while (start < textPositions.size) {
                                    while (start < textPositions.size && textPositions[start].unicode.isBlank()) {
                                        start++
                                    }
                                    if (start >= textPositions.size) break
                                    var end = start
                                    val sb = StringBuilder()
                                    var minX = Float.MAX_VALUE
                                    var minY = Float.MAX_VALUE
                                    var maxX = 0f
                                    var maxY = 0f
                                    while (end < textPositions.size && !textPositions[end].unicode.isBlank()) {
                                        val tp = textPositions[end]
                                        sb.append(tp.unicode)
                                        minX = minOf(minX, tp.xDirAdj)
                                        maxX = maxOf(maxX, tp.xDirAdj + tp.widthDirAdj)
                                        val topY = tp.yDirAdj - tp.heightDir
                                        minY = minOf(minY, topY)
                                        maxY = maxOf(maxY, tp.yDirAdj)
                                        end++
                                    }
                                    val word = sb.toString().trim()
                                    if (word.isNotEmpty() && minX < maxX && minY < maxY) {
                                        out.add(
                                            IncomingFileValidator.IndexedWord(
                                                pageIndex = p,
                                                text = word,
                                                left = (minX / pw).coerceIn(0f, 1f),
                                                top = (minY / ph).coerceIn(0f, 1f),
                                                right = (maxX / pw).coerceIn(0f, 1f),
                                                bottom = (maxY / ph).coerceIn(0f, 1f),
                                            ),
                                        )
                                    }
                                    start = end
                                }
                            }
                        }
                        stripper.startPage = p + 1
                        stripper.endPage = p + 1
                        stripper.getText(doc)
                    }
                }
            }
            return out
        }

        private fun decodeBoundedUprightBitmap(file: File, maxSide: Int): Bitmap? {
            return ImageOrientation.decodeThumbnail(file, maxSidePx = maxSide)
        }

        private fun queryDisplayName(context: Context, uri: Uri): String? {
            if (uri.scheme == "content") {
                runCatching {
                    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                        ?.use { c ->
                            if (c.moveToFirst()) {
                                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                                if (idx >= 0) return c.getString(idx)
                            }
                        }
                }
            }
            return uri.lastPathSegment
        }

        private fun copyStreamBounded(context: Context, uri: Uri, dest: File, maxBytes: Long): Long {
            val stream: InputStream = context.contentResolver.openInputStream(uri) ?: return -1L
            var total = 0L
            stream.use { input ->
                FileOutputStream(dest).use { output ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        total += n
                        if (total > maxBytes) {
                            return -1L
                        }
                        output.write(buf, 0, n)
                    }
                }
            }
            return total
        }

        private fun readHeaderBytes(file: File, maxLen: Int): ByteArray {
            val len = minOf(file.length(), maxLen.toLong()).toInt().coerceAtLeast(0)
            val buf = ByteArray(len)
            file.inputStream().use { it.read(buf) }
            return buf
        }
    }
}
