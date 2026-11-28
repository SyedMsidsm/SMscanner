package io.github.syedmsidsm.smscanner

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import io.github.syedmsidsm.smscanner.data.settings.AppTheme
import io.github.syedmsidsm.smscanner.data.settings.CropScreenMode
import io.github.syedmsidsm.smscanner.data.settings.FileSizePreset
import io.github.syedmsidsm.smscanner.data.settings.OcrLanguage
import io.github.syedmsidsm.smscanner.data.settings.PageFilter
import io.github.syedmsidsm.smscanner.data.settings.PageSize
import io.github.syedmsidsm.smscanner.data.settings.ScannerChoice
import io.github.syedmsidsm.smscanner.data.settings.SettingsRepository
import io.github.syedmsidsm.smscanner.data.settings.ShareAs
import io.github.syedmsidsm.smscanner.domain.imaging.RenderPipeline
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Block9SettingsThemeTest {

    private class InMemoryPreferencesDataStore : DataStore<Preferences> {
        private val state = MutableStateFlow(emptyPreferences())
        override val data: Flow<Preferences> = state
        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences {
            val updated = transform(state.value)
            state.value = updated
            return updated
        }
    }

    @Test
    fun settingsRepository_persists_all_block9_preferences() = runTest {
        val repo = SettingsRepository(InMemoryPreferencesDataStore())

        repo.setAutoShutter(false)
        repo.setShutterSound(false)
        repo.setVolumeKeysShoot(true)
        repo.setAutoCrop(false)
        repo.setScanner(ScannerChoice.GOOGLE)
        repo.setCropScreen(CropScreenMode.AFTER_EVERY_PHOTO)
        repo.setStartFilter(PageFilter.MAGIC_COLOR)
        repo.setReadText(false)
        repo.setOcrLanguages(setOf(OcrLanguage.ENGLISH, OcrLanguage.KANNADA))
        repo.setMarkUnsure(false)
        repo.setJoinLines(false)
        repo.setNamePattern("Receipt yyyy-MM-dd")
        repo.setMirrorPdf(true)
        repo.setPageSize(PageSize.LETTER)
        repo.setFileSize(FileSizePreset.BEST)
        repo.setSearchablePdf(false)
        repo.setShareAs(ShareAs.PDF)
        repo.setTheme(AppTheme.LIGHT)

        val s = repo.settings.first()
        assertFalse(s.autoShutter)
        assertFalse(s.shutterSound)
        assertTrue(s.volumeKeysShoot)
        assertFalse(s.autoCrop)
        assertEquals(ScannerChoice.GOOGLE, s.scanner)
        assertEquals(CropScreenMode.AFTER_EVERY_PHOTO, s.cropScreen)
        assertEquals(PageFilter.MAGIC_COLOR, s.startFilter)
        assertFalse(s.readText)
        assertEquals(setOf(OcrLanguage.ENGLISH, OcrLanguage.KANNADA), s.ocrLanguages)
        assertFalse(s.markUnsure)
        assertFalse(s.joinLines)
        assertEquals("Receipt yyyy-MM-dd", s.namePattern)
        assertTrue(s.mirrorPdf)
        assertEquals(PageSize.LETTER, s.pageSize)
        assertEquals(FileSizePreset.BEST, s.fileSize)
        assertFalse(s.searchablePdf)
        assertEquals(ShareAs.PDF, s.shareAs)
        assertEquals(AppTheme.LIGHT, s.theme)
    }

    @Test
    fun namePattern_formats_tokens_and_falls_back_on_blank() {
        val sample = RenderPipeline.formatDefaultDocName("Bill yyyy-MM-dd", 1700000000000L)
        assertTrue(sample.startsWith("Bill 2023-11-"))
        val fallback = RenderPipeline.formatDefaultDocName("   ", 1700000000000L)
        assertTrue(fallback.startsWith("New Doc "))
    }
}
