package io.github.syedmsidsm.smscanner

import io.github.syedmsidsm.smscanner.data.settings.AppSettings
import io.github.syedmsidsm.smscanner.data.settings.AppTheme
import io.github.syedmsidsm.smscanner.data.settings.CropScreenMode
import io.github.syedmsidsm.smscanner.data.settings.FileSizePreset
import io.github.syedmsidsm.smscanner.data.settings.HomeViewMode
import io.github.syedmsidsm.smscanner.data.settings.OcrLanguage
import io.github.syedmsidsm.smscanner.data.settings.PageFilter
import io.github.syedmsidsm.smscanner.data.settings.PageSize
import io.github.syedmsidsm.smscanner.data.settings.RelockAfter
import io.github.syedmsidsm.smscanner.data.settings.ScannerChoice
import io.github.syedmsidsm.smscanner.data.settings.ShareAs
import io.github.syedmsidsm.smscanner.data.settings.SortOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class AppSettingsDefaultsTest {

    @Test
    fun defaultsMatchSpecSection8() {
        val s = AppSettings(ocrLanguages = AppSettings.defaultOcrLanguages(Locale.US))
        assertTrue(s.autoShutter)
        assertTrue(s.shutterSound)
        assertTrue(s.autoCrop)
        assertFalse(s.volumeKeysShoot)
        assertEquals(
            if (BuildConfig.IS_GITHUB_FLAVOR) ScannerChoice.GOOGLE else ScannerChoice.SMSCANNER,
            s.scanner,
        )
        assertEquals(CropScreenMode.ONLY_WHEN_UNSURE, s.cropScreen)
        assertEquals(PageFilter.MAGIC_COLOR, s.startFilter)
        assertFalse(s.offerScreenshots)

        assertTrue(s.readText)
        assertEquals(setOf(OcrLanguage.ENGLISH), s.ocrLanguages)
        assertTrue(s.markUnsure)
        assertTrue(s.joinLines)

        assertEquals("New Doc dd-MM-yyyy HH.mm", s.namePattern)
        assertFalse(s.mirrorPdf)
        assertEquals(PageSize.A4, s.pageSize)
        assertEquals(FileSizePreset.BALANCED, s.fileSize)
        assertTrue(s.searchablePdf)
        assertEquals(ShareAs.ASK, s.shareAs)

        assertFalse(s.autoBackup)
        assertFalse(s.protectBackups)
        assertFalse(s.driveCopy)
        assertTrue(s.driveWifiOnly)
        assertEquals(3, s.driveKeepLast)

        assertFalse(s.lockOn)
        assertTrue(s.fingerprint)
        assertEquals(RelockAfter.ONE_MINUTE, s.relockAfter)
        assertTrue(s.hideInRecents)

        assertTrue(s.updateCheck)
        assertFalse(s.testVersions)
        assertTrue(s.translateWifiOnly)

        assertEquals(AppTheme.DARK, s.theme)
        assertFalse(s.firstRunDone)
        assertEquals(SortOrder.LAST_CHANGED, s.sortOrder)
        assertEquals(HomeViewMode.LIST, s.homeView)
    }

    @Test
    fun defaultOcrLanguagesAddsDeviceLanguageWhenSupported() {
        assertEquals(
            setOf(OcrLanguage.ENGLISH, OcrLanguage.ARABIC),
            AppSettings.defaultOcrLanguages(Locale.forLanguageTag("ar-BH")),
        )
        assertEquals(
            setOf(OcrLanguage.ENGLISH, OcrLanguage.URDU),
            AppSettings.defaultOcrLanguages(Locale.forLanguageTag("ur-PK")),
        )
        assertEquals(
            setOf(OcrLanguage.ENGLISH, OcrLanguage.KANNADA),
            AppSettings.defaultOcrLanguages(Locale.forLanguageTag("kn-IN")),
        )
        assertEquals(
            setOf(OcrLanguage.ENGLISH),
            AppSettings.defaultOcrLanguages(Locale.forLanguageTag("fr-FR")),
        )
    }
}
