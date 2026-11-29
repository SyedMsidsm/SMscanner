package io.github.syedmsidsm.smscanner.domain.tools

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import androidx.room.withTransaction
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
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

/**
 * Performs lossless SMscanner-document merging (no image re-encoding; preserves OCR & marks)
 * and PdfBox-Android phone-PDF merging (preserving embedded text), with cancellation rollback
 * (SPEC Block 17 steps 3–4).
 */
object MergeEngine {

    data class StagedPhonePdf(
        val id: String,
        val displayName: String,
        val stagedFile: File,
        val unlockedFile: File,
        val pageCount: Int,
        val sizeBytes: Long,
    )

    sealed class PhonePdfProbeResult {
        data class Ready(val pdf: StagedPhonePdf) : PhonePdfProbeResult()
        data class PasswordRequired(val displayName: String, val stagedFile: File, val sizeBytes: Long) : PhonePdfProbeResult()
        data object WrongPassword : PhonePdfProbeResult()
        data class Failed(val displayName: String, val reason: String) : PhonePdfProbeResult()
    }

    data class MergeResult(
        val docId: String?,
        val outputName: String,
        val pageCount: Int,
        val sizeBytes: Long,
        val shareUri: Uri?,
        val savedInDocs: Boolean,
        val originalsCount: Int,
        val originalsKept: Boolean,
        val savedLocalFile: File?,
    )

