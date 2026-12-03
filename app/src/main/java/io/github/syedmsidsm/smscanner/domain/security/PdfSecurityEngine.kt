package io.github.syedmsidsm.smscanner.domain.security

import android.content.Context
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 25.2 Protect PDF & 25.3 Unlock PDF engines (SPEC Block 25.2–25.3, 08 Boards 32–33).
 * - Protect uses PdfBox AES-256 (`encryptionKeyLength = 256`, `isPreferAES = true`).
 * - Passwords are never logged or persisted (SPEC S12 & 25.2).
 * - Unlock removes protection only when the user supplies the valid current password.
 */
object PdfSecurityEngine {

    const val MIN_PASSWORD_LENGTH = 6

    enum class PdfLockStatus {
        ENCRYPTED,
        UNLOCKED,
        UNREADABLE,
    }

    sealed class UnlockOutcome {
        data class Success(val pageCount: Int) : UnlockOutcome()
        data object WrongPassword : UnlockOutcome()
        data class Failed(val reason: String) : UnlockOutcome()
    }

    data class ProtectResult(
        val pageCount: Int,
        val outputSizeBytes: Long,
    )

    /** Checks whether [pdfFile] requires a password to open. */
    suspend fun inspectLockStatus(context: Context?, pdfFile: File): PdfLockStatus = withContext(Dispatchers.IO) {
        if (!pdfFile.exists() || pdfFile.length() == 0L) return@withContext PdfLockStatus.UNREADABLE
        if (context != null) PDFBoxResourceLoader.init(context.applicationContext)
        try {
            PDDocument.load(pdfFile).use { doc ->
                if (doc.isEncrypted) PdfLockStatus.ENCRYPTED else PdfLockStatus.UNLOCKED
            }
        } catch (_: InvalidPasswordException) {
            PdfLockStatus.ENCRYPTED
        } catch (_: Throwable) {
            PdfLockStatus.UNREADABLE
        }
    }

    /**
     * Encrypts [inputPdf] with AES-256 and saves the protected copy to [outputPdf].
     * Original [inputPdf] is never modified. Password is never stored or logged.
     */
    suspend fun protectPdf(
        context: Context?,
        inputPdf: File,
        outputPdf: File,
        password: String,
        blockPrinting: Boolean,
        blockCopying: Boolean,
    ): ProtectResult = withContext(Dispatchers.IO) {
        require(password.length >= MIN_PASSWORD_LENGTH) {
            "Password must be at least $MIN_PASSWORD_LENGTH characters."
        }
        if (context != null) PDFBoxResourceLoader.init(context.applicationContext)
        outputPdf.parentFile?.mkdirs()

        val pages = PDDocument.load(inputPdf).use { doc ->
            val ap = AccessPermission().apply {
                setCanPrint(!blockPrinting)
                @Suppress("DEPRECATION")
                setCanPrintDegraded(!blockPrinting)
                setCanExtractContent(!blockCopying)
                setCanExtractForAccessibility(!blockCopying)
            }
            // Use a distinct random owner password whenever restrictions are requested so opening
            // with the user password strictly enforces blockPrinting / blockCopying in all PDF viewers.
            val ownerPassword = if (blockPrinting || blockCopying) {
                val bytes = ByteArray(24)
                java.security.SecureRandom().nextBytes(bytes)
                bytes.joinToString("") { "%02x".format(it) }
            } else {
                password
            }
            val policy = StandardProtectionPolicy(ownerPassword, password, ap).apply {
                encryptionKeyLength = 256
                isPreferAES = true
            }
            doc.protect(policy)
            val count = doc.numberOfPages
            doc.save(outputPdf)
            count
        }
        ProtectResult(pageCount = pages, outputSizeBytes = outputPdf.length())
    }

    /**
     * Unlocks [inputPdf] using [password] and saves a password-free copy to [outputPdf].
     * Returns [UnlockOutcome.WrongPassword] when the password does not open the PDF.
     */
    suspend fun unlockPdf(
        context: Context?,
        inputPdf: File,
        outputPdf: File,
        password: String,
    ): UnlockOutcome = withContext(Dispatchers.IO) {
        if (!inputPdf.exists() || inputPdf.length() == 0L) {
            return@withContext UnlockOutcome.Failed("File could not be read.")
        }
        if (context != null) PDFBoxResourceLoader.init(context.applicationContext)
        outputPdf.parentFile?.mkdirs()

        try {
            PDDocument.load(inputPdf, password).use { doc ->
                doc.isAllSecurityToBeRemoved = true
                val count = doc.numberOfPages
                doc.save(outputPdf)
                UnlockOutcome.Success(pageCount = count)
            }
        } catch (_: InvalidPasswordException) {
            outputPdf.delete()
            UnlockOutcome.WrongPassword
        } catch (t: Throwable) {
            outputPdf.delete()
            UnlockOutcome.Failed(t.message ?: "Could not unlock PDF.")
        }
    }
}
