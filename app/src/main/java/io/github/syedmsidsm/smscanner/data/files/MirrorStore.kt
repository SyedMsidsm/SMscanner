package io.github.syedmsidsm.smscanner.data.files

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File

/**
 * Optional Documents/SMscanner mirror copy (SPEC 7.3, Block 6 step 7).
 * The toggle lives in Settings (Block 9, off by default); this store handles write, rename, and delete cleanly.
 */
interface MirrorBackend {
    fun writePdf(sourcePdf: File, docName: String, existingUri: String?): String?
    fun renamePdf(existingUri: String, newDocName: String): String?
    fun deletePdf(existingUri: String): Boolean
}

class DirectoryMirrorBackend(private val rootDir: File) : MirrorBackend {
    override fun writePdf(sourcePdf: File, docName: String, existingUri: String?): String? {
        if (!sourcePdf.exists()) return null
        rootDir.mkdirs()
        val safeName = SafePaths.sanitizeFileName("$docName.pdf")
        val target = SafePaths.child(rootDir, safeName)
        if (existingUri != null) {
            val prev = File(existingUri)
            if (prev.exists() && prev.canonicalPath != target.canonicalPath) prev.delete()
        }
        val tmp = SafePaths.child(rootDir, "$safeName.tmp")
        sourcePdf.copyTo(tmp, overwrite = true)
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
        return target.absolutePath
    }

    override fun renamePdf(existingUri: String, newDocName: String): String? {
        val prev = File(existingUri)
        if (!prev.exists()) return null
        val safeName = SafePaths.sanitizeFileName("$newDocName.pdf")
        val target = SafePaths.child(rootDir, safeName)
        if (prev.canonicalPath == target.canonicalPath) return target.absolutePath
        if (!prev.renameTo(target)) {
            prev.copyTo(target, overwrite = true)
            prev.delete()
        }
        return target.absolutePath
    }

    override fun deletePdf(existingUri: String): Boolean {
        val prev = File(existingUri)
        return !prev.exists() || prev.delete()
    }
}

class MediaStoreMirrorBackend(private val context: Context) : MirrorBackend {
    override fun writePdf(sourcePdf: File, docName: String, existingUri: String?): String? {
        if (!sourcePdf.exists()) return null
        val safeName = SafePaths.sanitizeFileName("$docName.pdf")
        val resolver = context.contentResolver
        val existing = existingUri?.let { runCatching { Uri.parse(it) }.getOrNull() }
        if (existing != null) {
            val updated = runCatching {
                resolver.openOutputStream(existing, "wt")?.use { out ->
                    sourcePdf.inputStream().use { input -> input.copyTo(out) }
                }
                existing.toString()
            }.getOrNull()
            if (updated != null) return updated
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, safeName)
                put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
                put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOCUMENTS}/SMscanner")
            }
            val uri = resolver.insert(MediaStore.Files.getContentUri("external"), values) ?: return null
            return runCatching {
                resolver.openOutputStream(uri)?.use { out ->
                    sourcePdf.inputStream().use { input -> input.copyTo(out) }
                }
                uri.toString()
            }.getOrElse {
                resolver.delete(uri, null, null)
                null
            }
        }
        val legacyDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS), "SMscanner")
        return DirectoryMirrorBackend(legacyDir).writePdf(sourcePdf, docName, existingUri)
    }

    override fun renamePdf(existingUri: String, newDocName: String): String? {
        val safeName = SafePaths.sanitizeFileName("$newDocName.pdf")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && existingUri.startsWith("content://")) {
            val uri = Uri.parse(existingUri)
            val values = ContentValues().apply { put(MediaStore.MediaColumns.DISPLAY_NAME, safeName) }
            val rows = runCatching { context.contentResolver.update(uri, values, null, null) }.getOrDefault(0)
            return if (rows > 0) existingUri else null
        }
        val legacyDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS), "SMscanner")
        return DirectoryMirrorBackend(legacyDir).renamePdf(existingUri, newDocName)
    }

    override fun deletePdf(existingUri: String): Boolean {
        if (existingUri.startsWith("content://")) {
            val uri = Uri.parse(existingUri)
            return runCatching {
                ContentUris.parseId(uri)
                context.contentResolver.delete(uri, null, null) >= 0
            }.getOrDefault(false)
        }
        return DirectoryMirrorBackend(File(existingUri).parentFile ?: return false).deletePdf(existingUri)
    }
}

class MirrorStore(private val backend: MirrorBackend) {
    fun writeCopy(sourcePdf: File, docName: String, existingUri: String?): String? =
        backend.writePdf(sourcePdf, docName, existingUri)

    fun renameCopy(existingUri: String, newDocName: String): String? =
        backend.renamePdf(existingUri, newDocName)

    fun removeCopy(existingUri: String): Boolean =
        backend.deletePdf(existingUri)
}
