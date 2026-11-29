package io.github.syedmsidsm.smscanner

import io.github.syedmsidsm.smscanner.domain.viewer.IncomingFileValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for Block 16 untrusted file validation, name sanitization, and Find-in-page search
 * (SPEC Block 16, S5, S14).
 */
class Block16ImportViewerTest {

    @Test
    fun acceptsValidPdfAndImageMagicBytes() {
        val pdf = "%PDF-1.7\n1 0 obj".toByteArray()
        assertEquals(
            IncomingFileValidator.ValidationResult.Valid(IncomingFileValidator.IncomingKind.PDF),
            IncomingFileValidator.validateMagicAndSize(pdf, 4096L),
        )

        val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 0x00, 0x10)
        assertEquals(
            IncomingFileValidator.ValidationResult.Valid(IncomingFileValidator.IncomingKind.IMAGE),
            IncomingFileValidator.validateMagicAndSize(jpeg, 2048L),
        )

        val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00)
        assertEquals(
            IncomingFileValidator.ValidationResult.Valid(IncomingFileValidator.IncomingKind.IMAGE),
            IncomingFileValidator.validateMagicAndSize(png, 2048L),
        )

        val webp = "RIFF\u0024\u0000\u0000\u0000WEBPVP8 ".toByteArray(Charsets.ISO_8859_1)
        assertEquals(
            IncomingFileValidator.ValidationResult.Valid(IncomingFileValidator.IncomingKind.IMAGE),
            IncomingFileValidator.validateMagicAndSize(webp, 2048L),
        )

        val heic = byteArrayOf(0, 0, 0, 24, 'f'.code.toByte(), 't'.code.toByte(), 'y'.code.toByte(), 'p'.code.toByte(),
            'h'.code.toByte(), 'e'.code.toByte(), 'i'.code.toByte(), 'c'.code.toByte())
        assertEquals(
            IncomingFileValidator.ValidationResult.Valid(IncomingFileValidator.IncomingKind.IMAGE),
            IncomingFileValidator.validateMagicAndSize(heic, 2048L),
        )
    }

    @Test
    fun rejectsEmptyOversizedAndDisguisedFiles() {
        val pdf = "%PDF-1.7\n".toByteArray()
        assertTrue(IncomingFileValidator.validateMagicAndSize(pdf, 0L) is IncomingFileValidator.ValidationResult.Rejected)
        assertTrue(
            IncomingFileValidator.validateMagicAndSize(pdf, IncomingFileValidator.MAX_FILE_BYTES + 1L)
                is IncomingFileValidator.ValidationResult.Rejected,
        )

        // ZIP / APK disguised as PDF
        val apk = byteArrayOf('P'.code.toByte(), 'K'.code.toByte(), 0x03, 0x04, 0x14, 0x00)
        assertTrue(IncomingFileValidator.validateMagicAndSize(apk, 1024L) is IncomingFileValidator.ValidationResult.Rejected)

        // Random damaged bytes
        val garbage = byteArrayOf(0x12, 0x34, 0x56, 0x78, 0x9A.toByte(), 0xBC.toByte())
        assertTrue(IncomingFileValidator.validateMagicAndSize(garbage, 512L) is IncomingFileValidator.ValidationResult.Rejected)
    }

    @Test
    fun sanitizesUntrustedFileNames() {
        assertEquals("passwd", IncomingFileValidator.sanitizeDisplayName("../../etc/passwd"))
        assertEquals("report.pdf", IncomingFileValidator.sanitizeDisplayName("C:\\Users\\evil\\report.pdf"))
        assertEquals("hello_world.pdf", IncomingFileValidator.sanitizeDisplayName("hello..world.pdf"))
        assertEquals("Fallback", IncomingFileValidator.sanitizeDisplayName("   \u0000\u0007  ", "Fallback"))
        assertEquals("Lease agreement", IncomingFileValidator.stripExtension("Lease agreement.pdf"))
    }

    @Test
    fun findsSingleWordAndMultiWordMatchesAcrossPages() {
        val words = listOf(
            IncomingFileValidator.IndexedWord(0, "Monthly", 0.10f, 0.20f, 0.25f, 0.24f),
            IncomingFileValidator.IndexedWord(0, "Rent", 0.27f, 0.20f, 0.38f, 0.24f),
            IncomingFileValidator.IndexedWord(0, "Agreement", 0.40f, 0.20f, 0.62f, 0.24f),
            IncomingFileValidator.IndexedWord(1, "rent:", 0.15f, 0.50f, 0.28f, 0.54f),
        )

        val single = IncomingFileValidator.findMatches(words, "rent")
        assertEquals(2, single.size)
        assertEquals(0, single[0].pageIndex)
        assertEquals(1, single[1].pageIndex)

        val phrase = IncomingFileValidator.findMatches(words, "monthly rent")
        assertEquals(1, phrase.size)
        assertEquals(0, phrase[0].pageIndex)
        assertEquals(0.10f, phrase[0].left, 0.001f)
        assertEquals(0.38f, phrase[0].right, 0.001f)

        assertTrue(IncomingFileValidator.findMatches(words, "nonexistent").isEmpty())
    }
}
