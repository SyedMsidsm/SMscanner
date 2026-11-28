package io.github.syedmsidsm.smscanner.data.files

import io.github.syedmsidsm.smscanner.data.settings.PageFilter
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

@Serializable
data class ScanSessionPage(
    val id: String,
    val fileName: String,
    val capturedAt: Long,
    val blurry: Boolean = false,
    val corners: List<Float>? = null, // 8 normalized 0..1 coords: tl.x, tl.y, tr.x, tr.y, br.x, br.y, bl.x, bl.y
    val edgeConfidence: Float = 0f,
    val unsure: Boolean = true,
    val croppedFileName: String? = null, // Perspective-warped crop; fileName stays the untouched original (SPEC Block 4 step 4)
    val rotationDeg: Int = 0,
    val filter: PageFilter = PageFilter.ORIGINAL,
    val blurryDismissed: Boolean = false,
    val renderedFileName: String? = null, // Final filtered+rotated output saved on Review Done (SPEC Block 5)
)

@Serializable
data class ScanSession(
    val sessionId: String,
    val createdAt: Long,
    val pages: List<ScanSessionPage> = emptyList(),
    val docName: String = "",
)

/**
 * Persistent scan session stored in filesDir/scan-session/ (NEVER cacheDir — SPEC 7.1, Block 2 step 4).
 * Uses atomic temp-file + rename for session.json and SafePaths for every path (SPEC 0.2 rule 3, S1).
 */
class ScanSessionStore(private val filesDir: File) {

    private val json = Json { ignoreUnknownKeys = true; prettyPrint = false }
    private val sessionsRoot: File get() = File(filesDir, "scan-session")

    fun createNewSession(nowMs: Long = System.currentTimeMillis()): ScanSession {
        val id = UUID.randomUUID().toString().lowercase()
        val session = ScanSession(sessionId = id, createdAt = nowMs, pages = emptyList())
        saveSession(session)
        return session
    }

    fun sessionDir(sessionId: String): File {
        SafePaths.requireUuidV4(sessionId)
        return SafePaths.child(sessionsRoot, sessionId).apply { mkdirs() }
    }

    fun newPageFile(sessionId: String): Pair<String, File> {
        val pageId = UUID.randomUUID().toString().lowercase()
        val file = SafePaths.child(sessionDir(sessionId), "$pageId.jpg")
        return pageId to file
    }

    fun pageFile(sessionId: String, fileName: String): File =
        SafePaths.child(sessionDir(sessionId), fileName)

    fun croppedPageFile(sessionId: String, pageId: String): File {
        SafePaths.requireUuidV4(pageId)
        return SafePaths.child(sessionDir(sessionId), "${pageId}_crop.jpg")
    }

    fun renderedPageFile(sessionId: String, pageId: String): File {
        SafePaths.requireUuidV4(pageId)
        return SafePaths.child(sessionDir(sessionId), "${pageId}_render.jpg")
    }

    fun updatePage(session: ScanSession, updatedPage: ScanSessionPage): ScanSession {
        val updated = session.copy(
            pages = session.pages.map { if (it.id == updatedPage.id) updatedPage else it },
        )
        saveSession(updated)
        return updated
    }

    fun insertPageAt(session: ScanSession, page: ScanSessionPage, index: Int): ScanSession {
        val mutable = session.pages.toMutableList()
        mutable.add(index.coerceIn(0, mutable.size), page)
        val updated = session.copy(pages = mutable)
        saveSession(updated)
        return updated
    }

    fun reorderPages(session: ScanSession, fromIndex: Int, toIndex: Int): ScanSession {
        if (fromIndex !in session.pages.indices || toIndex !in session.pages.indices || fromIndex == toIndex) {
            return session
        }
        val mutable = session.pages.toMutableList()
        val item = mutable.removeAt(fromIndex)
        mutable.add(toIndex, item)
        val updated = session.copy(pages = mutable)
        saveSession(updated)
        return updated
    }

