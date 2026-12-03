package io.github.syedmsidsm.smscanner.domain.edittools

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.core.content.FileProvider
import io.github.syedmsidsm.smscanner.data.files.SafePaths
import io.github.syedmsidsm.smscanner.data.settings.PageSize
import io.github.syedmsidsm.smscanner.di.AppContainer
import io.github.syedmsidsm.smscanner.domain.convertfrom.PdfPageExtractor
import io.github.syedmsidsm.smscanner.domain.ocr.OcrWordStore
import io.github.syedmsidsm.smscanner.domain.office.HtmlPdfPrinter
import io.github.syedmsidsm.smscanner.domain.pdf.PdfBuilder
import io.github.syedmsidsm.smscanner.domain.viewer.IncomingFileValidator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.math.roundToInt

/**
 * Shared source/output plumbing for all 4 Block 23 Edit tools (Page numbers, Watermark, Crop pages, Forms).
 */
sealed class EditToolSource {
    abstract val displayName: String
    abstract val pageCount: Int

    data class SmscannerDoc(
        val docId: String,
        override val displayName: String,
        override val pageCount: Int,
    ) : EditToolSource()

    data class PhonePdf(
        val pdfFile: File,
        override val displayName: String,
        override val pageCount: Int,
    ) : EditToolSource()
}

data class EditToolResult(
    val outputName: String,
    val outputFile: File,
    val savedDisplayPath: String,
    val shareUri: Uri,
    val sizeBytes: Long,
    val docId: String?,
    val itemCount: Int = 1,
    val allShareUris: List<Uri> = listOf(shareUri),
)

object EditToolsRunner {

    /** Resolves [source] to a readable on-disk PDF file (building an SMscanner doc's PDF on demand if absent). */
    suspend fun resolveSourcePdf(
        context: Context,
        container: AppContainer,
        source: EditToolSource,
    ): File = withContext(Dispatchers.IO) {
        when (source) {
            is EditToolSource.PhonePdf -> source.pdfFile
            is EditToolSource.SmscannerDoc -> {
                val existing = container.fileStore.pdfFile(source.docId)
                if (existing.exists() && existing.length() > 0L) return@withContext existing
                val doc = container.database.documentDao().getById(source.docId)
                    ?: error("Document not found")
                val pages = container.database.pageDao().getPages(source.docId)
                val settings = container.settingsRepository.settings.first()
                val files = pages.map { container.fileStore.resolve(it.renderedPath) }.filter { it.exists() }
                val ocrList = pages.map { p -> p.ocrWordsPath?.let { OcrWordStore.load(container.fileStore.resolve(it)) } }
                val ps = runCatching { PageSize.valueOf(doc.pageSize) }.getOrDefault(settings.pageSize)
                val built = PdfBuilder.buildPdf(
                    pageFiles = files,
                    destPdf = existing,
                    title = doc.name,
                    pageSize = ps,
                    fileSize = settings.fileSize,
                    appContext = context.applicationContext,
                    pageOcrList = ocrList,
                )
                if (!built || !existing.exists()) error("Could not prepare PDF for ${doc.name}")
                container.database.documentDao().markPdfBuilt(source.docId, System.currentTimeMillis())
                existing
            }
        }
    }

    /** Renders a single PDF page (0-based) to a crisp upright preview Bitmap. */
    suspend fun renderPdfPagePreview(
        pdfFile: File,
        pageIndex: Int,
        maxWidthPx: Int = 1080,
    ): Bitmap? = withContext(Dispatchers.IO) {
        val pfd = runCatching { ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY) }.getOrNull()
            ?: return@withContext null
        pfd.use {
            val renderer = runCatching { PdfRenderer(it) }.getOrNull() ?: return@withContext null
            renderer.use { r ->
                if (pageIndex !in 0 until r.pageCount) return@withContext null
                r.openPage(pageIndex).use { page ->
                    val w = page.width.coerceAtLeast(1)
                    val h = page.height.coerceAtLeast(1)
                    val scale = (maxWidthPx.toFloat() / w.toFloat()).coerceAtMost(2.5f)
                    val bw = (w * scale).roundToInt().coerceIn(120, 1600)
                    val bh = (h * scale).roundToInt().coerceIn(120, 2200)
                    val bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
                    Canvas(bmp).drawColor(Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bmp
                }
            }
        }
    }

    /**
     * Saves [tempPdf] into `Documents/SMscanner` (collision-safe), imports it into SMscanner Docs so it
     * appears immediately in the Docs tab with its `PDF` badge, and prepares a read-only `FileProvider` URI.
     */
    suspend fun finalizeEditedPdf(
        context: Context,
        container: AppContainer,
        tempPdf: File,
        sourceName: String,
        suffix: String,
    ): EditToolResult = withContext(Dispatchers.IO) {
        val base = SafePaths.sanitizeFileName(IncomingFileValidator.stripExtension(sourceName)).ifBlank { "Document" }
        val docName = if (suffix.isBlank()) base else "$base ($suffix)"
        val fileName = "$docName.pdf"

        val (savedLabel, _) = PdfPageExtractor.saveToDocumentsFolder(
            context = context,
            srcFile = tempPdf,
            baseName = docName,
            extension = "pdf",
            mimeType = "application/pdf",
        )
        val settings = container.settingsRepository.settings.first()
        val importedDocId = runCatching {
            HtmlPdfPrinter.importGeneratedPdfAsDocument(
                context = context,
                container = container,
                pdfFile = tempPdf,
                docName = docName,
                pageSize = settings.pageSize,
                runOcr = false,
            )
        }.getOrNull()

        val shareCopy = container.fileStore.copyToShareCache(tempPdf, fileName)
        val shareUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", shareCopy)
        EditToolResult(
            outputName = fileName,
            outputFile = shareCopy,
            savedDisplayPath = savedLabel,
            shareUri = shareUri,
            sizeBytes = tempPdf.length(),
            docId = importedDocId,
        )
    }

