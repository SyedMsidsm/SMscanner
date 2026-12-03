package io.github.syedmsidsm.smscanner.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Locale

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "smscanner_settings",
)

class SettingsRepository(private val dataStore: DataStore<Preferences>) {

    constructor(context: Context) : this(context.applicationContext.settingsDataStore)

    val settings: Flow<AppSettings> = dataStore.data.map { prefs ->
        val defaults = AppSettings(ocrLanguages = AppSettings.defaultOcrLanguages(Locale.getDefault()))
        AppSettings(
            autoShutter = prefs[Keys.AUTO_SHUTTER] ?: defaults.autoShutter,
            shutterSound = prefs[Keys.SHUTTER_SOUND] ?: defaults.shutterSound,
            autoCrop = prefs[Keys.AUTO_CROP] ?: defaults.autoCrop,
            volumeKeysShoot = prefs[Keys.VOLUME_KEYS_SHOOT] ?: defaults.volumeKeysShoot,
            scanner = enumOrDefault(prefs[Keys.SCANNER], defaults.scanner),
            cropScreen = enumOrDefault(prefs[Keys.CROP_SCREEN], defaults.cropScreen),
            startFilter = enumOrDefault(prefs[Keys.START_FILTER], defaults.startFilter),
            offerScreenshots = prefs[Keys.OFFER_SCREENSHOTS] ?: defaults.offerScreenshots,
            screenshotAskShown = prefs[Keys.SCREENSHOT_ASK_SHOWN] ?: defaults.screenshotAskShown,
            dismissedScreenshotIds = prefs[Keys.DISMISSED_SCREENSHOT_IDS]
                ?.split(',')
                ?.mapNotNull { it.trim().toLongOrNull() }
                ?: emptyList(),
            readText = prefs[Keys.READ_TEXT] ?: defaults.readText,
            ocrLanguages = prefs[Keys.OCR_LANGUAGES]
                ?.mapNotNull { code -> OcrLanguage.entries.firstOrNull { it.code == code } }
                ?.toSet()
                ?.takeIf { it.isNotEmpty() }
                ?: defaults.ocrLanguages,
            markUnsure = prefs[Keys.MARK_UNSURE] ?: defaults.markUnsure,
            joinLines = prefs[Keys.JOIN_LINES] ?: defaults.joinLines,
            namePattern = prefs[Keys.NAME_PATTERN] ?: defaults.namePattern,
            mirrorPdf = prefs[Keys.MIRROR_PDF] ?: defaults.mirrorPdf,
            pageSize = enumOrDefault(prefs[Keys.PAGE_SIZE], defaults.pageSize),
            fileSize = enumOrDefault(prefs[Keys.FILE_SIZE], defaults.fileSize),
            searchablePdf = prefs[Keys.SEARCHABLE_PDF] ?: defaults.searchablePdf,
            shareAs = enumOrDefault(prefs[Keys.SHARE_AS], defaults.shareAs),
            autoBackup = prefs[Keys.AUTO_BACKUP] ?: defaults.autoBackup,
            autoBackupDay = prefs[Keys.AUTO_BACKUP_DAY] ?: defaults.autoBackupDay,
            autoBackupHour = prefs[Keys.AUTO_BACKUP_HOUR] ?: defaults.autoBackupHour,
            autoBackupMinute = prefs[Keys.AUTO_BACKUP_MINUTE] ?: defaults.autoBackupMinute,
            autoBackupKeep = prefs[Keys.AUTO_BACKUP_KEEP] ?: defaults.autoBackupKeep,
            autoBackupFolderUri = prefs[Keys.AUTO_BACKUP_FOLDER_URI],
            autoBackupFolderLabel = prefs[Keys.AUTO_BACKUP_FOLDER_LABEL],
            protectBackups = prefs[Keys.PROTECT_BACKUPS] ?: defaults.protectBackups,
            lastBackupAt = prefs[Keys.LAST_BACKUP_AT] ?: 0L,
            lastBackupSizeBytes = prefs[Keys.LAST_BACKUP_SIZE] ?: 0L,
            autoBackupFailed = prefs[Keys.AUTO_BACKUP_FAILED] ?: false,
            driveCopy = prefs[Keys.DRIVE_COPY] ?: defaults.driveCopy,
            driveAccountEmail = prefs[Keys.DRIVE_ACCOUNT_EMAIL],
            driveWifiOnly = prefs[Keys.DRIVE_WIFI_ONLY] ?: defaults.driveWifiOnly,
            driveKeepLast = prefs[Keys.DRIVE_KEEP_LAST] ?: defaults.driveKeepLast,
            driveFailedCount = prefs[Keys.DRIVE_FAILED_COUNT] ?: 0,
            driveCopyFailed = prefs[Keys.DRIVE_COPY_FAILED] ?: false,
            driveLastUploadedAt = prefs[Keys.DRIVE_LAST_UPLOADED_AT] ?: 0L,
            driveLastAttemptAt = prefs[Keys.DRIVE_LAST_ATTEMPT_AT] ?: (prefs[Keys.DRIVE_LAST_UPLOADED_AT] ?: 0L),
            driveLastSuccess = prefs[Keys.DRIVE_LAST_SUCCESS] ?: ((prefs[Keys.DRIVE_LAST_UPLOADED_AT] ?: 0L) > 0L),
            driveLastSizeBytes = prefs[Keys.DRIVE_LAST_SIZE] ?: 0L,
            driveLastError = prefs[Keys.DRIVE_LAST_ERROR],
            lockOn = prefs[Keys.LOCK_ON] ?: defaults.lockOn,
            fingerprint = prefs[Keys.FINGERPRINT] ?: defaults.fingerprint,
            relockAfter = enumOrDefault(prefs[Keys.RELOCK_AFTER], defaults.relockAfter),
            hideInRecents = prefs[Keys.HIDE_IN_RECENTS] ?: defaults.hideInRecents,
            updateCheck = prefs[Keys.UPDATE_CHECK] ?: defaults.updateCheck,
            testVersions = prefs[Keys.TEST_VERSIONS] ?: defaults.testVersions,
            lastUpdateCheckAt = prefs[Keys.LAST_UPDATE_CHECK_AT] ?: 0L,
            translateWifiOnly = prefs[Keys.TRANSLATE_WIFI_ONLY] ?: defaults.translateWifiOnly,
            theme = enumOrDefault(prefs[Keys.THEME], defaults.theme),
            firstRunDone = prefs[Keys.FIRST_RUN_DONE] ?: defaults.firstRunDone,
            sortOrder = enumOrDefault(prefs[Keys.SORT_ORDER], defaults.sortOrder),
            homeView = enumOrDefault(prefs[Keys.HOME_VIEW], defaults.homeView),
            cameraGridOn = prefs[Keys.CAMERA_GRID_ON] ?: defaults.cameraGridOn,
        )
    }

