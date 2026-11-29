package io.github.syedmsidsm.smscanner.ui.screens.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.syedmsidsm.smscanner.BuildConfig
import io.github.syedmsidsm.smscanner.R
import io.github.syedmsidsm.smscanner.data.settings.AppSettings
import io.github.syedmsidsm.smscanner.data.settings.AppTheme
import io.github.syedmsidsm.smscanner.data.settings.CropScreenMode
import io.github.syedmsidsm.smscanner.data.settings.FileSizePreset
import io.github.syedmsidsm.smscanner.data.settings.OcrLanguage
import io.github.syedmsidsm.smscanner.data.settings.PageFilter
import io.github.syedmsidsm.smscanner.domain.screenshot.PhotoAccessLevel
import io.github.syedmsidsm.smscanner.domain.screenshot.ScreenshotFinder
import io.github.syedmsidsm.smscanner.data.settings.PageSize
import io.github.syedmsidsm.smscanner.data.settings.ScannerChoice
import io.github.syedmsidsm.smscanner.data.settings.SettingsRepository
import io.github.syedmsidsm.smscanner.data.settings.ShareAs
import io.github.syedmsidsm.smscanner.domain.imaging.RenderPipeline
import io.github.syedmsidsm.smscanner.ui.holo.HoloCheckbox
import io.github.syedmsidsm.smscanner.ui.holo.HoloDialog
import io.github.syedmsidsm.smscanner.ui.holo.HoloFonts
import io.github.syedmsidsm.smscanner.ui.holo.HoloRadio
import io.github.syedmsidsm.smscanner.ui.holo.HoloSectionHeader
import io.github.syedmsidsm.smscanner.ui.holo.HoloSwitch
import io.github.syedmsidsm.smscanner.ui.holo.HoloTheme
import io.github.syedmsidsm.smscanner.ui.holo.SMscannerLogo
import kotlinx.coroutines.launch
import java.util.Locale

private const val REPO_URL = "https://github.com/SyedMsidsm/SMscanner"
private const val PRIVACY_URL = "https://github.com/SyedMsidsm/SMscanner/blob/main/PRIVACY.md"
private const val ISSUES_URL = "https://github.com/SyedMsidsm/SMscanner/issues"

private val OSS_NOTICE_TEXT = """
SMscanner — Third-Party Software & Font Notices
Licensed under GNU AGPL-3.0.

Bundled Fonts
• Roboto (Google Fonts) — Apache License 2.0
• Noto Naskh Arabic (Google Fonts) — SIL OFL 1.1
• Noto Nastaliq Urdu (Google Fonts) — SIL OFL 1.1
• Noto Sans Kannada (Google Fonts) — SIL OFL 1.1
• Montserrat ExtraBold (static vector logo paths) — SIL OFL 1.1

Libraries
• Kotlin Standard Library & Coroutines — Apache License 2.0
• AndroidX Core, Activity, Fragment, Lifecycle, SplashScreen, Compose, Navigation, Room, DataStore, WorkManager, CameraX, ExifInterface — Apache License 2.0
• kotlinx.serialization — Apache License 2.0
• Tesseract4Android & tessdata_fast (eng, ara, urd, kan) — Apache License 2.0
• OpenCV for Android — Apache License 2.0
• DocAligner LCNet100 — Apache License 2.0
• PdfBox-Android — Apache License 2.0
• Google ML Kit Text Recognition & Document Scanner (GitHub version only) — Google APIs Terms of Service
""".trimIndent()

// ── 1. Settings Home (Board 1 + Theme Board 10) ─────────────────────────────

