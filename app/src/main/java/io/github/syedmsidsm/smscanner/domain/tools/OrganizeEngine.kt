package io.github.syedmsidsm.smscanner.domain.tools

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import androidx.core.content.FileProvider
import androidx.room.withTransaction
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import io.github.syedmsidsm.smscanner.data.db.DocumentEntity
import io.github.syedmsidsm.smscanner.data.db.PageEntity
import io.github.syedmsidsm.smscanner.di.AppContainer
import io.github.syedmsidsm.smscanner.domain.pdf.PdfBuilder
import io.github.syedmsidsm.smscanner.domain.viewer.IncomingFileValidator
import io.github.syedmsidsm.smscanner.work.PdfRebuildWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.roundToInt

/**
 * Executes all 5 Block 18 Organize tools (Split, Remove pages, Extract pages, Organize pages, Rotate)
 * on both SMscanner documents and phone PDFs, with lossless phone-PDF rotation and cancel rollback.
 */
object OrganizeEngine {

    /** Renders lightweight page thumbnails (240 px wide) of a phone PDF for the 3-column grid. */
    suspend fun renderPhonePdfThumbs(
        pdfFile: File,
        pageCount: Int,
        thumbWidthPx: Int = 260,
    ): List<Bitmap?> = withContext(Dispatchers.IO) {
        val out = ArrayList<Bitmap?>(pageCount)
        val pfd = runCatching {
            ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
        }.getOrNull() ?: return@withContext List(pageCount) { null }
        pfd.use {
            val renderer = runCatching { PdfRenderer(it) }.getOrNull() ?: return@withContext List(pageCount) { null }
            renderer.use { r ->
                val count = minOf(r.pageCount, pageCount)
                for (i in 0 until count) {
                    coroutineContext.ensureActive()
                    val bmp = runCatching {
                        r.openPage(i).use { page ->
                            val scale = thumbWidthPx.toFloat() / page.width.coerceAtLeast(1).toFloat()
                            val w = thumbWidthPx.coerceAtLeast(64)
                            val h = (page.height * scale).roundToInt().coerceIn(64, 520)
                            val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                            Canvas(b).drawColor(Color.WHITE)
                            page.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            b
                        }
                    }.getOrNull()
                    out.add(bmp)
                }
            }
        }
        out
    }

    /**
     * Splits an SMscanner document into [parts] new TOOL_RESULT documents.
     * Cancelling rolls back all created directories and commits zero Room rows.
     */
    suspend fun splitSmscannerDoc(
        context: Context,
        container: AppContainer,
        sourceDocId: String,
        parts: List<OrganizeOps.PageRangePart>,
        keepOriginal: Boolean,
        onProgress: (donePages: Int, totalPages: Int) -> Unit,
    ): MergeEngine.MergeResult = withContext(Dispatchers.IO) {
        require(parts.isNotEmpty()) { "No split parts" }
        val db = container.database
        val sourceDoc = db.documentDao().getById(sourceDocId) ?: error("Document not found")
        val sourcePages = db.pageDao().getPages(sourceDocId)
        val totalWork = parts.sumOf { it.zeroBasedIndices.size }.coerceAtLeast(1)
        val createdDocIds = ArrayList<String>(parts.size)
        var donePages = 0
        var firstResult: MergeEngine.MergeResult? = null

        try {
            for ((partIdx, part) in parts.withIndex()) {
                coroutineContext.ensureActive()
                val plan = part.zeroBasedIndices.mapIndexed { i, srcIdx ->
                    OrganizeOps.OrganizePageItem(uid = "sp_${partIdx}_$i", sourceIndex = srcIdx)
                }
                val partName = "${sourceDoc.name} (${partIdx + 1})"
                val res = applyPlanToSmscannerDoc(
                    context = context,
                    container = container,
                    sourceDocId = sourceDocId,
                    sourcePages = sourcePages,
                    plan = plan,
                    outputName = partName,
                    onProgress = { _, _ ->
                        donePages++
                        onProgress(donePages, totalWork)
                    },
                )
                res.docId?.let { createdDocIds.add(it) }
                if (firstResult == null) firstResult = res
            }

            if (!keepOriginal) {
                container.documentRepository.moveToRecycleBin(sourceDocId)
            }

            val first = firstResult ?: error("Split produced no output")
            first.copy(
                outputName = if (parts.size == 1) first.outputName else "${sourceDoc.name} (${parts.size} documents)",
                pageCount = totalWork,
                originalsCount = 1,
                originalsKept = keepOriginal,
            )
        } catch (t: Throwable) {
            if (createdDocIds.isNotEmpty()) {
                runCatching { container.documentRepository.deleteDocumentsForever(createdDocIds.toSet()) }
            }
            throw t
        }
    }

