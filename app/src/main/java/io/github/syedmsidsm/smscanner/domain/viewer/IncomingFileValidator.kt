package io.github.syedmsidsm.smscanner.domain.viewer

import java.util.Locale

/**
 * Pure validation, sanitization, and search helpers for untrusted files opened from other apps
 * (SPEC Block 16, S5, S14).
 */
object IncomingFileValidator {
    const val MAX_FILE_BYTES: Long = 100L * 1024L * 1024L // 100 MB (S14)
    const val MAX_PAGES: Int = 500 // S14
    const val MAX_IMAGE_SIDE_PX: Int = 4096 // S14

    enum class IncomingKind { PDF, IMAGE }

    sealed class ValidationResult {
        data class Valid(val kind: IncomingKind) : ValidationResult()
        data class Rejected(val reason: String) : ValidationResult()
    }

    data class IndexedWord(
        val pageIndex: Int,
        val text: String,
        val left: Float,
        val top: Float,
        val right: Float,
        val bottom: Float,
    )

    data class TextMatchBox(
        val pageIndex: Int,
        val left: Float,
        val top: Float,
        val right: Float,
        val bottom: Float,
    )

    /**
     * Validates an incoming file using actual magic bytes plus size limits (never trusting MIME or
     * filename extensions alone, SPEC S5 / S14).
     */
    fun validateMagicAndSize(headerBytes: ByteArray, sizeBytes: Long): ValidationResult {
        if (sizeBytes <= 0L) return ValidationResult.Rejected("Empty file")
        if (sizeBytes > MAX_FILE_BYTES) return ValidationResult.Rejected("File exceeds 100 MB limit")
        if (headerBytes.size < 4) return ValidationResult.Rejected("Header too short")

        // PDF: "%PDF-" anywhere in the first 1024 bytes (per PDF 1.7 spec)
        if (containsPdfHeader(headerBytes)) {
            return ValidationResult.Valid(IncomingKind.PDF)
        }

        // JPEG: FF D8 FF
        if (headerBytes[0] == 0xFF.toByte() &&
            headerBytes[1] == 0xD8.toByte() &&
            headerBytes[2] == 0xFF.toByte()
        ) {
            return ValidationResult.Valid(IncomingKind.IMAGE)
        }

        // PNG: 89 50 4E 47 0D 0A 1A 0A
        if (headerBytes.size >= 8 &&
            headerBytes[0] == 0x89.toByte() &&
            headerBytes[1] == 0x50.toByte() &&
            headerBytes[2] == 0x4E.toByte() &&
            headerBytes[3] == 0x47.toByte() &&
            headerBytes[4] == 0x0D.toByte() &&
            headerBytes[5] == 0x0A.toByte() &&
            headerBytes[6] == 0x1A.toByte() &&
            headerBytes[7] == 0x0A.toByte()
        ) {
            return ValidationResult.Valid(IncomingKind.IMAGE)
        }

        // WebP: RIFF....WEBP
        if (headerBytes.size >= 12 &&
            headerBytes[0] == 'R'.code.toByte() &&
            headerBytes[1] == 'I'.code.toByte() &&
            headerBytes[2] == 'F'.code.toByte() &&
            headerBytes[3] == 'F'.code.toByte() &&
            headerBytes[8] == 'W'.code.toByte() &&
            headerBytes[9] == 'E'.code.toByte() &&
            headerBytes[10] == 'B'.code.toByte() &&
            headerBytes[11] == 'P'.code.toByte()
        ) {
            return ValidationResult.Valid(IncomingKind.IMAGE)
        }

        // BMP: "BM"
        if (headerBytes[0] == 'B'.code.toByte() && headerBytes[1] == 'M'.code.toByte()) {
            return ValidationResult.Valid(IncomingKind.IMAGE)
        }

        // GIF: "GIF87a" or "GIF89a"
        if (headerBytes.size >= 6 &&
            headerBytes[0] == 'G'.code.toByte() &&
            headerBytes[1] == 'I'.code.toByte() &&
            headerBytes[2] == 'F'.code.toByte() &&
            headerBytes[3] == '8'.code.toByte() &&
            (headerBytes[4] == '7'.code.toByte() || headerBytes[4] == '9'.code.toByte()) &&
            headerBytes[5] == 'a'.code.toByte()
        ) {
            return ValidationResult.Valid(IncomingKind.IMAGE)
        }

        // HEIC / HEIF / AVIF ISO BMFF box: bytes 4..7 == "ftyp" and brand matches image family
        if (headerBytes.size >= 12 &&
            headerBytes[4] == 'f'.code.toByte() &&
            headerBytes[5] == 't'.code.toByte() &&
            headerBytes[6] == 'y'.code.toByte() &&
            headerBytes[7] == 'p'.code.toByte()
        ) {
            val brand = String(headerBytes, 8, 4, Charsets.US_ASCII)
            if (brand in setOf("heic", "heix", "hevc", "hevx", "heim", "heis", "mif1", "msf1", "avif", "avis")) {
                return ValidationResult.Valid(IncomingKind.IMAGE)
            }
        }

        return ValidationResult.Rejected("Unsupported or damaged file format")
    }