@Composable
fun SettingsHomeScreen(
    settings: AppSettings,
    settingsRepository: SettingsRepository,
    onBack: () -> Unit,
    onOpenCamera: () -> Unit,
    onOpenReading: () -> Unit,
    onOpenDocuments: () -> Unit,
    onOpenBackup: () -> Unit = {},
    onOpenAppLock: () -> Unit = {},
    updateSupported: Boolean = false,
    onOpenOnlineUpdates: () -> Unit = {},
    onOpenAbout: () -> Unit,
) {
    val c = HoloTheme.colors
    val scope = rememberCoroutineScope()
    var showThemeDialog by remember { mutableStateOf(false) }

    val autoWord = stringResource(if (settings.autoShutter) R.string.settings_on_word else R.string.settings_off_word)
    val cropWord = cropModeLabel(settings.cropScreen).lowercase(Locale.ROOT)
    val cameraSummary = stringResource(R.string.settings_camera_summary, autoWord, cropWord)

    val langNames = settings.ocrLanguages.map { languageEnglishName(it) }.joinToString(", ")
    val readingSummary = if (settings.readText) {
        stringResource(R.string.settings_reading_summary_on, langNames)
    } else {
        stringResource(R.string.settings_reading_summary_off)
    }

    val nameExample = remember(settings.namePattern) { RenderPipeline.formatDefaultDocName(settings.namePattern) }
    val docsSummary = stringResource(R.string.settings_documents_summary, nameExample, pageSizeLabel(settings.pageSize))

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.page)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        SettingsTopBar(title = stringResource(R.string.settings_title), onBack = onBack)
        Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            HoloSectionHeader(title = stringResource(R.string.settings_sec_scanning))
            PrefNavRow(
                title = stringResource(R.string.settings_camera_title),
                summary = cameraSummary,
                icon = { CameraRowIcon(c.textStrong) },
                onClick = onOpenCamera,
            )
            PrefDivider()
            PrefNavRow(
                title = stringResource(R.string.settings_reading_title),
                summary = readingSummary,
                icon = { TextDocRowIcon(c.textStrong) },
                onClick = onOpenReading,
            )
            PrefDivider()

            HoloSectionHeader(title = stringResource(R.string.settings_sec_documents))
            PrefNavRow(
                title = stringResource(R.string.settings_documents_title),
                summary = docsSummary,
                icon = { PageRowIcon(c.textStrong) },
                onClick = onOpenDocuments,
            )
            PrefDivider()
            val backupSummary = if (settings.lastBackupAt > 0L) {
                val dateFmt = remember { java.text.SimpleDateFormat("dd MMM yyyy", Locale.US) }
                stringResource(R.string.settings_backup_summary_last, dateFmt.format(java.util.Date(settings.lastBackupAt)))
            } else {
                stringResource(R.string.settings_backup_summary_never)
            }
            PrefNavRow(
                title = stringResource(R.string.settings_backup_title),
                summary = backupSummary,
                icon = { BackupBoxRowIcon(c.textStrong) },
                onClick = onOpenBackup,
            )
            PrefDivider()

            HoloSectionHeader(title = stringResource(R.string.settings_sec_privacy))
            val lockSummary = when {
                !settings.lockOn -> stringResource(R.string.settings_applock_summary_off)
                settings.fingerprint -> stringResource(R.string.settings_applock_summary_both)
                else -> stringResource(R.string.settings_applock_summary_pin)
            }
            PrefNavRow(
                title = stringResource(R.string.settings_applock_title),
                summary = lockSummary,
                icon = { PadlockRowIcon(c.textStrong) },
                onClick = onOpenAppLock,
            )
            PrefDivider()
            if (updateSupported) {
                PrefNavRow(
                    title = stringResource(R.string.settings_online_title),
                    summary = stringResource(
                        if (settings.updateCheck) R.string.settings_online_summary_on else R.string.settings_online_summary_off,
                    ),
                    icon = { GlobeRowIcon(c.textStrong) },
                    onClick = onOpenOnlineUpdates,
                )
                PrefDivider()
            }

            HoloSectionHeader(title = stringResource(R.string.settings_sec_app))
            PrefNavRow(
                title = stringResource(R.string.settings_theme_title),
                summary = themeLabel(settings.theme),
                icon = { ThemeRowIcon(c.textStrong) },
                onClick = { showThemeDialog = true },
            )
            PrefDivider()
            PrefNavRow(
                title = stringResource(R.string.settings_about_title),
                summary = stringResource(R.string.settings_about_summary, BuildConfig.VERSION_NAME),
                icon = { InfoRowIcon(c.textStrong) },
                onClick = onOpenAbout,
            )
            PrefDivider()
        }
    }

    if (showThemeDialog) {
        HoloDialog(
            title = stringResource(R.string.settings_theme_title),
            onDismissRequest = { showThemeDialog = false },
            negativeText = stringResource(R.string.dialog_cancel),
            onNegative = { showThemeDialog = false },
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                PrefRadioRow(
                    title = stringResource(R.string.settings_theme_dark),
                    subtitle = stringResource(R.string.settings_theme_dark_sub),
                    selected = settings.theme == AppTheme.DARK,
                    onClick = {
                        showThemeDialog = false
                        scope.launch { settingsRepository.setTheme(AppTheme.DARK) }
                    },
                )
                PrefDivider()
                PrefRadioRow(
                    title = stringResource(R.string.settings_theme_light),
                    subtitle = stringResource(R.string.settings_theme_light_sub),
                    selected = settings.theme == AppTheme.LIGHT,
                    onClick = {
                        showThemeDialog = false
                        scope.launch { settingsRepository.setTheme(AppTheme.LIGHT) }
                    },
                )
                PrefDivider()
                PrefRadioRow(
                    title = stringResource(R.string.settings_theme_system),
                    subtitle = stringResource(R.string.settings_theme_system_sub),
                    selected = settings.theme == AppTheme.SYSTEM,
                    onClick = {
                        showThemeDialog = false
                        scope.launch { settingsRepository.setTheme(AppTheme.SYSTEM) }
                    },
                )
                PrefDivider()
                BasicText(
                    text = stringResource(R.string.settings_theme_note),
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.5.sp, lineHeight = 19.sp, color = c.secondaryText),
                )
            }
        }
    }
}

// ── 2. Camera & scanning (Board 2 + Board 3) ────────────────────────────────

