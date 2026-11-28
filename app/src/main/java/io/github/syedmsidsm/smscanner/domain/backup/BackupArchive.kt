package io.github.syedmsidsm.smscanner.domain.backup

import io.github.syedmsidsm.smscanner.data.files.SafePaths
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class InvalidBackupException(message: String) : Exception(message)

data class BackupArchiveFile(
    val entryName: String,
    val sourceFile: File,
    val stored: Boolean,
)

data class InspectedBackup(
    val manifest: BackupManifestDto,
    val data: BackupDataDto,
    val isFromOldApp: Boolean,
    val totalEntries: Int,
    val totalUncompressedBytes: Long,
)

/**
 * Hardened `.smbackup` ZIP writer and reader enforcing SPEC rules S1 and S2:
 * - Known entry names only (`manifest.json`, `data.json`, `files/docs/{uuid}/{src|orig|pages|ocr}/{uuid}.{jpg|json}`, `files/signatures/{uuid}.png`)
 * - Strict UUID v4 validation on every document, page, signature, and workflow ID
 * - Entry count <= 100,000; JSON <= 50 MB; single image <= 200 MB; total uncompressed <= available budget
 */
object BackupArchive {
    const val MAX_ENTRIES = 100_000
    const val MAX_JSON_BYTES = 50L * 1024L * 1024L
    const val MAX_IMAGE_BYTES = 200L * 1024L * 1024L
    const val FREE_SPACE_HEADROOM_BYTES = 200L * 1024L * 1024L

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val DOC_FILE_REGEX = Regex(
        "^files/docs/([0-9a-fA-F-]{36})/(src|orig|pages|ocr)/([0-9a-fA-F-]{36})\\.(jpg|json)$",
    )
    private val SIG_FILE_REGEX = Regex(
        "^files/signatures/([0-9a-fA-F-]{36})\\.png$",
    )

    fun isAllowedEntryName(name: String): Boolean {
        if (name == "manifest.json" || name == "data.json") return true
        if (name.contains("..") || name.startsWith("/") || name.contains("\\")) return false
        val docMatch = DOC_FILE_REGEX.matchEntire(name)
        if (docMatch != null) {
            val docId = docMatch.groupValues[1]
            val folder = docMatch.groupValues[2]
            val pageId = docMatch.groupValues[3]
            val ext = docMatch.groupValues[4]
            if (!SafePaths.isValidUuidV4(docId) || !SafePaths.isValidUuidV4(pageId)) return false
            return (folder == "ocr" && ext == "json") || (folder != "ocr" && ext == "jpg")
        }
        val sigMatch = SIG_FILE_REGEX.matchEntire(name)
        if (sigMatch != null) {
            return SafePaths.isValidUuidV4(sigMatch.groupValues[1])
        }
        return false
    }

    fun writeZip(
        destZip: File,
        manifest: BackupManifestDto,
        data: BackupDataDto,
        files: List<BackupArchiveFile>,
        onFileProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ) {
        val tmp = File(destZip.parentFile, "${destZip.name}.zip.tmp")
        try {
            val manifestBytes = json.encodeToString(BackupManifestDto.serializer(), manifest).toByteArray(Charsets.UTF_8)
            val dataBytes = json.encodeToString(BackupDataDto.serializer(), data).toByteArray(Charsets.UTF_8)
            ZipOutputStream(FileOutputStream(tmp)).use { zos ->
                writeDeflatedBytes(zos, "manifest.json", manifestBytes)
                writeDeflatedBytes(zos, "data.json", dataBytes)
                files.forEachIndexed { idx, item ->
                    if (!isAllowedEntryName(item.entryName)) {
                        throw InvalidBackupException("Refusing invalid backup entry name: ${item.entryName}")
                    }
                    if (item.sourceFile.exists()) {
                        if (item.stored) {
                            writeStoredFile(zos, item.entryName, item.sourceFile)
                        } else {
                            writeDeflatedFile(zos, item.entryName, item.sourceFile)
                        }
                    }
                    onFileProgress(idx + 1, files.size)
                }
            }
            // Verify: reopen zip, parse manifest, and confirm entry count (SPEC Block 10 step 3)
            ZipFile(tmp).use { zf ->
                val mEntry = zf.getEntry("manifest.json")
                    ?: throw IOException("Backup verification failed: missing manifest.json")
                val parsed = zf.getInputStream(mEntry).use {
                    json.decodeFromString(BackupManifestDto.serializer(), it.readBytes().toString(Charsets.UTF_8))
                }
                val expectedEntries = parsed.fileCount + 2
                if (zf.size() != expectedEntries) {
                    throw IOException("Backup verification failed: expected $expectedEntries entries, got ${zf.size()}")
                }
            }
            if (destZip.exists()) destZip.delete()
            if (!tmp.renameTo(destZip)) {
                tmp.copyTo(destZip, overwrite = true)
                tmp.delete()
            }
        } catch (e: Exception) {
            tmp.delete()
            throw e
        }
    }

