package io.github.syedmsidsm.smscanner.domain.security

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Pure cryptographic and validation logic for SMscanner App Lock (SPEC S8, Block 11 step 2).
 * - Easy-PIN detection: any 4–8 digit PIN with a single repeated digit or straight run up/down
 * - PBKDF2-HMAC-SHA256 (>= 120,000 iterations, 16-byte random salt, constant-time compare)
 * - 12-character unambiguous recovery code (`XXXX-XXXX-XXXX`)
 * - Exponential lock-out after 5 wrong tries: 30 s, doubling each time up to 1 hour
 */
object AppLockCrypto {
    const val MIN_PIN_LEN = 4
    const val MAX_PIN_LEN = 8
    const val MIN_ITERATIONS = 120_000
    const val MAX_ITERATIONS = 600_000
    const val SALT_BYTES = 16
    const val KEY_BITS = 256
    const val MAX_FREE_ATTEMPTS = 5
    private const val BASE_LOCKOUT_MS = 30_000L
    private const val MAX_LOCKOUT_MS = 3_600_000L
    private const val RECOVERY_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    fun isValidPinFormat(pin: String): Boolean =
        pin.length in MIN_PIN_LEN..MAX_PIN_LEN && pin.all { it in '0'..'9' }

    /**
     * S8 easy-PIN check: true if all digits are identical (e.g. 0000, 1111, 777777)
     * OR every consecutive step is +1 (e.g. 1234, 56789) OR -1 (e.g. 4321, 98765432).
     * 1357, 2580, and 1122 are NOT flagged.
     */
    fun isEasyPin(pin: String): Boolean {
        if (!isValidPinFormat(pin)) return false
        if (pin.all { it == pin[0] }) return true
        var ascending = true
        var descending = true
        for (i in 1 until pin.length) {
            val diff = (pin[i] - '0') - (pin[i - 1] - '0')
            if (diff != 1) ascending = false
            if (diff != -1) descending = false
        }
        return ascending || descending
    }

    fun generateSalt(): ByteArray = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }

    fun generateRecoveryCode(): String {
        val rng = SecureRandom()
        val chars = CharArray(12) { RECOVERY_ALPHABET[rng.nextInt(RECOVERY_ALPHABET.length)] }
        return "${String(chars, 0, 4)}-${String(chars, 4, 4)}-${String(chars, 8, 4)}"
    }

    fun normalizeRecoveryCode(raw: String): String =
        raw.filter { it.isLetterOrDigit() }.uppercase()

    fun hashSecret(secret: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        require(iterations >= MIN_ITERATIONS) { "Iterations must be >= $MIN_ITERATIONS" }
        val spec = PBEKeySpec(secret, salt, iterations, KEY_BITS)
        return try {
            val skf = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            skf.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    fun verifySecret(
        secret: CharArray,
        salt: ByteArray,
        iterations: Int,
        expectedHash: ByteArray,
    ): Boolean {
        if (salt.isEmpty() || expectedHash.isEmpty() || iterations < MIN_ITERATIONS) return false
        val actual = hashSecret(secret, salt, iterations)
        return MessageDigest.isEqual(actual, expectedHash)
    }

    /**
     * Tunes PBKDF2 iterations so one check takes ~300 ms on this device, never below 120,000 (SPEC S8).
     */
    fun tuneIterations(): Int {
        val probeIterations = 20_000
        val probeSalt = ByteArray(SALT_BYTES)
        val t0 = System.nanoTime()
        val spec = PBEKeySpec("1357".toCharArray(), probeSalt, probeIterations, KEY_BITS)
        try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec)
        } finally {
            spec.clearPassword()
        }
        val elapsedMs = ((System.nanoTime() - t0) / 1_000_000L).coerceAtLeast(1L)
        val scaled = ((probeIterations.toDouble() * 300.0) / elapsedMs.toDouble()).toInt()
        return scaled.coerceIn(MIN_ITERATIONS, MAX_ITERATIONS)
    }

    /**
     * Lock-out wait duration in ms for a given total [failedAttempts] count:
     * 0..4 -> 0 ms; 5 -> 30 s; 6 -> 60 s; 7 -> 120 s; ... capped at 1 hour (3,600 s).
     */
    fun lockoutDurationMs(failedAttempts: Int): Long {
        if (failedAttempts < MAX_FREE_ATTEMPTS) return 0L
        val shift = (failedAttempts - MAX_FREE_ATTEMPTS).coerceAtMost(10)
        return (BASE_LOCKOUT_MS shl shift).coerceAtMost(MAX_LOCKOUT_MS)
    }
}