@Composable
fun CameraSettingsScreen(
    settings: AppSettings,
    settingsRepository: SettingsRepository,
    googleScannerAvailable: Boolean,
    onBack: () -> Unit,
) {
    val c = HoloTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showCropDialog by remember { mutableStateOf(false) }
    var showScannerDialog by remember { mutableStateOf(false) }
    var showFilterDialog by remember { mutableStateOf(false) }
    var accessLevel by remember { mutableStateOf(ScreenshotFinder.photoAccessLevel(context)) }
    val photoPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        val level = ScreenshotFinder.photoAccessLevel(context)
        accessLevel = level
        scope.launch {
            settingsRepository.markScreenshotAskShown()
            settingsRepository.setOfferScreenshots(level != PhotoAccessLevel.NONE)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.page)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        SettingsTopBar(title = stringResource(R.string.settings_camera_title), onBack = onBack)
        Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            HoloSectionHeader(title = stringResource(R.string.settings_sec_taking_photos))
            PrefCheckboxRow(
                title = stringResource(R.string.settings_auto_shutter),
                summary = stringResource(R.string.settings_auto_shutter_sub),
                checked = settings.autoShutter,
                onCheckedChange = { scope.launch { settingsRepository.setAutoShutter(it) } },
            )
            PrefDivider()
            PrefCheckboxRow(
                title = stringResource(R.string.settings_shutter_sound),
                summary = stringResource(R.string.settings_shutter_sound_sub),
                checked = settings.shutterSound,
                onCheckedChange = { scope.launch { settingsRepository.setShutterSound(it) } },
            )
            PrefDivider()
            PrefCheckboxRow(
                title = stringResource(R.string.settings_volume_keys),
                summary = stringResource(R.string.settings_volume_keys_sub),
                checked = settings.volumeKeysShoot,
                onCheckedChange = { scope.launch { settingsRepository.setVolumeKeysShoot(it) } },
            )
            PrefDivider()
            if (googleScannerAvailable) {
                PrefValueRow(
                    title = stringResource(R.string.settings_scanner),
                    value = stringResource(
                        if (settings.scanner == ScannerChoice.GOOGLE) R.string.settings_scanner_google else R.string.settings_scanner_sm,
                    ),
                    onClick = { showScannerDialog = true },
                )
                PrefDivider()
            }

            HoloSectionHeader(title = stringResource(R.string.settings_sec_after_photo))
            PrefValueRow(
                title = stringResource(R.string.settings_crop_screen),
                value = cropModeLabel(settings.cropScreen),
                onClick = { showCropDialog = true },
            )
            PrefDivider()
            PrefCheckboxRow(
                title = stringResource(R.string.settings_auto_crop),
                summary = stringResource(R.string.settings_auto_crop_sub),
                checked = settings.autoCrop,
                onCheckedChange = { scope.launch { settingsRepository.setAutoCrop(it) } },
            )
            PrefDivider()
            PrefValueRow(
                title = stringResource(R.string.settings_start_filter),
                value = filterLabel(settings.startFilter),
                onClick = { showFilterDialog = true },
            )
            PrefDivider()

            HoloSectionHeader(title = stringResource(R.string.settings_sec_screenshots))
            val screenshotSummary = if (settings.offerScreenshots && accessLevel == PhotoAccessLevel.SELECTED_ONLY) {
                stringResource(R.string.settings_offer_screenshots_partial)
            } else {
                stringResource(R.string.settings_offer_screenshots_sub)
            }
            PrefCheckboxRow(
                title = stringResource(R.string.settings_offer_screenshots),
                summary = screenshotSummary,
                checked = settings.offerScreenshots && accessLevel != PhotoAccessLevel.NONE,
                onCheckedChange = { wantOn ->
                    if (!wantOn) {
                        scope.launch { settingsRepository.setOfferScreenshots(false) }
                    } else {
                        val current = ScreenshotFinder.photoAccessLevel(context)
                        accessLevel = current
                        if (current != PhotoAccessLevel.NONE) {
                            scope.launch {
                                settingsRepository.markScreenshotAskShown()
                                settingsRepository.setOfferScreenshots(true)
                            }
                        } else {
                            photoPermLauncher.launch(ScreenshotFinder.requiredPhotoPermissions())
                        }
                    }
                },
            )
            PrefDivider()
        }
    }

    if (showCropDialog) {
        HoloDialog(
            title = stringResource(R.string.settings_crop_screen),
            onDismissRequest = { showCropDialog = false },
            negativeText = stringResource(R.string.dialog_cancel),
            onNegative = { showCropDialog = false },
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                PrefRadioRow(
                    title = stringResource(R.string.settings_crop_unsure),
                    subtitle = stringResource(R.string.settings_crop_unsure_sub),
                    selected = settings.cropScreen == CropScreenMode.ONLY_WHEN_UNSURE,
                    onClick = {
                        showCropDialog = false
                        scope.launch { settingsRepository.setCropScreen(CropScreenMode.ONLY_WHEN_UNSURE) }
                    },
                )
                PrefDivider()
                PrefRadioRow(
                    title = stringResource(R.string.settings_crop_every),
                    subtitle = stringResource(R.string.settings_crop_every_sub),
                    selected = settings.cropScreen == CropScreenMode.AFTER_EVERY_PHOTO,
                    onClick = {
                        showCropDialog = false
                        scope.launch { settingsRepository.setCropScreen(CropScreenMode.AFTER_EVERY_PHOTO) }
                    },
                )
                PrefDivider()
                PrefRadioRow(
                    title = stringResource(R.string.settings_crop_never),
                    subtitle = stringResource(R.string.settings_crop_never_sub),
                    selected = settings.cropScreen == CropScreenMode.NEVER,
                    onClick = {
                        showCropDialog = false
                        scope.launch { settingsRepository.setCropScreen(CropScreenMode.NEVER) }
                    },
                )
            }
        }
    }

    if (showScannerDialog) {
        HoloDialog(
            title = stringResource(R.string.settings_scanner),
            onDismissRequest = { showScannerDialog = false },
            negativeText = stringResource(R.string.dialog_cancel),
            onNegative = { showScannerDialog = false },
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                PrefRadioRow(
                    title = stringResource(R.string.settings_scanner_sm),
                    subtitle = null,
                    selected = settings.scanner == ScannerChoice.SMSCANNER,
                    onClick = {
                        showScannerDialog = false
                        scope.launch { settingsRepository.setScanner(ScannerChoice.SMSCANNER) }
                    },
                )
                PrefDivider()
                PrefRadioRow(
                    title = stringResource(R.string.settings_scanner_google),
                    subtitle = null,
                    selected = settings.scanner == ScannerChoice.GOOGLE,
                    onClick = {
                        showScannerDialog = false
                        scope.launch { settingsRepository.setScanner(ScannerChoice.GOOGLE) }
                    },
                )
            }
        }
    }

    if (showFilterDialog) {
        HoloDialog(
            title = stringResource(R.string.settings_start_filter),
            onDismissRequest = { showFilterDialog = false },
            negativeText = stringResource(R.string.dialog_cancel),
            onNegative = { showFilterDialog = false },
        ) {
            Column(modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                PageFilter.entries.forEachIndexed { idx, filter ->
                    PrefRadioRow(
                        title = filterLabel(filter),
                        subtitle = null,
                        selected = settings.startFilter == filter,
                        onClick = {
                            showFilterDialog = false
                            scope.launch { settingsRepository.setStartFilter(filter) }
                        },
                    )
                    if (idx < PageFilter.entries.lastIndex) PrefDivider()
                }
            }
        }
    }
}