    /**
     * Inspects and validates a ZIP backup strictly against S1 and S2 without extracting any files to app storage.
     */
    fun inspectZip(
        zipFile: File,
        maxTotalBytes: Long,
        maxEntries: Int = MAX_ENTRIES,
        maxJsonBytes: Long = MAX_JSON_BYTES,
        maxImageBytes: Long = MAX_IMAGE_BYTES,
    ): InspectedBackup {
        if (!zipFile.exists() || zipFile.length() == 0L) {
            throw InvalidBackupException("This backup file is empty or missing.")
        }
        var entryCount = 0
        var totalUncompressed = 0L
        var manifestJson: String? = null
        var dataJson: String? = null

        try {
            ZipInputStream(FileInputStream(zipFile)).use { zis ->
                val buf = ByteArray(32_768)
                while (true) {
                    val entry = zis.nextEntry ?: break
                    entryCount++
                    if (entryCount > maxEntries) {
                        throw InvalidBackupException("This backup has too many entries and was refused.")
                    }
                    if (entry.isDirectory || !isAllowedEntryName(entry.name)) {
                        throw InvalidBackupException("This backup contains an unexpected entry and was refused.")
                    }
                    val isJson = entry.name.endsWith(".json")
                    val entryLimit = if (isJson) maxJsonBytes else maxImageBytes
                    var entryBytes = 0L
                    val capture = if (entry.name == "manifest.json" || entry.name == "data.json") {
                        ByteArrayOutputStream()
                    } else {
                        null
                    }
                    while (true) {
                        val n = zis.read(buf)
                        if (n < 0) break
                        entryBytes += n
                        totalUncompressed += n
                        if (entryBytes > entryLimit) {
                            throw InvalidBackupException("An entry in this backup is too large and was refused.")
                        }
                        if (totalUncompressed > maxTotalBytes) {
                            throw InvalidBackupException("Not enough free space to safely open this backup.")
                        }
                        capture?.write(buf, 0, n)
                    }
                    if (entry.name == "manifest.json") manifestJson = capture?.toString(Charsets.UTF_8.name())
                    if (entry.name == "data.json") dataJson = capture?.toString(Charsets.UTF_8.name())
                    zis.closeEntry()
                }
            }
        } catch (e: InvalidBackupException) {
            throw e
        } catch (e: Exception) {
            throw InvalidBackupException("This file isn't a valid SMscanner backup.")
        }

        val mRaw = manifestJson ?: throw InvalidBackupException("Missing manifest.json in backup.")
        val dRaw = dataJson ?: throw InvalidBackupException("Missing data.json in backup.")

        val manifest = try {
            json.decodeFromString(BackupManifestDto.serializer(), mRaw)
        } catch (e: Exception) {
            throw InvalidBackupException("Couldn't read backup manifest.")
        }

        val isOldApp = when (manifest.format) {
            BackupManifestDto.FORMAT_SMSCANNER -> false
            BackupManifestDto.FORMAT_OLD_ABDULS -> true
            else -> throw InvalidBackupException("Unrecognized backup format: ${manifest.format}")
        }
        if (manifest.formatVersion > BackupManifestDto.CURRENT_VERSION) {
            throw InvalidBackupException("This backup was made with a newer version of SMscanner.")
        }
        if (manifest.formatVersion < 1) {
            throw InvalidBackupException("Invalid backup version.")
        }

        val data = try {
            json.decodeFromString(BackupDataDto.serializer(), dRaw)
        } catch (e: Exception) {
            throw InvalidBackupException("Couldn't read backup data.")
        }

        // Strict S1 ID validation on EVERY record in data.json
        for (doc in data.documents) {
            if (!SafePaths.isValidUuidV4(doc.id)) {
                throw InvalidBackupException("Invalid document ID in backup.")
            }
            if (doc.coverPageId != null && !SafePaths.isValidUuidV4(doc.coverPageId)) {
                throw InvalidBackupException("Invalid cover page ID in backup.")
            }
        }
        for (page in data.pages) {
            if (!SafePaths.isValidUuidV4(page.id) || !SafePaths.isValidUuidV4(page.resolvedDocumentId())) {
                throw InvalidBackupException("Invalid page or document ID in backup.")
            }
        }
        for (dt in data.documentTags) {
            if (!SafePaths.isValidUuidV4(dt.resolvedDocumentId())) {
                throw InvalidBackupException("Invalid document tag ID in backup.")
            }
        }
        for (sig in data.signatures) {
            if (!SafePaths.isValidUuidV4(sig.id)) {
                throw InvalidBackupException("Invalid signature ID in backup.")
            }
        }
        for (wf in data.workflows) {
            if (!SafePaths.isValidUuidV4(wf.id)) {
                throw InvalidBackupException("Invalid workflow ID in backup.")
            }
        }

        return InspectedBackup(
            manifest = manifest,
            data = data,
            isFromOldApp = isOldApp,
            totalEntries = entryCount,
            totalUncompressedBytes = totalUncompressed,
        )
    }

