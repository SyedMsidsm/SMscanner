package io.github.syedmsidsm.smscanner.domain.backup

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.StatFs
import androidx.room.withTransaction
import io.github.syedmsidsm.smscanner.BuildConfig
import io.github.syedmsidsm.smscanner.data.db.DocumentEntity
import io.github.syedmsidsm.smscanner.data.db.DocumentTagCrossRef
import io.github.syedmsidsm.smscanner.data.db.PageEntity
import io.github.syedmsidsm.smscanner.data.db.QrHistoryEntity
import io.github.syedmsidsm.smscanner.data.db.SMscannerDatabase
import io.github.syedmsidsm.smscanner.data.db.SignatureEntity
import io.github.syedmsidsm.smscanner.data.db.TagEntity
import io.github.syedmsidsm.smscanner.data.db.WorkflowEntity
import io.github.syedmsidsm.smscanner.data.files.FileStore
import io.github.syedmsidsm.smscanner.data.files.SafePaths
import io.github.syedmsidsm.smscanner.data.repo.DocumentRepository
import io.github.syedmsidsm.smscanner.data.settings.SettingsRepository
import io.github.syedmsidsm.smscanner.domain.scan.ImageOrientation
import io.github.syedmsidsm.smscanner.work.PdfRebuildWorker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID

data class BackupWriteResult(
    val documentCount: Int,
    val pageCount: Int,
    val sizeBytes: Long,
    val createdAt: Long,
)

sealed interface BackupInspectResult {
    data class NeedsPassword(val tempFile: File) : BackupInspectResult
    data class Ready(
        val tempZipFile: File,
        val inspected: InspectedBackup,
        val alreadyOnPhoneCount: Int,
    ) : BackupInspectResult
}

data class RestoreResult(
    val restoredDocs: Int,
    val skippedDocs: Int,
    val restoredPages: Int,
)

/**
 * Coordinates snapshot, verified `.smbackup` writing (plain or AES-256-GCM encrypted),
 * S1/S2/S9 inspection, and additive restore (SPEC Block 10 steps 3–6).
 */
