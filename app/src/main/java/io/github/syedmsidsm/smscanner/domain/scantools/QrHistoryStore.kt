package io.github.syedmsidsm.smscanner.domain.scantools

import java.io.File
import java.util.UUID

/**
 * On-device persistent QR scan history (newest first, capped at 200 entries, SPEC Block 19.2).
 * Stored as an escaped TSV file so it has zero external/Android-JSON runtime dependencies.
 */
class QrHistoryStore(private val filesDir: File) {

    data class QrHistoryEntry(
        val id: String,
        val raw: String,
        val source: String, // "camera" or "from a picture"
        val scannedAt: Long,
    )

    private val storeFile: File
        get() = File(filesDir, "qr_history.tsv")

    @Synchronized
    fun list(): List<QrHistoryEntry> {
        val file = storeFile
        if (!file.exists()) return emptyList()
        return runCatching {
            file.readLines()
                .mapNotNull { line ->
                    val parts = line.split('\t', limit = 4)
                    if (parts.size < 4) return@mapNotNull null
                    QrHistoryEntry(
                        id = unescape(parts[0]),
                        scannedAt = parts[1].toLongOrNull() ?: 0L,
                        source = unescape(parts[2]),
                        raw = unescape(parts[3]),
                    )
                }
                .sortedByDescending { it.scannedAt }
        }.getOrDefault(emptyList())
    }

    @Synchronized
    fun record(raw: String, source: String = "camera", nowMs: Long = System.currentTimeMillis()): QrHistoryEntry {
        val entry = QrHistoryEntry(
            id = UUID.randomUUID().toString(),
            raw = raw.trim(),
            source = source,
            scannedAt = nowMs,
        )
        val existing = list().filterNot { it.raw == entry.raw && (nowMs - it.scannedAt) < 5_000L }
        saveAll((listOf(entry) + existing).take(MAX_ENTRIES))
        return entry
    }

    @Synchronized
    fun delete(id: String) {
        saveAll(list().filterNot { it.id == id })
    }

    @Synchronized
    fun clearAll() {
        storeFile.delete()
    }

    private fun saveAll(entries: List<QrHistoryEntry>) {
        storeFile.parentFile?.mkdirs()
        val body = entries.joinToString("\n") { e ->
            "${escape(e.id)}\t${e.scannedAt}\t${escape(e.source)}\t${escape(e.raw)}"
        }
        storeFile.writeText(body)
    }

    private fun escape(s: String): String =
        s.replace("\\", "\\\\").replace("\t", "\\t").replace("\n", "\\n").replace("\r", "\\r")

    private fun unescape(s: String): String {
        val sb = StringBuilder(s.length)
        var i = 0
        while (i < s.length) {
            if (s[i] == '\\' && i + 1 < s.length) {
                when (s[i + 1]) {
                    '\\' -> sb.append('\\')
                    't' -> sb.append('\t')
                    'n' -> sb.append('\n')
                    'r' -> sb.append('\r')
                    else -> {
                        sb.append('\\')
                        sb.append(s[i + 1])
                    }
                }
                i += 2
            } else {
                sb.append(s[i])
                i++
            }
        }
        return sb.toString()
    }

    companion object {
        private const val MAX_ENTRIES = 200
    }
}
