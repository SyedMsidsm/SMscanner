package io.github.syedmsidsm.smscanner.ui.screens.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import io.github.syedmsidsm.smscanner.R
import io.github.syedmsidsm.smscanner.data.settings.AppSettings
import io.github.syedmsidsm.smscanner.data.settings.SettingsRepository
import io.github.syedmsidsm.smscanner.domain.backup.BackupInspectResult
import io.github.syedmsidsm.smscanner.domain.backup.BackupManager
import io.github.syedmsidsm.smscanner.domain.backup.BackupWriteResult
import io.github.syedmsidsm.smscanner.domain.backup.RestoreResult
import io.github.syedmsidsm.smscanner.domain.backup.WrongBackupPasswordException
import io.github.syedmsidsm.smscanner.domain.drive.DriveAuthOutcome
import io.github.syedmsidsm.smscanner.domain.drive.DriveCopy
import io.github.syedmsidsm.smscanner.ui.holo.HoloCheckbox
import io.github.syedmsidsm.smscanner.ui.holo.HoloDialog
import io.github.syedmsidsm.smscanner.ui.holo.HoloFonts
import io.github.syedmsidsm.smscanner.ui.holo.HoloRadio
import io.github.syedmsidsm.smscanner.ui.holo.HoloSectionHeader
import io.github.syedmsidsm.smscanner.ui.holo.HoloSwitch
import io.github.syedmsidsm.smscanner.ui.holo.HoloTheme
import io.github.syedmsidsm.smscanner.ui.holo.SMscannerLogo
import io.github.syedmsidsm.smscanner.work.AutoBackupWorker
import io.github.syedmsidsm.smscanner.work.DriveCopyWorker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ── Backup & restore screen (Settings Board 7 + 07 Boards 17–22) ────────────