    /**
     * Splits a phone PDF into [parts] separate PDFs saved to Documents/SMscanner without re-encoding.
     */
    suspend fun splitPhonePdf(
        context: Context,
        pdf: MergeEngine.StagedPhonePdf,
        parts: List<OrganizeOps.PageRangePart>,
        onProgress: (donePages: Int, totalPages: Int) -> Unit,
    ): MergeEngine.MergeResult = withContext(Dispatchers.IO) {
        PDFBoxResourceLoader.init(context.applicationContext)
        val baseName = IncomingFileValidator.stripExtension(pdf.displayName)
        val totalWork = parts.sumOf { it.zeroBasedIndices.size }.coerceAtLeast(1)
        var done = 0
        var firstRes: MergeEngine.MergeResult? = null

        for ((idx, part) in parts.withIndex()) {
            coroutineContext.ensureActive()
            val plan = part.zeroBasedIndices.mapIndexed { i, srcIdx ->
                OrganizeOps.OrganizePageItem(uid = "pp_${idx}_$i", sourceIndex = srcIdx)
            }
            val partName = "$baseName (${idx + 1})"
            val res = applyPlanToPhonePdf(
                context = context,
                pdf = pdf,
                plan = plan,
                outputName = partName,
                onProgress = { _, _ ->
                    done++
                    onProgress(done, totalWork)
                },
            )
            if (firstRes == null) firstRes = res
        }
        val first = firstRes ?: error("Split produced no output")
        first.copy(
            outputName = if (parts.size == 1) first.outputName else "$baseName (${parts.size} PDFs)",
            pageCount = totalWork,
            originalsCount = 1,
            originalsKept = true,
        )
    }

