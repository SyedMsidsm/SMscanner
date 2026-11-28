package io.github.syedmsidsm.smscanner.data.files

import java.io.File

/**
 * Path and ID safety helpers (SPEC 7.2 and S1).
 */
object SafePaths {
    private val UUID_V4_REGEX =
        Regex("^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$")

    fun isValidUuidV4(id: String): Boolean = UUID_V4_REGEX.matches(id)

    fun requireUuidV4(id: String): String {
        if (!isValidUuidV4(id)) {
            throw SecurityException("Invalid UUID v4 identifier.")
        }
        return id
    }

    fun child(base: File, vararg parts: String): File {
        require(parts.isNotEmpty()) { "At least one path segment is required." }
        val baseCanonical = base.canonicalFile
        var current = baseCanonical
        for (part in parts) {
            if (part.isEmpty() || part == "." || part == ".." || part.contains('/') || part.contains('\\')) {
                throw SecurityException("Unsafe path segment rejected.")
            }
            current = File(current, part)
        }
        val resolved = current.canonicalFile
        val basePath = baseCanonical.path.trimEnd(File.separatorChar) + File.separatorChar
        if (!resolved.path.startsWith(basePath)) {
            throw SecurityException("Resolved path escapes base directory.")
        }
        return resolved
    }

    /** Strips path traversal and illegal filesystem characters for safe export/share file names. */
    fun sanitizeFileName(raw: String): String {
        val cleaned = raw
            .replace("..", "_")
            .replace(Regex("[/\\\\:*?\"<>|\\p{Cntrl}]"), "_")
            .trim()
            .trim('.')
        return cleaned.ifBlank { "document" }.take(120)
    }
}