@Composable
fun BackupSettingsScreen(
    settings: AppSettings,
    settingsRepository: SettingsRepository,
    backupManager: BackupManager,
    driveCopy: DriveCopy? = null,
    onBack: () -> Unit,
    onOpenAutoBackup: () -> Unit,
) {
    val c = HoloTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showCreatePasswordDialog by remember { mutableStateOf(false) }
    var pendingBackupPassword by remember { mutableStateOf<CharArray?>(null) }
    var activeJob by remember { mutableStateOf<Job?>(null) }
    var progressMode by remember { mutableStateOf<String?>(null) } // "backup" | "restore"
    var progressDone by remember { mutableIntStateOf(0) }
    var progressTotal by remember { mutableIntStateOf(0) }
    var savedResult by remember { mutableStateOf<BackupWriteResult?>(null) }
    var restoreResult by remember { mutableStateOf<RestoreResult?>(null) }
    var errorDialog by remember { mutableStateOf<Pair<String, String>?>(null) }

    var pendingEncFile by remember { mutableStateOf<File?>(null) }
    var wrongPasswordError by remember { mutableStateOf(false) }
    var readyRestore by remember { mutableStateOf<BackupInspectResult.Ready?>(null) }

    // Block 26: Google Drive dialogs & auth launcher (GitHub flavor only)
    var showDriveExplainDialog by remember { mutableStateOf(false) }
    var showDriveStopDialog by remember { mutableStateOf(false) }
    var showDriveUploadOptionsDialog by remember { mutableStateOf(false) }
    var driveBusy by remember { mutableStateOf(false) }
    val driveConnectedToast = stringResource(R.string.drive_signed_in_toast)
    val driveStoppedToast = stringResource(R.string.drive_stopped_toast)
    val driveQueuedToast = stringResource(R.string.drive_upload_queued)
    val driveTitleForError = stringResource(R.string.drive_copy_title)
    val driveWorkInfos by remember(context) {
        WorkManager.getInstance(context).getWorkInfosForUniqueWorkFlow(DriveCopyWorker.UNIQUE_UPLOAD)
    }.collectAsState(initial = emptyList())
    val activeDriveWork = driveWorkInfos.firstOrNull { !it.state.isFinished }
    val driveIsRunning = activeDriveWork?.state == WorkInfo.State.RUNNING
    val driveIsWaiting = activeDriveWork?.state == WorkInfo.State.ENQUEUED || activeDriveWork?.state == WorkInfo.State.BLOCKED
    val driveWaitingForWifi = driveIsWaiting && (activeDriveWork?.tags?.contains(DriveCopyWorker.TAG_WIFI_ONLY) == true)

    fun triggerDriveBackupNow() {
        scope.launch {
            settingsRepository.clearDriveCopyFailure()
            DriveCopyWorker.enqueueUpload(
                context = context,
                backupUri = null,
                fileName = null,
                wifiOnly = false,
            )
            Toast.makeText(context, driveQueuedToast, Toast.LENGTH_SHORT).show()
        }
    }

    val driveConsentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { res ->
        val dc = driveCopy ?: return@rememberLauncherForActivityResult
        driveBusy = true
        scope.launch {
            try {
                when (val outcome = dc.parseConsentResult(res.resultCode, res.data)) {
                    is DriveAuthOutcome.Authorized -> {
                        settingsRepository.enableDriveCopy(outcome.accountEmail)
                        Toast.makeText(context, driveConnectedToast, Toast.LENGTH_SHORT).show()
                    }
                    DriveAuthOutcome.Cancelled -> Unit
                    is DriveAuthOutcome.Failed -> {
                        errorDialog = driveTitleForError to outcome.message
                    }
                    is DriveAuthOutcome.NeedsUserConsent -> Unit
                }
            } finally {
                driveBusy = false
            }
        }
    }

    fun startDriveSignIn() {
        val dc = driveCopy ?: return
        if (driveBusy) return
        driveBusy = true
        scope.launch {
            try {
                when (val outcome = dc.authorizeInteractive()) {
                    is DriveAuthOutcome.Authorized -> {
                        settingsRepository.enableDriveCopy(outcome.accountEmail)
                        Toast.makeText(context, driveConnectedToast, Toast.LENGTH_SHORT).show()
                    }
                    is DriveAuthOutcome.NeedsUserConsent -> {
                        driveConsentLauncher.launch(IntentSenderRequest.Builder(outcome.intentSender).build())
                    }
                    DriveAuthOutcome.Cancelled -> Unit
                    is DriveAuthOutcome.Failed -> {
                        errorDialog = driveTitleForError to outcome.message
                    }
                }
            } finally {
                driveBusy = false
            }
        }
    }

    val backupErrorTitle = stringResource(R.string.backup_error_title)
    val restoreErrorTitle = stringResource(R.string.restore_error_title)

    val createBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri: Uri? ->
        val pw = pendingBackupPassword
        pendingBackupPassword = null
        if (uri == null) {
            pw?.fill('\u0000')
            return@rememberLauncherForActivityResult
        }
        progressMode = "backup"
        progressDone = 0
        progressTotal = 0
        activeJob = scope.launch {
            try {
                val res = backupManager.writeBackupToUri(uri, pw) { done, total ->
                    progressDone = done
                    progressTotal = total
                }
                savedResult = res
            } catch (e: CancellationException) {
                // User cancelled; partial file already deleted
            } catch (e: Exception) {
                errorDialog = backupErrorTitle to (e.message ?: "Backup failed.")
            } finally {
                pw?.fill('\u0000')
                progressMode = null
                activeJob = null
            }
        }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        progressMode = "inspect"
        activeJob = scope.launch {
            try {
                when (val inspected = backupManager.inspectBackupUri(uri)) {
                    is BackupInspectResult.NeedsPassword -> {
                        wrongPasswordError = false
                        pendingEncFile = inspected.tempFile
                    }
                    is BackupInspectResult.Ready -> {
                        readyRestore = inspected
                    }
                }
            } catch (e: CancellationException) {
                // Cancelled
            } catch (e: Exception) {
                errorDialog = restoreErrorTitle to (e.message ?: "This file couldn't be opened.")
            } finally {
                progressMode = null
                activeJob = null
            }
        }
    }

    fun launchSaveFilePicker() {
        val stamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        createBackupLauncher.launch("SMscanner-backup-$stamp.smbackup")
    }

    val autoSub = when {
        !settings.autoBackup -> stringResource(R.string.backup_auto_sub_off)
        settings.autoBackupFolderLabel.isNullOrBlank() ->
            stringResource(R.string.backup_auto_sub_on_no_folder, dayOfWeekName(settings.autoBackupDay))
        else ->
            stringResource(R.string.backup_auto_sub_on, dayOfWeekName(settings.autoBackupDay), settings.autoBackupFolderLabel)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.page)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        BackupTopBar(title = stringResource(R.string.settings_backup_title), onBack = onBack)
        Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            HoloSectionHeader(title = stringResource(R.string.backup_sec_back_up))
            BackupPrefRow(
                title = stringResource(R.string.backup_now_title),
                summary = stringResource(R.string.backup_now_sub),
                onClick = {
                    if (settings.protectBackups) {
                        showCreatePasswordDialog = true
                    } else {
                        pendingBackupPassword = null
                        launchSaveFilePicker()
                    }
                },
            )
            BackupDivider()
            BackupPrefRow(
                title = stringResource(R.string.backup_auto_title),
                summary = autoSub,
                onClick = onOpenAutoBackup,
            )
            BackupDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Checkbox) {
                        scope.launch { settingsRepository.setProtectBackups(!settings.protectBackups) }
                    }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 14.dp)) {
                    BasicText(
                        text = stringResource(R.string.backup_protect_title),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 17.sp, color = c.textStrong),
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    BasicText(
                        text = stringResource(R.string.backup_protect_sub),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.5.sp, color = c.secondaryText),
                    )
                }
                HoloCheckbox(
                    checked = settings.protectBackups,
                    onCheckedChange = { scope.launch { settingsRepository.setProtectBackups(it) } },
                )
            }
            BackupDivider()

            // GOOGLE DRIVE section (Settings Board 7 — GitHub version only; hidden on F-Droid)
            if (driveCopy?.isSupported == true) {
                HoloSectionHeader(title = stringResource(R.string.drive_sec_header))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !driveBusy, role = Role.Switch) {
                            if (settings.driveCopy) {
                                showDriveStopDialog = true
                            } else {
                                showDriveExplainDialog = true
                            }
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 14.dp)) {
                        BasicText(
                            text = stringResource(R.string.drive_copy_title),
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 17.sp, color = c.textStrong),
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        BasicText(
                            text = stringResource(R.string.drive_copy_sub),
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.5.sp, lineHeight = 18.sp, color = c.secondaryText),
                        )
                    }
                    HoloSwitch(
                        checked = settings.driveCopy,
                        onCheckedChange = { checked ->
                            if (!driveBusy) {
                                if (checked) showDriveExplainDialog = true else showDriveStopDialog = true
                            }
                        },
                    )
                }
                BackupDivider()

                val accountSummary = when {
                    !settings.driveCopy -> stringResource(R.string.drive_account_none)
                    !settings.driveAccountEmail.isNullOrBlank() -> settings.driveAccountEmail
                    else -> stringResource(R.string.drive_account_signed_in)
                }
                BackupPrefRow(
                    title = stringResource(R.string.drive_account_title),
                    summary = accountSummary,
                    onClick = {
                        if (!driveBusy) {
                            if (settings.driveCopy) {
                                showDriveStopDialog = true
                            } else {
                                showDriveExplainDialog = true
                            }
                        }
                    },
                )
                BackupDivider()

                val uploadSummary = when {
                    settings.driveWifiOnly && settings.driveKeepLast > 0 ->
                        stringResource(R.string.drive_upload_sub_wifi_keep, settings.driveKeepLast)
                    settings.driveWifiOnly ->
                        stringResource(R.string.drive_upload_sub_wifi_all)
                    settings.driveKeepLast > 0 ->
                        stringResource(R.string.drive_upload_sub_any_keep, settings.driveKeepLast)
                    else ->
                        stringResource(R.string.drive_upload_sub_any_all)
                }
                BackupPrefRow(
                    title = stringResource(R.string.drive_upload_title),
                    summary = uploadSummary,
                    onClick = { showDriveUploadOptionsDialog = true },
                )
                BackupDivider()

                if (settings.driveCopy) {
                    val driveDateText = if (settings.driveLastAttemptAt > 0L) {
                        formatBackupDateTime(settings.driveLastAttemptAt)
                    } else {
                        null
                    }
                    val (driveStatusText, driveStatusColor) = when {
                        driveIsRunning ->
                            stringResource(R.string.drive_status_uploading) to c.accent
                        driveWaitingForWifi ->
                            stringResource(R.string.drive_status_waiting_wifi) to c.unsureWord
                        driveIsWaiting ->
                            stringResource(R.string.drive_status_queued) to c.unsureWord
                        driveDateText != null && settings.driveLastSuccess -> {
                            val text = if (settings.driveLastSizeBytes > 0L) {
                                stringResource(
                                    R.string.drive_status_success_size,
                                    driveDateText,
                                    formatBackupSize(settings.driveLastSizeBytes),
                                )
                            } else {
                                stringResource(R.string.drive_status_success, driveDateText)
                            }
                            text to c.accent
                        }
                        driveDateText != null -> {
                            val err = settings.driveLastError
                            val text = if (!err.isNullOrBlank()) {
                                stringResource(R.string.drive_status_failed_reason, driveDateText, err)
                            } else {
                                stringResource(R.string.drive_status_failed, driveDateText)
                            }
                            text to c.error
                        }
                        else ->
                            stringResource(R.string.drive_status_never) to c.secondaryText
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !driveIsRunning, role = Role.Button) {
                                triggerDriveBackupNow()
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            BasicText(
                                text = stringResource(R.string.drive_status_title),
                                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 17.sp, color = c.textStrong),
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            BasicText(
                                text = driveStatusText,
                                style = TextStyle(
                                    fontFamily = HoloFonts.Roboto,
                                    fontSize = 13.5.sp,
                                    lineHeight = 18.sp,
                                    color = driveStatusColor,
                                ),
                            )
                        }
                        BasicText(
                            text = if (driveIsRunning) {
                                stringResource(R.string.drive_uploading_btn)
                            } else {
                                stringResource(R.string.drive_backup_now_btn)
                            },
                            style = TextStyle(
                                fontFamily = HoloFonts.Roboto,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = if (driveIsRunning) c.secondaryText else c.accent,
                            ),
                        )
                    }
                    BackupDivider()
                }
            }

            HoloSectionHeader(title = stringResource(R.string.backup_sec_restore))
            BackupPrefRow(
                title = stringResource(R.string.backup_restore_title),
                summary = stringResource(R.string.backup_restore_sub),
                onClick = { openBackupLauncher.launch(arrayOf("*/*")) },
            )
            BackupDivider()
        }
    }

    // 1. Set backup password dialog (07 Board 18)
    if (showDriveExplainDialog) {
        HoloDialog(
            title = stringResource(R.string.drive_explain_title),
            onDismissRequest = { showDriveExplainDialog = false },
            negativeText = stringResource(R.string.dialog_cancel),
            onNegative = { showDriveExplainDialog = false },
            positiveText = stringResource(R.string.drive_sign_in_btn),
            onPositive = {
                showDriveExplainDialog = false
                startDriveSignIn()
            },
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp)) {
                BasicText(
                    text = stringResource(R.string.drive_explain_lead),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.sp, lineHeight = 21.sp, color = c.textStrong),
                )
                Spacer(modifier = Modifier.height(10.dp))
                BasicText(
                    text = stringResource(R.string.drive_explain_body),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.5.sp, lineHeight = 19.sp, color = c.secondaryText),
                )
            }
        }
    }

    if (showDriveStopDialog) {
        HoloDialog(
            title = stringResource(R.string.drive_stop_title),
            onDismissRequest = { showDriveStopDialog = false },
            negativeText = stringResource(R.string.dialog_cancel),
            onNegative = { showDriveStopDialog = false },
            positiveText = stringResource(R.string.drive_stop_btn),
            onPositive = {
                showDriveStopDialog = false
                val dc = driveCopy
                driveBusy = true
                scope.launch {
                    try {
                        DriveCopyWorker.cancel(context)
                        dc?.revokeAccess()
                        settingsRepository.disableDriveCopy()
                        Toast.makeText(context, driveStoppedToast, Toast.LENGTH_SHORT).show()
                    } finally {
                        driveBusy = false
                    }
                }
            },
        ) {
            BasicText(
                text = stringResource(R.string.drive_stop_body),
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.sp, lineHeight = 21.sp, color = c.textStrong),
            )
        }
    }

    if (showDriveUploadOptionsDialog) {
        var wifiOnly by remember(settings.driveWifiOnly) { mutableStateOf(settings.driveWifiOnly) }
        var keepCount by remember(settings.driveKeepLast) { mutableIntStateOf(settings.driveKeepLast) }
        val keepChoices = listOf(1, 3, 5, 10, 0)
        HoloDialog(
            title = stringResource(R.string.drive_upload_dialog_title),
            onDismissRequest = { showDriveUploadOptionsDialog = false },
            negativeText = if (settings.driveCopy) stringResource(R.string.drive_upload_now_btn) else stringResource(R.string.dialog_cancel),
            onNegative = {
                showDriveUploadOptionsDialog = false
                if (settings.driveCopy) {
                    scope.launch {
                        settingsRepository.setDriveUploadOptions(wifiOnly, keepCount)
                        triggerDriveBackupNow()
                    }
                }
            },
            positiveText = stringResource(R.string.dialog_ok),
            onPositive = {
                showDriveUploadOptionsDialog = false
                scope.launch { settingsRepository.setDriveUploadOptions(wifiOnly, keepCount) }
            },
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Checkbox) { wifiOnly = !wifiOnly }
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BasicText(
                        text = stringResource(R.string.drive_upload_wifi_only),
                        modifier = Modifier.weight(1f),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.5.sp, color = c.textStrong),
                    )
                    HoloCheckbox(checked = wifiOnly, onCheckedChange = { wifiOnly = it })
                }
                BackupDivider()
                BasicText(
                    text = stringResource(R.string.drive_upload_keep_label),
                    modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 4.dp),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Medium, fontSize = 13.sp, color = c.accent),
                )
                for (opt in keepChoices) {
                    val label = if (opt == 0) {
                        stringResource(R.string.drive_keep_all)
                    } else {
                        stringResource(R.string.drive_keep_last_n, opt)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.RadioButton) { keepCount = opt }
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BasicText(
                            text = label,
                            modifier = Modifier.weight(1f),
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.sp, color = c.textStrong),
                        )
                        HoloRadio(selected = keepCount == opt, onClick = { keepCount = opt })
                    }
                }
            }
        }
    }

    if (showCreatePasswordDialog) {
        var pw1 by remember { mutableStateOf("") }
        var pw2 by remember { mutableStateOf("") }
        var showPw by remember { mutableStateOf(false) }
        val valid = pw1.length >= 8 && pw1 == pw2
        val showMismatch = pw2.isNotEmpty() && pw1 != pw2

        HoloDialog(
            title = stringResource(R.string.backup_pw_title),
            onDismissRequest = { showCreatePasswordDialog = false },
            negativeText = stringResource(R.string.dialog_cancel),
            onNegative = { showCreatePasswordDialog = false },
            positiveText = stringResource(R.string.backup_pw_action),
            onPositive = {
                if (valid) {
                    pendingBackupPassword = pw1.toCharArray()
                    showCreatePasswordDialog = false
                    launchSaveFilePicker()
                }
            },
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp)) {
                BasicText(
                    text = stringResource(R.string.backup_pw_label),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.5.sp, color = c.secondaryText),
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BasicTextField(
                        value = pw1,
                        onValueChange = { pw1 = it },
                        singleLine = true,
                        visualTransformation = if (showPw) VisualTransformation.None else PasswordVisualTransformation(),
                        cursorBrush = SolidColor(c.accent),
                        textStyle = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, color = c.textStrong),
                        modifier = Modifier.weight(1f),
                    )
                    BasicText(
                        text = if (showPw) "HIDE" else "SHOW",
                        modifier = Modifier
                            .clickable(role = Role.Button) { showPw = !showPw }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = c.accent),
                    )
                }
                Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(c.accent))
                Spacer(modifier = Modifier.height(14.dp))
                BasicText(
                    text = stringResource(R.string.backup_pw_confirm),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.5.sp, color = c.secondaryText),
                )
                Spacer(modifier = Modifier.height(6.dp))
                BasicTextField(
                    value = pw2,
                    onValueChange = { pw2 = it },
                    singleLine = true,
                    visualTransformation = if (showPw) VisualTransformation.None else PasswordVisualTransformation(),
                    cursorBrush = SolidColor(c.accent),
                    textStyle = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, color = c.textStrong),
                    modifier = Modifier.fillMaxWidth(),
                )
                Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(if (showMismatch) c.error else c.accent))
                if (showMismatch) {
                    Spacer(modifier = Modifier.height(6.dp))
                    BasicText(
                        text = stringResource(R.string.backup_pw_mismatch),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.5.sp, color = c.error),
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                BasicText(
                    text = stringResource(R.string.backup_pw_note),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, lineHeight = 18.sp, color = c.secondaryText),
                )
            }
        }
    }

    // 2. Progress dialog with CANCEL (07 Board 17)
    if (progressMode != null) {
        val titleRes = if (progressMode == "backup") R.string.backup_progress_title else R.string.restore_progress_title
        HoloDialog(
            title = stringResource(titleRes),
            onDismissRequest = {},
            negativeText = stringResource(R.string.dialog_cancel),
            onNegative = {
                activeJob?.cancel()
                progressMode = null
            },
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 18.dp)) {
                val msg = if (progressTotal > 0) {
                    stringResource(R.string.backup_progress_pages, progressDone, progressTotal)
                } else {
                    "…"
                }
                BasicText(
                    text = msg,
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.sp, color = c.textStrong),
                )
            }
        }
    }

    // 3. Backup saved dialog (07 Board 19)
    val saved = savedResult
    if (saved != null) {
        HoloDialog(
            title = stringResource(R.string.backup_saved_title),
            onDismissRequest = { savedResult = null },
            negativeText = stringResource(R.string.about_close),
            onNegative = { savedResult = null },
        ) {
            BasicText(
                text = stringResource(
                    R.string.backup_saved_body,
                    saved.documentCount,
                    saved.pageCount,
                    formatBackupSize(saved.sizeBytes),
                ),
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.sp, color = c.text),
            )
        }
    }

    // 4. Enter password to open protected backup (07 Board 21)
    val encFile = pendingEncFile
    if (encFile != null) {
        var pw by remember(encFile) { mutableStateOf("") }
        var showPw by remember { mutableStateOf(false) }
        var unlocking by remember { mutableStateOf(false) }
        HoloDialog(
            title = stringResource(R.string.restore_pw_title),
            onDismissRequest = {
                if (!unlocking) {
                    encFile.delete()
                    pendingEncFile = null
                }
            },
            negativeText = stringResource(R.string.dialog_cancel),
            onNegative = {
                if (!unlocking) {
                    encFile.delete()
                    pendingEncFile = null
                }
            },
            positiveText = stringResource(R.string.restore_pw_open),
            onPositive = {
                if (!unlocking && pw.isNotEmpty()) {
                    unlocking = true
                    wrongPasswordError = false
                    val chars = pw.toCharArray()
                    scope.launch {
                        try {
                            val ready = backupManager.unlockAndInspect(encFile, chars)
                            pendingEncFile = null
                            readyRestore = ready
                        } catch (_: WrongBackupPasswordException) {
                            wrongPasswordError = true
                        } catch (e: Exception) {
                            encFile.delete()
                            pendingEncFile = null
                            errorDialog = restoreErrorTitle to (e.message ?: "Couldn't open backup.")
                        } finally {
                            chars.fill('\u0000')
                            unlocking = false
                        }
                    }
                }
            },
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp)) {
                BasicText(
                    text = stringResource(R.string.restore_pw_label),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.5.sp, color = c.secondaryText),
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BasicTextField(
                        value = pw,
                        onValueChange = {
                            pw = it
                            wrongPasswordError = false
                        },
                        singleLine = true,
                        visualTransformation = if (showPw) VisualTransformation.None else PasswordVisualTransformation(),
                        cursorBrush = SolidColor(c.accent),
                        textStyle = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, color = c.textStrong),
                        modifier = Modifier.weight(1f),
                    )
                    BasicText(
                        text = if (showPw) "HIDE" else "SHOW",
                        modifier = Modifier
                            .clickable(role = Role.Button) { showPw = !showPw }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = c.accent),
                    )
                }
                Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(if (wrongPasswordError) c.error else c.accent))
                if (wrongPasswordError) {
                    Spacer(modifier = Modifier.height(8.dp))
                    BasicText(
                        text = stringResource(R.string.restore_pw_wrong),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, color = c.error),
                    )
                }
            }
        }
    }

    // 5. Restore summary confirmation dialog (07 Board 20)
    val ready = readyRestore
    if (ready != null) {
        val dateStr = remember(ready.inspected.manifest.createdAt) {
            SimpleDateFormat("dd MMM yyyy 'at' HH:mm", Locale.US).format(Date(ready.inspected.manifest.createdAt))
        }
        HoloDialog(
            title = stringResource(R.string.restore_summary_title),
            onDismissRequest = {
                ready.tempZipFile.delete()
                readyRestore = null
            },
            negativeText = stringResource(R.string.dialog_cancel),
            onNegative = {
                ready.tempZipFile.delete()
                readyRestore = null
            },
            positiveText = stringResource(R.string.restore_action),
            onPositive = {
                val target = ready
                readyRestore = null
                progressMode = "restore"
                progressDone = 0
                progressTotal = target.inspected.manifest.pageCount
                activeJob = scope.launch {
                    try {
                        restoreResult = backupManager.restore(target) { done, total ->
                            progressDone = done
                            progressTotal = total
                        }
                    } catch (e: CancellationException) {
                        // Cancelled
                    } catch (e: Exception) {
                        errorDialog = restoreErrorTitle to (e.message ?: "Restore failed.")
                    } finally {
                        progressMode = null
                        activeJob = null
                    }
                }
            },
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp)) {
                if (ready.inspected.isFromOldApp) {
                    BasicText(
                        text = stringResource(R.string.restore_summary_old_app),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = c.accent),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }
                BasicText(
                    text = stringResource(
                        R.string.restore_summary_body,
                        ready.inspected.manifest.documentCount,
                        ready.inspected.manifest.pageCount,
                        dateStr,
                    ),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.5.sp, lineHeight = 22.sp, color = c.textStrong),
                )
                Spacer(modifier = Modifier.height(10.dp))
                BasicText(
                    text = if (ready.alreadyOnPhoneCount > 0) {
                        stringResource(R.string.restore_summary_skip, ready.alreadyOnPhoneCount)
                    } else {
                        stringResource(R.string.restore_summary_none_skip)
                    },
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.5.sp, lineHeight = 19.sp, color = c.secondaryText),
                )
            }
        }
    }

    // 6. Restored result dialog (07 Board 22)
    val res = restoreResult
    if (res != null) {
        HoloDialog(
            title = stringResource(R.string.restore_done_title),
            onDismissRequest = { restoreResult = null },
            negativeText = stringResource(R.string.about_close),
            onNegative = { restoreResult = null },
        ) {
            val body = if (res.skippedDocs > 0) {
                stringResource(R.string.restore_done_body_with_skip, res.restoredDocs, res.skippedDocs)
            } else {
                stringResource(R.string.restore_done_body, res.restoredDocs)
            }
            BasicText(
                text = body,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.sp, color = c.text),
            )
        }
    }

    // 7. Error dialog
    val err = errorDialog
    if (err != null) {
        HoloDialog(
            title = err.first,
            onDismissRequest = { errorDialog = null },
            negativeText = stringResource(R.string.about_close),
            onNegative = { errorDialog = null },
        ) {
            BasicText(
                text = err.second,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.5.sp, color = c.text),
            )
        }
    }
}