// ── 3. Text recognition (Board 4) ───────────────────────────────────────────

@Composable
fun ReadingSettingsScreen(
    settings: AppSettings,
    settingsRepository: SettingsRepository,
    onBack: () -> Unit,
) {
    val c = HoloTheme.colors
    val scope = rememberCoroutineScope()

    fun toggleLanguage(lang: OcrLanguage, checked: Boolean) {
        val next = settings.ocrLanguages.toMutableSet()
        if (checked) {
            next += lang
        } else if (next.size > 1) {
            next -= lang
        } else {
            return
        }
        scope.launch { settingsRepository.setOcrLanguages(next) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.page)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        SettingsTopBar(title = stringResource(R.string.settings_reading_title), onBack = onBack)
        Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            // Whole-feature ON/OFF switch
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Switch) {
                        scope.launch { settingsRepository.setReadText(!settings.readText) }
                    }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    BasicText(
                        text = stringResource(R.string.settings_read_text),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 17.sp, color = c.textStrong),
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    BasicText(
                        text = stringResource(R.string.settings_read_text_sub),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.5.sp, lineHeight = 18.sp, color = c.secondaryText),
                    )
                }
                HoloSwitch(
                    checked = settings.readText,
                    onCheckedChange = { scope.launch { settingsRepository.setReadText(it) } },
                )
            }
            PrefDivider()

            HoloSectionHeader(title = stringResource(R.string.settings_sec_languages))
            BasicText(
                text = stringResource(R.string.settings_languages_note),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.5.sp, lineHeight = 19.sp, color = c.secondaryText),
            )
            PrefDivider()

            LanguageCheckboxRow(
                englishName = "English",
                nativeSample = null,
                nativeFont = HoloFonts.Roboto,
                checked = OcrLanguage.ENGLISH in settings.ocrLanguages,
                onCheckedChange = { toggleLanguage(OcrLanguage.ENGLISH, it) },
            )
            PrefDivider()
            LanguageCheckboxRow(
                englishName = "Arabic",
                nativeSample = "العربية",
                nativeFont = HoloFonts.NotoArabic,
                checked = OcrLanguage.ARABIC in settings.ocrLanguages,
                onCheckedChange = { toggleLanguage(OcrLanguage.ARABIC, it) },
            )
            PrefDivider()
            LanguageCheckboxRow(
                englishName = "Urdu",
                nativeSample = "اردو",
                nativeFont = HoloFonts.NotoUrdu,
                checked = OcrLanguage.URDU in settings.ocrLanguages,
                onCheckedChange = { toggleLanguage(OcrLanguage.URDU, it) },
            )
            PrefDivider()
            LanguageCheckboxRow(
                englishName = "Kannada",
                nativeSample = "ಕನ್ನಡ",
                nativeFont = HoloFonts.NotoKannada,
                checked = OcrLanguage.KANNADA in settings.ocrLanguages,
                onCheckedChange = { toggleLanguage(OcrLanguage.KANNADA, it) },
            )
            PrefDivider()

            HoloSectionHeader(title = stringResource(R.string.settings_sec_text))
            PrefCheckboxRow(
                title = stringResource(R.string.settings_mark_unsure),
                summary = stringResource(R.string.settings_mark_unsure_sub),
                checked = settings.markUnsure,
                onCheckedChange = { scope.launch { settingsRepository.setMarkUnsure(it) } },
            )
            PrefDivider()
            PrefCheckboxRow(
                title = stringResource(R.string.settings_join_lines),
                summary = stringResource(R.string.settings_join_lines_sub),
                checked = settings.joinLines,
                onCheckedChange = { scope.launch { settingsRepository.setJoinLines(it) } },
            )
            PrefDivider()
        }
    }
}

