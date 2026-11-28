package io.github.syedmsidsm.smscanner.domain.security

import android.content.Context
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

private val Context.appLockDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "smscanner_applock",
)

data class AppLockState(
    val hasPin: Boolean = false,
    val pinLength: Int = 4,
    val failedAttempts: Int = 0,
    val lockoutUntilMs: Long = 0L,
)

/**
 * Private persistent storage for App Lock hashes, salt, iteration count, and lock-out state (SPEC S8).
 * Never included in `.smbackup` backups and never logged.
 */
class AppLockStore(private val dataStore: DataStore<Preferences>) {

    constructor(context: Context) : this(context.applicationContext.appLockDataStore)

    val state: Flow<AppLockState> = dataStore.data.map { prefs ->
        AppLockState(
            hasPin = !prefs[Keys.PIN_HASH].isNullOrBlank(),
            pinLength = prefs[Keys.PIN_LEN] ?: 4,
            failedAttempts = prefs[Keys.FAILED_ATTEMPTS] ?: 0,
            lockoutUntilMs = prefs[Keys.LOCKOUT_UNTIL] ?: 0L,
        )
    }

    suspend fun hasPin(): Boolean = state.first().hasPin

    /**
     * Sets (or changes) the PIN and generates a fresh recovery code (if [generateNewRecovery] is true).
     * Returns the newly generated recovery code (shown once to the user) or null if unchanged.
     */
    suspend fun setPin(
        pin: String,
        generateNewRecovery: Boolean,
        fixedIterations: Int? = null,
    ): String? = withContext(Dispatchers.Default) {
        val iters = fixedIterations ?: AppLockCrypto.tuneIterations()
        val pinSalt = AppLockCrypto.generateSalt()
        val pinChars = pin.toCharArray()
        val pinHash = try {
            AppLockCrypto.hashSecret(pinChars, pinSalt, iters)
        } finally {
            pinChars.fill('\u0000')
        }

        var recoveryPlain: String? = null
        var recSalt: ByteArray? = null
        var recHash: ByteArray? = null
        if (generateNewRecovery) {
            recoveryPlain = AppLockCrypto.generateRecoveryCode()
            val norm = AppLockCrypto.normalizeRecoveryCode(recoveryPlain).toCharArray()
            recSalt = AppLockCrypto.generateSalt()
            recHash = try {
                AppLockCrypto.hashSecret(norm, recSalt, iters)
            } finally {
                norm.fill('\u0000')
            }
        }

        dataStore.edit { prefs ->
            prefs[Keys.PIN_HASH] = b64Encode(pinHash)
            prefs[Keys.PIN_SALT] = b64Encode(pinSalt)
            prefs[Keys.ITERATIONS] = iters
            prefs[Keys.PIN_LEN] = pin.length
            prefs[Keys.FAILED_ATTEMPTS] = 0
            prefs[Keys.LOCKOUT_UNTIL] = 0L
            if (recSalt != null && recHash != null) {
                prefs[Keys.RECOVERY_HASH] = b64Encode(recHash)
                prefs[Keys.RECOVERY_SALT] = b64Encode(recSalt)
            }
        }
        recoveryPlain
    }

    /**
     * Generates and stores a brand-new recovery code (used when viewing/regenerating after biometric check).
     */
    suspend fun regenerateRecoveryCode(fixedIterations: Int? = null): String = withContext(Dispatchers.Default) {
        val prefs = dataStore.data.first()
        val iters = fixedIterations ?: (prefs[Keys.ITERATIONS] ?: AppLockCrypto.tuneIterations())
        val plain = AppLockCrypto.generateRecoveryCode()
        val norm = AppLockCrypto.normalizeRecoveryCode(plain).toCharArray()
        val salt = AppLockCrypto.generateSalt()
        val hash = try {
            AppLockCrypto.hashSecret(norm, salt, iters)
        } finally {
            norm.fill('\u0000')
        }
        dataStore.edit { p ->
            p[Keys.RECOVERY_HASH] = b64Encode(hash)
            p[Keys.RECOVERY_SALT] = b64Encode(salt)
        }
        plain
    }

