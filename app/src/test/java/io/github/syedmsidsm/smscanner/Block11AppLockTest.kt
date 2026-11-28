package io.github.syedmsidsm.smscanner

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import io.github.syedmsidsm.smscanner.domain.security.AppLockCrypto
import io.github.syedmsidsm.smscanner.domain.security.AppLockStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for Block 11 App Lock (SPEC S8, Block 11 step 2):
 * - Easy-PIN detection for 4–8 digit repeated and straight-run PINs (and non-easy PINs)
 * - PBKDF2 hashing, right/wrong PIN, lock-out after 5 tries, exponential doubling up to 1 hour
 * - Restart persistence of lock-out state
 * - Recovery code verification
 */
class Block11AppLockTest {

    private class InMemoryDataStore : DataStore<Preferences> {
        private val flow = MutableStateFlow(emptyPreferences())
        override val data: Flow<Preferences> = flow
        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences {
            val next = transform(flow.value)
            flow.value = next
            return next
        }
    }

    @Test
    fun easyPin_catches_repeated_and_straight_runs_and_allows_strong_pins() {
        val easy = listOf(
            "0000", "1111", "999999", "55555555",
            "1234", "4321", "56789", "98765432", "01234567", "3210",
        )
        for (pin in easy) {
            assertTrue("Expected '$pin' to be flagged as easy", AppLockCrypto.isEasyPin(pin))
        }
        val allowed = listOf("1357", "2580", "1122", "4829", "904182", "73915024")
        for (pin in allowed) {
            assertFalse("Expected '$pin' NOT to be flagged as easy", AppLockCrypto.isEasyPin(pin))
        }
    }

    @Test
    fun lockoutDuration_doubles_after_5_wrong_tries_up_to_1_hour() {
        assertEquals(0L, AppLockCrypto.lockoutDurationMs(0))
        assertEquals(0L, AppLockCrypto.lockoutDurationMs(4))
        assertEquals(30_000L, AppLockCrypto.lockoutDurationMs(5))
        assertEquals(60_000L, AppLockCrypto.lockoutDurationMs(6))
        assertEquals(120_000L, AppLockCrypto.lockoutDurationMs(7))
        assertEquals(240_000L, AppLockCrypto.lockoutDurationMs(8))
        assertEquals(3_600_000L, AppLockCrypto.lockoutDurationMs(20))
    }

    @Test
    fun appLockStore_pin_lockout_persistence_and_recovery_code() = runTest {
        val backing = InMemoryDataStore()
        val store = AppLockStore(backing)

        val recoveryCode = store.setPin("4829", generateNewRecovery = true, fixedIterations = AppLockCrypto.MIN_ITERATIONS)
        assertNotNull(recoveryCode)
        assertEquals(14, recoveryCode!!.length) // XXXX-XXXX-XXXX
        assertTrue(store.hasPin())

        // Right PIN succeeds
        assertTrue(store.verifyPin("4829", nowMs = 1_000L))

        // 5 wrong PINs trigger 30s lock-out
        var t = 10_000L
        repeat(5) {
            assertFalse(store.verifyPin("9999", nowMs = t))
            t += 100L
        }
        val lockedState = store.state.first()
        assertEquals(5, lockedState.failedAttempts)
        assertTrue(lockedState.lockoutUntilMs > t)

        // Simulating app restart: a brand-new AppLockStore reading the same DataStore stays locked out!
        val restartedStore = AppLockStore(backing)
        assertFalse(restartedStore.verifyPin("4829", nowMs = t + 5_000L))

        // Once lock-out expires, recovery code unlocks cleanly
        val afterWait = lockedState.lockoutUntilMs + 1_000L
        assertTrue(restartedStore.verifyRecoveryCode(recoveryCode.lowercase().replace("-", ""), nowMs = afterWait))
        assertEquals(0, restartedStore.state.first().failedAttempts)
    }
}
