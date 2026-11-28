package io.github.syedmsidsm.smscanner.domain.backup

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

class WrongBackupPasswordException : Exception("That password didn't open this backup.")

/**
 * AES-256-GCM streaming file encryption for password-protected `.smbackup` files (SPEC S9).
 * Header (37 bytes, authenticated as AAD):
 *   0..3   : ASCII "SMBK"
 *   4      : envelope version (1)
 *   5..8   : big-endian PBKDF2-HMAC-SHA256 iterations (>= 310,000)
 *   9..24  : 16-byte random salt
 *   25..36 : 12-byte random GCM nonce
 */
object BackupCrypto {
    private val MAGIC = byteArrayOf('S'.code.toByte(), 'M'.code.toByte(), 'B'.code.toByte(), 'K'.code.toByte())
    private const val ENVELOPE_VERSION: Byte = 1
    const val MIN_ITERATIONS = 310_000
    private const val MAX_ITERATIONS = 2_000_000
    private const val SALT_LEN = 16
    private const val NONCE_LEN = 12
    private const val KEY_BITS = 256
    private const val GCM_TAG_BITS = 128
    private const val HEADER_LEN = 4 + 1 + 4 + SALT_LEN + NONCE_LEN

    fun isEncrypted(file: File): Boolean {
        if (!file.exists() || file.length() < HEADER_LEN) return false
        val head = ByteArray(4)
        FileInputStream(file).use { input ->
            if (input.read(head) != 4) return false
        }
        return head.contentEquals(MAGIC)
    }

    fun encryptFile(
        plainFile: File,
        destFile: File,
        password: CharArray,
        iterations: Int = MIN_ITERATIONS,
    ) {
        require(iterations >= MIN_ITERATIONS) { "PBKDF2 iterations must be >= $MIN_ITERATIONS" }
        val rng = SecureRandom()
        val salt = ByteArray(SALT_LEN).also { rng.nextBytes(it) }
        val nonce = ByteArray(NONCE_LEN).also { rng.nextBytes(it) }
        val header = buildHeader(iterations, salt, nonce)
        val key = deriveKey(password, salt, iterations)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, nonce))
            updateAAD(header)
        }
        val tmp = File(destFile.parentFile, "${destFile.name}.enc.tmp")
        try {
            FileOutputStream(tmp).use { fos ->
                fos.write(header)
                CipherOutputStream(fos, cipher).use { cos ->
                    FileInputStream(plainFile).use { fis ->
                        fis.copyTo(cos, bufferSize = 65_536)
                    }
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
    }

    fun decryptFile(
        encFile: File,
        destFile: File,
        password: CharArray,
    ) {
        val tmp = File(destFile.parentFile, "${destFile.name}.dec.tmp")
        try {
            FileInputStream(encFile).use { fis ->
                val header = ByteArray(HEADER_LEN)
                DataInputStream(fis).readFully(header)
                if (!header.copyOfRange(0, 4).contentEquals(MAGIC)) {
                    throw WrongBackupPasswordException()
                }
                val version = header[4]
                if (version != ENVELOPE_VERSION) {
                    throw IOException("Unsupported encrypted backup version: $version")
                }
                val iterations = ByteBuffer.wrap(header, 5, 4).int
                if (iterations < MIN_ITERATIONS || iterations > MAX_ITERATIONS) {
                    throw IOException("Invalid backup key derivation parameters")
                }
                val salt = header.copyOfRange(9, 9 + SALT_LEN)
                val nonce = header.copyOfRange(9 + SALT_LEN, HEADER_LEN)
                val key = deriveKey(password, salt, iterations)
                val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
                    init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, nonce))
                    updateAAD(header)
                }
                FileOutputStream(tmp).use { fos ->
                    CipherInputStream(fis, cipher).use { cis ->
                        val buf = ByteArray(65_536)
                        while (true) {
                            val n = cis.read(buf)
                            if (n < 0) break
                            fos.write(buf, 0, n)
                        }
                    }
                }
            }
            if (destFile.exists()) destFile.delete()
            if (!tmp.renameTo(destFile)) {
                tmp.copyTo(destFile, overwrite = true)
                tmp.delete()
            }
        } catch (e: Exception) {
            tmp.delete()
            if (isAuthFailure(e)) throw WrongBackupPasswordException()
            throw e
        }
    }

    private fun isAuthFailure(e: Throwable?): Boolean {
        var cur = e
        while (cur != null) {
            if (cur is AEADBadTagException) return true
            cur = cur.cause
        }
        return false
    }

    private fun buildHeader(iterations: Int, salt: ByteArray, nonce: ByteArray): ByteArray {
        val buf = ByteBuffer.allocate(HEADER_LEN)
        buf.put(MAGIC)
        buf.put(ENVELOPE_VERSION)
        buf.putInt(iterations)
        buf.put(salt)
        buf.put(nonce)
        return buf.array()
    }

    private fun deriveKey(password: CharArray, salt: ByteArray, iterations: Int): SecretKeySpec {
        val spec = PBEKeySpec(password, salt, iterations, KEY_BITS)
        return try {
            val skf = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            SecretKeySpec(skf.generateSecret(spec).encoded, "AES")
        } finally {
            spec.clearPassword()
        }
    }
}
