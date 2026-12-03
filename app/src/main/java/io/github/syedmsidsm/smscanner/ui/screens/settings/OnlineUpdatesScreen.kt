package io.github.syedmsidsm.smscanner.ui.screens.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import io.github.syedmsidsm.smscanner.BuildConfig
import io.github.syedmsidsm.smscanner.R
import io.github.syedmsidsm.smscanner.data.settings.AppSettings
import io.github.syedmsidsm.smscanner.data.settings.SettingsRepository
import io.github.syedmsidsm.smscanner.domain.translate.DocumentTranslator
import io.github.syedmsidsm.smscanner.domain.translate.TranslateLang
import io.github.syedmsidsm.smscanner.domain.update.ReleaseCandidate
import io.github.syedmsidsm.smscanner.domain.update.UpdateChecker
import io.github.syedmsidsm.smscanner.domain.update.UpdateVerifyResult
import io.github.syedmsidsm.smscanner.ui.screens.translate.ManageTranslateLanguagesDialog
import io.github.syedmsidsm.smscanner.ui.holo.HoloCheckbox
import io.github.syedmsidsm.smscanner.ui.holo.HoloDialog
import io.github.syedmsidsm.smscanner.ui.holo.HoloFonts
import io.github.syedmsidsm.smscanner.ui.holo.HoloSectionHeader
import io.github.syedmsidsm.smscanner.ui.holo.HoloTheme
import io.github.syedmsidsm.smscanner.ui.holo.SMscannerLogo
import io.github.syedmsidsm.smscanner.work.UpdateCheckWorker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Settings › Online & updates screen (GitHub version only; Settings Boards 8–9 & 07 Boards 31–33).
 */