    private fun containsPdfHeader(bytes: ByteArray): Boolean {
        val limit = minOf(bytes.size, 1024) - 5
        for (i in 0..limit) {
            if (bytes[i] == '%'.code.toByte() &&
                bytes[i + 1] == 'P'.code.toByte() &&
                bytes[i + 2] == 'D'.code.toByte() &&
                bytes[i + 3] == 'F'.code.toByte() &&
                bytes[i + 4] == '-'.code.toByte()
            ) {
                return true
            }
        }
        return false
    }

    /** Strips path traversal, separators, and control characters from an untrusted display name. */
    fun sanitizeDisplayName(raw: String?, fallback: String = "Document"): String {
        if (raw.isNullOrBlank()) return fallback
        val leaf = raw.substringAfterLast('/').substringAfterLast('\\')
        val cleaned = buildString(leaf.length) {
            for (ch in leaf) {
                if (ch.code >= 0x20 && ch != '\u007F' && ch != '/' && ch != '\\') {
                    append(ch)
                }
            }
        }.trim().replace("..", "_")
        return cleaned.take(120).ifBlank { fallback }
    }

    /** Removes a single known file extension for the default document name in Docs. */
    fun stripExtension(fileName: String): String {
        val dot = fileName.lastIndexOf('.')
        return if (dot in 1 until fileName.length - 1 && fileName.length - dot <= 6) {
            fileName.substring(0, dot).trim().ifBlank { fileName }
        } else {
            fileName
        }
    }

    fun formatByteSize(bytes: Long): String = when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> String.format(Locale.US, "%.0f KB", bytes / 1024.0)
        else -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    }

    /**
     * Finds case-insensitive matches for [query] across indexed words.
     * Supports both single-word substrings and multi-word phrases on the same page.
     */
    fun findMatches(words: List<IndexedWord>, query: String): List<TextMatchBox> {
        val q = query.trim().lowercase(Locale.ROOT)
        if (q.isEmpty() || words.isEmpty()) return emptyList()
        val tokens = q.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return emptyList()

        val out = ArrayList<TextMatchBox>()
        if (tokens.size == 1) {
            val needle = tokens[0]
            for (w in words) {
                if (w.text.lowercase(Locale.ROOT).contains(needle)) {
                    out.add(TextMatchBox(w.pageIndex, w.left, w.top, w.right, w.bottom))
                }
            }
        } else {
            val byPage = words.groupBy { it.pageIndex }
            for ((pageIdx, pageWords) in byPage) {
                val n = tokens.size
                var i = 0
                while (i <= pageWords.size - n) {
                    var ok = true
                    for (k in 0 until n) {
                        val wt = pageWords[i + k].text.lowercase(Locale.ROOT)
                        val match = when (k) {
                            0 -> wt.endsWith(tokens[k]) || wt.contains(tokens[k])
                            n - 1 -> wt.startsWith(tokens[k]) || wt.contains(tokens[k])
                            else -> wt == tokens[k] || wt.contains(tokens[k])
                        }
                        if (!match) {
                            ok = false
                            break
                        }
                    }
                    if (ok) {
                        var l = 1f
                        var t = 1f
                        var r = 0f
                        var b = 0f
                        for (k in 0 until n) {
                            val w = pageWords[i + k]
                            l = minOf(l, w.left)
                            t = minOf(t, w.top)
                            r = maxOf(r, w.right)
                            b = maxOf(b, w.bottom)
                        }
                        out.add(TextMatchBox(pageIdx, l, t, r, b))
                        i += n
                    } else {
                        i++
                    }
                }
            }
        }
        return out
    }
}
