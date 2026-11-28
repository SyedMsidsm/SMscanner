package io.github.syedmsidsm.smscanner.data.repo

import android.content.Context
import androidx.room.withTransaction
import io.github.syedmsidsm.smscanner.data.db.DocumentEntity
import io.github.syedmsidsm.smscanner.data.db.PageEntity
import io.github.syedmsidsm.smscanner.data.db.SMscannerDatabase
import io.github.syedmsidsm.smscanner.data.files.FileStore
import io.github.syedmsidsm.smscanner.data.files.MirrorStore
import io.github.syedmsidsm.smscanner.data.settings.PageSize
import io.github.syedmsidsm.smscanner.data.settings.SettingsRepository
import io.github.syedmsidsm.smscanner.domain.pdf.PdfBuilder
import io.github.syedmsidsm.smscanner.work.PdfRebuildWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/**
 * Single source of truth for Document & Page mutations (rename, reorder, delete/undo, copy, move, PDF rebuild).
 */
class DocumentRepository(
    private val appContext: Context,
    private val database: SMscannerDatabase,
    private val fileStore: FileStore,
    private val mirrorStore: MirrorStore,
    private val settingsRepository: SettingsRepository,
) {
    fun observeLiveDocuments(): Flow<List<DocumentEntity>> = database.documentDao().observeLiveDocuments()
    fun observeDocument(docId: String): Flow<DocumentEntity?> = database.documentDao().observeById(docId)
    fun observePages(docId: String): Flow<List<PageEntity>> = database.pageDao().observePages(docId)
    suspend fun getLiveDocuments(): List<DocumentEntity> = database.documentDao().getLiveDocuments()

    suspend fun renameDocument(docId: String, newName: String) = withContext(Dispatchers.IO) {
        val clean = newName.trim()
        if (clean.isEmpty()) return@withContext
        val now = System.currentTimeMillis()
        val doc = database.documentDao().getById(docId) ?: return@withContext
        database.withTransaction {
            database.documentDao().rename(docId, clean, now)
            database.documentDao().upsertSearchIndex(doc.searchRowId, clean, "")
        }
        val uri = doc.mirrorUri
        if (uri != null) {
            val updatedUri = mirrorStore.renameCopy(uri, clean)
            if (updatedUri != null && updatedUri != uri) {
                database.documentDao().updateMirrorUri(docId, updatedUri)
            }
        }
        PdfRebuildWorker.enqueue(appContext, docId)
    }

    suspend fun updatePageSize(docId: String, preset: PageSize) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        database.documentDao().updatePageSize(docId, preset.name, now)
        PdfRebuildWorker.enqueue(appContext, docId)
    }

    suspend fun reorderPages(docId: String, orderedPageIds: List<String>) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        database.withTransaction {
            val pageDao = database.pageDao()
            orderedPageIds.forEachIndexed { index, pageId ->
                pageDao.updatePosition(pageId, index)
            }
            database.documentDao().updatePageSummary(
                docId = docId,
                count = orderedPageIds.size,
                coverPageId = orderedPageIds.firstOrNull(),
                updatedAt = now,
            )
        }
        PdfRebuildWorker.enqueue(appContext, docId)
    }

    /**
     * Soft-removes selected pages from the DB (keeping files on disk until Undo expires).
     * If all pages are selected, moves the whole document to the recycle bin instead (SPEC Block 6 step 6).
     * Returns true if the whole document was moved to the recycle bin.
     */
    suspend fun removePagesForUndo(docId: String, pageIds: Set<String>): Boolean = withContext(Dispatchers.IO) {
        val allPages = database.pageDao().getPages(docId)
        val remaining = allPages.filterNot { it.id in pageIds }
        if (remaining.isEmpty()) {
            moveToRecycleBin(docId)
            return@withContext true
        }
        val now = System.currentTimeMillis()
        database.withTransaction {
            val pageDao = database.pageDao()
            pageDao.deleteByIds(pageIds.toList())
            remaining.forEachIndexed { idx, p -> pageDao.updatePosition(p.id, idx) }
            database.documentDao().updatePageSummary(docId, remaining.size, remaining.firstOrNull()?.id, now)
        }
        PdfRebuildWorker.enqueue(appContext, docId)
        false
    }

    suspend fun restoreDeletedPages(docId: String, deletedPages: List<PageEntity>) = withContext(Dispatchers.IO) {
        if (deletedPages.isEmpty()) return@withContext
        val now = System.currentTimeMillis()
        database.withTransaction {
            val pageDao = database.pageDao()
            val current = pageDao.getPages(docId)
            val merged = (current + deletedPages).sortedBy { it.position }
            pageDao.insertAll(deletedPages)
            merged.forEachIndexed { idx, p -> pageDao.updatePosition(p.id, idx) }
            database.documentDao().updatePageSummary(docId, merged.size, merged.firstOrNull()?.id, now)
        }
        PdfRebuildWorker.enqueue(appContext, docId)
    }

    suspend fun purgeDeletedPageFiles(deletedPages: List<PageEntity>) = withContext(Dispatchers.IO) {
        for (p in deletedPages) {
            fileStore.resolve(p.sourcePath).delete()
            p.originalPath?.let { fileStore.resolve(it).delete() }
            fileStore.resolve(p.renderedPath).delete()
            fileStore.resolve(p.thumbPath).delete()
        }
    }

    suspend fun copyPagesToDocument(sourceDocId: String, pageIds: Set<String>, targetDocId: String?) =
        transferPages(sourceDocId, pageIds, targetDocId, deleteSource = false)

    suspend fun movePagesToDocument(sourceDocId: String, pageIds: Set<String>, targetDocId: String?): Boolean =
        transferPages(sourceDocId, pageIds, targetDocId, deleteSource = true)

    private suspend fun transferPages(
        sourceDocId: String,
        pageIds: Set<String>,
        targetDocId: String?,
        deleteSource: Boolean,
    ): Boolean = withContext(Dispatchers.IO) {
        val sourcePages = database.pageDao().getPages(sourceDocId)
        val chosen = sourcePages.filter { it.id in pageIds }
        if (chosen.isEmpty()) return@withContext false

        val now = System.currentTimeMillis()
        val settings = settingsRepository.settings.first()
        val destDocId = targetDocId ?: UUID.randomUUID().toString().lowercase()
        val isNewDoc = targetDocId == null
        val destExisting = if (isNewDoc) emptyList() else database.pageDao().getPages(destDocId)
        val startPos = destExisting.size

        val copiedEntities = chosen.mapIndexed { idx, srcPage ->
            val newPageId = UUID.randomUUID().toString().lowercase()
            val newSrcRel = fileStore.srcRelPath(destDocId, newPageId)
            val newOrigRel = srcPage.originalPath?.let { fileStore.origRelPath(destDocId, newPageId) }
            val newRendRel = fileStore.renderedRelPath(destDocId, newPageId)
            val newThumbRel = fileStore.thumbRelPath(destDocId, newPageId)

            fileStore.resolve(srcPage.sourcePath).takeIf { it.exists() }?.copyTo(fileStore.resolve(newSrcRel), overwrite = true)
            if (srcPage.originalPath != null && newOrigRel != null) {
                fileStore.resolve(srcPage.originalPath).takeIf { it.exists() }?.copyTo(fileStore.resolve(newOrigRel), overwrite = true)
            }
            fileStore.resolve(srcPage.renderedPath).takeIf { it.exists() }?.copyTo(fileStore.resolve(newRendRel), overwrite = true)
            fileStore.resolve(srcPage.thumbPath).takeIf { it.exists() }?.copyTo(fileStore.resolve(newThumbRel), overwrite = true)

            srcPage.copy(
                id = newPageId,
                documentId = destDocId,
                position = startPos + idx,
                sourcePath = newSrcRel,
                originalPath = newOrigRel,
                renderedPath = newRendRel,
                thumbPath = newThumbRel,
                createdAt = now,
            )
        }

        var sourceBecameEmpty = false
        database.withTransaction {
            val docDao = database.documentDao()
            val pageDao = database.pageDao()
            if (isNewDoc) {
                val searchRowId = docDao.nextSearchRowId()
                val newName = "New Doc " + java.text.SimpleDateFormat("dd-MM-yyyy HH.mm", java.util.Locale.US).format(java.util.Date(now))
                docDao.upsert(
                    DocumentEntity(
                        id = destDocId,
                        searchRowId = searchRowId,
                        name = newName,
                        kind = "SCAN",
                        createdAt = now,
                        updatedAt = now,
                        pageCount = copiedEntities.size,
                        coverPageId = copiedEntities.first().id,
                        pageSize = settings.pageSize.name,
                    ),
                )
                docDao.upsertSearchIndex(searchRowId, newName, "")
            }
            pageDao.insertAll(copiedEntities)
            if (!isNewDoc) {
                val destDoc = docDao.getById(destDocId)
                docDao.updatePageSummary(
                    destDocId,
                    destExisting.size + copiedEntities.size,
                    destDoc?.coverPageId ?: copiedEntities.first().id,
                    now,
                )
            }
            if (deleteSource) {
                val remaining = sourcePages.filterNot { it.id in pageIds }
                if (remaining.isEmpty()) {
                    docDao.moveToRecycleBin(sourceDocId, now)
                    sourceBecameEmpty = true
                } else {
                    pageDao.deleteByIds(pageIds.toList())
                    remaining.forEachIndexed { idx, p -> pageDao.updatePosition(p.id, idx) }
                    docDao.updatePageSummary(sourceDocId, remaining.size, remaining.firstOrNull()?.id, now)
                }
            }
        }
        if (deleteSource && !sourceBecameEmpty) {
            purgeDeletedPageFiles(chosen)
            PdfRebuildWorker.enqueue(appContext, sourceDocId)
        }
        PdfRebuildWorker.enqueue(appContext, destDocId)
        sourceBecameEmpty
    }

    suspend fun moveToRecycleBin(docId: String) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val doc = database.documentDao().getById(docId)
        database.documentDao().moveToRecycleBin(docId, now)
        doc?.mirrorUri?.let { mirrorStore.removeCopy(it) }
    }

    /**
     * Ensures the PDF on disk is up to date for sharing, printing, or saving to phone (SPEC Block 6 step 5).
     */
    suspend fun ensurePdfUpToDate(docId: String, selectedPageIds: Set<String>? = null): File? = withContext(Dispatchers.IO) {
        val doc = database.documentDao().getById(docId) ?: return@withContext null
        val allPages = database.pageDao().getPages(docId)
        if (allPages.isEmpty()) return@withContext null
        val settings = settingsRepository.settings.first()
        val pageSize = runCatching { PageSize.valueOf(doc.pageSize) }.getOrDefault(settings.pageSize)

        // Subset share (select mode) builds a temporary PDF in share cache without overwriting doc's main pdf.pdf
        if (selectedPageIds != null && selectedPageIds.size < allPages.size) {
            val chosen = allPages.filter { it.id in selectedPageIds }
            if (chosen.isEmpty()) return@withContext null
            val outFile = File(fileStore.shareCacheDir, "${io.github.syedmsidsm.smscanner.data.files.SafePaths.sanitizeFileName(doc.name)}.pdf")
            val ok = PdfBuilder.buildPdf(
                pageFiles = chosen.map { fileStore.resolve(it.renderedPath) },
                destPdf = outFile,
                title = doc.name,
                pageSize = pageSize,
                fileSize = settings.fileSize,
            )
            return@withContext if (ok) outFile else null
        }

        val pdfFile = fileStore.pdfFile(docId)
        val isFresh = pdfFile.exists() && doc.pdfBuiltAt != null && doc.pdfBuiltAt >= doc.updatedAt
        if (!isFresh) {
            val ok = PdfBuilder.buildPdf(
                pageFiles = allPages.map { fileStore.resolve(it.renderedPath) },
                destPdf = pdfFile,
                title = doc.name,
                pageSize = pageSize,
                fileSize = settings.fileSize,
            )
            if (!ok) return@withContext null
            database.documentDao().markPdfBuilt(docId, doc.updatedAt)
        }
        pdfFile
    }
}