// ── Automatic backup screen (07 Board 23) ───────────────────────────────────

@Composable
fun AutoBackupScreen(
    settings: AppSettings,
    settingsRepository: SettingsRepository,
    onBack: () -> Unit,
) {
    val c = HoloTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showDayDialog by remember { mutableStateOf(false) }
    var showTimeDialog by remember { mutableStateOf(false) }
    var showKeepDialog by remember { mutableStateOf(false) }
    val startedToast = stringResource(R.string.backup_auto_run_started)

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { /* Permission optional; failures still show the Home banner */ }

    val folderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(uri, flags)
        }
        val label = uri.lastPathSegment?.substringAfter(':')?.ifBlank { uri.toString() } ?: uri.toString()
        scope.launch {
            settingsRepository.setAutoBackupFolder(uri.toString(), label)
            if (settings.autoBackup) {
                AutoBackupWorker.schedule(context, true, settings.autoBackupDay, settings.autoBackupHour, settings.autoBackupMinute)
            }
        }
    }

    fun toggleAutoBackup(enabled: Boolean) {
        if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        scope.launch {
            settingsRepository.setAutoBackup(enabled)
            AutoBackupWorker.schedule(context, enabled, settings.autoBackupDay, settings.autoBackupHour, settings.autoBackupMinute)
            if (enabled && settings.autoBackupFolderUri.isNullOrBlank()) {
                folderPicker.launch(null)
            }
        }
    }

    val autoWorkInfos by remember(context) {
        WorkManager.getInstance(context).getWorkInfosForUniqueWorkFlow(AutoBackupWorker.UNIQUE_FORCE)
    }.collectAsState(initial = emptyList())
    val autoIsRunning = autoWorkInfos.any { it.state == WorkInfo.State.RUNNING || it.state == WorkInfo.State.ENQUEUED }

    val (lastStr, lastColor) = when {
        autoIsRunning ->
            stringResource(R.string.backup_auto_running) to c.accent
        settings.autoBackupFailed && settings.lastBackupAt > 0L ->
            stringResource(R.string.backup_auto_status_failed, formatBackupDateTime(settings.lastBackupAt)) to c.error
        settings.autoBackupFailed ->
            stringResource(R.string.backup_auto_status_failed_never) to c.error
        settings.lastBackupAt > 0L -> {
            val dt = formatBackupDateTime(settings.lastBackupAt)
            val detail = if (settings.lastBackupSizeBytes > 0L) "$dt · ${formatBackupSize(settings.lastBackupSizeBytes)}" else dt
            stringResource(R.string.backup_auto_status_success, detail) to c.accent
        }
        else ->
            stringResource(R.string.settings_backup_summary_never) to c.secondaryText
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.page)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        BackupTopBar(title = stringResource(R.string.backup_auto_title), onBack = onBack)
        Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Switch) { toggleAutoBackup(!settings.autoBackup) }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    BasicText(
                        text = stringResource(R.string.backup_auto_title),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 17.sp, color = c.textStrong),
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    BasicText(
                        text = stringResource(R.string.backup_auto_switch_sub),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.5.sp, color = c.secondaryText),
                    )
                }
                HoloSwitch(checked = settings.autoBackup, onCheckedChange = { toggleAutoBackup(it) })
            }
            BackupDivider()

            HoloSectionHeader(title = stringResource(R.string.backup_auto_sec_where))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button) { folderPicker.launch(null) }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    BasicText(
                        text = stringResource(R.string.backup_auto_folder),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 17.sp, color = c.textStrong),
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    BasicText(
                        text = settings.autoBackupFolderLabel ?: stringResource(R.string.backup_auto_folder_none),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.5.sp, color = c.secondaryText),
                    )
                }
                BasicText(
                    text = stringResource(R.string.backup_auto_change),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = c.accent),
                )
            }
            BackupDivider()
            BasicText(
                text = stringResource(R.string.backup_auto_drive_note),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, lineHeight = 18.sp, color = c.secondaryText),
            )

            HoloSectionHeader(title = stringResource(R.string.backup_auto_sec_when))
            BackupPrefRow(
                title = stringResource(R.string.backup_auto_day),
                summary = dayOfWeekName(settings.autoBackupDay),
                onClick = { showDayDialog = true },
            )
            BackupDivider()
            BackupPrefRow(
                title = stringResource(R.string.backup_auto_time),
                summary = formatBackupTime(settings.autoBackupHour, settings.autoBackupMinute),
                onClick = { showTimeDialog = true },
            )
            BackupDivider()
            val keepSummary = when (settings.autoBackupKeep) {
                0 -> stringResource(R.string.backup_auto_keep_all)
                1 -> stringResource(R.string.backup_auto_keep_one)
                else -> stringResource(R.string.backup_auto_keep_count, settings.autoBackupKeep)
            }
            BackupPrefRow(
                title = stringResource(R.string.backup_auto_keep),
                summary = keepSummary,
                onClick = { showKeepDialog = true },
            )
            BackupDivider()
            BasicText(
                text = stringResource(R.string.backup_auto_rules_note),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, lineHeight = 18.sp, color = c.secondaryText),
            )

            HoloSectionHeader(title = stringResource(R.string.backup_auto_sec_status))
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
                BasicText(
                    text = stringResource(R.string.backup_auto_last),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 17.sp, color = c.textStrong),
                )
                Spacer(modifier = Modifier.height(3.dp))
                BasicText(
                    text = lastStr,
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.5.sp, color = lastColor),
                )
            }
            BackupDivider()
            if (!settings.autoBackupFolderUri.isNullOrBlank()) {
                BackupPrefRow(
                    title = stringResource(R.string.backup_auto_run_now),
                    summary = stringResource(R.string.backup_auto_run_now_sub),
                    onClick = {
                        AutoBackupWorker.runNow(context)
                        Toast.makeText(context, startedToast, Toast.LENGTH_SHORT).show()
                    },
                )
                BackupDivider()
            }
        }
    }

    if (showDayDialog) {
        HoloDialog(
            title = stringResource(R.string.backup_auto_day),
            onDismissRequest = { showDayDialog = false },
            negativeText = stringResource(R.string.dialog_cancel),
            onNegative = { showDayDialog = false },
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                (1..7).forEach { day ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.RadioButton) {
                                showDayDialog = false
                                scope.launch {
                                    settingsRepository.setAutoBackupDay(day)
                                    if (settings.autoBackup) {
                                        AutoBackupWorker.schedule(context, true, day, settings.autoBackupHour, settings.autoBackupMinute)
                                    }
                                }
                            }
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BasicText(
                            text = dayOfWeekName(day),
                            modifier = Modifier.weight(1f),
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, color = c.textStrong),
                        )
                        HoloRadio(
                            selected = settings.autoBackupDay == day,
                            onClick = {
                                showDayDialog = false
                                scope.launch {
                                    settingsRepository.setAutoBackupDay(day)
                                    if (settings.autoBackup) {
                                        AutoBackupWorker.schedule(context, true, day, settings.autoBackupHour, settings.autoBackupMinute)
                                    }
                                }
                            },
                        )
                    }
                    if (day < 7) BackupDivider()
                }
            }
        }
    }

    if (showTimeDialog) {
        var hour24 by remember(settings.autoBackupHour) { mutableIntStateOf(settings.autoBackupHour) }
        var minute by remember(settings.autoBackupMinute) { mutableIntStateOf(settings.autoBackupMinute) }
        val isPm = hour24 >= 12
        val hour12 = when (val h = hour24 % 12) { 0 -> 12; else -> h }

        HoloDialog(
            title = stringResource(R.string.backup_auto_time),
            onDismissRequest = { showTimeDialog = false },
            negativeText = stringResource(R.string.dialog_cancel),
            onNegative = { showTimeDialog = false },
            positiveText = stringResource(R.string.review_save_btn),
            onPositive = {
                showTimeDialog = false
                scope.launch {
                    settingsRepository.setAutoBackupTime(hour24, minute)
                    if (settings.autoBackup) {
                        AutoBackupWorker.schedule(context, true, settings.autoBackupDay, hour24, minute)
                    }
                }
            },
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceEvenly,
            ) {
                // Hour stepper
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    BasicText(
                        text = "+",
                        modifier = Modifier
                            .clickable(role = Role.Button) { hour24 = (hour24 + 1) % 24 }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = c.accent),
                    )
                    BasicText(
                        text = String.format(Locale.US, "%02d", hour12),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Medium, fontSize = 26.sp, color = c.textStrong),
                    )
                    BasicText(
                        text = "−",
                        modifier = Modifier
                            .clickable(role = Role.Button) { hour24 = (hour24 + 23) % 24 }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = c.accent),
                    )
                }
                BasicText(":", style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 26.sp, color = c.textStrong))
                // Minute stepper (15-min steps)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    BasicText(
                        text = "+",
                        modifier = Modifier
                            .clickable(role = Role.Button) { minute = (minute + 15) % 60 }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = c.accent),
                    )
                    BasicText(
                        text = String.format(Locale.US, "%02d", minute),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Medium, fontSize = 26.sp, color = c.textStrong),
                    )
                    BasicText(
                        text = "−",
                        modifier = Modifier
                            .clickable(role = Role.Button) { minute = (minute + 45) % 60 }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = c.accent),
                    )
                }
                // AM / PM toggle
                Box(
                    modifier = Modifier
                        .background(c.accent.copy(alpha = 0.16f), RoundedCornerShape(4.dp))
                        .clickable(role = Role.Button) { hour24 = (hour24 + 12) % 24 }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    BasicText(
                        text = if (isPm) "PM" else "AM",
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = c.accent),
                    )
                }
            }
        }
    }

    if (showKeepDialog) {
        val options = listOf(1, 3, 5, 10, 0)
        HoloDialog(
            title = stringResource(R.string.backup_auto_keep),
            onDismissRequest = { showKeepDialog = false },
            negativeText = stringResource(R.string.dialog_cancel),
            onNegative = { showKeepDialog = false },
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                options.forEachIndexed { idx, count ->
                    val label = when (count) {
                        0 -> stringResource(R.string.backup_auto_keep_opt_all)
                        1 -> stringResource(R.string.backup_auto_keep_opt_one)
                        else -> stringResource(R.string.backup_auto_keep_opt_many, count)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.RadioButton) {
                                showKeepDialog = false
                                scope.launch { settingsRepository.setAutoBackupKeep(count) }
                            }
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BasicText(
                            text = label,
                            modifier = Modifier.weight(1f),
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, color = c.textStrong),
                        )
                        HoloRadio(
                            selected = settings.autoBackupKeep == count,
                            onClick = {
                                showKeepDialog = false
                                scope.launch { settingsRepository.setAutoBackupKeep(count) }
                            },
                        )
                    }
                    if (idx < options.lastIndex) BackupDivider()
                }
            }
        }
    }
}

