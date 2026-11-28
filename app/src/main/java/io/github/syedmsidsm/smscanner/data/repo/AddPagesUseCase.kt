package io.github.syedmsidsm.smscanner.data.repo

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.room.withTransaction
import io.github.syedmsidsm.smscanner.data.db.DocumentEntity
import io.github.syedmsidsm.smscanner.data.db.PageEntity
import io.github.syedmsidsm.smscanner.data.db.SMscannerDatabase
import io.github.syedmsidsm.smscanner.data.files.FileStore
import io.github.syedmsidsm.smscanner.data.files.ScanSession
import io.github.syedmsidsm.smscanner.data.files.ScanSessionStore
import io.github.syedmsidsm.smscanner.data.settings.AppSettings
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
    suspend fun saveSession(
        session: ScanSession,
        settings: AppSettings,
        targetDocumentId: String? = null,
        beforeDbCommitHook: (() -> Unit)? = null,
    ): String = withContext(Dispatchers.IO) {
        require(session.pages.isNotEmpty()) { "Cannot save an empty scan session" }
        val now = System.currentTimeMillis()
        val isAppending = targetDocumentId != null
        val docId = targetDocumentId ?: UUID.randomUUID().toString().lowercase()
        val createdFiles = ArrayList<File>()

        try {
            val existingPages = if (isAppending) database.pageDao().getPages(docId) else emptyList()
            val startPos = existingPages.size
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
                        ocrStatus = "NONE",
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
                if (isAppending) {
                    val existingDoc = docDao.getById(docId)
                        ?: error("Target document $docId not found")
                    pageDao.insertAll(newPageEntities)
                    val allCount = existingPages.size + newPageEntities.size
                    val cover = existingDoc.coverPageId ?: newPageEntities.first().id
                    docDao.updatePageSummary(docId, allCount, cover, now)
                } else {
                    val searchRowId = docDao.nextSearchRowId()
                    val doc = DocumentEntity(
                        id = docId,
                        searchRowId = searchRowId,
                        name = docName,
                        kind = "SCAN",
                        createdAt = now,
                        updatedAt = now,
                        pageCount = newPageEntities.size,
                        coverPageId = newPageEntities.first().id,
                        pageSize = settings.pageSize.name,
                        locked = 0,
                        deletedAt = null,
                        pdfBuiltAt = null,
                        mirrorUri = null,
                        sourceName = null,
                    )
                    docDao.upsert(doc)
                    pageDao.insertAll(newPageEntities)
                    docDao.upsertSearchIndex(searchRowId, docName, "")
                }
            }

            // Only discard the temporary scan session AFTER the DB transaction succeeded
            scanSessionStore.discardSession(session.sessionId)
            docId
        } catch (t: Throwable) {
            // Roll back any newly written files so a crash never leaves orphaned or half-saved artifacts
            if (!isAppending) {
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