    suspend fun completeFirstRun(updateCheck: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.FIRST_RUN_DONE] = true
            prefs[Keys.UPDATE_CHECK] = updateCheck
        }
    }

    suspend fun setAutoShutter(enabled: Boolean) {
        dataStore.edit { it[Keys.AUTO_SHUTTER] = enabled }
    }

    suspend fun setAutoCrop(enabled: Boolean) {
        dataStore.edit { it[Keys.AUTO_CROP] = enabled }
    }

    suspend fun setCropScreen(mode: CropScreenMode) {
        dataStore.edit { it[Keys.CROP_SCREEN] = mode.name }
    }

    suspend fun setShutterSound(enabled: Boolean) {
        dataStore.edit { it[Keys.SHUTTER_SOUND] = enabled }
    }

    suspend fun setStartFilter(filter: PageFilter) {
        dataStore.edit { it[Keys.START_FILTER] = filter.name }
    }

    suspend fun setCameraGridOn(enabled: Boolean) {
        dataStore.edit { it[Keys.CAMERA_GRID_ON] = enabled }
    }

    suspend fun setScanner(choice: ScannerChoice) {
        dataStore.edit { it[Keys.SCANNER] = choice.name }
    }

    suspend fun setSortOrder(order: SortOrder) {
        dataStore.edit { it[Keys.SORT_ORDER] = order.name }
    }

    suspend fun setHomeView(mode: HomeViewMode) {
        dataStore.edit { it[Keys.HOME_VIEW] = mode.name }
    }

    suspend fun setVolumeKeysShoot(enabled: Boolean) {
        dataStore.edit { it[Keys.VOLUME_KEYS_SHOOT] = enabled }
    }

    suspend fun setReadText(enabled: Boolean) {
        dataStore.edit { it[Keys.READ_TEXT] = enabled }
    }

    suspend fun setOcrLanguages(languages: Set<OcrLanguage>) {
        if (languages.isEmpty()) return
        dataStore.edit { it[Keys.OCR_LANGUAGES] = languages.map { lang -> lang.code }.toSet() }
    }

    suspend fun setMarkUnsure(enabled: Boolean) {
        dataStore.edit { it[Keys.MARK_UNSURE] = enabled }
    }

    suspend fun setJoinLines(enabled: Boolean) {
        dataStore.edit { it[Keys.JOIN_LINES] = enabled }
    }

    suspend fun setNamePattern(pattern: String) {
        dataStore.edit { it[Keys.NAME_PATTERN] = pattern.trim().ifBlank { "New Doc dd-MM-yyyy HH.mm" } }
    }

    suspend fun setMirrorPdf(enabled: Boolean) {
        dataStore.edit { it[Keys.MIRROR_PDF] = enabled }
    }

    suspend fun setPageSize(size: PageSize) {
        dataStore.edit { it[Keys.PAGE_SIZE] = size.name }
    }

    suspend fun setFileSize(preset: FileSizePreset) {
        dataStore.edit { it[Keys.FILE_SIZE] = preset.name }
    }

    suspend fun setSearchablePdf(enabled: Boolean) {
        dataStore.edit { it[Keys.SEARCHABLE_PDF] = enabled }
    }

    suspend fun setShareAs(shareAs: ShareAs) {
        dataStore.edit { it[Keys.SHARE_AS] = shareAs.name }
    }

    suspend fun setTheme(theme: AppTheme) {
        dataStore.edit { it[Keys.THEME] = theme.name }
    }

    suspend fun setProtectBackups(enabled: Boolean) {
        dataStore.edit { it[Keys.PROTECT_BACKUPS] = enabled }
    }

    suspend fun setAutoBackup(enabled: Boolean) {
        dataStore.edit { it[Keys.AUTO_BACKUP] = enabled }
    }

    suspend fun setAutoBackupDay(dayOfWeek: Int) {
        dataStore.edit { it[Keys.AUTO_BACKUP_DAY] = dayOfWeek.coerceIn(1, 7) }
    }

    suspend fun setAutoBackupTime(hour: Int, minute: Int) {
        dataStore.edit {
            it[Keys.AUTO_BACKUP_HOUR] = hour.coerceIn(0, 23)
            it[Keys.AUTO_BACKUP_MINUTE] = minute.coerceIn(0, 59)
        }
    }

    suspend fun setAutoBackupKeep(keepCount: Int) {
        dataStore.edit { it[Keys.AUTO_BACKUP_KEEP] = keepCount.coerceAtLeast(0) }
    }

    suspend fun setAutoBackupFolder(uri: String?, label: String?) {
        dataStore.edit { prefs ->
            if (uri == null) prefs.remove(Keys.AUTO_BACKUP_FOLDER_URI) else prefs[Keys.AUTO_BACKUP_FOLDER_URI] = uri
            if (label == null) prefs.remove(Keys.AUTO_BACKUP_FOLDER_LABEL) else prefs[Keys.AUTO_BACKUP_FOLDER_LABEL] = label
            prefs[Keys.AUTO_BACKUP_FAILED] = false
        }
    }

    suspend fun recordBackupSuccess(atMs: Long, sizeBytes: Long) {
        dataStore.edit { prefs ->
            prefs[Keys.LAST_BACKUP_AT] = atMs
            prefs[Keys.LAST_BACKUP_SIZE] = sizeBytes
            prefs[Keys.AUTO_BACKUP_FAILED] = false
        }
    }

    suspend fun setAutoBackupFailed(failed: Boolean) {
        dataStore.edit { it[Keys.AUTO_BACKUP_FAILED] = failed }
    }

    suspend fun enableDriveCopy(accountEmail: String?) {
        dataStore.edit { prefs ->
            prefs[Keys.DRIVE_COPY] = true
            if (accountEmail.isNullOrBlank()) {
                prefs.remove(Keys.DRIVE_ACCOUNT_EMAIL)
            } else {
                prefs[Keys.DRIVE_ACCOUNT_EMAIL] = accountEmail.trim()
            }
            prefs[Keys.DRIVE_FAILED_COUNT] = 0
            prefs[Keys.DRIVE_COPY_FAILED] = false
        }
    }

    suspend fun disableDriveCopy() {
        dataStore.edit { prefs ->
            prefs[Keys.DRIVE_COPY] = false
            prefs.remove(Keys.DRIVE_ACCOUNT_EMAIL)
            prefs[Keys.DRIVE_FAILED_COUNT] = 0
            prefs[Keys.DRIVE_COPY_FAILED] = false
            prefs.remove(Keys.DRIVE_LAST_ATTEMPT_AT)
            prefs.remove(Keys.DRIVE_LAST_SUCCESS)
            prefs.remove(Keys.DRIVE_LAST_SIZE)
            prefs.remove(Keys.DRIVE_LAST_ERROR)
        }
    }

    suspend fun setDriveUploadOptions(wifiOnly: Boolean, keepLast: Int) {
        dataStore.edit { prefs ->
            prefs[Keys.DRIVE_WIFI_ONLY] = wifiOnly
            prefs[Keys.DRIVE_KEEP_LAST] = keepLast.coerceAtLeast(0)
        }
    }

    suspend fun recordDriveUploadSuccess(atMs: Long, sizeBytes: Long = 0L) {
        dataStore.edit { prefs ->
            prefs[Keys.DRIVE_LAST_UPLOADED_AT] = atMs
            prefs[Keys.DRIVE_LAST_ATTEMPT_AT] = atMs
            prefs[Keys.DRIVE_LAST_SUCCESS] = true
            prefs[Keys.DRIVE_LAST_SIZE] = sizeBytes.coerceAtLeast(0L)
            prefs.remove(Keys.DRIVE_LAST_ERROR)
            prefs[Keys.DRIVE_FAILED_COUNT] = 0
            prefs[Keys.DRIVE_COPY_FAILED] = false
        }
    }

    suspend fun recordDriveUploadFailure(
        atMs: Long = System.currentTimeMillis(),
        reason: String? = null,
        forceShowBanner: Boolean = false,
    ): Int {
        var nextCount = 0
        dataStore.edit { prefs ->
            nextCount = (prefs[Keys.DRIVE_FAILED_COUNT] ?: 0) + 1
            prefs[Keys.DRIVE_FAILED_COUNT] = nextCount
            prefs[Keys.DRIVE_LAST_ATTEMPT_AT] = atMs
            prefs[Keys.DRIVE_LAST_SUCCESS] = false
            val cleanReason = reason?.trim()?.take(80)
            if (cleanReason.isNullOrBlank()) {
                prefs.remove(Keys.DRIVE_LAST_ERROR)
            } else {
                prefs[Keys.DRIVE_LAST_ERROR] = cleanReason
            }
            if (forceShowBanner || nextCount >= 3) {
                prefs[Keys.DRIVE_COPY_FAILED] = true
            }
        }
        return nextCount
    }

    suspend fun clearDriveCopyFailure() {
        dataStore.edit { prefs ->
            prefs[Keys.DRIVE_FAILED_COUNT] = 0
            prefs[Keys.DRIVE_COPY_FAILED] = false
        }
    }

    suspend fun setLockOn(enabled: Boolean) {
        dataStore.edit { it[Keys.LOCK_ON] = enabled }
    }

    suspend fun setFingerprint(enabled: Boolean) {
        dataStore.edit { it[Keys.FINGERPRINT] = enabled }
    }

    suspend fun setRelockAfter(after: RelockAfter) {
        dataStore.edit { it[Keys.RELOCK_AFTER] = after.name }
    }

    suspend fun setHideInRecents(enabled: Boolean) {
        dataStore.edit { it[Keys.HIDE_IN_RECENTS] = enabled }
    }

    suspend fun setUpdateCheck(enabled: Boolean) {
        dataStore.edit { it[Keys.UPDATE_CHECK] = enabled }
    }

    suspend fun setTestVersions(enabled: Boolean) {
        dataStore.edit { it[Keys.TEST_VERSIONS] = enabled }
    }

    suspend fun recordUpdateCheck(atMs: Long) {
        dataStore.edit { it[Keys.LAST_UPDATE_CHECK_AT] = atMs }
    }

    suspend fun setTranslateWifiOnly(wifiOnly: Boolean) {
        dataStore.edit { it[Keys.TRANSLATE_WIFI_ONLY] = wifiOnly }
    }

    suspend fun setOfferScreenshots(enabled: Boolean) {
        dataStore.edit { it[Keys.OFFER_SCREENSHOTS] = enabled }
    }

    suspend fun markScreenshotAskShown() {
        dataStore.edit { it[Keys.SCREENSHOT_ASK_SHOWN] = true }
    }

    suspend fun dismissScreenshotId(mediaId: Long) {
        dataStore.edit { prefs ->
            val current = prefs[Keys.DISMISSED_SCREENSHOT_IDS]
                ?.split(',')
                ?.mapNotNull { it.trim().toLongOrNull() }
                ?: emptyList()
            val updated = io.github.syedmsidsm.smscanner.domain.screenshot.ScreenshotFinder
                .appendDismissedId(current, mediaId)
            prefs[Keys.DISMISSED_SCREENSHOT_IDS] = updated.joinToString(",")
        }
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(raw: String?, default: T): T =
        raw?.let { runCatching { enumValueOf<T>(it) }.getOrNull() } ?: default

    private object Keys {
        val AUTO_SHUTTER = booleanPreferencesKey("autoShutter")
        val SHUTTER_SOUND = booleanPreferencesKey("shutterSound")
        val AUTO_CROP = booleanPreferencesKey("autoCrop")
        val VOLUME_KEYS_SHOOT = booleanPreferencesKey("volumeKeysShoot")
        val SCANNER = stringPreferencesKey("scanner")
        val CROP_SCREEN = stringPreferencesKey("cropScreen")
        val START_FILTER = stringPreferencesKey("startFilter")
        val OFFER_SCREENSHOTS = booleanPreferencesKey("offerScreenshots")
        val SCREENSHOT_ASK_SHOWN = booleanPreferencesKey("screenshotAskShown")
        val DISMISSED_SCREENSHOT_IDS = stringPreferencesKey("dismissedScreenshotIds")
        val READ_TEXT = booleanPreferencesKey("readText")
        val OCR_LANGUAGES = stringSetPreferencesKey("ocrLanguages")
        val MARK_UNSURE = booleanPreferencesKey("markUnsure")
        val JOIN_LINES = booleanPreferencesKey("joinLines")
        val NAME_PATTERN = stringPreferencesKey("namePattern")
        val MIRROR_PDF = booleanPreferencesKey("mirrorPdf")
        val PAGE_SIZE = stringPreferencesKey("pageSize")
        val FILE_SIZE = stringPreferencesKey("fileSize")
        val SEARCHABLE_PDF = booleanPreferencesKey("searchablePdf")
        val SHARE_AS = stringPreferencesKey("shareAs")
        val AUTO_BACKUP = booleanPreferencesKey("autoBackup")
        val AUTO_BACKUP_DAY = intPreferencesKey("autoBackupDay")
        val AUTO_BACKUP_HOUR = intPreferencesKey("autoBackupHour")
        val AUTO_BACKUP_MINUTE = intPreferencesKey("autoBackupMinute")
        val AUTO_BACKUP_KEEP = intPreferencesKey("autoBackupKeep")
        val AUTO_BACKUP_FOLDER_URI = stringPreferencesKey("autoBackupFolderUri")
        val AUTO_BACKUP_FOLDER_LABEL = stringPreferencesKey("autoBackupFolderLabel")
        val PROTECT_BACKUPS = booleanPreferencesKey("protectBackups")
        val LAST_BACKUP_AT = longPreferencesKey("lastBackupAt")
        val LAST_BACKUP_SIZE = longPreferencesKey("lastBackupSize")
        val AUTO_BACKUP_FAILED = booleanPreferencesKey("autoBackupFailed")
        val DRIVE_COPY = booleanPreferencesKey("driveCopy")
        val DRIVE_ACCOUNT_EMAIL = stringPreferencesKey("driveAccountEmail")
        val DRIVE_WIFI_ONLY = booleanPreferencesKey("driveWifiOnly")
        val DRIVE_KEEP_LAST = intPreferencesKey("driveKeepLast")
        val DRIVE_FAILED_COUNT = intPreferencesKey("driveFailedCount")
        val DRIVE_COPY_FAILED = booleanPreferencesKey("driveCopyFailed")
        val DRIVE_LAST_UPLOADED_AT = longPreferencesKey("driveLastUploadedAt")
        val DRIVE_LAST_ATTEMPT_AT = longPreferencesKey("driveLastAttemptAt")
        val DRIVE_LAST_SUCCESS = booleanPreferencesKey("driveLastSuccess")
        val DRIVE_LAST_SIZE = longPreferencesKey("driveLastSize")
        val DRIVE_LAST_ERROR = stringPreferencesKey("driveLastError")
        val LOCK_ON = booleanPreferencesKey("lockOn")
        val FINGERPRINT = booleanPreferencesKey("fingerprint")
        val RELOCK_AFTER = stringPreferencesKey("relockAfter")
        val HIDE_IN_RECENTS = booleanPreferencesKey("hideInRecents")
        val UPDATE_CHECK = booleanPreferencesKey("updateCheck")
        val TEST_VERSIONS = booleanPreferencesKey("testVersions")
        val LAST_UPDATE_CHECK_AT = longPreferencesKey("lastUpdateCheckAt")
        val TRANSLATE_WIFI_ONLY = booleanPreferencesKey("translateWifiOnly")
        val THEME = stringPreferencesKey("theme")
        val FIRST_RUN_DONE = booleanPreferencesKey("firstRunDone")
        val SORT_ORDER = stringPreferencesKey("sortOrder")
        val HOME_VIEW = stringPreferencesKey("homeView")
        val CAMERA_GRID_ON = booleanPreferencesKey("cameraGridOn")
    }
}
