package io.github.syedmsidsm.smscanner.data.repo

import android.content.Context
import androidx.room.withTransaction
import io.github.syedmsidsm.smscanner.data.db.DocumentEntity
import io.github.syedmsidsm.smscanner.data.db.DocumentTagCrossRef
import io.github.syedmsidsm.smscanner.data.db.PageEntity
import io.github.syedmsidsm.smscanner.data.db.SMscannerDatabase
import io.github.syedmsidsm.smscanner.data.db.TagEntity
import io.github.syedmsidsm.smscanner.data.db.TagWithCount
import io.github.syedmsidsm.smscanner.data.files.FileStore
import io.github.syedmsidsm.smscanner.data.files.MirrorStore
import io.github.syedmsidsm.smscanner.data.settings.PageSize
import io.github.syedmsidsm.smscanner.data.settings.SettingsRepository
import io.github.syedmsidsm.smscanner.domain.ocr.OcrWordStore
import io.github.syedmsidsm.smscanner.domain.ocr.ReadingOrderFormatter
import io.github.syedmsidsm.smscanner.domain.pdf.PdfBuilder
import io.github.syedmsidsm.smscanner.domain.search.SearchNormalizer
import io.github.syedmsidsm.smscanner.work.PdfRebuildWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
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
    fun observeTrashDocuments(): Flow<List<DocumentEntity>> = database.documentDao().observeDeletedDocuments()
    fun observeDocument(docId: String): Flow<DocumentEntity?> = database.documentDao().observeById(docId)
    fun observePages(docId: String): Flow<List<PageEntity>> = database.pageDao().observePages(docId)
    fun observeTagsWithCounts(): Flow<List<TagWithCount>> = database.tagDao().observeAllWithCounts()
    fun observeDocumentTagIdsMap(): Flow<Map<String, Set<Long>>> =
        database.tagDao().observeAllCrossRefs().map { refs ->
            refs.groupBy({ it.documentId }, { it.tagId }).mapValues { it.value.toSet() }
        }
    suspend fun getLiveDocuments(): List<DocumentEntity> = database.documentDao().getLiveDocuments()

    suspend fun createTag(rawName: String): Long? = withContext(Dispatchers.IO) {
        val clean = rawName.trim().take(60)
        if (clean.isEmpty()) return@withContext null
        val existing = database.tagDao().findByName(clean)
        if (existing != null) return@withContext existing.id
        val inserted = database.tagDao().insert(TagEntity(name = clean, createdAt = System.currentTimeMillis()))
        if (inserted > 0L) inserted else database.tagDao().findByName(clean)?.id
    }

    suspend fun renameTag(tagId: Long, newName: String): Boolean = withContext(Dispatchers.IO) {
        val clean = newName.trim().take(60)
        if (clean.isEmpty()) return@withContext false
        val collision = database.tagDao().findByName(clean)
        if (collision != null && collision.id != tagId) return@withContext false
        database.tagDao().rename(tagId, clean)
        true
    }

    suspend fun deleteTag(tagId: Long) = withContext(Dispatchers.IO) {
        database.tagDao().deleteById(tagId)
    }

    suspend fun setDocumentTags(docIds: Set<String>, tagIds: Set<Long>) = withContext(Dispatchers.IO) {
        if (docIds.isEmpty()) return@withContext
        database.withTransaction {
            val tagDao = database.tagDao()
            for (docId in docIds) {
                tagDao.clearTagsForDocument(docId)
                for (tagId in tagIds) {
                    tagDao.insertCrossRef(DocumentTagCrossRef(docId, tagId))
                }
            }
        }
    }

    data class SearchHit(
        val document: DocumentEntity,
        val matchedSnippet: String? = null,
    )

    suspend fun searchByName(rawQuery: String): List<DocumentEntity> =
        searchDocuments(rawQuery).map { it.document }

    /**
     * Full-text search across document names and OCR page text (SPEC Block 8 step 4, S8: locked docs never returned).
     */
    suspend fun searchDocuments(rawQuery: String): List<SearchHit> = withContext(Dispatchers.IO) {
        val q = rawQuery.trim()
        if (q.isEmpty()) return@withContext database.documentDao().getLiveDocuments().filter { it.locked == 0 }.map { SearchHit(it) }
        val fts = SearchNormalizer.buildFtsQuery(q)
        val ftsMatches = if (fts.isNotEmpty()) {
            runCatching { database.documentDao().searchLiveFts(fts) }.getOrDefault(emptyList())
        } else {
            emptyList()
        }
        val likeMatches = database.documentDao().searchLiveLike(q)
        val combined = (ftsMatches + likeMatches).distinctBy { it.id }
        val normQ = SearchNormalizer.normalize(q)
        combined.map { doc ->
            val snippet = findMatchedSnippet(doc.id, normQ)
            SearchHit(doc, snippet)
        }
    }

    private suspend fun findMatchedSnippet(docId: String, normQuery: String): String? {
        if (normQuery.isBlank()) return null
        val pages = database.pageDao().getPages(docId)
        for (p in pages) {
            val raw = p.ocrText ?: continue
            val norm = SearchNormalizer.normalize(raw)
            val idx = norm.indexOf(normQuery)
            if (idx >= 0) {
                val start = (idx - 24).coerceAtLeast(0)
                val end = (idx + normQuery.length + 36).coerceAtMost(raw.length)
                val slice = raw.substring(start.coerceAtMost(raw.length), end).replace('\n', ' ').trim()
                if (slice.isNotEmpty()) return if (start > 0) "…$slice…" else "$slice…"
            }
        }
        return null
    }

    suspend fun setDocumentLocked(docId: String, locked: Boolean) = withContext(Dispatchers.IO) {
        val doc = database.documentDao().getById(docId) ?: return@withContext
        database.documentDao().setLocked(docId, if (locked) 1 else 0, System.currentTimeMillis())
        if (locked && !doc.mirrorUri.isNullOrBlank()) {
            // S8: locked documents never have a Documents-folder copy
            runCatching { mirrorStore.removeCopy(doc.mirrorUri) }
            database.documentDao().updateMirrorUri(docId, null)
        }
    }

    suspend fun rebuildSearchIndex(docId: String) = withContext(Dispatchers.IO) {
        val doc = database.documentDao().getById(docId) ?: return@withContext
        val pages = database.pageDao().getPages(docId)
        val body = pages.mapNotNull { it.ocrText }.joinToString("\n")
        database.documentDao().upsertSearchIndex(
            searchRowId = doc.searchRowId,
            name = SearchNormalizer.normalize(doc.name),
            body = SearchNormalizer.normalize(body),
        )
    }

    suspend fun updatePageOcrText(docId: String, pageId: String, newText: String) = withContext(Dispatchers.IO) {
        val page = database.pageDao().getById(pageId) ?: return@withContext
        database.pageDao().updateOcr(pageId, newText, page.ocrLangs, "DONE", page.ocrWordsPath)
        rebuildSearchIndex(docId)
        PdfRebuildWorker.enqueue(appContext, docId)
    }

    suspend fun fixOcrWord(docId: String, pageId: String, wordIndex: Int, newWordText: String) = withContext(Dispatchers.IO) {
        val page = database.pageDao().getById(pageId) ?: return@withContext
        val wordsPath = page.ocrWordsPath ?: return@withContext
        val wordsFile = fileStore.resolve(wordsPath)
        val data = OcrWordStore.load(wordsFile) ?: return@withContext
        if (wordIndex !in data.words.indices) return@withContext

        val updatedWords = data.words.mapIndexed { idx, w ->
            if (idx == wordIndex) w.copy(text = newWordText.trim(), confidence = 1f, fixedByUser = true) else w
        }.filter { it.text.isNotEmpty() }
        OcrWordStore.save(wordsFile, data.copy(words = updatedWords))

        val settings = settingsRepository.settings.first()
        val formatted = ReadingOrderFormatter.formatWords(updatedWords, joinBrokenLines = settings.joinLines)
        database.pageDao().updateOcr(pageId, formatted, page.ocrLangs, "DONE", wordsPath)
        rebuildSearchIndex(docId)
        PdfRebuildWorker.enqueue(appContext, docId)
    }

    suspend fun restoreFromRecycleBin(docIds: Set<String>) = withContext(Dispatchers.IO) {
        if (docIds.isEmpty()) return@withContext
        val now = System.currentTimeMillis()
        database.withTransaction {
            val dao = database.documentDao()
            for (id in docIds) {
                dao.restoreFromRecycleBin(id, now)
            }
        }
    }

    suspend fun deleteDocumentsForever(docIds: Set<String>) = withContext(Dispatchers.IO) {
        if (docIds.isEmpty()) return@withContext
        for (docId in docIds) {
            val doc = database.documentDao().getById(docId) ?: continue
            doc.mirrorUri?.let { mirrorStore.removeCopy(it) }
            database.withTransaction {
                database.documentDao().deleteForever(docId)
                database.documentDao().deleteSearchIndex(doc.searchRowId)
            }
            fileStore.deleteDocumentFiles(docId)
        }
    }

    suspend fun emptyRecycleBin() = withContext(Dispatchers.IO) {
        val trashed = database.documentDao().observeDeletedDocuments().first()
        deleteDocumentsForever(trashed.map { it.id }.toSet())
    }

    suspend fun purgeExpiredTrash(cutoffMs: Long) = withContext(Dispatchers.IO) {
        val expired = database.documentDao().getExpiredDeletedDocuments(cutoffMs)
        deleteDocumentsForever(expired.map { it.id }.toSet())
    }

    companion object {
        fun buildFtsPrefixQuery(raw: String): String? {
            val tokens = raw.trim()
                .split(Regex("\\s+"))
                .map { it.replace(Regex("[\"*^():\\-]"), "") }
                .filter { it.isNotEmpty() }
            if (tokens.isEmpty()) return null
            return tokens.joinToString(" ") { "$it*" }
        }
    }

    suspend fun renameDocument(docId: String, newName: String) = withContext(Dispatchers.IO) {
        val clean = newName.trim()
        if (clean.isEmpty()) return@withContext
        val now = System.currentTimeMillis()
        val doc = database.documentDao().getById(docId) ?: return@withContext
        database.withTransaction {
            database.documentDao().rename(docId, clean, now)
        }
        rebuildSearchIndex(docId)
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

        val ocrList = if (settings.searchablePdf) {
            allPages.map { p -> p.ocrWordsPath?.let { OcrWordStore.load(fileStore.resolve(it)) } }
        } else {
            emptyList()
        }

        // Subset share (select mode) builds a temporary PDF in share cache without overwriting doc's main pdf.pdf
        if (selectedPageIds != null && selectedPageIds.size < allPages.size) {
            val chosen = allPages.filter { it.id in selectedPageIds }
            if (chosen.isEmpty()) return@withContext null
            val chosenOcr = if (settings.searchablePdf) {
                chosen.map { p -> p.ocrWordsPath?.let { OcrWordStore.load(fileStore.resolve(it)) } }
            } else {
                emptyList()
            }
            val outFile = File(fileStore.shareCacheDir, "${io.github.syedmsidsm.smscanner.data.files.SafePaths.sanitizeFileName(doc.name)}.pdf")
            val ok = PdfBuilder.buildPdf(
                pageFiles = chosen.map { fileStore.resolve(it.renderedPath) },
                destPdf = outFile,
                title = doc.name,
                pageSize = pageSize,
                fileSize = settings.fileSize,
                appContext = appContext,
                pageOcrList = chosenOcr,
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
                appContext = appContext,
                pageOcrList = ocrList,
            )
            if (!ok) return@withContext null
            database.documentDao().markPdfBuilt(docId, doc.updatedAt)
        }
        pdfFile
    }

    data class PageEditorDraft(
        val pageId: String,
        val sourcePageId: String = pageId,
        val filter: io.github.syedmsidsm.smscanner.data.settings.PageFilter,
        val rotation: Int,
        val brightness: Int,
        val contrast: Int,
        val saturation: Int = 0,
        val warmth: Int = 0,
        val cropQuad: List<Float>?,
        val marks: List<io.github.syedmsidsm.smscanner.domain.editor.PageMark>,
        val retakeFilePath: String? = null,
        val croppedPreviewPath: String? = null,
    )

    /**
     * Persists all Block 15 Page Editor changes for [docId] atomically:
     * reorder, duplicate (via sourcePageId), delete, crop, rotate, filter, adjust, retake, and marks.
     */
    suspend fun applyPageEditorChanges(
        docId: String,
        drafts: List<PageEditorDraft>,
    ): Boolean = withContext(Dispatchers.IO) {
        val doc = database.documentDao().getById(docId) ?: return@withContext false
        val existingPages = database.pageDao().getPages(docId)
        if (existingPages.isEmpty() || drafts.isEmpty()) return@withContext false
        val byId = existingPages.associateBy { it.id }

        val updatedEntities = mutableListOf<PageEntity>()
        val retakenOrCroppedIds = mutableListOf<String>()
        val survivingIds = drafts.map { it.pageId }.toSet()
        val deletedPages = existingPages.filter { it.id !in survivingIds }
        var structureChanged = deletedPages.isNotEmpty() || drafts.size != existingPages.size

        for ((newPosition, draft) in drafts.withIndex()) {
            val isDuplicate = draft.pageId !in byId
            val old = byId[draft.pageId] ?: byId[draft.sourcePageId] ?: continue
            if (isDuplicate) structureChanged = true
            val positionChanged = !isDuplicate && old.position != newPosition
            if (positionChanged) structureChanged = true

            val oldQuad = parseCropQuad(old.cropQuad)
            val newMarksJson = io.github.syedmsidsm.smscanner.domain.editor.PageMarkJson.encode(draft.marks)
            val visualChanged = isDuplicate ||
                old.filter != draft.filter.name ||
                ((old.rotation % 360) + 360) % 360 != ((draft.rotation % 360) + 360) % 360 ||
                old.brightness != draft.brightness ||
                old.contrast != draft.contrast ||
                draft.saturation != 0 ||
                draft.warmth != 0 ||
                oldQuad != draft.cropQuad ||
                old.marks != newMarksJson ||
                draft.retakeFilePath != null ||
                draft.croppedPreviewPath != null

            if (!visualChanged && !positionChanged) continue
            if (!visualChanged && positionChanged) {
                updatedEntities += old.copy(position = newPosition)
                continue
            }

            val targetPageId = draft.pageId
            val targetOrigRel = if (isDuplicate) fileStore.origRelPath(docId, targetPageId) else (old.originalPath ?: fileStore.origRelPath(docId, targetPageId))
            val targetSrcRel = if (isDuplicate) fileStore.srcRelPath(docId, targetPageId) else old.sourcePath
            val targetRenderedRel = if (isDuplicate) fileStore.renderedRelPath(docId, targetPageId) else old.renderedPath
            val targetThumbRel = if (isDuplicate) fileStore.thumbRelPath(docId, targetPageId) else old.thumbPath

            val origFile = fileStore.resolve(targetOrigRel)
            val srcFile = fileStore.resolve(targetSrcRel)
            val renderedFile = fileStore.resolve(targetRenderedRel)
            val thumbFile = fileStore.resolve(targetThumbRel)

            // If duplicated, seed orig & src from source page first
            if (isDuplicate) {
                val srcOrig = fileStore.resolve(old.originalPath ?: old.sourcePath)
                val srcCrop = fileStore.resolve(old.sourcePath)
                if (srcOrig.exists()) srcOrig.copyTo(origFile, overwrite = true)
                if (srcCrop.exists()) srcCrop.copyTo(srcFile, overwrite = true)
            }

            // 1. If retaken, replace orig & src from the new camera capture
            if (draft.retakeFilePath != null) {
                val retakeFile = File(draft.retakeFilePath)
                if (retakeFile.exists()) {
                    retakeFile.copyTo(origFile, overwrite = true)
                    retakeFile.copyTo(srcFile, overwrite = true)
                    retakenOrCroppedIds += targetPageId
                }
            }

            // 2. If re-cropped, warp orig -> src (keeping orig untouched)
            val quadObj = io.github.syedmsidsm.smscanner.domain.scan.CropGeometry.fromNormalizedList(draft.cropQuad)
            if (draft.croppedPreviewPath != null && File(draft.croppedPreviewPath).exists()) {
                File(draft.croppedPreviewPath).copyTo(srcFile, overwrite = true)
                retakenOrCroppedIds += targetPageId
            } else if (oldQuad != draft.cropQuad && quadObj != null) {
                val warpSource = if (origFile.exists()) origFile else srcFile
                if (!io.github.syedmsidsm.smscanner.domain.scan.CropGeometry.isFullPhoto(quadObj) &&
                    !io.github.syedmsidsm.smscanner.domain.scan.CropGeometry.isCrossedOrInvalid(quadObj)
                ) {
                    io.github.syedmsidsm.smscanner.domain.scan.PerspectiveWarper.warpToFile(warpSource, srcFile, quadObj)
                } else if (warpSource.canonicalFile != srcFile.canonicalFile) {
                    warpSource.copyTo(srcFile, overwrite = true)
                }
                retakenOrCroppedIds += targetPageId
            }

            // 3. Render src -> renderedFile with rotation, filter, brightness, contrast, saturation, warmth
            val normRot = ((draft.rotation % 360) + 360) % 360
            val renderedOk = io.github.syedmsidsm.smscanner.domain.imaging.RenderPipeline.renderToFile(
                origFile = srcFile,
                cropQuad = null,
                rotationDeg = normRot,
                filter = draft.filter,
                destFile = renderedFile,
                croppedFile = srcFile,
                brightness = draft.brightness,
                contrast = draft.contrast,
                saturation = draft.saturation,
                warmth = draft.warmth,
            )
            if (!renderedOk) continue

            // 4. Composite marks on top of renderedFile (source stays untouched)
            if (draft.marks.isNotEmpty()) {
                io.github.syedmsidsm.smscanner.domain.editor.PageMarkRenderer.applyMarksToFile(renderedFile, draft.marks)
            }

            // 5. Regenerate thumbnail & read dimensions
            val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            android.graphics.BitmapFactory.decodeFile(renderedFile.absolutePath, bounds)
            val wPx = if (bounds.outWidth > 0) bounds.outWidth else old.widthPx
            val hPx = if (bounds.outHeight > 0) bounds.outHeight else old.heightPx
            val thumbBmp = io.github.syedmsidsm.smscanner.domain.scan.ImageOrientation.decodeThumbnail(renderedFile, 720)
            if (thumbBmp != null) {
                try {
                    val tmpThumb = File(thumbFile.parentFile, "${thumbFile.name}.tmp")
                    tmpThumb.outputStream().use { out ->
                        thumbBmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 82, out)
                    }
                    if (!tmpThumb.renameTo(thumbFile)) {
                        tmpThumb.copyTo(thumbFile, overwrite = true)
                        tmpThumb.delete()
                    }
                } finally {
                    thumbBmp.recycle()
                }
            }

            val quadJson = draft.cropQuad?.takeIf { it.size == 8 }?.joinToString(",", prefix = "[", postfix = "]")
            val savedOrigPath = if (isDuplicate || draft.retakeFilePath != null) targetOrigRel else old.originalPath
            updatedEntities += old.copy(
                id = targetPageId,
                position = newPosition,
                sourcePath = targetSrcRel,
                originalPath = savedOrigPath,
                renderedPath = targetRenderedRel,
                thumbPath = targetThumbRel,
                widthPx = wPx,
                heightPx = hPx,
                cropQuad = quadJson,
                rotation = normRot,
                filter = draft.filter.name,
                brightness = draft.brightness,
                contrast = draft.contrast,
                marks = newMarksJson,
                ocrText = if (isDuplicate) old.ocrText else old.ocrText,
                ocrStatus = if (isDuplicate) "PENDING" else old.ocrStatus,
                ocrWordsPath = if (isDuplicate) null else old.ocrWordsPath,
                createdAt = if (isDuplicate) System.currentTimeMillis() else old.createdAt,
            )
        }

        if (updatedEntities.isEmpty() && !structureChanged) return@withContext true

        val now = System.currentTimeMillis()
        database.withTransaction {
            if (deletedPages.isNotEmpty()) {
                database.pageDao().deleteByIds(deletedPages.map { it.id })
            }
            if (updatedEntities.isNotEmpty()) {
                database.pageDao().insertAll(updatedEntities)
            }
            database.documentDao().update(
                doc.copy(
                    pageCount = drafts.size,
                    coverPageId = drafts.firstOrNull()?.pageId,
                    updatedAt = now,
                    pdfBuiltAt = null,
                ),
            )
        }
        // Clean up deleted page files after DB commit
        for (del in deletedPages) {
            purgeDeletedPageFiles(listOf(del))
        }
        PdfRebuildWorker.enqueue(appContext, docId)
        if (retakenOrCroppedIds.isNotEmpty() || drafts.any { it.pageId !in byId }) {
            io.github.syedmsidsm.smscanner.work.ReadTextWorker.enqueue(appContext, docId)
        }
        true
    }

    /**
     * Extracts [selectedDrafts] from [sourceDocId] into a brand-new document (SPEC Block 15.2).
     */
    suspend fun extractPagesToNewDocument(
        sourceDocId: String,
        selectedDrafts: List<PageEditorDraft>,
        newDocName: String,
    ): String? = withContext(Dispatchers.IO) {
        if (selectedDrafts.isEmpty()) return@withContext null
        val sourceDoc = database.documentDao().getById(sourceDocId) ?: return@withContext null
        val sourcePages = database.pageDao().getPages(sourceDocId).associateBy { it.id }

        val newDocId = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val cleanName = newDocName.trim().ifBlank { "${sourceDoc.name} (extracted)" }.take(80)
        val searchRowId = database.documentDao().nextSearchRowId()
        val newEntities = mutableListOf<PageEntity>()

        for ((pos, draft) in selectedDrafts.withIndex()) {
            val basePage = sourcePages[draft.pageId] ?: sourcePages[draft.sourcePageId] ?: continue
            val newPageId = UUID.randomUUID().toString()
            val origRel = fileStore.origRelPath(newDocId, newPageId)
            val srcRel = fileStore.srcRelPath(newDocId, newPageId)
            val renderedRel = fileStore.renderedRelPath(newDocId, newPageId)
            val thumbRel = fileStore.thumbRelPath(newDocId, newPageId)

            val origDst = fileStore.resolve(origRel)
            val srcDst = fileStore.resolve(srcRel)
            val renderedDst = fileStore.resolve(renderedRel)
            val thumbDst = fileStore.resolve(thumbRel)

            val srcOrig = draft.retakeFilePath?.let { File(it) }?.takeIf { it.exists() }
                ?: fileStore.resolve(basePage.originalPath ?: basePage.sourcePath)
            val srcImg = draft.croppedPreviewPath?.let { File(it) }?.takeIf { it.exists() }
                ?: draft.retakeFilePath?.let { File(it) }?.takeIf { it.exists() }
                ?: fileStore.resolve(basePage.sourcePath)

            if (srcOrig.exists()) srcOrig.copyTo(origDst, overwrite = true)
            if (srcImg.exists()) srcImg.copyTo(srcDst, overwrite = true)

            val normRot = ((draft.rotation % 360) + 360) % 360
            val ok = io.github.syedmsidsm.smscanner.domain.imaging.RenderPipeline.renderToFile(
                origFile = srcDst,
                cropQuad = null,
                rotationDeg = normRot,
                filter = draft.filter,
                destFile = renderedDst,
                croppedFile = srcDst,
                brightness = draft.brightness,
                contrast = draft.contrast,
                saturation = draft.saturation,
                warmth = draft.warmth,
            )
            if (!ok) continue
            if (draft.marks.isNotEmpty()) {
                io.github.syedmsidsm.smscanner.domain.editor.PageMarkRenderer.applyMarksToFile(renderedDst, draft.marks)
            }

            val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            android.graphics.BitmapFactory.decodeFile(renderedDst.absolutePath, bounds)
            val thumbBmp = io.github.syedmsidsm.smscanner.domain.scan.ImageOrientation.decodeThumbnail(renderedDst, 720)
            if (thumbBmp != null) {
                try {
                    thumbDst.outputStream().use { thumbBmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 82, it) }
                } finally {
                    thumbBmp.recycle()
                }
            }

            val quadJson = draft.cropQuad?.takeIf { it.size == 8 }?.joinToString(",", prefix = "[", postfix = "]")
            newEntities += PageEntity(
                id = newPageId,
                documentId = newDocId,
                position = pos,
                sourcePath = srcRel,
                originalPath = origRel,
                renderedPath = renderedRel,
                thumbPath = thumbRel,
                widthPx = if (bounds.outWidth > 0) bounds.outWidth else basePage.widthPx,
                heightPx = if (bounds.outHeight > 0) bounds.outHeight else basePage.heightPx,
                cropQuad = quadJson,
                rotation = normRot,
                filter = draft.filter.name,
                brightness = draft.brightness,
                contrast = draft.contrast,
                marks = io.github.syedmsidsm.smscanner.domain.editor.PageMarkJson.encode(draft.marks),
                ocrStatus = "PENDING",
                createdAt = now,
            )
        }

        if (newEntities.isEmpty()) return@withContext null
        val newDoc = DocumentEntity(
            id = newDocId,
            searchRowId = searchRowId,
            name = cleanName,
            kind = "SCAN",
            createdAt = now,
            updatedAt = now,
            pageCount = newEntities.size,
            coverPageId = newEntities.first().id,
            pageSize = sourceDoc.pageSize,
        )
        database.withTransaction {
            database.documentDao().upsert(newDoc)
            database.pageDao().insertAll(newEntities)
            database.documentDao().upsertSearchIndex(searchRowId, SearchNormalizer.normalize(cleanName), "")
        }
        PdfRebuildWorker.enqueue(appContext, newDocId)
        io.github.syedmsidsm.smscanner.work.ReadTextWorker.enqueue(appContext, newDocId, keepExisting = true)
        io.github.syedmsidsm.smscanner.work.ReadTextWorker.enqueue(appContext, newDocId)
        newDocId
    }

    private fun parseCropQuad(raw: String?): List<Float>? {
        if (raw.isNullOrBlank()) return null
        val nums = raw.trim().removePrefix("[").removeSuffix("]")
            .split(',')
            .mapNotNull { it.trim().toFloatOrNull() }
        return nums.takeIf { it.size == 8 }
    }
}
