package io.github.syedmsidsm.smscanner.data.repo

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.room.withTransaction
import io.github.syedmsidsm.smscanner.data.db.DocumentEntity
import io.github.syedmsidsm.smscanner.data.db.PageEntity
import io.github.syedmsidsm.smscanner.data.db.SMscannerDatabase
import io.github.syedmsidsm.smscanner.data.files.FileStore
import io.github.syedmsidsm.smscanner.data.files.ScanSession
import io.github.syedmsidsm.smscanner.data.files.ScanSessionPage
import io.github.syedmsidsm.smscanner.data.files.ScanSessionStore
import io.github.syedmsidsm.smscanner.data.settings.AppSettings
import io.github.syedmsidsm.smscanner.data.settings.PageFilter
import io.github.syedmsidsm.smscanner.domain.imaging.RenderPipeline
import io.github.syedmsidsm.smscanner.domain.scan.CropGeometry
import io.github.syedmsidsm.smscanner.domain.scan.ImageOrientation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/**
 * Atomically saves a ScanSession into Room + private document storage (SPEC 5.3, Block 6 step 1).
 * Files are written first, then all DB rows are committed inside one Room transaction.
 * If an exception/crash occurs before commit, staged files are rolled back so no half-saved document exists.
 */
class AddPagesUseCase(
    private val database: SMscannerDatabase,
    private val fileStore: FileStore,
    private val scanSessionStore: ScanSessionStore,
) {
    /**
     * Hydrates a temporary ScanSession from an existing saved document so the user can reopen Review
     * to change filters, rotate, re-crop, retake, or reorder pages.
     */
    suspend fun openDocumentAsEditSession(docId: String): String? = withContext(Dispatchers.IO) {
        val doc = database.documentDao().getById(docId) ?: return@withContext null
        val pages = database.pageDao().getPages(docId)
        if (pages.isEmpty()) return@withContext null
        var session = scanSessionStore.createNewSession(doc.createdAt).copy(docName = doc.name)
        val sessionPages = ArrayList<ScanSessionPage>(pages.size)
        for (p in pages) {
            val (pageId, destOrig) = scanSessionStore.newPageFile(session.sessionId)
            val origSrc = p.originalPath?.let { fileStore.resolve(it) }?.takeIf { it.exists() }
                ?: fileStore.resolve(p.sourcePath)
            if (!origSrc.exists()) continue
            copyAtomically(origSrc, destOrig)

            val srcFile = fileStore.resolve(p.sourcePath)
            var croppedName: String? = null
            if (srcFile.exists() && srcFile.canonicalPath != origSrc.canonicalPath) {
                val destCrop = scanSessionStore.croppedPageFile(session.sessionId, pageId)
                copyAtomically(srcFile, destCrop)
                croppedName = destCrop.name
            }

            val parsedCorners = p.cropQuad
                ?.trim()
                ?.removePrefix("[")
                ?.removeSuffix("]")
                ?.split(",")
                ?.mapNotNull { it.trim().toFloatOrNull() }
                ?.takeIf { it.size == 8 }
            val filter = runCatching { PageFilter.valueOf(p.filter) }.getOrDefault(PageFilter.ORIGINAL)

            sessionPages.add(
                ScanSessionPage(
                    id = pageId,
                    fileName = destOrig.name,
                    capturedAt = p.createdAt,
                    blurry = false,
                    corners = parsedCorners,
                    edgeConfidence = 1f,
                    unsure = false,
                    croppedFileName = croppedName,
                    rotationDeg = p.rotation,
                    filter = filter,
                    blurryDismissed = true,
                ),
            )
        }
        if (sessionPages.isEmpty()) {
            scanSessionStore.discardSession(session.sessionId)
            return@withContext null
        }
        session = session.copy(pages = sessionPages)
        scanSessionStore.saveSession(session)
        session.sessionId
    }

    suspend fun saveSession(
        session: ScanSession,
        settings: AppSettings,
        targetDocumentId: String? = null,
        replaceExistingPages: Boolean = false,
        kind: String = "SCAN",
        sourceName: String? = null,
        beforeDbCommitHook: (() -> Unit)? = null,
    ): String = withContext(Dispatchers.IO) {
        require(session.pages.isNotEmpty()) { "Cannot save an empty scan session" }
        val now = System.currentTimeMillis()
        val isAppending = targetDocumentId != null && !replaceExistingPages
        val isReplacing = targetDocumentId != null && replaceExistingPages
        val docId = targetDocumentId ?: UUID.randomUUID().toString().lowercase()
        val createdFiles = ArrayList<File>()

        try {
            val existingPages = if (targetDocumentId != null) database.pageDao().getPages(docId) else emptyList()
            val startPos = if (isAppending) existingPages.size else 0
            val newPageEntities = ArrayList<PageEntity>(session.pages.size)

            for ((idx, sp) in session.pages.withIndex()) {
                val pageId = UUID.randomUUID().toString().lowercase()
                val origSrc = scanSessionStore.pageFile(session.sessionId, sp.fileName)
                val croppedSrc = sp.croppedFileName?.let { scanSessionStore.pageFile(session.sessionId, it) }
                val preRenderedSrc = sp.renderedFileName?.let { scanSessionStore.pageFile(session.sessionId, it) }

                val origRel = fileStore.origRelPath(docId, pageId)
                val srcRel = fileStore.srcRelPath(docId, pageId)
                val renderedRel = fileStore.renderedRelPath(docId, pageId)
                val thumbRel = fileStore.thumbRelPath(docId, pageId)

                val origDest = fileStore.resolve(origRel)
                val srcDest = fileStore.resolve(srcRel)
                val renderedDest = fileStore.resolve(renderedRel)
                val thumbDest = fileStore.resolve(thumbRel)

                copyAtomically(origSrc, origDest)
                createdFiles.add(origDest)

                val sourceImg = if (croppedSrc != null && croppedSrc.exists()) croppedSrc else origSrc
                copyAtomically(sourceImg, srcDest)
                createdFiles.add(srcDest)

                if (preRenderedSrc != null && preRenderedSrc.exists()) {
                    copyAtomically(preRenderedSrc, renderedDest)
                } else {
                    val quad = CropGeometry.fromNormalizedList(sp.corners)
                    val ok = RenderPipeline.renderToFile(
                        origFile = origSrc,
                        cropQuad = quad,
                        rotationDeg = sp.rotationDeg,
                        filter = sp.filter,
                        destFile = renderedDest,
                        croppedFile = croppedSrc,
                    )
                    if (!ok) copyAtomically(sourceImg, renderedDest)
                }
                createdFiles.add(renderedDest)

                // Generate 360 px long-side thumbnail (JPEG 80, SPEC 7.1)
                writeThumbnail(renderedDest, thumbDest)
                createdFiles.add(thumbDest)

                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(renderedDest.absolutePath, bounds)
                val wPx = bounds.outWidth.coerceAtLeast(1)
                val hPx = bounds.outHeight.coerceAtLeast(1)

                val cropQuadJson = sp.corners?.takeIf { it.size == 8 }?.joinToString(
                    prefix = "[",
                    postfix = "]",
                ) { it.toString() }

                newPageEntities.add(
                    PageEntity(
                        id = pageId,
                        documentId = docId,
                        position = startPos + idx,
                        sourcePath = srcRel,
                        originalPath = origRel,
                        renderedPath = renderedRel,
                        thumbPath = thumbRel,
                        widthPx = wPx,
                        heightPx = hPx,
                        cropQuad = cropQuadJson,
                        rotation = sp.rotationDeg,
                        filter = sp.filter.name,
                        brightness = 0,
                        contrast = 0,
                        marks = "[]",
                        ocrText = null,
                        ocrLangs = null,
                        ocrStatus = if (settings.readText) "PENDING" else "NONE",
                        ocrWordsPath = null,
                        createdAt = sp.capturedAt,
                    ),
                )
            }

            // Optional test hook for crash-atomicity verification (SPEC Block 6 step 1 Check)
            beforeDbCommitHook?.invoke()

            val docName = session.docName.trim().ifBlank {
                RenderPipeline.formatDefaultDocName(settings.namePattern, session.createdAt)
            }

            database.withTransaction {
                val docDao = database.documentDao()
                val pageDao = database.pageDao()
                when {
                    isReplacing -> {
                        val existingDoc = docDao.getById(docId)
                            ?: error("Target document $docId not found")
                        pageDao.deleteAllForDocument(docId)
                        pageDao.insertAll(newPageEntities)
                        docDao.rename(docId, docName, now)
                        docDao.updatePageSummary(docId, newPageEntities.size, newPageEntities.first().id, now)
                        docDao.upsertSearchIndex(existingDoc.searchRowId, docName, "")
                    }
                    isAppending -> {
                        val existingDoc = docDao.getById(docId)
                            ?: error("Target document $docId not found")
                        pageDao.insertAll(newPageEntities)
                        val allCount = existingPages.size + newPageEntities.size
                        val cover = existingDoc.coverPageId ?: newPageEntities.first().id
                        docDao.updatePageSummary(docId, allCount, cover, now)
                    }
                    else -> {
                        val searchRowId = docDao.nextSearchRowId()
                        val doc = DocumentEntity(
                            id = docId,
                            searchRowId = searchRowId,
                            name = docName,
                            kind = kind,
                            createdAt = now,
                            updatedAt = now,
                            pageCount = newPageEntities.size,
                            coverPageId = newPageEntities.first().id,
                            pageSize = settings.pageSize.name,
                            locked = 0,
                            deletedAt = null,
                            pdfBuiltAt = null,
                            mirrorUri = null,
                            sourceName = sourceName,
                        )
                        docDao.upsert(doc)
                        pageDao.insertAll(newPageEntities)
                        docDao.upsertSearchIndex(searchRowId, docName, "")
                    }
                }
            }

            if (isReplacing) {
                for (old in existingPages) {
                    fileStore.resolve(old.sourcePath).delete()
                    old.originalPath?.let { fileStore.resolve(it).delete() }
                    fileStore.resolve(old.renderedPath).delete()
                    fileStore.resolve(old.thumbPath).delete()
                }
            }

            // Only discard the temporary scan session AFTER the DB transaction succeeded
            scanSessionStore.discardSession(session.sessionId)
            docId
        } catch (t: Throwable) {
            // Roll back any newly written files so a crash never leaves orphaned or half-saved artifacts
            if (targetDocumentId == null) {
                fileStore.deleteDocumentFiles(docId)
            } else {
                createdFiles.forEach { it.delete() }
            }
            throw t
        }
    }

    private fun copyAtomically(src: File, dest: File) {
        dest.parentFile?.mkdirs()
        val tmp = File(dest.parentFile, "${dest.name}.tmp")
        src.copyTo(tmp, overwrite = true)
        if (!tmp.renameTo(dest)) {
            tmp.copyTo(dest, overwrite = true)
            tmp.delete()
        }
    }

    private fun writeThumbnail(renderedFile: File, thumbFile: File) {
        thumbFile.parentFile?.mkdirs()
        val bmp = ImageOrientation.decodeThumbnail(renderedFile, maxSidePx = 360)
        if (bmp != null) {
            val tmp = File(thumbFile.parentFile, "${thumbFile.name}.tmp")
            try {
                tmp.outputStream().use { out ->
                    bmp.compress(Bitmap.CompressFormat.JPEG, 80, out)
                }
                if (!tmp.renameTo(thumbFile)) {
                    tmp.copyTo(thumbFile, overwrite = true)
                    tmp.delete()
                }
            } finally {
                bmp.recycle()
            }
        } else {
            copyAtomically(renderedFile, thumbFile)
        }
    }
}