    /**
     * Applies any [OrganizeOps.OrganizePageItem] plan (Remove, Extract, Organize, Rotate) to an SMscanner
     * document, creating a new TOOL_RESULT document while leaving the original untouched.
     */
    suspend fun applyPlanToSmscannerDoc(
        context: Context,
        container: AppContainer,
        sourceDocId: String,
        sourcePages: List<PageEntity>? = null,
        plan: List<OrganizeOps.OrganizePageItem>,
        outputName: String,
        onProgress: (donePages: Int, totalPages: Int) -> Unit,
    ): MergeEngine.MergeResult = withContext(Dispatchers.IO) {
        require(plan.isNotEmpty()) { "A document needs at least one page." }
        val db = container.database
        val fileStore = container.fileStore
        val settings = container.settingsRepository.settings.first()
        val pages = sourcePages ?: db.pageDao().getPages(sourceDocId)

        val newDocId = UUID.randomUUID().toString().lowercase()
        val now = System.currentTimeMillis()
        val newDocDir = File(context.filesDir, "docs/$newDocId")
        val newPages = ArrayList<PageEntity>(plan.size)
        val combinedOcr = StringBuilder()

        try {
            for ((pos, item) in plan.withIndex()) {
                coroutineContext.ensureActive()
                val newPageId = UUID.randomUUID().toString().lowercase()
                val newSrcRel = fileStore.srcRelPath(newDocId, newPageId)
                val newRenderedRel = fileStore.renderedRelPath(newDocId, newPageId)
                val newThumbRel = fileStore.thumbRelPath(newDocId, newPageId)

                val newSrcFile = fileStore.resolve(newSrcRel)
                val newRenderedFile = fileStore.resolve(newRenderedRel)
                val newThumbFile = fileStore.resolve(newThumbRel)

                if (item.isBlank || item.sourceIndex == null || item.sourceIndex !in pages.indices) {
                    writeBlankA4Page(newSrcFile, newRenderedFile, newThumbFile)
                    newPages.add(
                        PageEntity(
                            id = newPageId,
                            documentId = newDocId,
                            position = pos,
                            sourcePath = newSrcRel,
                            originalPath = null,
                            renderedPath = newRenderedRel,
                            thumbPath = newThumbRel,
                            widthPx = 1240,
                            heightPx = 1754,
                            cropQuad = null,
                            rotation = 0,
                            filter = "ORIGINAL",
                            brightness = 0,
                            contrast = 0,
                            marks = "[]",
                            ocrText = null,
                            ocrLangs = null,
                            ocrStatus = "NONE",
                            ocrWordsPath = null,
                            createdAt = now,
                        ),
                    )
                } else {
                    val src = pages[item.sourceIndex]
                    val rot = ((item.extraRotationDeg % 360) + 360) % 360
                    if (rot == 0) {
                        copyFileSafe(fileStore.resolve(src.sourcePath), newSrcFile)
                        copyFileSafe(fileStore.resolve(src.renderedPath), newRenderedFile)
                        copyFileSafe(fileStore.resolve(src.thumbPath), newThumbFile)
                    } else {
                        rotateJpegFile(fileStore.resolve(src.sourcePath), newSrcFile, rot)
                        rotateJpegFile(fileStore.resolve(src.renderedPath), newRenderedFile, rot)
                        rotateJpegFile(fileStore.resolve(src.thumbPath), newThumbFile, rot)
                    }

                    val newOrigRel = src.originalPath?.let { oRel ->
                        val f = fileStore.resolve(oRel)
                        if (f.exists()) {
                            val dRel = fileStore.origRelPath(newDocId, newPageId)
                            copyFileSafe(f, fileStore.resolve(dRel))
                            dRel
                        } else {
                            null
                        }
                    }
                    val newOcrWordsRel = src.ocrWordsPath?.let { wRel ->
                        val f = fileStore.resolve(wRel)
                        if (f.exists() && rot == 0) {
                            val dRel = fileStore.ocrWordsRelPath(newDocId, newPageId)
                            copyFileSafe(f, fileStore.resolve(dRel))
                            dRel
                        } else {
                            null
                        }
                    }

                    if (!src.ocrText.isNullOrBlank()) {
                        if (combinedOcr.isNotEmpty()) combinedOcr.append('\n')
                        combinedOcr.append(src.ocrText.trim())
                    }

                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(newRenderedFile.absolutePath, bounds)
                    val wPx = bounds.outWidth.coerceAtLeast(1)
                    val hPx = bounds.outHeight.coerceAtLeast(1)

                    newPages.add(
                        src.copy(
                            id = newPageId,
                            documentId = newDocId,
                            position = pos,
                            sourcePath = newSrcRel,
                            originalPath = if (rot == 0) newOrigRel else null,
                            renderedPath = newRenderedRel,
                            thumbPath = newThumbRel,
                            widthPx = wPx,
                            heightPx = hPx,
                            rotation = if (rot == 0) src.rotation else 0,
                            ocrWordsPath = newOcrWordsRel,
                            createdAt = now,
                        ),
                    )
                }
                onProgress(pos + 1, plan.size)
            }

            coroutineContext.ensureActive()

            db.withTransaction {
                val docDao = db.documentDao()
                val pageDao = db.pageDao()
                val searchRowId = docDao.nextSearchRowId()
                docDao.upsert(
                    DocumentEntity(
                        id = newDocId,
                        searchRowId = searchRowId,
                        name = outputName,
                        kind = "TOOL_RESULT",
                        createdAt = now,
                        updatedAt = now,
                        pageCount = newPages.size,
                        coverPageId = newPages.first().id,
                        pageSize = settings.pageSize.name,
                        locked = 0,
                        deletedAt = null,
                        pdfBuiltAt = null,
                        mirrorUri = null,
                        sourceName = null,
                    ),
                )
                pageDao.insertAll(newPages)
                docDao.upsertSearchIndex(searchRowId, outputName, combinedOcr.toString())
            }

            val pdfFile = fileStore.pdfFile(newDocId)
            val builtOk = runCatching {
                PdfBuilder.buildPdf(
                    pageFiles = newPages.map { fileStore.resolve(it.renderedPath) },
                    destPdf = pdfFile,
                    title = outputName,
                    pageSize = settings.pageSize,
                    fileSize = settings.fileSize,
                    appContext = context.applicationContext,
                )
            }.getOrDefault(false)
            if (builtOk) {
                db.documentDao().markPdfBuilt(newDocId, System.currentTimeMillis())
            } else {
                PdfRebuildWorker.enqueue(context.applicationContext, newDocId)
            }

            val shareUri = if (pdfFile.exists()) {
                val shareDir = File(context.cacheDir, "share").apply { mkdirs() }
                val safeName = IncomingFileValidator.sanitizeDisplayName("$outputName.pdf", "document.pdf")
                val shareCopy = File(shareDir, safeName)
                pdfFile.copyTo(shareCopy, overwrite = true)
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", shareCopy)
            } else {
                null
            }

            MergeEngine.MergeResult(
                docId = newDocId,
                outputName = outputName,
                pageCount = newPages.size,
                sizeBytes = if (pdfFile.exists()) pdfFile.length() else 0L,
                shareUri = shareUri,
                savedInDocs = true,
                originalsCount = 1,
                originalsKept = true,
                savedLocalFile = pdfFile.takeIf { it.exists() },
            )
        } catch (t: Throwable) {
            runCatching { newDocDir.deleteRecursively() }
            throw t
        }
    }