    /**
     * Saves an encrypted (password-protected) PDF to `Documents/SMscanner`, registers it in SMscanner's
     * Docs list (with a locked-PDF cover thumbnail so it appears right at the top of Docs without needing
     * decryption), and prepares a read-only `FileProvider` share URI.
     */
    suspend fun finalizeProtectedPdf(
        context: Context,
        container: AppContainer,
        tempPdf: File,
        sourceName: String,
        pageCount: Int = 1,
        suffix: String = "protected",
    ): EditToolResult = withContext(Dispatchers.IO) {
        val base = SafePaths.sanitizeFileName(IncomingFileValidator.stripExtension(sourceName)).ifBlank { "Document" }
        val docName = if (suffix.isBlank()) base else "$base ($suffix)"
        val fileName = "$docName.pdf"
        val (savedLabel, _) = PdfPageExtractor.saveToDocumentsFolder(
            context = context,
            srcFile = tempPdf,
            baseName = docName,
            extension = "pdf",
            mimeType = "application/pdf",
        )

        val registeredDocId = runCatching {
            registerProtectedPdfInDocs(container, tempPdf, docName, pageCount)
        }.getOrNull()

        val shareCopy = container.fileStore.copyToShareCache(tempPdf, fileName)
        val shareUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", shareCopy)
        EditToolResult(
            outputName = fileName,
            outputFile = shareCopy,
            savedDisplayPath = savedLabel,
            shareUri = shareUri,
            sizeBytes = tempPdf.length(),
            docId = registeredDocId,
        )
    }

    private suspend fun registerProtectedPdfInDocs(
        container: AppContainer,
        encryptedPdf: File,
        docName: String,
        pageCount: Int,
    ): String {
        val docId = UUID.randomUUID().toString().lowercase()
        val pageId = UUID.randomUUID().toString().lowercase()
        val now = System.currentTimeMillis()
        val docDir = container.fileStore.docDir(docId)
        val storedExport = SafePaths.child(docDir, "export.pdf")
        encryptedPdf.copyTo(storedExport, overwrite = true)
        val mainPdf = container.fileStore.pdfFile(docId)
        mainPdf.parentFile?.mkdirs()
        encryptedPdf.copyTo(mainPdf, overwrite = true)

        val thumbRel = container.fileStore.thumbRelPath(docId, pageId)
        val renderedRel = container.fileStore.renderedRelPath(docId, pageId)
        val srcRel = container.fileStore.srcRelPath(docId, pageId)
        val thumbFile = container.fileStore.resolve(thumbRel)
        val renderedFile = container.fileStore.resolve(renderedRel)
        thumbFile.parentFile?.mkdirs()
        renderedFile.parentFile?.mkdirs()

        // Render a crisp locked-PDF cover thumbnail (matching Board 33 Unlock's locked document tile)
        val bmp = Bitmap.createBitmap(420, 560, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(bmp)
            canvas.drawColor(Color.rgb(34, 34, 34))
            val bodyPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(51, 214, 155)
                style = android.graphics.Paint.Style.STROKE
                strokeWidth = 14f
                strokeCap = android.graphics.Paint.Cap.ROUND
                strokeJoin = android.graphics.Paint.Join.ROUND
            }
            canvas.drawRoundRect(130f, 260f, 290f, 385f, 12f, 12f, bodyPaint)
            canvas.drawArc(160f, 175f, 260f, 275f, 180f, 180f, false, bodyPaint)
            canvas.drawLine(160f, 225f, 160f, 260f, bodyPaint)
            canvas.drawLine(260f, 225f, 260f, 260f, bodyPaint)
            canvas.drawLine(210f, 305f, 210f, 342f, bodyPaint)
            java.io.FileOutputStream(thumbFile).use { bmp.compress(Bitmap.CompressFormat.JPEG, 88, it) }
            thumbFile.copyTo(renderedFile, overwrite = true)
        } finally {
            bmp.recycle()
        }

        val searchRowId = container.database.documentDao().nextSearchRowId()
        val docEntity = io.github.syedmsidsm.smscanner.data.db.DocumentEntity(
            id = docId,
            searchRowId = searchRowId,
            name = docName,
            kind = "EXPORT_FILE",
            createdAt = now,
            updatedAt = now,
            pageCount = pageCount.coerceAtLeast(1),
            coverPageId = pageId,
            pageSize = "A4",
            pdfBuiltAt = now,
            sourceName = "application/pdf|pdf|protected",
        )
        val pageEntity = io.github.syedmsidsm.smscanner.data.db.PageEntity(
            id = pageId,
            documentId = docId,
            position = 0,
            sourcePath = srcRel,
            renderedPath = renderedRel,
            thumbPath = thumbRel,
            widthPx = 420,
            heightPx = 560,
            ocrText = null,
            ocrStatus = "NONE",
            createdAt = now,
        )
        container.database.documentDao().upsert(docEntity)
        container.database.pageDao().insertAll(listOf(pageEntity))
        container.documentRepository.rebuildSearchIndex(docId)
        return docId
    }

    fun tempWorkPdf(context: Context, prefix: String): File {
        val dir = File(context.cacheDir, "edit_tools_tmp").apply { mkdirs() }
        return File(dir, "${prefix}_${UUID.randomUUID()}.pdf")
    }
}