    /**
     * Verifies a PIN off the main thread. Updates persistent failed-attempt and lock-out counters on mismatch.
     */
    suspend fun verifyPin(pin: String, nowMs: Long = System.currentTimeMillis()): Boolean =
        withContext(Dispatchers.Default) {
            val prefs = dataStore.data.first()
            val lockoutUntil = prefs[Keys.LOCKOUT_UNTIL] ?: 0L
            if (lockoutUntil > nowMs) return@withContext false

            val hashStr = prefs[Keys.PIN_HASH] ?: return@withContext false
            val saltStr = prefs[Keys.PIN_SALT] ?: return@withContext false
            val iters = prefs[Keys.ITERATIONS] ?: return@withContext false

            val chars = pin.toCharArray()
            val ok = try {
                AppLockCrypto.verifySecret(chars, b64Decode(saltStr), iters, b64Decode(hashStr))
            } finally {
                chars.fill('\u0000')
            }
            recordAttemptResult(ok, nowMs)
            ok
        }

    /**
     * Verifies a recovery code off the main thread. A wrong code counts toward the same lock-out wait (SPEC S8).
     */
    suspend fun verifyRecoveryCode(rawCode: String, nowMs: Long = System.currentTimeMillis()): Boolean =
        withContext(Dispatchers.Default) {
            val prefs = dataStore.data.first()
            val lockoutUntil = prefs[Keys.LOCKOUT_UNTIL] ?: 0L
            if (lockoutUntil > nowMs) return@withContext false

            val hashStr = prefs[Keys.RECOVERY_HASH] ?: return@withContext false
            val saltStr = prefs[Keys.RECOVERY_SALT] ?: return@withContext false
            val iters = prefs[Keys.ITERATIONS] ?: return@withContext false

            val norm = AppLockCrypto.normalizeRecoveryCode(rawCode).toCharArray()
            val ok = try {
                AppLockCrypto.verifySecret(norm, b64Decode(saltStr), iters, b64Decode(hashStr))
            } finally {
                norm.fill('\u0000')
            }
            recordAttemptResult(ok, nowMs)
            ok
        }

    suspend fun clearFailedAttempts() {
        dataStore.edit { prefs ->
            prefs[Keys.FAILED_ATTEMPTS] = 0
            prefs[Keys.LOCKOUT_UNTIL] = 0L
        }
    }

    private suspend fun recordAttemptResult(success: Boolean, nowMs: Long) {
        dataStore.edit { prefs ->
            if (success) {
                prefs[Keys.FAILED_ATTEMPTS] = 0
                prefs[Keys.LOCKOUT_UNTIL] = 0L
            } else {
                val nextCount = (prefs[Keys.FAILED_ATTEMPTS] ?: 0) + 1
                prefs[Keys.FAILED_ATTEMPTS] = nextCount
                val waitMs = AppLockCrypto.lockoutDurationMs(nextCount)
                if (waitMs > 0L) {
                    prefs[Keys.LOCKOUT_UNTIL] = nowMs + waitMs
                }
            }
        }
    }

    private fun b64Encode(bytes: ByteArray): String =
        java.util.Base64.getEncoder().encodeToString(bytes)

    private fun b64Decode(raw: String): ByteArray =
        java.util.Base64.getDecoder().decode(raw)

    private object Keys {
        val PIN_HASH = stringPreferencesKey("pinHash")
        val PIN_SALT = stringPreferencesKey("pinSalt")
        val ITERATIONS = intPreferencesKey("iterations")
        val PIN_LEN = intPreferencesKey("pinLen")
        val RECOVERY_HASH = stringPreferencesKey("recoveryHash")
        val RECOVERY_SALT = stringPreferencesKey("recoverySalt")
        val FAILED_ATTEMPTS = intPreferencesKey("failedAttempts")
        val LOCKOUT_UNTIL = longPreferencesKey("lockoutUntilMs")
    }
}