// ── 4. Names & PDF (Board 5) ────────────────────────────────────────────────

@Composable
fun DocumentsSettingsScreen(
    settings: AppSettings,
    settingsRepository: SettingsRepository,
    onBack: () -> Unit,
) {
    val c = HoloTheme.colors
    val scope = rememberCoroutineScope()
    var showNameDialog by remember { mutableStateOf(false) }
    var showPageSizeDialog by remember { mutableStateOf(false) }
    var showFileSizeDialog by remember { mutableStateOf(false) }
    var showShareAsDialog by remember { mutableStateOf(false) }

    val nameExample = remember(settings.namePattern) { RenderPipeline.formatDefaultDocName(settings.namePattern) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.page)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        SettingsTopBar(title = stringResource(R.string.settings_documents_title), onBack = onBack)
        Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            HoloSectionHeader(title = stringResource(R.string.settings_sec_new_docs))
            PrefValueRow(
                title = stringResource(R.string.settings_doc_name),
                value = nameExample,
                onClick = { showNameDialog = true },
            )
            PrefDivider()
            PrefCheckboxRow(
                title = stringResource(R.string.settings_mirror_pdf),
                summary = stringResource(R.string.settings_mirror_pdf_sub),
                checked = settings.mirrorPdf,
                onCheckedChange = { scope.launch { settingsRepository.setMirrorPdf(it) } },
            )
            PrefDivider()

            HoloSectionHeader(title = stringResource(R.string.settings_sec_pdf))
            PrefValueRow(
                title = stringResource(R.string.settings_page_size),
                value = pageSizeLabel(settings.pageSize),
                onClick = { showPageSizeDialog = true },
            )
            PrefDivider()
            PrefValueRow(
                title = stringResource(R.string.settings_file_size),
                value = fileSizeLabel(settings.fileSize),
                onClick = { showFileSizeDialog = true },
            )
            PrefDivider()
            PrefCheckboxRow(
                title = stringResource(R.string.settings_searchable_pdf),
                summary = stringResource(R.string.settings_searchable_pdf_sub),
                checked = settings.searchablePdf,
                onCheckedChange = { scope.launch { settingsRepository.setSearchablePdf(it) } },
            )
            PrefDivider()

            HoloSectionHeader(title = stringResource(R.string.settings_sec_sharing))
            PrefValueRow(
                title = stringResource(R.string.settings_share_as),
                value = shareAsLabel(settings.shareAs),
                onClick = { showShareAsDialog = true },
            )
            PrefDivider()
        }
    }

    if (showNameDialog) {
        var draft by remember(settings.namePattern) { mutableStateOf(settings.namePattern) }
        val preview = remember(draft) { RenderPipeline.formatDefaultDocName(draft) }
        HoloDialog(
            title = stringResource(R.string.settings_doc_name),
            onDismissRequest = { showNameDialog = false },
            negativeText = stringResource(R.string.dialog_cancel),
            onNegative = { showNameDialog = false },
            positiveText = stringResource(R.string.review_save_btn),
            onPositive = {
                showNameDialog = false
                scope.launch { settingsRepository.setNamePattern(draft) }
            },
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp)) {
                BasicTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    singleLine = true,
                    cursorBrush = SolidColor(c.accent),
                    textStyle = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, color = c.textStrong),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(6.dp))
                Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(c.accent))
                Spacer(modifier = Modifier.height(10.dp))
                BasicText(
                    text = stringResource(R.string.settings_doc_name_preview, preview),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.5.sp, color = c.accent),
                )
                Spacer(modifier = Modifier.height(4.dp))
                BasicText(
                    text = stringResource(R.string.settings_doc_name_hint),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.5.sp, color = c.secondaryText),
                )
            }
        }
    }

    if (showPageSizeDialog) {
        HoloDialog(
            title = stringResource(R.string.settings_page_size),
            onDismissRequest = { showPageSizeDialog = false },
            negativeText = stringResource(R.string.dialog_cancel),
            onNegative = { showPageSizeDialog = false },
        ) {
            Column(modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                PageSize.entries.forEachIndexed { idx, sz ->
                    PrefRadioRow(
                        title = pageSizeLabel(sz),
                        subtitle = null,
                        selected = settings.pageSize == sz,
                        onClick = {
                            showPageSizeDialog = false
                            scope.launch { settingsRepository.setPageSize(sz) }
                        },
                    )
                    if (idx < PageSize.entries.lastIndex) PrefDivider()
                }
            }
        }
    }

    if (showFileSizeDialog) {
        HoloDialog(
            title = stringResource(R.string.settings_file_size),
            onDismissRequest = { showFileSizeDialog = false },
            negativeText = stringResource(R.string.dialog_cancel),
            onNegative = { showFileSizeDialog = false },
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                FileSizePreset.entries.forEachIndexed { idx, preset ->
                    PrefRadioRow(
                        title = fileSizeLabel(preset),
                        subtitle = null,
                        selected = settings.fileSize == preset,
                        onClick = {
                            showFileSizeDialog = false
                            scope.launch { settingsRepository.setFileSize(preset) }
                        },
                    )
                    if (idx < FileSizePreset.entries.lastIndex) PrefDivider()
                }
            }
        }
    }

    if (showShareAsDialog) {
        HoloDialog(
            title = stringResource(R.string.settings_share_as),
            onDismissRequest = { showShareAsDialog = false },
            negativeText = stringResource(R.string.dialog_cancel),
            onNegative = { showShareAsDialog = false },
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                ShareAs.entries.forEachIndexed { idx, opt ->
                    PrefRadioRow(
                        title = shareAsLabel(opt),
                        subtitle = null,
                        selected = settings.shareAs == opt,
                        onClick = {
                            showShareAsDialog = false
                            scope.launch { settingsRepository.setShareAs(opt) }
                        },
                    )
                    if (idx < ShareAs.entries.lastIndex) PrefDivider()
                }
            }
        }
    }
}