    /**
     * Merges 2+ SMscanner documents in [orderedDocIds] order into a single new TOOL_RESULT document
     * without re-encoding images, preserving all marks and OCR text.
     * Cancelling mid-way deletes all staged files and leaves zero partial DB rows.
     */
    suspend fun mergeSmscannerDocs(
        context: Context,
        container: AppContainer,
        orderedDocIds: List<String>,
        outputName: String,
        keepOriginals: Boolean,
        onProgress: (donePages: Int, totalPages: Int) -> Unit,
    ): MergeResult = withContext(Dispatchers.IO) {
        require(orderedDocIds.size >= 2) { "Need at least 2 documents to merge" }
        val db = container.database
        val fileStore = container.fileStore
        val settings = container.settingsRepository.settings.first()

        val sourcePages = ArrayList<PageEntity>()
        for (docId in orderedDocIds) {
            sourcePages.addAll(db.pageDao().getPages(docId))
        }
        require(sourcePages.isNotEmpty()) { "Selected documents have no pages" }

        val totalPages = sourcePages.size
        val newDocId = UUID.randomUUID().toString().lowercase()
        val now = System.currentTimeMillis()
        val newDocDir = File(context.filesDir, "docs/$newDocId")
        val newPages = ArrayList<PageEntity>(totalPages)
        val combinedOcr = StringBuilder()

        try {
            for ((idx, src) in sourcePages.withIndex()) {
                coroutineContext.ensureActive()
                val newPageId = UUID.randomUUID().toString().lowercase()

                val newSrcRel = fileStore.srcRelPath(newDocId, newPageId)
                val newRenderedRel = fileStore.renderedRelPath(newDocId, newPageId)
                val newThumbRel = fileStore.thumbRelPath(newDocId, newPageId)

                copyFileSafe(fileStore.resolve(src.sourcePath), fileStore.resolve(newSrcRel))
                copyFileSafe(fileStore.resolve(src.renderedPath), fileStore.resolve(newRenderedRel))
                copyFileSafe(fileStore.resolve(src.thumbPath), fileStore.resolve(newThumbRel))

                val newOrigRel = src.originalPath?.let { origRel ->
                    val origFile = fileStore.resolve(origRel)
                    if (origFile.exists()) {
                        val destRel = fileStore.origRelPath(newDocId, newPageId)
                        copyFileSafe(origFile, fileStore.resolve(destRel))
                        destRel
                    } else {
                        null
                    }
                }

                val newOcrWordsRel = src.ocrWordsPath?.let { wRel ->
                    val wFile = fileStore.resolve(wRel)
                    if (wFile.exists()) {
                        val destRel = fileStore.ocrWordsRelPath(newDocId, newPageId)
                        copyFileSafe(wFile, fileStore.resolve(destRel))
                        destRel
                    } else {
                        null
                    }
                }

                if (!src.ocrText.isNullOrBlank()) {
                    if (combinedOcr.isNotEmpty()) combinedOcr.append('\n')
                    combinedOcr.append(src.ocrText.trim())
                }

                newPages.add(
                    src.copy(
                        id = newPageId,
                        documentId = newDocId,
                        position = idx,
                        sourcePath = newSrcRel,
                        originalPath = newOrigRel,
                        renderedPath = newRenderedRel,
                        thumbPath = newThumbRel,
                        ocrWordsPath = newOcrWordsRel,
                        createdAt = now,
                    ),
                )
                onProgress(idx + 1, totalPages)
            }

            coroutineContext.ensureActive()

            val cleanName = outputName.trim().ifBlank { ToolCatalog.formatMergedDocName(now) }
            db.withTransaction {
                val docDao = db.documentDao()
                val pageDao = db.pageDao()
                val searchRowId = docDao.nextSearchRowId()
                val entity = DocumentEntity(
                    id = newDocId,
                    searchRowId = searchRowId,
                    name = cleanName,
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
                )
                docDao.upsert(entity)
                pageDao.insertAll(newPages)
                docDao.upsertSearchIndex(searchRowId, cleanName, combinedOcr.toString())
            }

            // Build the merged PDF right away so Done dialog has accurate size & instant Share
            val pdfFile = fileStore.pdfFile(newDocId)
            val builtOk = runCatching {
                PdfBuilder.buildPdf(
                    pageFiles = newPages.map { fileStore.resolve(it.renderedPath) },
                    destPdf = pdfFile,
                    title = cleanName,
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

            if (!keepOriginals) {
                for (origId in orderedDocIds) {
                    container.documentRepository.moveToRecycleBin(origId)
                }
            }

            val shareUri = if (pdfFile.exists()) {
                val shareDir = File(context.cacheDir, "share").apply { mkdirs() }
                val safeName = IncomingFileValidator.sanitizeDisplayName("$cleanName.pdf", "merged.pdf")
                val shareCopy = File(shareDir, safeName)
                pdfFile.copyTo(shareCopy, overwrite = true)
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", shareCopy)
            } else {
                null
            }

            MergeResult(
                docId = newDocId,
                outputName = cleanName,
                pageCount = newPages.size,
                sizeBytes = if (pdfFile.exists()) pdfFile.length() else 0L,
                shareUri = shareUri,
                savedInDocs = true,
                originalsCount = orderedDocIds.size,
                originalsKept = keepOriginals,
                savedLocalFile = pdfFile.takeIf { it.exists() },
            )
        } catch (t: Throwable) {
            // Roll back all staged files so cancellation/errors leave zero partial document
            runCatching { newDocDir.deleteRecursively() }
            throw t
        }
    }

    /** Copies and probes a phone PDF URI into a private staging directory. */
    suspend fun stageAndProbePhonePdf(
        context: Context,
        uri: Uri,
        stagingDir: File,
    ): PhonePdfProbeResult = withContext(Dispatchers.IO) {
        PDFBoxResourceLoader.init(context.applicationContext)
        stagingDir.mkdirs()
        val displayName = IncomingFileValidator.sanitizeDisplayName(queryDisplayName(context, uri), "document.pdf")
        val dest = File(stagingDir, "src_${UUID.randomUUID()}.pdf")
        val copied = copyUriBounded(context, uri, dest, IncomingFileValidator.MAX_FILE_BYTES)
        if (copied <= 0L) {
            dest.delete()
            return@withContext PhonePdfProbeResult.Failed(displayName, "Empty or exceeds 100 MB")
        }
        val header = ByteArray(minOf(copied, 1024L).toInt()).also { buf ->
            dest.inputStream().use { it.read(buf) }
        }
        val check = IncomingFileValidator.validateMagicAndSize(header, copied)
        if (check !is IncomingFileValidator.ValidationResult.Valid ||
            check.kind != IncomingFileValidator.IncomingKind.PDF
        ) {
            dest.delete()
            return@withContext PhonePdfProbeResult.Failed(displayName, "Not a valid PDF")
        }
        unlockStagedPhonePdf(displayName, dest, copied, password = null)
    }

    suspend fun unlockStagedPhonePdf(
        displayName: String,
        stagedFile: File,
        sizeBytes: Long,
        password: String?,
    ): PhonePdfProbeResult = withContext(Dispatchers.IO) {
        var doc: PDDocument? = null
        try {
            doc = PDDocument.load(stagedFile, password ?: "")
            val count = doc.numberOfPages
            if (count <= 0 || count > IncomingFileValidator.MAX_PAGES) {
                doc.close()
                return@withContext PhonePdfProbeResult.Failed(displayName, "Unsupported page count ($count)")
            }
            val unlocked = if (doc.isEncrypted) {
                val out = File(stagedFile.parentFile, "unlocked_${stagedFile.name}")
                doc.isAllSecurityToBeRemoved = true
                doc.save(out)
                out
            } else {
                stagedFile
            }
            doc.close()
            doc = null
            PhonePdfProbeResult.Ready(
                StagedPhonePdf(
                    id = UUID.randomUUID().toString(),
                    displayName = displayName,
                    stagedFile = stagedFile,
                    unlockedFile = unlocked,
                    pageCount = count,
                    sizeBytes = sizeBytes,
                ),
            )
        } catch (_: InvalidPasswordException) {
            runCatching { doc?.close() }
            if (password == null) {
                PhonePdfProbeResult.PasswordRequired(displayName, stagedFile, sizeBytes)
            } else {
                PhonePdfProbeResult.WrongPassword
            }
        } catch (t: Throwable) {
            runCatching { doc?.close() }
            PhonePdfProbeResult.Failed(displayName, t.message ?: "Damaged PDF")
        }
    }

    /**
     * Merges 2+ phone PDFs using PdfBox-Android, preserving embedded text and vector fidelity.
     * Saves the result to Documents/SMscanner/<name>.pdf (and a share copy in cacheDir/share/).
     */
    suspend fun mergePhonePdfs(
        context: Context,
        orderedPdfs: List<StagedPhonePdf>,
        outputName: String,
        onProgress: (donePages: Int, totalPages: Int) -> Unit,
    ): MergeResult = withContext(Dispatchers.IO) {
        require(orderedPdfs.size >= 2) { "Need at least 2 PDFs to merge" }
        PDFBoxResourceLoader.init(context.applicationContext)

        val totalPages = orderedPdfs.sumOf { it.pageCount }
        val cleanName = outputName.trim().ifBlank { ToolCatalog.formatMergedDocName() }
        val safeFileName = IncomingFileValidator.sanitizeDisplayName(
            if (cleanName.endsWith(".pdf", ignoreCase = true)) cleanName else "$cleanName.pdf",
            "Merged.pdf",
        )
        val shareDir = File(context.cacheDir, "share").apply { mkdirs() }
        val tempOut = File(shareDir, "tmp_${UUID.randomUUID()}.pdf")
        val finalShareFile = File(shareDir, safeFileName)
        val openedSources = ArrayList<PDDocument>()
        val mergedDoc = PDDocument()

        try {
            var done = 0
            for (item in orderedPdfs) {
                coroutineContext.ensureActive()
                val srcDoc = PDDocument.load(item.unlockedFile)
                openedSources.add(srcDoc)
                for (p in 0 until srcDoc.numberOfPages) {
                    coroutineContext.ensureActive()
                    mergedDoc.importPage(srcDoc.getPage(p))
                    done++
                    onProgress(done, totalPages)
                }
            }
            coroutineContext.ensureActive()
            mergedDoc.save(tempOut)
            mergedDoc.close()
            openedSources.forEach { runCatching { it.close() } }
            openedSources.clear()

            tempOut.copyTo(finalShareFile, overwrite = true)
            tempOut.delete()

            // Save to Documents/SMscanner via MediaStore (SPEC Block 17 step 3.5)
            saveCopyToDocumentsFolder(context, finalShareFile, safeFileName)

            val shareUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                finalShareFile,
            )

            MergeResult(
                docId = null,
                outputName = IncomingFileValidator.stripExtension(safeFileName),
                pageCount = totalPages,
                sizeBytes = finalShareFile.length(),
                shareUri = shareUri,
                savedInDocs = false,
                originalsCount = orderedPdfs.size,
                originalsKept = true,
                savedLocalFile = finalShareFile,
            )
        } catch (t: Throwable) {
            runCatching { mergedDoc.close() }
            openedSources.forEach { runCatching { it.close() } }
            runCatching { tempOut.delete() }
            throw t
        }
    }

    private fun saveCopyToDocumentsFolder(context: Context, srcFile: File, fileName: String) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOCUMENTS}/SMscanner")
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Files.getContentUri("external"), values) ?: return
                resolver.openOutputStream(uri)?.use { out ->
                    srcFile.inputStream().use { input -> input.copyTo(out) }
                }
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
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

    private fun copyUriBounded(context: Context, uri: Uri, dest: File, maxBytes: Long): Long {
        val stream = context.contentResolver.openInputStream(uri) ?: return -1L
        var total = 0L
        stream.use { input ->
            FileOutputStream(dest).use { output ->
                val buf = ByteArray(16 * 1024)
                while (true) {
                    val n = input.read(buf)
                    if (n <= 0) break
                    total += n
                    if (total > maxBytes) return -1L
                    output.write(buf, 0, n)
                }
            }
        }
        return total
    }
}