@Composable
fun OnlineUpdatesScreen(
    settings: AppSettings,
    settingsRepository: SettingsRepository,
    updateChecker: UpdateChecker,
    translator: DocumentTranslator? = null,
    autoCheckOnOpen: Boolean = false,
    onOpenBackupSettings: () -> Unit = {},
    onBack: () -> Unit,
) {
    val c = HoloTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var checking by remember { mutableStateOf(false) }
    var availableRelease by remember { mutableStateOf<ReleaseCandidate?>(null) }
    var downloadJob by remember { mutableStateOf<Job?>(null) }
    var downloadingRelease by remember { mutableStateOf<ReleaseCandidate?>(null) }
    var downloadedBytes by remember { mutableLongStateOf(0L) }
    var totalBytes by remember { mutableLongStateOf(0L) }
    var failedCandidate by remember { mutableStateOf<ReleaseCandidate?>(null) }
    var pendingInstallApk by remember { mutableStateOf<File?>(null) }
    var downloadedLangs by remember { mutableStateOf<Set<TranslateLang>>(emptySet()) }
    var showManageLangsDialog by remember { mutableStateOf(false) }
    var busyLang by remember { mutableStateOf<TranslateLang?>(null) }

    LaunchedEffect(translator) {
        if (translator?.isAvailable == true) {
            downloadedLangs = translator.downloadedLanguages()
        }
    }

    val upToDateMsg = stringResource(R.string.update_up_to_date)

    fun launchInstaller(apkFile: File) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            pendingInstallApk = apkFile
            return
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun startDownload(candidate: ReleaseCandidate) {
        availableRelease = null
        failedCandidate = null
        downloadingRelease = candidate
        downloadedBytes = 0L
        totalBytes = candidate.apkSizeBytes
        downloadJob = scope.launch {
            try {
                when (
                    val res = updateChecker.downloadAndVerify(candidate) { done, total ->
                        downloadedBytes = done
                        if (total > 0L) totalBytes = total
                    }
                ) {
                    is UpdateVerifyResult.Verified -> {
                        downloadingRelease = null
                        launchInstaller(res.apkFile)
                    }
                    is UpdateVerifyResult.Rejected -> {
                        downloadingRelease = null
                        failedCandidate = candidate
                    }
                }
            } catch (_: CancellationException) {
                downloadingRelease = null
            } finally {
                downloadJob = null
            }
        }
    }

    fun runCheck(showUpToDateToast: Boolean) {
        if (checking) return
        checking = true
        scope.launch {
            try {
                val found = updateChecker.checkForUpdate(
                    installedVersionCode = BuildConfig.VERSION_CODE.toLong(),
                    includePrereleases = settings.testVersions,
                )
                settingsRepository.recordUpdateCheck(System.currentTimeMillis())
                if (found != null) {
                    availableRelease = found
                } else if (showUpToDateToast) {
                    Toast.makeText(context, upToDateMsg, Toast.LENGTH_SHORT).show()
                }
            } finally {
                checking = false
            }
        }
    }

    LaunchedEffect(autoCheckOnOpen) {
        if (autoCheckOnOpen) runCheck(showUpToDateToast = false)
    }

    val checkSummary = when {
        checking -> stringResource(R.string.update_checking)
        settings.lastUpdateCheckAt > 0L -> {
            val fmt = SimpleDateFormat("dd MMM, HH:mm", Locale.US).format(Date(settings.lastUpdateCheckAt))
            stringResource(R.string.update_checked_at, BuildConfig.VERSION_NAME, fmt)
        }
        else -> stringResource(R.string.update_never_checked, BuildConfig.VERSION_NAME)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.page)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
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
                BasicText("‹", style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 26.sp, color = c.textStrong))
                Spacer(modifier = Modifier.width(6.dp))
                SMscannerLogo(modifier = Modifier.size(30.dp).clip(RoundedCornerShape(6.dp)))
            }
            Spacer(modifier = Modifier.width(10.dp))
            BasicText(
                text = stringResource(R.string.settings_online_title),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Light, fontSize = 21.sp, color = c.textStrong),
            )
        }
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.actionBarEdge))

        Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            HoloSectionHeader(title = stringResource(R.string.update_sec_updates))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Checkbox) {
                        val next = !settings.updateCheck
                        scope.launch {
                            settingsRepository.setUpdateCheck(next)
                            UpdateCheckWorker.schedule(context, next)
                        }
                    }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 14.dp)) {
                    BasicText(
                        text = stringResource(R.string.update_tell_me),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 17.sp, color = c.textStrong),
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    BasicText(
                        text = stringResource(R.string.update_tell_me_sub),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.5.sp, lineHeight = 18.sp, color = c.secondaryText),
                    )
                }
                HoloCheckbox(
                    checked = settings.updateCheck,
                    onCheckedChange = { next ->
                        scope.launch {
                            settingsRepository.setUpdateCheck(next)
                            UpdateCheckWorker.schedule(context, next)
                        }
                    },
                )
            }
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Checkbox) {
                        scope.launch { settingsRepository.setTestVersions(!settings.testVersions) }
                    }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 14.dp)) {
                    BasicText(
                        text = stringResource(R.string.update_include_beta),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 17.sp, color = c.textStrong),
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    BasicText(
                        text = stringResource(R.string.update_include_beta_sub),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.5.sp, lineHeight = 18.sp, color = c.secondaryText),
                    )
                }
                HoloCheckbox(
                    checked = settings.testVersions,
                    onCheckedChange = { scope.launch { settingsRepository.setTestVersions(it) } },
                )
            }
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !checking, role = Role.Button) { runCheck(showUpToDateToast = true) }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                BasicText(
                    text = stringResource(R.string.update_check_now),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 17.sp, color = c.textStrong),
                )
                Spacer(modifier = Modifier.height(3.dp))
                BasicText(
                    text = checkSummary,
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.5.sp, color = c.secondaryText),
                )
            }
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))

            // BACKUP section (Settings Board 8 — GitHub flavor only)
            HoloSectionHeader(title = stringResource(R.string.online_sec_backup))
            val driveLastLabel = if (settings.driveLastAttemptAt > 0L) {
                val dt = SimpleDateFormat("dd MMM, hh:mm a", Locale.US).format(Date(settings.driveLastAttemptAt))
                if (settings.driveLastSuccess) "$dt (Success)" else "$dt (Failed)"
            } else {
                null
            }
            val driveSummary = when {
                settings.driveCopy && !settings.driveAccountEmail.isNullOrBlank() && driveLastLabel != null ->
                    stringResource(R.string.online_drive_on_email_status, settings.driveAccountEmail, driveLastLabel)
                settings.driveCopy && !settings.driveAccountEmail.isNullOrBlank() ->
                    stringResource(R.string.online_drive_on_email, settings.driveAccountEmail)
                settings.driveCopy && driveLastLabel != null ->
                    stringResource(R.string.online_drive_on_no_email_status, driveLastLabel)
                settings.driveCopy ->
                    stringResource(R.string.online_drive_on_no_email)
                else ->
                    stringResource(R.string.online_drive_off)
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button, onClick = onOpenBackupSettings)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                BasicText(
                    text = stringResource(R.string.drive_copy_title),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 17.sp, color = c.textStrong),
                )
                Spacer(modifier = Modifier.height(3.dp))
                BasicText(
                    text = driveSummary,
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.5.sp, color = c.secondaryText),
                )
            }
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))

            // TRANSLATE section (Settings Board 8 — GitHub flavor only)
            if (translator?.isAvailable == true) {
                HoloSectionHeader(title = stringResource(R.string.settings_translate_sec))
                val langsSummary = if (downloadedLangs.isEmpty()) {
                    stringResource(R.string.settings_translate_langs_none)
                } else {
                    val names = TranslateLang.entries.filter { it in downloadedLangs }.joinToString(", ") { it.displayName }
                    val mb = downloadedLangs.sumOf { it.approxMb }
                    stringResource(R.string.settings_translate_langs_some, names, mb)
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Button) { showManageLangsDialog = true }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    BasicText(
                        text = stringResource(R.string.settings_translate_langs_title),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 17.sp, color = c.textStrong),
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    BasicText(
                        text = langsSummary,
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.5.sp, color = c.secondaryText),
                    )
                }
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Checkbox) {
                            scope.launch { settingsRepository.setTranslateWifiOnly(!settings.translateWifiOnly) }
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 14.dp)) {
                        BasicText(
                            text = stringResource(R.string.settings_translate_wifi_only),
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 17.sp, color = c.textStrong),
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        BasicText(
                            text = stringResource(R.string.settings_translate_wifi_only_sub),
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.5.sp, lineHeight = 18.sp, color = c.secondaryText),
                        )
                    }
                    HoloCheckbox(
                        checked = settings.translateWifiOnly,
                        onCheckedChange = { scope.launch { settingsRepository.setTranslateWifiOnly(it) } },
                    )
                }
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))
            }
        }
    }

    if (showManageLangsDialog && translator?.isAvailable == true) {
        ManageTranslateLanguagesDialog(
            downloaded = downloadedLangs,
            busyLang = busyLang,
            onDownload = { lang ->
                busyLang = lang
                scope.launch {
                    val res = translator.downloadLanguage(lang, wifiOnly = settings.translateWifiOnly)
                    downloadedLangs = translator.downloadedLanguages()
                    busyLang = null
                    if (res.isFailure) {
                        Toast.makeText(context, R.string.translate_dl_failed, Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onRemove = { lang ->
                busyLang = lang
                scope.launch {
                    translator.removeLanguage(lang)
                    downloadedLangs = translator.downloadedLanguages()
                    busyLang = null
                }
            },
            onDismiss = { showManageLangsDialog = false },
        )
    }

    // 1. New version dialog (Settings Board 9)
    val rel = availableRelease
    if (rel != null) {
        val sizeStr = formatMb(rel.apkSizeBytes)
        HoloDialog(
            title = stringResource(R.string.update_notif_title, rel.versionName),
            onDismissRequest = { availableRelease = null },
            negativeText = stringResource(R.string.update_later),
            onNegative = { availableRelease = null },
            positiveText = stringResource(R.string.update_download),
            onPositive = { startDownload(rel) },
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp)) {
                BasicText(
                    text = stringResource(R.string.update_dialog_whats_new),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, letterSpacing = 0.8.sp, color = c.secondaryText),
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (rel.notesPlainText.isNotBlank()) {
                    BasicText(
                        text = rel.notesPlainText,
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.5.sp, lineHeight = 20.sp, color = c.textStrong),
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                }
                BasicText(
                    text = stringResource(R.string.update_dialog_footer, sizeStr),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, lineHeight = 18.sp, color = c.secondaryText),
                )
            }
        }
    }

    // 2. Downloading progress dialog (07 Board 31)
    val dl = downloadingRelease
    if (dl != null) {
        val frac = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0.1f
        val pct = (frac * 100f).toInt()
        HoloDialog(
            title = stringResource(R.string.update_downloading_title, dl.versionName),
            onDismissRequest = {},
            negativeText = stringResource(R.string.dialog_cancel),
            onNegative = {
                downloadJob?.cancel()
                downloadingRelease = null
            },
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp)) {
                BasicText(
                    text = stringResource(R.string.update_downloading_from),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.5.sp, color = c.textStrong),
                )
                Spacer(modifier = Modifier.height(10.dp))
                Box(modifier = Modifier.fillMaxWidth().height(4.dp).background(c.dividerStrong)) {
                    Box(modifier = Modifier.fillMaxWidth(frac).fillMaxHeight().background(c.accent))
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    BasicText(
                        text = "${formatMb(downloadedBytes)} of ${formatMb(totalBytes)}",
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, color = c.secondaryText),
                    )
                    BasicText(
                        text = "$pct%",
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, color = c.secondaryText),
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                BasicText(
                    text = stringResource(R.string.update_downloading_note),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, lineHeight = 18.sp, color = c.secondaryText),
                )
            }
        }
    }

    // 3. Failed check dialog (07 Board 32)
    val failed = failedCandidate
    if (failed != null) {
        HoloDialog(
            title = stringResource(R.string.update_failed_title),
            onDismissRequest = { failedCandidate = null },
            negativeText = stringResource(R.string.about_close),
            onNegative = { failedCandidate = null },
            positiveText = stringResource(R.string.update_try_again),
            onPositive = { startDownload(failed) },
        ) {
            BasicText(
                text = stringResource(R.string.update_failed_body),
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.5.sp, lineHeight = 20.sp, color = c.text),
            )
        }
    }

    // 4. Allow installs once dialog (07 Board 33)
    val pendingApk = pendingInstallApk
    if (pendingApk != null) {
        HoloDialog(
            title = stringResource(R.string.update_allow_title),
            onDismissRequest = { pendingInstallApk = null },
            negativeText = stringResource(R.string.dialog_cancel),
            onNegative = { pendingInstallApk = null },
            positiveText = stringResource(R.string.update_continue),
            onPositive = {
                pendingInstallApk = null
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    val intent = Intent(
                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${context.packageName}"),
                    )
                    runCatching { context.startActivity(intent) }
                }
            },
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp)) {
                BasicText(
                    text = stringResource(R.string.update_allow_body),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.5.sp, lineHeight = 20.sp, color = c.textStrong),
                )
                Spacer(modifier = Modifier.height(10.dp))
                BasicText(
                    text = stringResource(R.string.update_allow_sub),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, lineHeight = 18.sp, color = c.secondaryText),
                )
            }
        }
    }
}

private fun formatMb(bytes: Long): String {
    val mb = bytes / (1024.0 * 1024.0)
    return String.format(Locale.US, "%.1f MB", mb)
}