@Composable
private fun BackupTopBar(title: String, onBack: () -> Unit) {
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
            BasicText("‹", style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 26.sp, color = c.textStrong))
            Spacer(modifier = Modifier.width(6.dp))
            SMscannerLogo(modifier = Modifier.size(30.dp).clip(RoundedCornerShape(6.dp)))
        }
        Spacer(modifier = Modifier.width(10.dp))
        BasicText(
            text = title,
            style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Light, fontSize = 21.sp, color = c.textStrong),
        )
    }
    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.actionBarEdge))
}

@Composable
private fun BackupPrefRow(title: String, summary: String, onClick: () -> Unit) {
    val c = HoloTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        BasicText(text = title, style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 17.sp, color = c.textStrong))
        Spacer(modifier = Modifier.height(3.dp))
        BasicText(text = summary, style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.5.sp, color = c.secondaryText))
    }
}

@Composable
private fun BackupDivider() {
    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(HoloTheme.colors.divider))
}

private fun dayOfWeekName(day: Int): String = when (day) {
    1 -> "Monday"
    2 -> "Tuesday"
    3 -> "Wednesday"
    4 -> "Thursday"
    5 -> "Friday"
    6 -> "Saturday"
    else -> "Sunday"
}

private fun formatBackupTime(hour24: Int, minute: Int): String {
    val isPm = hour24 >= 12
    val h12 = when (val h = hour24 % 12) { 0 -> 12; else -> h }
    return String.format(Locale.US, "%02d:%02d %s", h12, minute.coerceIn(0, 59), if (isPm) "PM" else "AM")
}

private fun formatBackupDateTime(atMs: Long): String =
    SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date(atMs))

private fun formatBackupSize(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.0f KB", kb)
    return String.format(Locale.US, "%.1f MB", kb / 1024.0)
}
