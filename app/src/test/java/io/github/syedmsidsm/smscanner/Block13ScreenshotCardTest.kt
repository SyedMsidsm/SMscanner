package io.github.syedmsidsm.smscanner

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import io.github.syedmsidsm.smscanner.data.settings.SettingsRepository
import io.github.syedmsidsm.smscanner.domain.screenshot.ScreenshotFinder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Block13ScreenshotCardTest {

    private class InMemoryDataStore : DataStore<Preferences> {
        private val state = MutableStateFlow(emptyPreferences())
        override val data: Flow<Preferences> = state
        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences {
            val next = transform(state.value)
            state.value = next
            return next
        }
    }

    @Test
    fun eligibleScreenshotMatchesSamsungAndStockPathsWithinTenMinutes() {
        val now = 1_800_000_000_000L
        assertTrue(
            ScreenshotFinder.isEligibleScreenshot(
                relativePath = "DCIM/Screenshots/",
                displayName = "Screenshot_20261129_061000.jpg",
                takenAtMs = now - 60_000L,
                nowMs = now,
                id = 101L,
                dismissedIds = emptyList(),
            ),
        )
        assertTrue(
            ScreenshotFinder.isEligibleScreenshot(
                relativePath = "Pictures/Screenshots/",
                displayName = "IMG_1234.png",
                takenAtMs = now - 9 * 60_000L,
                nowMs = now,
                id = 102L,
                dismissedIds = emptyList(),
            ),
        )
    }

    @Test
    fun rejectsNonScreenshotsOldImagesAndDismissedIds() {
        val now = 1_800_000_000_000L
        // Regular camera photo
        assertFalse(
            ScreenshotFinder.isEligibleScreenshot(
                relativePath = "DCIM/Camera/",
                displayName = "20261129_061000.jpg",
                takenAtMs = now - 5_000L,
                nowMs = now,
                id = 201L,
                dismissedIds = emptyList(),
            ),
        )
        // Older than 10 minutes
        assertFalse(
            ScreenshotFinder.isEligibleScreenshot(
                relativePath = "DCIM/Screenshots/",
                displayName = "Screenshot_old.png",
                takenAtMs = now - ScreenshotFinder.MAX_AGE_MS - 1_000L,
                nowMs = now,
                id = 202L,
                dismissedIds = emptyList(),
            ),
        )
        // Already dismissed
        assertFalse(
            ScreenshotFinder.isEligibleScreenshot(
                relativePath = "DCIM/Screenshots/",
                displayName = "Screenshot_dismissed.png",
                takenAtMs = now - 5_000L,
                nowMs = now,
                id = 203L,
                dismissedIds = listOf(203L),
            ),
        )
    }

    @Test
    fun dismissedIdsPersistDeduplicateAndCapAtFifty() = runBlocking {
        val repo = SettingsRepository(InMemoryDataStore())
        assertFalse(repo.settings.first().offerScreenshots)
        assertFalse(repo.settings.first().screenshotAskShown)

        repo.markScreenshotAskShown()
        repo.setOfferScreenshots(true)
        assertTrue(repo.settings.first().screenshotAskShown)
        assertTrue(repo.settings.first().offerScreenshots)

        for (id in 1L..60L) {
            repo.dismissScreenshotId(id)
        }
        val saved = repo.settings.first().dismissedScreenshotIds
        assertEquals(ScreenshotFinder.MAX_DISMISSED_IDS, saved.size)
        assertEquals(11L, saved.first())
        assertEquals(60L, saved.last())

        // Re-dismissing an existing ID moves it to the end without growing past 50
        repo.dismissScreenshotId(15L)
        val afterDup = repo.settings.first().dismissedScreenshotIds
        assertEquals(ScreenshotFinder.MAX_DISMISSED_IDS, afterDup.size)
        assertEquals(15L, afterDup.last())
    }
}