// ── 5. About SMscanner (SPEC Block 9 step 5) ────────────────────────────────

@Composable
fun AboutScreen(
    onBack: () -> Unit,
) {
    val c = HoloTheme.colors
    val context = LocalContext.current
    var showLicencesDialog by remember { mutableStateOf(false) }
    val linkFailMsg = stringResource(R.string.about_open_link_failed)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.page)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        SettingsTopBar(title = stringResource(R.string.settings_about_title), onBack = onBack)
        Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp, horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                SMscannerLogo(modifier = Modifier.size(64.dp).clip(RoundedCornerShape(14.dp)))
                Spacer(modifier = Modifier.height(12.dp))
                BasicText(
                    text = stringResource(R.string.app_name),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Medium, fontSize = 22.sp, color = c.textStrong),
                )
                Spacer(modifier = Modifier.height(4.dp))
                BasicText(
                    text = "Version ${BuildConfig.VERSION_NAME}",
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.sp, color = c.secondaryText),
                )
            }
            PrefDivider()
            PrefValueRow(
                title = stringResource(R.string.about_licence_title),
                value = stringResource(R.string.about_licence_sub),
                onClick = { openExternalUrl(context, "$REPO_URL/blob/main/LICENSE", linkFailMsg) },
            )
            PrefDivider()
            PrefValueRow(
                title = stringResource(R.string.about_source_title),
                value = stringResource(R.string.about_source_sub),
                onClick = { openExternalUrl(context, REPO_URL, linkFailMsg) },
            )
            PrefDivider()
            PrefValueRow(
                title = stringResource(R.string.about_privacy_title),
                value = stringResource(R.string.about_privacy_sub),
                onClick = { openExternalUrl(context, PRIVACY_URL, linkFailMsg) },
            )
            PrefDivider()
            PrefValueRow(
                title = stringResource(R.string.about_oss_title),
                value = stringResource(R.string.about_oss_sub),
                onClick = { showLicencesDialog = true },
            )
            PrefDivider()
            PrefValueRow(
                title = stringResource(R.string.about_feedback_title),
                value = stringResource(R.string.about_feedback_sub),
                onClick = { openExternalUrl(context, ISSUES_URL, linkFailMsg) },
            )
            PrefDivider()
            BasicText(
                text = stringResource(R.string.about_lock_note),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, lineHeight = 18.sp, color = c.secondaryText),
            )
        }
    }

    if (showLicencesDialog) {
        HoloDialog(
            title = stringResource(R.string.about_oss_title),
            onDismissRequest = { showLicencesDialog = false },
            negativeText = stringResource(R.string.about_close),
            onNegative = { showLicencesDialog = false },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                BasicText(
                    text = OSS_NOTICE_TEXT,
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.5.sp, lineHeight = 20.sp, color = c.text),
                )
            }
        }
    }
}

private fun openExternalUrl(context: Context, url: String, failMsg: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }.onFailure {
        Toast.makeText(context, failMsg, Toast.LENGTH_SHORT).show()
    }
}

// ── Shared Holo Preference Components ───────────────────────────────────────

@Composable
private fun SettingsTopBar(
    title: String,
    onBack: () -> Unit,
) {
    val c = HoloTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .background(c.actionBar)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .clickable(role = Role.Button, onClick = onBack)
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText(
                text = "‹",
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 26.sp, color = c.textStrong),
            )
            Spacer(modifier = Modifier.width(6.dp))
            SMscannerLogo(modifier = Modifier.size(30.dp).clip(RoundedCornerShape(6.dp)))
        }
        Spacer(modifier = Modifier.width(10.dp))
        BasicText(
            text = title,
            style = TextStyle(
                fontFamily = HoloFonts.Roboto,
                fontWeight = FontWeight.Light,
                fontSize = 21.sp,
                color = c.textStrong,
            ),
        )
    }
    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.actionBarEdge))
}

@Composable
private fun PrefNavRow(
    title: String,
    summary: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
) {
    val c = HoloTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(32.dp), contentAlignment = Alignment.Center) { icon() }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            BasicText(
                text = title,
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 17.sp, color = c.textStrong),
            )
            Spacer(modifier = Modifier.height(3.dp))
            BasicText(
                text = summary,
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.5.sp, color = c.secondaryText),
            )
        }
    }
}

