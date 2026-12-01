package io.github.syedmsidsm.smscanner.domain.office

import org.w3c.dom.Document
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.Locale
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Thrown when an Office archive (.docx, .xlsx, .pptx) violates SPEC security rules S2 or S3
 * (zip bomb, path traversal, oversized entry, or XML `<!DOCTYPE` entity bomb).
 */
class UnsafeOfficeFileException(message: String) : IllegalArgumentException(message)

/**
 * Hardened ZIP + XML reader for .docx, .xlsx, and .pptx files enforcing SPEC rules S2, S3, and S4:
 * - S2: max 100,000 entries, max 50 MB per XML/JSON entry, max 200 MB per image entry,
 *   bounded total uncompressed bytes, rejects path traversal (`..`).
 * - S3: refuses any XML containing `<!DOCTYPE` before parsing; disables external entities.
 * - S4: strict HTML escaping helper for all text emitted into WebView HTML.
 */
object SafeOfficeZip {

    const val MAX_ENTRIES = 100_000
    const val MAX_XML_ENTRY_BYTES = 50L * 1024L * 1024L
    const val MAX_IMAGE_ENTRY_BYTES = 200L * 1024L * 1024L
    const val MAX_TOTAL_BYTES = 200L * 1024L * 1024L

    /**
     * Reads only entries matching [allowedPrefixes] from [inputStream] under strict S2 limits.
     */
    fun readEntries(
        inputStream: InputStream,
        allowedPrefixes: List<String>,
        maxTotalBytes: Long = MAX_TOTAL_BYTES,
    ): Map<String, ByteArray> {
        val entries = LinkedHashMap<String, ByteArray>()
        var entryCount = 0
        var totalBytes = 0L
        val buf = ByteArray(8192)

        ZipInputStream(inputStream).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                entryCount++
                if (entryCount > MAX_ENTRIES) {
                    throw UnsafeOfficeFileException("Archive has too many entries (limit $MAX_ENTRIES).")
                }
                val name = entry.name.replace('\\', '/').trimStart('/')
                if (name.contains("..")) {
                    throw UnsafeOfficeFileException("Archive contains an unsafe path.")
                }
                if (!entry.isDirectory && allowedPrefixes.any { name.startsWith(it, ignoreCase = true) }) {
                    val isImage = isImagePath(name)
                    val entryLimit = if (isImage) MAX_IMAGE_ENTRY_BYTES else MAX_XML_ENTRY_BYTES
                    val out = ByteArrayOutputStream()
                    var entryBytes = 0L
                    while (true) {
                        val n = zis.read(buf)
                        if (n <= 0) break
                        entryBytes += n
                        totalBytes += n
                        if (entryBytes > entryLimit) {
                            throw UnsafeOfficeFileException("File entry '$name' exceeds the safe size limit.")
                        }
                        if (totalBytes > maxTotalBytes) {
                            throw UnsafeOfficeFileException("Uncompressed file is too large to open safely.")
                        }
                        out.write(buf, 0, n)
                    }
                    entries[name] = out.toByteArray()
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return entries
    }

    /**
     * Parses XML bytes under SPEC rule S3: refuses `<!DOCTYPE` before touching the parser
     * and disables external entity resolution.
     */
    fun parseXmlSafely(bytes: ByteArray): Document {
        if (bytes.size.toLong() > MAX_XML_ENTRY_BYTES) {
            throw UnsafeOfficeFileException("XML entry exceeds 50 MB limit.")
        }
        if (containsDoctype(bytes)) {
            throw UnsafeOfficeFileException("Refused XML containing <!DOCTYPE (SPEC S3).")
        }
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            runCatching { isXIncludeAware = false }
            runCatching { isExpandEntityReferences = false }
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
            runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
            runCatching { setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false) }
        }
        return factory.newDocumentBuilder().parse(ByteArrayInputStream(bytes))
    }

    fun containsDoctype(bytes: ByteArray): Boolean {
        // Fast ASCII/UTF-8 scan for "<!doctype" (case-insensitive)
        val probe = String(bytes, 0, minOf(bytes.size, 65_536), Charsets.UTF_8)
        if (probe.contains("<!doctype", ignoreCase = true)) return true
        if (bytes.size > 65_536) {
            return String(bytes, Charsets.UTF_8).contains("<!doctype", ignoreCase = true)
        }
        return false
    }

    fun escapeHtml(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&#39;")

    /**
     * Validates a user-typed web address for Block 21.5 (SPEC S4: http and https only).
     * Returns normalized URL or null if unsafe/invalid.
     */
    fun normalizeHttpUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val lower = trimmed.lowercase(Locale.ROOT)
        // Explicitly reject dangerous schemes before adding https://
        val colonIdx = lower.indexOf(':')
        if (colonIdx > 0) {
            val scheme = lower.substring(0, colonIdx)
            if (scheme != "http" && scheme != "https") return null
            val host = trimmed.substring(colonIdx + 1).removePrefix("//").substringBefore('/').substringBefore('?')
            return if (host.contains('.') || host == "localhost") trimmed else null
        }
        // Bare domain like "example.com/news" -> prepend https://
        val candidate = "https://$trimmed"
        val host = trimmed.substringBefore('/').substringBefore('?')
        return if (host.contains('.') && !host.contains(' ')) candidate else null
    }

    private fun isImagePath(path: String): Boolean {
        val l = path.lowercase(Locale.ROOT)
        return l.endsWith(".png") || l.endsWith(".jpg") || l.endsWith(".jpeg") || l.endsWith(".gif") || l.endsWith(".webp")
    }
}
