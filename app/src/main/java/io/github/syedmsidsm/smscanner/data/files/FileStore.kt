package io.github.syedmsidsm.smscanner.data.files

import java.io.File

/**
 * Manages all private document files under filesDir/docs/{docId}/ strictly via SafePaths (SPEC 7.1, S1).
 */
class FileStore(
    val filesDir: File,
    val cacheDir: File,
) {
    private val docsRoot: File get() = File(filesDir, "docs")
    val shareCacheDir: File get() = File(cacheDir, "share").apply { mkdirs() }

    fun docDir(docId: String): File {
        SafePaths.requireUuidV4(docId)
        return SafePaths.child(docsRoot, docId).apply { mkdirs() }
    }

    fun origRelPath(docId: String, pageId: String): String {
        SafePaths.requireUuidV4(docId)
        SafePaths.requireUuidV4(pageId)
        return "docs/$docId/orig/$pageId.jpg"
    }

    fun srcRelPath(docId: String, pageId: String): String {
        SafePaths.requireUuidV4(docId)
        SafePaths.requireUuidV4(pageId)
        return "docs/$docId/src/$pageId.jpg"
    }

    fun renderedRelPath(docId: String, pageId: String): String {
        SafePaths.requireUuidV4(docId)
        SafePaths.requireUuidV4(pageId)
        return "docs/$docId/pages/$pageId.jpg"
    }

    fun thumbRelPath(docId: String, pageId: String): String {
        SafePaths.requireUuidV4(docId)
        SafePaths.requireUuidV4(pageId)
        return "docs/$docId/thumbs/$pageId.jpg"
    }

    fun ocrWordsRelPath(docId: String, pageId: String): String {
        SafePaths.requireUuidV4(docId)
        SafePaths.requireUuidV4(pageId)
        return "docs/$docId/ocr/$pageId.json"
    }

    fun pdfFile(docId: String): File = SafePaths.child(docDir(docId), "pdf.pdf")

    fun resolve(relativePath: String): File {
        val parts = relativePath.split('/').filter { it.isNotEmpty() }.toTypedArray()
        val f = SafePaths.child(filesDir, *parts)
        f.parentFile?.mkdirs()
        return f
    }

    fun deleteDocumentFiles(docId: String) {
        SafePaths.requireUuidV4(docId)
        SafePaths.child(docsRoot, docId).deleteRecursively()
    }

    fun copyToShareCache(src: File, displayName: String): File {
        val safeName = SafePaths.sanitizeFileName(displayName)
        val out = SafePaths.child(shareCacheDir, safeName)
        if (src.canonicalFile == out.canonicalFile) return out
        val tmp = SafePaths.child(shareCacheDir, "${safeName}.${java.util.UUID.randomUUID()}.tmp")
        src.copyTo(tmp, overwrite = true)
        if (!tmp.renameTo(out)) {
            tmp.copyTo(out, overwrite = true)
            tmp.delete()
        }
        return out
    }
}