@Composable
private fun PrefValueRow(
    title: String,
    value: String,
    onClick: () -> Unit,
) {
    val c = HoloTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        BasicText(
            text = title,
            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 17.sp, color = c.textStrong),
        )
        Spacer(modifier = Modifier.height(3.dp))
        BasicText(
            text = value,
            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.5.sp, color = c.secondaryText),
        )
    }
}

@Composable
private fun PrefCheckboxRow(
    title: String,
    summary: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val c = HoloTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Checkbox) { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 14.dp)) {
            BasicText(
                text = title,
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 17.sp, color = c.textStrong),
            )
            Spacer(modifier = Modifier.height(3.dp))
            BasicText(
                text = summary,
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.5.sp, lineHeight = 18.sp, color = c.secondaryText),
            )
        }
        HoloCheckbox(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun LanguageCheckboxRow(
    englishName: String,
    nativeSample: String?,
    nativeFont: androidx.compose.ui.text.font.FontFamily,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val c = HoloTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Checkbox) { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BasicText(
                text = englishName,
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 17.sp, color = c.textStrong),
            )
            if (nativeSample != null) {
                BasicText(
                    text = nativeSample,
                    style = TextStyle(fontFamily = nativeFont, fontSize = 17.sp, color = c.secondaryText),
                )
            }
        }
        HoloCheckbox(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun PrefRadioRow(
    title: String,
    subtitle: String?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val c = HoloTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            BasicText(
                text = title,
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, color = c.textStrong),
            )
            if (subtitle != null) {
                Spacer(modifier = Modifier.height(2.dp))
                BasicText(
                    text = subtitle,
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, color = c.secondaryText),
                )
            }
        }
        HoloRadio(selected = selected, onClick = onClick)
    }
}

@Composable
private fun PrefDivider() {
    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(HoloTheme.colors.divider))
}

// ── Labels & Crisp Vector Icons ─────────────────────────────────────────────

@Composable
private fun themeLabel(theme: AppTheme): String = when (theme) {
    AppTheme.DARK -> stringResource(R.string.settings_theme_dark)
    AppTheme.LIGHT -> stringResource(R.string.settings_theme_light)
    AppTheme.SYSTEM -> stringResource(R.string.settings_theme_system)
}

@Composable
private fun cropModeLabel(mode: CropScreenMode): String = when (mode) {
    CropScreenMode.ONLY_WHEN_UNSURE -> stringResource(R.string.settings_crop_unsure)
    CropScreenMode.AFTER_EVERY_PHOTO -> stringResource(R.string.settings_crop_every)
    CropScreenMode.NEVER -> stringResource(R.string.settings_crop_never)
}

@Composable
private fun filterLabel(filter: PageFilter): String = when (filter) {
    PageFilter.NO_SHADOW -> stringResource(R.string.camera_filter_no_shadow)
    PageFilter.ORIGINAL -> stringResource(R.string.camera_filter_original)
    PageFilter.LIGHTEN -> stringResource(R.string.camera_filter_lighten)
    PageFilter.MAGIC_COLOR -> stringResource(R.string.camera_filter_magic_color)
    PageFilter.GRAYSCALE -> stringResource(R.string.camera_filter_grayscale)
    PageFilter.BW -> stringResource(R.string.camera_filter_bw)
    PageFilter.ECO -> stringResource(R.string.camera_filter_eco)
}

@Composable
private fun pageSizeLabel(size: PageSize): String = when (size) {
    PageSize.AUTO -> stringResource(R.string.doc_page_size_auto)
    PageSize.A4 -> stringResource(R.string.doc_page_size_a4)
    PageSize.A3 -> stringResource(R.string.doc_page_size_a3)
    PageSize.A5 -> stringResource(R.string.doc_page_size_a5)
    PageSize.B5 -> stringResource(R.string.doc_page_size_b5)
    PageSize.LETTER -> stringResource(R.string.doc_page_size_letter)
    PageSize.LEGAL -> stringResource(R.string.doc_page_size_legal)
    PageSize.BUSINESS_CARD -> stringResource(R.string.doc_page_size_business_card)
}

@Composable
private fun fileSizeLabel(preset: FileSizePreset): String = when (preset) {
    FileSizePreset.SMALL -> stringResource(R.string.settings_file_small)
    FileSizePreset.BALANCED -> stringResource(R.string.settings_file_balanced)
    FileSizePreset.BEST -> stringResource(R.string.settings_file_best)
}

@Composable
private fun shareAsLabel(shareAs: ShareAs): String = when (shareAs) {
    ShareAs.ASK -> stringResource(R.string.settings_share_ask)
    ShareAs.PDF -> stringResource(R.string.settings_share_pdf)
    ShareAs.PICTURES -> stringResource(R.string.settings_share_pictures)
}

private fun languageEnglishName(lang: OcrLanguage): String = when (lang) {
    OcrLanguage.ENGLISH -> "English"
    OcrLanguage.ARABIC -> "Arabic"
    OcrLanguage.URDU -> "Urdu"
    OcrLanguage.KANNADA -> "Kannada"
}

