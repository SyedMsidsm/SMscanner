package io.github.syedmsidsm.smscanner.data.settings

import io.github.syedmsidsm.smscanner.BuildConfig
import java.util.Locale

enum class ScannerChoice { SMSCANNER, GOOGLE }
enum class CropScreenMode { ONLY_WHEN_UNSURE, AFTER_EVERY_PHOTO, NEVER }
enum class PageFilter { NO_SHADOW, ORIGINAL, LIGHTEN, MAGIC_COLOR, GRAYSCALE, BW, ECO }
enum class PageSize { AUTO, A4, A3, A5, B5, LETTER, LEGAL, BUSINESS_CARD }
enum class FileSizePreset { SMALL, BALANCED, BEST }
enum class ShareAs { ASK, PDF, PICTURES }
enum class RelockAfter { IMMEDIATELY, ONE_MINUTE, FIVE_MINUTES }
enum class AppTheme { DARK, LIGHT, SYSTEM }
enum class SortOrder { LAST_CHANGED, DATE_CREATED, NAME }
enum class HomeViewMode { LIST, GRID }

enum class OcrLanguage(val code: String) {
    ENGLISH("en"),
    ARABIC("ar"),
    URDU("ur"),
    KANNADA("kn"),
}

/**
 * Complete application settings with defaults matching SPEC section 8.
 */
data class AppSettings(
    // Camera & scanning
    val autoShutter: Boolean = true,
    val shutterSound: Boolean = true,
    val autoCrop: Boolean = true,
    val volumeKeysShoot: Boolean = false,
    val scanner: ScannerChoice = ScannerChoice.SMSCANNER,
    val cropScreen: CropScreenMode = CropScreenMode.ONLY_WHEN_UNSURE,
    val startFilter: PageFilter = PageFilter.ORIGINAL,
    val offerScreenshots: Boolean = false,
    val screenshotAskShown: Boolean = false,
    val dismissedScreenshotIds: List<Long> = emptyList(),
    // Text recognition
    val readText: Boolean = true,
    val ocrLanguages: Set<OcrLanguage> = defaultOcrLanguages(Locale.getDefault()),
    val markUnsure: Boolean = true,
    val joinLines: Boolean = true,
    // Names & PDF
    val namePattern: String = "New Doc dd-MM-yyyy HH.mm",
    val mirrorPdf: Boolean = false,
    val pageSize: PageSize = PageSize.A4,
    val fileSize: FileSizePreset = FileSizePreset.BALANCED,
    val searchablePdf: Boolean = true,
    val shareAs: ShareAs = ShareAs.ASK,
    // Backup & restore
    val autoBackup: Boolean = false,
    val autoBackupDay: Int = 7, // 1=Mon .. 7=Sun
    val autoBackupHour: Int = 3, // 0..23 (default 03:00 AM)
    val autoBackupMinute: Int = 0, // 0..59
    val autoBackupKeep: Int = 3, // 1, 3, 5, 10, or 0 = keep all
    val autoBackupFolderUri: String? = null,
    val autoBackupFolderLabel: String? = null,
    val protectBackups: Boolean = false,
    val lastBackupAt: Long = 0L,
    val lastBackupSizeBytes: Long = 0L,
    val autoBackupFailed: Boolean = false,
    val driveCopy: Boolean = false,
    val driveAccountEmail: String? = null,
    val driveWifiOnly: Boolean = true,
    val driveKeepLast: Int = 3,
    val driveFailedCount: Int = 0,
    val driveCopyFailed: Boolean = false,
    val driveLastUploadedAt: Long = 0L,
    val driveLastAttemptAt: Long = 0L,
    val driveLastSuccess: Boolean = false,
    val driveLastSizeBytes: Long = 0L,
    val driveLastError: String? = null,
    // App lock
    val lockOn: Boolean = false,
    val fingerprint: Boolean = true,
    val relockAfter: RelockAfter = RelockAfter.ONE_MINUTE,
    val hideInRecents: Boolean = true,
    // Online & updates
    val updateCheck: Boolean = true,
    val testVersions: Boolean = false,
    val lastUpdateCheckAt: Long = 0L,
    val translateWifiOnly: Boolean = true,
    // App & internal
    val theme: AppTheme = AppTheme.DARK,
    val firstRunDone: Boolean = false,
    val sortOrder: SortOrder = SortOrder.LAST_CHANGED,
    val homeView: HomeViewMode = HomeViewMode.LIST,
    val cameraGridOn: Boolean = false,
) {
    companion object {
        fun defaultOcrLanguages(locale: Locale): Set<OcrLanguage> {
            val result = linkedSetOf(OcrLanguage.ENGLISH)
            when (locale.language.lowercase(Locale.ROOT)) {
                "ar" -> result += OcrLanguage.ARABIC
                "ur" -> result += OcrLanguage.URDU
                "kn" -> result += OcrLanguage.KANNADA
            }
            return result
        }
    }
}