    /**
     * Extracts validated files for non-skipped documents into private storage using temp+rename via [SafePaths].
     */
    fun extractFiles(
        zipFile: File,
        docsRoot: File,
        signaturesRoot: File,
        skipDocIds: Set<String>,
        maxTotalBytes: Long,
        onEntryExtracted: (done: Int) -> Unit = {},
    ) {
        var totalBytes = 0L
        var extracted = 0
        ZipInputStream(FileInputStream(zipFile)).use { zis ->
            val buf = ByteArray(32_768)
            while (true) {
                val entry = zis.nextEntry ?: break
                if (!isAllowedEntryName(entry.name)) {
                    throw InvalidBackupException("Unexpected backup entry during restore.")
                }
                if (entry.name == "manifest.json" || entry.name == "data.json") {
                    zis.closeEntry()
                    continue
                }
                val docMatch = DOC_FILE_REGEX.matchEntire(entry.name)
                val destFile: File? = if (docMatch != null) {
                    val docId = docMatch.groupValues[1]
                    val folder = docMatch.groupValues[2]
                    val pageId = docMatch.groupValues[3]
                    val ext = docMatch.groupValues[4]
                    if (docId in skipDocIds) {
                        null
                    } else {
                        val docDir = SafePaths.child(docsRoot, docId)
                        val subDir = SafePaths.child(docDir, folder)
                        subDir.mkdirs()
                        SafePaths.child(subDir, "$pageId.$ext")
                    }
                } else {
                    val sigMatch = SIG_FILE_REGEX.matchEntire(entry.name)
                    if (sigMatch != null) {
                        val sigId = sigMatch.groupValues[1]
                        signaturesRoot.mkdirs()
                        SafePaths.child(signaturesRoot, "$sigId.png")
                    } else {
                        null
                    }
                }

                if (destFile == null) {
                    zis.closeEntry()
                    continue
                }

                val limit = if (entry.name.endsWith(".json")) MAX_JSON_BYTES else MAX_IMAGE_BYTES
                val tmp = File(destFile.parentFile, "${destFile.name}.restore.tmp")
                var entryBytes = 0L
                try {
                    FileOutputStream(tmp).use { fos ->
                        while (true) {
                            val n = zis.read(buf)
                            if (n < 0) break
                            entryBytes += n
                            totalBytes += n
                            if (entryBytes > limit || totalBytes > maxTotalBytes) {
                                throw InvalidBackupException("Backup exceeded size limit during restore.")
                            }
                            fos.write(buf, 0, n)
                        }
                    }
                    if (destFile.exists()) destFile.delete()
                    if (!tmp.renameTo(destFile)) {
                        tmp.copyTo(destFile, overwrite = true)
                        tmp.delete()
                    }
                } catch (e: Exception) {
                    tmp.delete()
                    throw e
                }
                extracted++
                onEntryExtracted(extracted)
                zis.closeEntry()
            }
        }
    }

    private fun writeDeflatedBytes(zos: ZipOutputStream, entryName: String, bytes: ByteArray) {
        val entry = ZipEntry(entryName).apply { method = ZipEntry.DEFLATED }
        zos.putNextEntry(entry)
        zos.write(bytes)
        zos.closeEntry()
    }

    private fun writeDeflatedFile(zos: ZipOutputStream, entryName: String, file: File) {
        val entry = ZipEntry(entryName).apply { method = ZipEntry.DEFLATED }
        zos.putNextEntry(entry)
        FileInputStream(file).use { it.copyTo(zos, bufferSize = 65_536) }
        zos.closeEntry()
    }

    private fun writeStoredFile(zos: ZipOutputStream, entryName: String, file: File) {
        val crc = CRC32()
        var size = 0L
        FileInputStream(file).use { fis ->
            val buf = ByteArray(65_536)
            while (true) {
                val n = fis.read(buf)
                if (n < 0) break
                crc.update(buf, 0, n)
                size += n
            }
        }
        val entry = ZipEntry(entryName).apply {
            method = ZipEntry.STORED
            this.size = size
            this.compressedSize = size
            this.crc = crc.value
        }
        zos.putNextEntry(entry)
        FileInputStream(file).use { it.copyTo(zos, bufferSize = 65_536) }
        zos.closeEntry()
    }
}