@Composable
private fun CameraRowIcon(tint: Color) {
    Canvas(modifier = Modifier.size(22.dp)) {
        val w = size.width; val h = size.height; val sw = 1.9.dp.toPx()
        drawRoundRect(tint, Offset(w * 0.08f, h * 0.26f), Size(w * 0.84f, h * 0.58f), CornerRadius(3.dp.toPx()), style = Stroke(sw))
        drawRoundRect(tint, Offset(w * 0.34f, h * 0.14f), Size(w * 0.32f, h * 0.14f), CornerRadius(2.dp.toPx()), style = Stroke(sw))
        drawCircle(tint, w * 0.16f, Offset(w * 0.50f, h * 0.55f), style = Stroke(sw))
    }
}

@Composable
private fun TextDocRowIcon(tint: Color) {
    Canvas(modifier = Modifier.size(22.dp)) {
        val w = size.width; val h = size.height; val sw = 1.9.dp.toPx()
        drawRoundRect(tint, Offset(w * 0.18f, h * 0.10f), Size(w * 0.64f, h * 0.80f), CornerRadius(2.dp.toPx()), style = Stroke(sw))
        drawLine(tint, Offset(w * 0.34f, h * 0.36f), Offset(w * 0.66f, h * 0.36f), sw, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.50f, h * 0.36f), Offset(w * 0.50f, h * 0.70f), sw, StrokeCap.Round)
    }
}

@Composable
private fun PageRowIcon(tint: Color) {
    Canvas(modifier = Modifier.size(22.dp)) {
        val w = size.width; val h = size.height; val sw = 1.9.dp.toPx()
        drawRoundRect(tint, Offset(w * 0.18f, h * 0.10f), Size(w * 0.64f, h * 0.80f), CornerRadius(2.dp.toPx()), style = Stroke(sw))
        drawLine(tint, Offset(w * 0.32f, h * 0.36f), Offset(w * 0.68f, h * 0.36f), sw, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.32f, h * 0.52f), Offset(w * 0.68f, h * 0.52f), sw, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.32f, h * 0.68f), Offset(w * 0.54f, h * 0.68f), sw, StrokeCap.Round)
    }
}

@Composable
private fun ThemeRowIcon(tint: Color) {
    Canvas(modifier = Modifier.size(22.dp)) {
        val r = size.minDimension * 0.42f
        val center = Offset(size.width / 2f, size.height / 2f)
        drawCircle(tint, r, center, style = Stroke(2.dp.toPx()))
        drawArc(tint, startAngle = -90f, sweepAngle = 180f, useCenter = true, topLeft = Offset(center.x - r, center.y - r), size = Size(r * 2, r * 2))
    }
}

@Composable
private fun InfoRowIcon(tint: Color) {
    Canvas(modifier = Modifier.size(22.dp)) {
        val w = size.width; val h = size.height; val sw = 1.9.dp.toPx()
        drawCircle(tint, w * 0.42f, Offset(w * 0.5f, h * 0.5f), style = Stroke(sw))
        drawCircle(tint, 1.4.dp.toPx(), Offset(w * 0.5f, h * 0.31f))
        drawLine(tint, Offset(w * 0.5f, h * 0.46f), Offset(w * 0.5f, h * 0.70f), sw, StrokeCap.Round)
    }
}

@Composable
private fun BackupBoxRowIcon(tint: Color) {
    Canvas(modifier = Modifier.size(22.dp)) {
        val w = size.width; val h = size.height; val sw = 1.9.dp.toPx()
        drawRoundRect(tint, Offset(w * 0.12f, h * 0.18f), Size(w * 0.76f, h * 0.20f), CornerRadius(2.dp.toPx()), style = Stroke(sw))
        drawRoundRect(tint, Offset(w * 0.18f, h * 0.38f), Size(w * 0.64f, h * 0.46f), CornerRadius(2.dp.toPx()), style = Stroke(sw))
        drawLine(tint, Offset(w * 0.38f, h * 0.56f), Offset(w * 0.62f, h * 0.56f), sw, StrokeCap.Round)
    }
}

@Composable
private fun PadlockRowIcon(tint: Color) {
    Canvas(modifier = Modifier.size(22.dp)) {
        val w = size.width; val h = size.height; val sw = 1.9.dp.toPx()
        drawArc(tint, 180f, 180f, false, Offset(w * 0.28f, h * 0.12f), Size(w * 0.44f, h * 0.42f), style = Stroke(sw, cap = StrokeCap.Round))
        drawRoundRect(tint, Offset(w * 0.18f, h * 0.40f), Size(w * 0.64f, h * 0.46f), CornerRadius(2.5.dp.toPx()), style = Stroke(sw))
    }
}

@Composable
private fun GlobeRowIcon(tint: Color) {
    Canvas(modifier = Modifier.size(22.dp)) {
        val w = size.width; val h = size.height; val sw = 1.8.dp.toPx()
        drawCircle(tint, w * 0.42f, Offset(w * 0.5f, h * 0.5f), style = Stroke(sw))
        drawOval(tint, Offset(w * 0.28f, h * 0.08f), Size(w * 0.44f, h * 0.84f), style = Stroke(sw * 0.85f))
        drawLine(tint, Offset(w * 0.10f, h * 0.50f), Offset(w * 0.90f, h * 0.50f), sw * 0.85f)
    }
}