class BackupManager(
    private val appContext: Context,
    private val database: SMscannerDatabase,
    private val fileStore: FileStore,
    private val documentRepository: DocumentRepository,
    private val settingsRepository: SettingsRepository,
) {
    private val backupTmpDir: File get() = File(fileStore.cacheDir, "backup_tmp").apply { mkdirs() }
    private val docsRoot: File get() = File(fileStore.filesDir, "docs").apply { mkdirs() }
    private val signaturesRoot: File get() = File(fileStore.filesDir, "signatures").apply { mkdirs() }

    fun availableStorageBytes(): Long = runCatching {
        StatFs(fileStore.filesDir.absolutePath).availableBytes
    }.getOrDefault(512L * 1024L * 1024L)

    /**
     * Writes a verified backup (optionally AES-256-GCM encrypted) to [destUri] via ContentResolver.
     */
    suspend fun writeBackupToUri(
        destUri: Uri,
        password: CharArray? = null,
        onProgress: (donePages: Int, totalPages: Int) -> Unit = { _, _ -> },
    ): BackupWriteResult = withContext(Dispatchers.IO) {
        if (availableStorageBytes() < 50L * 1024L * 1024L) {
            throw IOException("Not enough space to save. Free up at least 50 MB and try again.")
        }
        val runId = UUID.randomUUID().toString()
        val rawZip = File(backupTmpDir, "raw_$runId.zip")
        val finalTemp = if (password != null) File(backupTmpDir, "enc_$runId.smbackup") else rawZip
        try {
            val (manifest, data, archiveFiles, totalPages) = snapshotLibrary()
            ensureActive()
            BackupArchive.writeZip(
                destZip = rawZip,
                manifest = manifest,
                data = data,
                files = archiveFiles,
            ) { doneFiles, totalFiles ->
                val scaled = if (totalFiles <= 0) totalPages else (doneFiles * totalPages) / totalFiles
                onProgress(scaled, totalPages)
            }
            ensureActive()
            if (password != null) {
                BackupCrypto.encryptFile(rawZip, finalTemp, password)
            }
            ensureActive()
            val expectedSize = finalTemp.length()
            val writtenBytes = copyFileToUri(finalTemp, destUri)
            if (writtenBytes != expectedSize) {
                throw IOException("Backup size verification failed ($writtenBytes != $expectedSize bytes)")
            }
            settingsRepository.recordBackupSuccess(manifest.createdAt, expectedSize)
            BackupWriteResult(
                documentCount = manifest.documentCount,
                pageCount = manifest.pageCount,
                sizeBytes = expectedSize,
                createdAt = manifest.createdAt,
            )
        } catch (e: CancellationException) {
            runCatching { appContext.contentResolver.delete(destUri, null, null) }
            throw e
        } finally {
            rawZip.delete()
            if (finalTemp !== rawZip) finalTemp.delete()
        }
    }

    /**
     * Copies a user-picked backup URI into private temp storage and inspects it (or detects AES-256-GCM password protection).
     */
    suspend fun inspectBackupUri(sourceUri: Uri): BackupInspectResult = withContext(Dispatchers.IO) {
        val runId = UUID.randomUUID().toString()
        val tempIn = File(backupTmpDir, "in_$runId.smbackup")
        try {
            val input = appContext.contentResolver.openInputStream(sourceUri)
                ?: throw InvalidBackupException("Couldn't open the selected backup file.")
            input.use { ins ->
                FileOutputStream(tempIn).use { fos ->
                    ins.copyTo(fos, bufferSize = 65_536)
                }
            }
            if (BackupCrypto.isEncrypted(tempIn)) {
                return@withContext BackupInspectResult.NeedsPassword(tempIn)
            }
            inspectPlainZipFile(tempIn)
        } catch (e: Exception) {
            tempIn.delete()
            throw e
        }
    }

    /**
     * Decrypts a previously copied encrypted backup file with [password] and inspects the inner ZIP.
     */
    suspend fun unlockAndInspect(encFile: File, password: CharArray): BackupInspectResult.Ready =
        withContext(Dispatchers.IO) {
            val decZip = File(backupTmpDir, "dec_${UUID.randomUUID()}.zip")
            try {
                BackupCrypto.decryptFile(encFile, decZip, password)
                val ready = inspectPlainZipFile(decZip)
                encFile.delete()
                ready
            } catch (e: Exception) {
                decZip.delete()
                throw e
            }
        }

    private suspend fun inspectPlainZipFile(zipFile: File): BackupInspectResult.Ready {
        val budget = (availableStorageBytes() - BackupArchive.FREE_SPACE_HEADROOM_BYTES)
            .coerceAtLeast(32L * 1024L * 1024L)
        val inspected = BackupArchive.inspectZip(zipFile, maxTotalBytes = budget)
        val existingIds = database.backupDao().getAllDocuments().map { it.id }.toSet()
        val alreadyOnPhone = inspected.data.documents.count { it.id in existingIds }
        return BackupInspectResult.Ready(
            tempZipFile = zipFile,
            inspected = inspected,
            alreadyOnPhoneCount = alreadyOnPhone,
        )
    }

    /**
     * Restores documents additively from an already-inspected [ready] backup (SPEC Block 10 step 5).
     */
    suspend fun restore(
        ready: BackupInspectResult.Ready,
        onProgress: (donePages: Int, totalPages: Int) -> Unit = { _, _ -> },
    ): RestoreResult = withContext(Dispatchers.IO) {
        val data = ready.inspected.data
        val existingDocIds = database.backupDao().getAllDocuments().map { it.id }.toSet()
        val docsToRestore = data.documents.filter { it.id !in existingDocIds }
        val skippedCount = data.documents.size - docsToRestore.size
        val restoreDocIdSet = docsToRestore.map { it.id }.toSet()
        val pagesToRestore = data.pages.filter { it.resolvedDocumentId() in restoreDocIdSet }

        val budget = (availableStorageBytes() - BackupArchive.FREE_SPACE_HEADROOM_BYTES)
            .coerceAtLeast(32L * 1024L * 1024L)
        val totalPages = pagesToRestore.size.coerceAtLeast(1)

        try {
            // 1. Write all files first via temp + rename (SPEC Block 10 step 5)
            BackupArchive.extractFiles(
                zipFile = ready.tempZipFile,
                docsRoot = docsRoot,
                signaturesRoot = signaturesRoot,
                skipDocIds = existingDocIds,
                maxTotalBytes = budget,
            ) { extracted ->
                onProgress((extracted / 2).coerceAtMost(totalPages), totalPages)
            }

            // Generate thumbnails for restored pages so Home/Document show them right away
            for ((idx, p) in pagesToRestore.withIndex()) {
                val docId = p.resolvedDocumentId()
                val rendered = fileStore.resolve(fileStore.renderedRelPath(docId, p.id))
                val src = fileStore.resolve(fileStore.srcRelPath(docId, p.id))
                val thumbTarget = fileStore.resolve(fileStore.thumbRelPath(docId, p.id))
                val thumbSrc = when {
                    rendered.exists() -> rendered
                    src.exists() -> src
                    else -> null
                }
                if (thumbSrc != null && !thumbTarget.exists()) {
                    val bmp = ImageOrientation.decodeThumbnail(thumbSrc, maxSidePx = 360)
                    if (bmp != null) {
                        val tmpThumb = File(thumbTarget.parentFile, "${thumbTarget.name}.tmp")
                        runCatching {
                            FileOutputStream(tmpThumb).use { bmp.compress(Bitmap.CompressFormat.JPEG, 82, it) }
                            tmpThumb.renameTo(thumbTarget)
                        }
                        bmp.recycle()
                    }
                }
                onProgress(idx + 1, totalPages)
            }

            // 2. Insert all database rows in one atomic transaction
            database.withTransaction {
                val docDao = database.documentDao()
                val pageDao = database.pageDao()
                val tagDao = database.tagDao()
                val backupDao = database.backupDao()

                // Merge tags by case-insensitive name
                val oldTagIdToNewId = mutableMapOf<Long, Long>()
                for (t in data.tags) {
                    val existing = tagDao.findByName(t.name.trim())
                    val newId = if (existing != null) {
                        existing.id
                    } else {
                        val inserted = tagDao.insert(TagEntity(name = t.name.trim(), createdAt = t.createdAt))
                        if (inserted > 0) inserted else tagDao.findByName(t.name.trim())?.id ?: continue
                    }
                    oldTagIdToNewId[t.id] = newId
                }

                var nextRowId = docDao.nextSearchRowId()
                val pagesByDoc = pagesToRestore.groupBy { it.resolvedDocumentId() }
                for (d in docsToRestore) {
                    val docPages = pagesByDoc[d.id].orEmpty().sortedBy { it.position }
                    val coverId = d.coverPageId?.takeIf { cid -> docPages.any { it.id == cid } }
                        ?: docPages.firstOrNull()?.id
                    val entity = DocumentEntity(
                        id = d.id,
                        searchRowId = nextRowId++,
                        name = d.name.ifBlank { "Restored document" }.take(120),
                        kind = d.kind.ifBlank { "DOCS" },
                        createdAt = if (d.createdAt > 0) d.createdAt else System.currentTimeMillis(),
                        updatedAt = if (d.updatedAt > 0) d.updatedAt else System.currentTimeMillis(),
                        pageCount = docPages.size,
                        coverPageId = coverId,
                        pageSize = d.pageSize.ifBlank { "A4" },
                        locked = if (d.locked != 0 || d.isLocked) 1 else 0,
                        deletedAt = d.deletedAt,
                        pdfBuiltAt = null,
                        mirrorUri = null,
                        sourceName = d.sourceName,
                    )
                    docDao.upsert(entity)
                    val pageEntities = docPages.mapIndexed { idx, p ->
                        val origRel = fileStore.origRelPath(d.id, p.id)
                        val hasOrig = p.hasOriginal || fileStore.resolve(origRel).exists()
                        val ocrRel = fileStore.ocrWordsRelPath(d.id, p.id)
                        val hasOcr = p.hasOcrWords || fileStore.resolve(ocrRel).exists()
                        PageEntity(
                            id = p.id,
                            documentId = d.id,
                            position = idx,
                            sourcePath = fileStore.srcRelPath(d.id, p.id),
                            originalPath = if (hasOrig) origRel else null,
                            renderedPath = fileStore.renderedRelPath(d.id, p.id),
                            thumbPath = fileStore.thumbRelPath(d.id, p.id),
                            widthPx = p.widthPx,
                            heightPx = p.heightPx,
                            cropQuad = p.cropQuad,
                            rotation = p.rotation,
                            filter = p.resolvedFilter(),
                            brightness = p.brightness,
                            contrast = p.contrast,
                            marks = p.resolvedMarks(),
                            ocrText = p.ocrText,
                            ocrLangs = p.resolvedOcrLangs(),
                            ocrStatus = p.ocrStatus.ifBlank { if (!p.ocrText.isNullOrBlank()) "DONE" else "NONE" },
                            ocrWordsPath = if (hasOcr) ocrRel else null,
                            createdAt = if (p.createdAt > 0) p.createdAt else entity.createdAt,
                        )
                    }
                    if (pageEntities.isNotEmpty()) pageDao.insertAll(pageEntities)
                }

                for (dt in data.documentTags) {
                    val docId = dt.resolvedDocumentId()
                    if (docId !in restoreDocIdSet) continue
                    val mappedTagId = oldTagIdToNewId[dt.tagId] ?: continue
                    tagDao.insertCrossRef(DocumentTagCrossRef(documentId = docId, tagId = mappedTagId))
                }

                if (data.qrHistory.isNotEmpty()) {
                    backupDao.insertQrHistory(
                        data.qrHistory.map {
                            QrHistoryEntity(
                                rawValue = it.rawValue,
                                format = it.format,
                                valueType = it.valueType,
                                source = it.source,
                                scannedAt = it.resolvedScannedAt(),
                            )
                        },
                    )
                }
                if (data.signatures.isNotEmpty()) {
                    backupDao.insertSignatures(
                        data.signatures.map {
                            SignatureEntity(id = it.id, path = "signatures/${it.id}.png", createdAt = it.createdAt)
                        },
                    )
                }
                if (data.workflows.isNotEmpty()) {
                    backupDao.insertWorkflows(
                        data.workflows.map {
                            WorkflowEntity(
                                id = it.id,
                                name = it.name,
                                stepsJson = it.stepsJson,
                                builtIn = it.builtIn,
                                sortOrder = it.sortOrder,
                                createdAt = it.createdAt,
                            )
                        },
                    )
                }
            }

            // 3. Rebuild search index & enqueue PDF rebuild for restored live documents
            for (d in docsToRestore) {
                documentRepository.rebuildSearchIndex(d.id)
                if (d.deletedAt == null) {
                    PdfRebuildWorker.enqueue(appContext, d.id)
                }
            }

            RestoreResult(
                restoredDocs = docsToRestore.size,
                skippedDocs = skippedCount,
                restoredPages = pagesToRestore.size,
            )
        } finally {
            ready.tempZipFile.delete()
        }
    }

    suspend fun hasChangesSince(lastBackupAt: Long): Boolean = withContext(Dispatchers.IO) {
        val docs = database.backupDao().getAllDocuments()
        if (docs.isEmpty()) return@withContext false
        if (lastBackupAt <= 0L) return@withContext true
        database.backupDao().getMaxDocumentUpdatedAt() > lastBackupAt
    }

    private data class SnapshotBundle(
        val manifest: BackupManifestDto,
        val data: BackupDataDto,
        val files: List<BackupArchiveFile>,
        val totalPages: Int,
    )

    private suspend fun snapshotLibrary(): SnapshotBundle {
        val now = System.currentTimeMillis()
        val (docs, pages, tags, docTags, qr, sigs, wfs) = database.withTransaction {
            val dao = database.backupDao()
            SnapshotTables(
                docs = dao.getAllDocuments(),
                pages = dao.getAllPages(),
                tags = dao.getAllTags(),
                docTags = dao.getAllDocumentTags(),
                qr = dao.getAllQrHistory(),
                sigs = dao.getAllSignatures(),
                wfs = dao.getAllWorkflows(),
            )
        }

        fun resolveExistingFile(rel: String?): File? =
            rel?.takeIf { it.isNotBlank() }
                ?.let { runCatching { fileStore.resolve(it) }.getOrNull() }
                ?.takeIf { it.isFile }

        val files = mutableListOf<BackupArchiveFile>()
        val pageDtos = pages.map { p ->
            val srcFile = resolveExistingFile(p.sourcePath)
            if (srcFile != null) {
                files += BackupArchiveFile("files/docs/${p.documentId}/src/${p.id}.jpg", srcFile, stored = true)
            }
            val origFile = resolveExistingFile(p.originalPath)
            if (origFile != null) {
                files += BackupArchiveFile("files/docs/${p.documentId}/orig/${p.id}.jpg", origFile, stored = true)
            }
            val renderedFile = resolveExistingFile(p.renderedPath)
            if (renderedFile != null) {
                files += BackupArchiveFile("files/docs/${p.documentId}/pages/${p.id}.jpg", renderedFile, stored = true)
            }
            val ocrFile = resolveExistingFile(p.ocrWordsPath)
            if (ocrFile != null) {
                files += BackupArchiveFile("files/docs/${p.documentId}/ocr/${p.id}.json", ocrFile, stored = false)
            }
            BackupPageDto(
                id = p.id,
                documentId = p.documentId,
                position = p.position,
                widthPx = p.widthPx,
                heightPx = p.heightPx,
                cropQuad = p.cropQuad,
                rotation = p.rotation,
                filter = p.filter,
                brightness = p.brightness,
                contrast = p.contrast,
                marks = p.marks,
                ocrText = p.ocrText,
                ocrLangs = p.ocrLangs,
                ocrStatus = p.ocrStatus,
                hasOriginal = origFile != null,
                hasOcrWords = ocrFile != null,
                createdAt = p.createdAt,
            )
        }

        for (s in sigs) {
            val sf = resolveExistingFile(s.path)
            if (sf != null && SafePaths.isValidUuidV4(s.id)) {
                files += BackupArchiveFile("files/signatures/${s.id}.png", sf, stored = true)
            }
        }

        val data = BackupDataDto(
            documents = docs.map { d ->
                BackupDocumentDto(
                    id = d.id,
                    name = d.name,
                    kind = d.kind,
                    createdAt = d.createdAt,
                    updatedAt = d.updatedAt,
                    pageCount = d.pageCount,
                    coverPageId = d.coverPageId,
                    pageSize = d.pageSize,
                    locked = d.locked,
                    deletedAt = d.deletedAt,
                    sourceName = d.sourceName,
                )
            },
            pages = pageDtos,
            tags = tags.map { BackupTagDto(id = it.id, name = it.name, createdAt = it.createdAt) },
            documentTags = docTags.map { BackupDocumentTagDto(documentId = it.documentId, tagId = it.tagId) },
            qrHistory = qr.map {
                BackupQrDto(
                    id = it.id,
                    rawValue = it.rawValue,
                    format = it.format,
                    valueType = it.valueType,
                    source = it.source,
                    scannedAt = it.scannedAt,
                )
            },
            signatures = sigs.map { BackupSignatureDto(id = it.id, createdAt = it.createdAt) },
            workflows = wfs.map {
                BackupWorkflowDto(
                    id = it.id,
                    name = it.name,
                    stepsJson = it.stepsJson,
                    builtIn = it.builtIn,
                    sortOrder = it.sortOrder,
                    createdAt = it.createdAt,
                )
            },
        )
        val manifest = BackupManifestDto(
            format = BackupManifestDto.FORMAT_SMSCANNER,
            formatVersion = BackupManifestDto.CURRENT_VERSION,
            appVersionName = BuildConfig.VERSION_NAME,
            appVersionCode = BuildConfig.VERSION_CODE.toLong(),
            createdAt = now,
            documentCount = docs.size,
            pageCount = pages.size,
            fileCount = files.size,
        )
        return SnapshotBundle(manifest, data, files, pages.size)
    }

    private data class SnapshotTables(
        val docs: List<DocumentEntity>,
        val pages: List<PageEntity>,
        val tags: List<TagEntity>,
        val docTags: List<DocumentTagCrossRef>,
        val qr: List<QrHistoryEntity>,
        val sigs: List<SignatureEntity>,
        val wfs: List<WorkflowEntity>,
    )

    private fun copyFileToUri(src: File, destUri: Uri): Long {
        val os = if (destUri.scheme == "file" && !destUri.path.isNullOrBlank()) {
            val f = File(destUri.path!!)
            f.parentFile?.mkdirs()
            FileOutputStream(f)
        } else {
            appContext.contentResolver.openOutputStream(destUri, "w")
                ?: throw IOException("Couldn't write to the chosen backup location.")
        }
        var total = 0L
        os.use { out ->
            FileInputStream(src).use { ins ->
                val buf = ByteArray(65_536)
                while (true) {
                    val n = ins.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    total += n
                }
                out.flush()
            }
        }
        return total
    }
}