    /**
     * Applies any [OrganizeOps.OrganizePageItem] plan (Remove, Extract, Organize, Rotate) to a phone PDF
     * via PdfBox-Android without re-encoding (updating page rotation attribute losslessly for Rotate!).
     */
    suspend fun applyPlanToPhonePdf(
        context: Context,
        pdf: MergeEngine.StagedPhonePdf,
        plan: List<OrganizeOps.OrganizePageItem>,
        outputName: String,
        onProgress: (donePages: Int, totalPages: Int) -> Unit,
    ): MergeEngine.MergeResult = withContext(Dispatchers.IO) {
        require(plan.isNotEmpty()) { "A document needs at least one page." }
        PDFBoxResourceLoader.init(context.applicationContext)

        val safeFileName = IncomingFileValidator.sanitizeDisplayName(
            if (outputName.endsWith(".pdf", ignoreCase = true)) outputName else "$outputName.pdf",
            "Result.pdf",
        )
        val shareDir = File(context.cacheDir, "share").apply { mkdirs() }
        val tempOut = File(shareDir, "tmp_${UUID.randomUUID()}.pdf")
        val finalFile = File(shareDir, safeFileName)
        var srcDoc: PDDocument? = null
        val outDoc = PDDocument()

        try {
            srcDoc = PDDocument.load(pdf.unlockedFile)
            val refBox = if (srcDoc.numberOfPages > 0) srcDoc.getPage(0).mediaBox else PDRectangle.A4

            for ((pos, item) in plan.withIndex()) {
                coroutineContext.ensureActive()
                if (item.isBlank || item.sourceIndex == null || item.sourceIndex !in 0 until srcDoc.numberOfPages) {
                    outDoc.addPage(PDPage(refBox))
                } else {
                    val imported = outDoc.importPage(srcDoc.getPage(item.sourceIndex))
                    if (item.extraRotationDeg != 0) {
                        imported.rotation = ((imported.rotation + item.extraRotationDeg) % 360 + 360) % 360
                    }
                }
                onProgress(pos + 1, plan.size)
            }

            coroutineContext.ensureActive()
            outDoc.save(tempOut)
            outDoc.close()
            srcDoc.close()
            srcDoc = null

            tempOut.copyTo(finalFile, overwrite = true)
            tempOut.delete()
            saveCopyToDocumentsFolder(context, finalFile, safeFileName)

            val shareUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", finalFile)
            MergeEngine.MergeResult(
                docId = null,
                outputName = IncomingFileValidator.stripExtension(safeFileName),
                pageCount = plan.size,
                sizeBytes = finalFile.length(),
                shareUri = shareUri,
                savedInDocs = false,
                originalsCount = 1,
                originalsKept = true,
                savedLocalFile = finalFile,
            )
        } catch (t: Throwable) {
            runCatching { outDoc.close() }
            runCatching { srcDoc?.close() }
            runCatching { tempOut.delete() }
            throw t
        }
    }