    fun removePage(session: ScanSession, pageId: String, deleteFiles: Boolean = true): ScanSession {
        val target = session.pages.firstOrNull { it.id == pageId }
        if (target != null && deleteFiles) {
            pageFile(session.sessionId, target.fileName).delete()
            target.croppedFileName?.let { pageFile(session.sessionId, it).delete() }
            target.renderedFileName?.let { pageFile(session.sessionId, it).delete() }
        }
        val updated = session.copy(pages = session.pages.filterNot { it.id == pageId })
        saveSession(updated)
        return updated
    }

    /** Replaces [oldPageId] in-place with [newPage], deleting the old page's files only after saving. */
    fun replacePage(session: ScanSession, oldPageId: String, newPage: ScanSessionPage): ScanSession {
        val old = session.pages.firstOrNull { it.id == oldPageId }
        val newPages = if (old != null) {
            session.pages.map { if (it.id == oldPageId) newPage else it }
        } else {
            session.pages + newPage
        }
        val updated = session.copy(pages = newPages)
        saveSession(updated)
        if (old != null) {
            pageFile(session.sessionId, old.fileName).delete()
            old.croppedFileName?.let { pageFile(session.sessionId, it).delete() }
            old.renderedFileName?.let { pageFile(session.sessionId, it).delete() }
        }
        return updated
    }

    fun loadSession(sessionId: String): ScanSession? {
        if (!SafePaths.isValidUuidV4(sessionId)) return null
        val dir = SafePaths.child(sessionsRoot, sessionId)
        val meta = File(dir, SESSION_JSON)
        if (!meta.exists()) return null
        return runCatching {
            val s = json.decodeFromString(ScanSession.serializer(), meta.readText(Charsets.UTF_8))
            val validPages = s.pages.filter { p -> File(dir, p.fileName).exists() }
            s.copy(pages = validPages)
        }.getOrNull()
    }

    fun saveSession(session: ScanSession) {
        val dir = sessionDir(session.sessionId)
        val target = SafePaths.child(dir, SESSION_JSON)
        val tmp = SafePaths.child(dir, "$SESSION_JSON.tmp")
        val encoded = json.encodeToString(ScanSession.serializer(), session)
        tmp.writeText(encoded, Charsets.UTF_8)
        if (!tmp.renameTo(target)) {
            target.writeText(encoded, Charsets.UTF_8)
            tmp.delete()
        }
    }

    fun addPage(session: ScanSession, page: ScanSessionPage): ScanSession {
        val updated = session.copy(pages = session.pages + page)
        saveSession(updated)
        return updated
    }

    fun findUnfinishedSession(): ScanSession? {
        if (!sessionsRoot.exists()) return null
        val dirs = sessionsRoot.listFiles { f -> f.isDirectory && SafePaths.isValidUuidV4(f.name) }
            ?: return null
        return dirs
            .mapNotNull { dir ->
                val meta = File(dir, SESSION_JSON)
                if (!meta.exists()) return@mapNotNull null
                runCatching {
                    val s = json.decodeFromString(ScanSession.serializer(), meta.readText(Charsets.UTF_8))
                    val validPages = s.pages.filter { p -> File(dir, p.fileName).exists() }
                    if (validPages.isEmpty()) null else s.copy(pages = validPages)
                }.getOrNull()
            }
            .maxByOrNull { it.createdAt }
    }

    fun discardSession(sessionId: String) {
        SafePaths.requireUuidV4(sessionId)
        SafePaths.child(sessionsRoot, sessionId).deleteRecursively()
    }

    /** Removes every temporary scan session so stale/orphaned scans never resurface. */
    fun discardAllSessions() {
        if (!sessionsRoot.exists()) return
        sessionsRoot.listFiles { f -> f.isDirectory && SafePaths.isValidUuidV4(f.name) }
            ?.forEach { dir -> SafePaths.child(sessionsRoot, dir.name).deleteRecursively() }
    }

    companion object {
        private const val SESSION_JSON = "session.json"
    }
}