    private fun writeBlankA4Page(srcFile: File, renderedFile: File, thumbFile: File) {
        srcFile.parentFile?.mkdirs()
        renderedFile.parentFile?.mkdirs()
        thumbFile.parentFile?.mkdirs()
        val full = Bitmap.createBitmap(1240, 1754, Bitmap.Config.ARGB_8888)
        Canvas(full).drawColor(Color.WHITE)
        try {
            FileOutputStream(srcFile).use { full.compress(Bitmap.CompressFormat.JPEG, 85, it) }
            srcFile.copyTo(renderedFile, overwrite = true)
        } finally {
            full.recycle()
        }
        val thumb = Bitmap.createBitmap(254, 360, Bitmap.Config.ARGB_8888)
        Canvas(thumb).drawColor(Color.WHITE)
        try {
            FileOutputStream(thumbFile).use { thumb.compress(Bitmap.CompressFormat.JPEG, 80, it) }
        } finally {
            thumb.recycle()
        }
    }

    private fun rotateJpegFile(src: File, dest: File, degrees: Int) {
        if (!src.exists()) return
        dest.parentFile?.mkdirs()
        val raw = BitmapFactory.decodeFile(src.absolutePath) ?: run {
            copyFileSafe(src, dest)
            return
        }
        val mat = Matrix().apply { postRotate(degrees.toFloat()) }
        val rotated = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, mat, true)
        try {
            FileOutputStream(dest).use { rotated.compress(Bitmap.CompressFormat.JPEG, 92, it) }
        } finally {
            if (rotated !== raw) rotated.recycle()
            raw.recycle()
        }
    }

    private fun copyFileSafe(src: File, dest: File) {
        if (!src.exists()) return
        dest.parentFile?.mkdirs()
        src.inputStream().use { input ->
            FileOutputStream(dest).use { output ->
                input.copyTo(output)
            }
        }
    }

    private fun saveCopyToDocumentsFolder(context: Context, srcFile: File, fileName: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        val resolver = context.contentResolver
        val base = IncomingFileValidator.stripExtension(fileName)
        val candidates = listOf(
            fileName,
            "${base}_${System.currentTimeMillis() % 100000}.pdf",
        )
        for (candidate in candidates) {
            val ok = runCatching {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, candidate)
                    put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOCUMENTS}/SMscanner")
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Files.getContentUri("external"), values)
                    ?: return@runCatching false
                resolver.openOutputStream(uri)?.use { out ->
                    srcFile.inputStream().use { input -> input.copyTo(out) }
                    out.flush()
                } ?: return@runCatching false
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                true
            }.getOrDefault(false)
            if (ok) return
        }
    }
}
