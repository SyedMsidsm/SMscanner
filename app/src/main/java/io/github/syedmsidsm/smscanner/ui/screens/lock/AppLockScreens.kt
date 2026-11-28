package io.github.syedmsidsm.smscanner.ui.screens.lock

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.syedmsidsm.smscanner.R
import io.github.syedmsidsm.smscanner.data.settings.AppSettings
import io.github.syedmsidsm.smscanner.data.settings.RelockAfter
import io.github.syedmsidsm.smscanner.data.settings.SettingsRepository
import io.github.syedmsidsm.smscanner.domain.security.AppLockCrypto
import io.github.syedmsidsm.smscanner.domain.security.AppLockState
import io.github.syedmsidsm.smscanner.domain.security.AppLockStore
import io.github.syedmsidsm.smscanner.domain.security.BiometricHelper
import io.github.syedmsidsm.smscanner.ui.holo.HoloCheckbox
import io.github.syedmsidsm.smscanner.ui.holo.HoloDialog
import io.github.syedmsidsm.smscanner.ui.holo.HoloFonts
import io.github.syedmsidsm.smscanner.ui.holo.HoloRadio
import io.github.syedmsidsm.smscanner.ui.holo.HoloSectionHeader
import io.github.syedmsidsm.smscanner.ui.holo.HoloSwitch
import io.github.syedmsidsm.smscanner.ui.holo.HoloTheme
import io.github.syedmsidsm.smscanner.ui.holo.SMscannerLogo
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

// ── 1. Settings › App lock (Settings Board 6) ───────────────────────────────

@Composable
fun AppLockSettingsScreen(
    settings: AppSettings,
    settingsRepository: SettingsRepository,
    appLockStore: AppLockStore,
    onBack: () -> Unit,
    onOpenSetPin: (isChanging: Boolean) -> Unit,
    onShowRecoveryCode: (code: String) -> Unit,
) {
    val c = HoloTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lockState by appLockStore.state.collectAsState(initial = AppLockState())
    val biometricAvailable = remember { BiometricHelper.isAvailable(context) }
    var showRelockDialog by remember { mutableStateOf(false) }

    val bioTitle = stringResource(R.string.lock_biometric_title)
    val usePinLabel = stringResource(R.string.lock_use_pin)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.page)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        LockTopBar(title = stringResource(R.string.settings_applock_title), onBack = onBack)
        Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Switch) {
                        if (!settings.lockOn) {
                            if (lockState.hasPin) {
                                scope.launch { settingsRepository.setLockOn(true) }
                            } else {
                                onOpenSetPin(false)
                            }
                        } else {
                            scope.launch { settingsRepository.setLockOn(false) }
                        }
                    }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    BasicText(
                        text = stringResource(R.string.applock_switch_title),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 17.sp, color = c.textStrong),
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    BasicText(
                        text = stringResource(R.string.applock_switch_sub),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.5.sp, color = c.secondaryText),
                    )
                }
                HoloSwitch(
                    checked = settings.lockOn,
                    onCheckedChange = { wantOn ->
                        if (wantOn && !lockState.hasPin) {
                            onOpenSetPin(false)
                        } else {
                            scope.launch { settingsRepository.setLockOn(wantOn) }
                        }
                    },
                )
            }
            LockDivider()

            HoloSectionHeader(title = stringResource(R.string.applock_sec_unlocking))
            LockPrefRow(
                title = stringResource(R.string.applock_change_pin),
                summary = stringResource(R.string.applock_change_pin_sub),
                onClick = { onOpenSetPin(lockState.hasPin) },
            )
            LockDivider()

            if (biometricAvailable) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Checkbox) {
                            scope.launch { settingsRepository.setFingerprint(!settings.fingerprint) }
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 14.dp)) {
                        BasicText(
                            text = stringResource(R.string.applock_fingerprint),
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 17.sp, color = c.textStrong),
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        BasicText(
                            text = stringResource(R.string.applock_fingerprint_sub),
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.5.sp, color = c.secondaryText),
                        )
                    }
                    HoloCheckbox(
                        checked = settings.fingerprint,
                        onCheckedChange = { scope.launch { settingsRepository.setFingerprint(it) } },
                    )
                }
                LockDivider()
            }

            LockPrefRow(
                title = stringResource(R.string.applock_relock_title),
                summary = relockLabel(settings.relockAfter),
                onClick = { showRelockDialog = true },
            )
            LockDivider()

            if (lockState.hasPin) {
                HoloSectionHeader(title = stringResource(R.string.applock_sec_forgot))
                LockPrefRow(
                    title = stringResource(R.string.applock_recovery_row),
                    summary = stringResource(R.string.applock_recovery_row_sub),
                    onClick = {
                        if (biometricAvailable) {
                            BiometricHelper.authenticate(
                                context = context,
                                title = bioTitle,
                                subtitle = null,
                                negativeButtonText = usePinLabel,
                                onSuccess = {
                                    scope.launch {
                                        val code = appLockStore.regenerateRecoveryCode()
                                        onShowRecoveryCode(code)
                                    }
                                },
                                onFallbackOrCancel = {},
                            )
                        } else {
                            scope.launch {
                                val code = appLockStore.regenerateRecoveryCode()
                                onShowRecoveryCode(code)
                            }
                        }
                    },
                )
                LockDivider()
            }

            HoloSectionHeader(title = stringResource(R.string.settings_sec_privacy))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Checkbox) {
                        scope.launch { settingsRepository.setHideInRecents(!settings.hideInRecents) }
                    }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 14.dp)) {
                    BasicText(
                        text = stringResource(R.string.applock_hide_recents),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 17.sp, color = c.textStrong),
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    BasicText(
                        text = stringResource(R.string.applock_hide_recents_sub),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.5.sp, color = c.secondaryText),
                    )
                }
                HoloCheckbox(
                    checked = settings.hideInRecents,
                    onCheckedChange = { scope.launch { settingsRepository.setHideInRecents(it) } },
                )
            }
            LockDivider()
        }
    }

    if (showRelockDialog) {
        HoloDialog(
            title = stringResource(R.string.applock_relock_title),
            onDismissRequest = { showRelockDialog = false },
            negativeText = stringResource(R.string.dialog_cancel),
            onNegative = { showRelockDialog = false },
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                RelockAfter.entries.forEachIndexed { idx, opt ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.RadioButton) {
                                showRelockDialog = false
                                scope.launch { settingsRepository.setRelockAfter(opt) }
                            }
                            .padding(horizontal = 18.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BasicText(
                            text = relockLabel(opt),
                            modifier = Modifier.weight(1f),
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, color = c.textStrong),
                        )
                        HoloRadio(
                            selected = settings.relockAfter == opt,
                            onClick = {
                                showRelockDialog = false
                                scope.launch { settingsRepository.setRelockAfter(opt) }
                            },
                        )
                    }
                    if (idx < RelockAfter.entries.lastIndex) LockDivider()
                }
            }
        }
    }
}

// ── 2. Set / Change PIN (07 Boards 27 & 28 + S8 Easy-PIN warning) ───────────

@Composable
fun SetPinScreen(
    isChanging: Boolean,
    appLockStore: AppLockStore,
    settingsRepository: SettingsRepository,
    onBack: () -> Unit,
    onPinSaved: (recoveryCode: String?) -> Unit,
) {
    val c = HoloTheme.colors
    val scope = rememberCoroutineScope()

    var step by remember { mutableStateOf(0) } // 0 = choose, 1 = confirm
    var firstPin by remember { mutableStateOf("") }
    var draft by remember { mutableStateOf("") }
    var mismatchError by remember { mutableStateOf(false) }
    var showEasyPinDialog by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }

    fun proceedFromChoose() {
        if (draft.length < AppLockCrypto.MIN_PIN_LEN) return
        if (AppLockCrypto.isEasyPin(draft)) {
            showEasyPinDialog = true
        } else {
            firstPin = draft
            draft = ""
            mismatchError = false
            step = 1
        }
    }

    fun confirmAndSave() {
        if (draft != firstPin) {
            mismatchError = true
            firstPin = ""
            draft = ""
            step = 0
            return
        }
        saving = true
        scope.launch {
            val code = appLockStore.setPin(draft, generateNewRecovery = !isChanging)
            settingsRepository.setLockOn(true)
            saving = false
            onPinSaved(code)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.page)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        LockTopBar(
            title = stringResource(if (isChanging) R.string.setpin_change_title else R.string.setpin_title),
            onBack = onBack,
        )
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            BasicText(
                text = stringResource(if (step == 0) R.string.setpin_choose else R.string.setpin_confirm),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Light, fontSize = 24.sp, color = c.textStrong),
            )
            Spacer(modifier = Modifier.height(6.dp))
            BasicText(
                text = if (mismatchError) stringResource(R.string.setpin_mismatch) else stringResource(R.string.setpin_digits_hint),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.5.sp, color = if (mismatchError) c.error else c.secondaryText),
            )
            Spacer(modifier = Modifier.height(22.dp))
            PinDotsRow(filled = draft.length, total = AppLockCrypto.MAX_PIN_LEN)
            Spacer(modifier = Modifier.height(36.dp))
            PinKeypad(
                enabled = !saving,
                showFingerprint = false,
                onDigit = { d ->
                    if (draft.length < AppLockCrypto.MAX_PIN_LEN) {
                        draft += d
                        mismatchError = false
                    }
                },
                onBackspace = { if (draft.isNotEmpty()) draft = draft.dropLast(1) },
                onFingerprint = {},
            )
        }
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.actionBarEdge))
        val canProceed = draft.length >= AppLockCrypto.MIN_PIN_LEN && !saving
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .background(c.actionBar)
                .clickable(enabled = canProceed, role = Role.Button) {
                    if (step == 0) proceedFromChoose() else confirmAndSave()
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            BasicText(
                text = "›  " + stringResource(if (step == 0) R.string.setpin_next else R.string.recovery_done),
                style = TextStyle(
                    fontFamily = HoloFonts.Roboto,
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.5.sp,
                    letterSpacing = 0.8.sp,
                    color = if (canProceed) c.accent else c.secondaryText.copy(alpha = 0.45f),
                ),
            )
        }
    }

    if (showEasyPinDialog) {
        HoloDialog(
            title = stringResource(R.string.setpin_easy_title),
            onDismissRequest = { showEasyPinDialog = false },
            negativeText = stringResource(R.string.setpin_easy_change),
            onNegative = {
                showEasyPinDialog = false
                draft = ""
            },
            positiveText = stringResource(R.string.setpin_easy_use),
            onPositive = {
                showEasyPinDialog = false
                firstPin = draft
                draft = ""
                mismatchError = false
                step = 1
            },
        ) {
            BasicText(
                text = stringResource(R.string.setpin_easy_body),
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.sp, color = c.text),
            )
        }
    }
}

// ── 3. Recovery code screen (07 Board 29) ───────────────────────────────────

@Composable
fun RecoveryCodeScreen(
    code: String,
    onDone: () -> Unit,
) {
    val c = HoloTheme.colors
    var writtenDown by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.page)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        LockTopBar(title = stringResource(R.string.recovery_title), onBack = if (writtenDown) onDone else ({}))
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp, vertical = 20.dp),
        ) {
            BasicText(
                text = stringResource(R.string.recovery_intro),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.5.sp, lineHeight = 22.sp, color = c.textStrong),
            )
            Spacer(modifier = Modifier.height(22.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(c.card)
                    .border(2.dp, c.accent)
                    .padding(vertical = 22.dp, horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    text = code,
                    style = TextStyle(
                        fontFamily = HoloFonts.Roboto,
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp,
                        letterSpacing = 2.4.sp,
                        color = c.textStrong,
                        textAlign = TextAlign.Center,
                    ),
                )
            }
            Spacer(modifier = Modifier.height(20.dp))
            BasicText(
                text = stringResource(R.string.recovery_note),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.sp, lineHeight = 20.sp, color = c.secondaryText),
            )
            Spacer(modifier = Modifier.height(24.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Checkbox) { writtenDown = !writtenDown }
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicText(
                    text = stringResource(R.string.recovery_written),
                    modifier = Modifier.weight(1f),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.5.sp, color = c.textStrong),
                )
                HoloCheckbox(checked = writtenDown, onCheckedChange = { writtenDown = it })
            }
        }
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.actionBarEdge))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .background(c.actionBar)
                .clickable(enabled = writtenDown, role = Role.Button, onClick = onDone),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            BasicText(
                text = "✓  " + stringResource(R.string.recovery_done),
                style = TextStyle(
                    fontFamily = HoloFonts.Roboto,
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.5.sp,
                    letterSpacing = 0.8.sp,
                    color = if (writtenDown) c.accent else c.secondaryText.copy(alpha = 0.45f),
                ),
            )
        }
    }
}

// ── 4. Lock Screen Overlay (07 Boards 25, 26, 30) ───────────────────────────

@Composable
fun LockScreenOverlay(
    subtitle: String?,
    allowFingerprint: Boolean,
    appLockStore: AppLockStore,
    onUnlocked: () -> Unit,
    onForgotPinVerified: () -> Unit,
    onCancelDocUnlock: (() -> Unit)? = null,
) {
    val c = HoloTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lockState by appLockStore.state.collectAsState(initial = AppLockState())
    val biometricReady = remember(allowFingerprint) { allowFingerprint && BiometricHelper.isAvailable(context) }

    var pin by remember { mutableStateOf("") }
    var wrongMsg by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showForgotDialog by remember { mutableStateOf(false) }

    // Tick countdown every 500 ms while locked out
    LaunchedEffect(lockState.lockoutUntilMs) {
        while (lockState.lockoutUntilMs > System.currentTimeMillis()) {
            nowMs = System.currentTimeMillis()
            delay(500)
        }
        nowMs = System.currentTimeMillis()
    }

    val remainingMs = (lockState.lockoutUntilMs - nowMs).coerceAtLeast(0L)
    val isLockedOut = remainingMs > 0L

    val bioTitle = subtitle ?: stringResource(R.string.lock_biometric_title)
    val usePinText = stringResource(R.string.lock_use_pin)

    fun launchBiometric() {
        if (!biometricReady || isLockedOut) return
        BiometricHelper.authenticate(
            context = context,
            title = bioTitle,
            subtitle = null,
            negativeButtonText = usePinText,
            onSuccess = {
                scope.launch {
                    appLockStore.clearFailedAttempts()
                    onUnlocked()
                }
            },
            onFallbackOrCancel = {},
        )
    }

    // Automatically trigger fingerprint prompt when screen appears (07 Board 25 note)
    LaunchedEffect(biometricReady, isLockedOut) {
        if (biometricReady && !isLockedOut) {
            delay(180)
            launchBiometric()
        }
    }

    // Auto-check as soon as PIN reaches stored length
    LaunchedEffect(pin, lockState.pinLength) {
        if (!isLockedOut && !checking && pin.length >= lockState.pinLength && lockState.pinLength >= AppLockCrypto.MIN_PIN_LEN) {
            checking = true
            val ok = appLockStore.verifyPin(pin)
            checking = false
            if (ok) {
                pin = ""
                wrongMsg = false
                onUnlocked()
            } else {
                pin = ""
                wrongMsg = true
                nowMs = System.currentTimeMillis()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.page)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        if (onCancelDocUnlock != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .size(48.dp)
                    .clickable(role = Role.Button, onClick = onCancelDocUnlock),
                contentAlignment = Alignment.Center,
            ) {
                BasicText("←", style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 24.sp, color = c.textStrong))
            }
        }
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            SMscannerLogo(modifier = Modifier.size(62.dp).clip(RoundedCornerShape(14.dp)))
            Spacer(modifier = Modifier.height(20.dp))
            BasicText(
                text = if (isLockedOut) {
                    stringResource(R.string.lock_too_many)
                } else {
                    subtitle ?: stringResource(R.string.lock_enter_pin)
                },
                style = TextStyle(
                    fontFamily = HoloFonts.Roboto,
                    fontWeight = FontWeight.Light,
                    fontSize = 23.sp,
                    color = c.textStrong,
                    textAlign = TextAlign.Center,
                ),
            )
            Spacer(modifier = Modifier.height(18.dp))
            PinDotsRow(filled = pin.length, total = lockState.pinLength.coerceIn(4, 8))
            Spacer(modifier = Modifier.height(12.dp))
            when {
                isLockedOut -> {
                    val secs = ((remainingMs + 999L) / 1000L).toInt()
                    val formatted = String.format(Locale.US, "%d:%02d", secs / 60, secs % 60)
                    BasicText(
                        text = stringResource(R.string.lock_try_again_in, formatted),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.sp, color = c.unsureWord),
                    )
                }
                wrongMsg -> {
                    BasicText(
                        text = stringResource(R.string.lock_wrong_pin),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.sp, color = c.error),
                    )
                }
                else -> Spacer(modifier = Modifier.height(18.dp))
            }
            Spacer(modifier = Modifier.height(28.dp))
            PinKeypad(
                enabled = !isLockedOut && !checking,
                showFingerprint = biometricReady && !isLockedOut,
                onDigit = { d ->
                    if (pin.length < AppLockCrypto.MAX_PIN_LEN) {
                        pin += d
                        wrongMsg = false
                    }
                },
                onBackspace = { if (pin.isNotEmpty()) pin = pin.dropLast(1) },
                onFingerprint = { launchBiometric() },
            )
            Spacer(modifier = Modifier.height(24.dp))
            BasicText(
                text = stringResource(R.string.lock_forgot_pin),
                modifier = Modifier
                    .clickable(enabled = !isLockedOut, role = Role.Button) { showForgotDialog = true }
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                style = TextStyle(
                    fontFamily = HoloFonts.Roboto,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.5.sp,
                    letterSpacing = 0.8.sp,
                    color = if (isLockedOut) c.secondaryText.copy(alpha = 0.45f) else c.accent,
                ),
            )
        }
    }

    if (showForgotDialog) {
        var codeDraft by remember { mutableStateOf("") }
        var wrongCode by remember { mutableStateOf(false) }
        var verifying by remember { mutableStateOf(false) }

        HoloDialog(
            title = stringResource(R.string.forgot_title),
            onDismissRequest = { if (!verifying) showForgotDialog = false },
            negativeText = stringResource(R.string.dialog_cancel),
            onNegative = { if (!verifying) showForgotDialog = false },
            positiveText = stringResource(R.string.forgot_action),
            onPositive = {
                if (!verifying && codeDraft.isNotBlank()) {
                    verifying = true
                    wrongCode = false
                    scope.launch {
                        val ok = appLockStore.verifyRecoveryCode(codeDraft)
                        verifying = false
                        if (ok) {
                            showForgotDialog = false
                            onForgotPinVerified()
                        } else {
                            wrongCode = true
                            nowMs = System.currentTimeMillis()
                        }
                    }
                }
            },
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp)) {
                BasicText(
                    text = stringResource(R.string.forgot_hint),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.5.sp, color = c.secondaryText),
                )
                Spacer(modifier = Modifier.height(10.dp))
                BasicTextField(
                    value = codeDraft,
                    onValueChange = {
                        codeDraft = it.uppercase(Locale.ROOT)
                        wrongCode = false
                    },
                    singleLine = true,
                    cursorBrush = SolidColor(c.accent),
                    textStyle = TextStyle(
                        fontFamily = HoloFonts.Roboto,
                        fontWeight = FontWeight.Medium,
                        fontSize = 17.sp,
                        letterSpacing = 1.5.sp,
                        color = c.textStrong,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(6.dp))
                Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(if (wrongCode) c.error else c.accent))
                if (wrongCode) {
                    Spacer(modifier = Modifier.height(8.dp))
                    BasicText(
                        text = stringResource(R.string.forgot_wrong),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, color = c.error),
                    )
                }
            }
        }
    }
}

// ── Shared Lock UI Components ───────────────────────────────────────────────

@Composable
private fun PinDotsRow(filled: Int, total: Int) {
    val c = HoloTheme.colors
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        for (i in 0 until total) {
            val isFilled = i < filled
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(if (isFilled) c.textStrong else Color.Transparent)
                    .border(2.dp, if (isFilled) c.textStrong else c.controlBorder, CircleShape),
            )
        }
    }
}

@Composable
private fun PinKeypad(
    enabled: Boolean,
    showFingerprint: Boolean,
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    onFingerprint: () -> Unit,
) {
    val c = HoloTheme.colors
    val digitColor = if (enabled) c.textStrong else c.secondaryText.copy(alpha = 0.35f)
    val rows = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
    )
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        for (row in rows) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                for (d in row) {
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clickable(enabled = enabled, role = Role.Button) { onDigit(d) },
                        contentAlignment = Alignment.Center,
                    ) {
                        BasicText(
                            text = d,
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Light, fontSize = 30.sp, color = digitColor),
                        )
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(68.dp)
                    .clickable(enabled = showFingerprint && enabled, role = Role.Button, onClick = onFingerprint),
                contentAlignment = Alignment.Center,
            ) {
                if (showFingerprint) {
                    FingerprintKeyIcon(tint = c.accent)
                }
            }
            Box(
                modifier = Modifier
                    .size(68.dp)
                    .clickable(enabled = enabled, role = Role.Button) { onDigit("0") },
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    text = "0",
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Light, fontSize = 30.sp, color = digitColor),
                )
            }
            Box(
                modifier = Modifier
                    .size(68.dp)
                    .clickable(enabled = enabled, role = Role.Button, onClick = onBackspace),
                contentAlignment = Alignment.Center,
            ) {
                BackspaceKeyIcon(tint = digitColor)
            }
        }
    }
}

@Composable
private fun FingerprintKeyIcon(tint: Color) {
    Canvas(modifier = Modifier.size(28.dp)) {
        val sw = 2.dp.toPx()
        val cx = size.width / 2f; val cy = size.height / 2f
        drawArc(tint, 200f, 140f, false, Offset(cx - 11.dp.toPx(), cy - 11.dp.toPx()), androidx.compose.ui.geometry.Size(22.dp.toPx(), 22.dp.toPx()), style = Stroke(sw, cap = StrokeCap.Round))
        drawArc(tint, 180f, 200f, false, Offset(cx - 7.5.dp.toPx(), cy - 7.5.dp.toPx()), androidx.compose.ui.geometry.Size(15.dp.toPx(), 15.dp.toPx()), style = Stroke(sw, cap = StrokeCap.Round))
        drawArc(tint, 150f, 220f, false, Offset(cx - 4.dp.toPx(), cy - 4.dp.toPx()), androidx.compose.ui.geometry.Size(8.dp.toPx(), 8.dp.toPx()), style = Stroke(sw, cap = StrokeCap.Round))
    }
}

@Composable
private fun BackspaceKeyIcon(tint: Color) {
    Canvas(modifier = Modifier.size(26.dp)) {
        val w = size.width; val h = size.height; val sw = 1.9.dp.toPx()
        val p = Path().apply {
            moveTo(w * 0.34f, h * 0.22f)
            lineTo(w * 0.90f, h * 0.22f)
            lineTo(w * 0.90f, h * 0.78f)
            lineTo(w * 0.34f, h * 0.78f)
            lineTo(w * 0.12f, h * 0.50f)
            close()
        }
        drawPath(p, tint, style = Stroke(sw, join = StrokeJoin.Round))
        drawLine(tint, Offset(w * 0.48f, h * 0.38f), Offset(w * 0.72f, h * 0.62f), sw, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.72f, h * 0.38f), Offset(w * 0.48f, h * 0.62f), sw, StrokeCap.Round)
    }
}

@Composable
private fun LockTopBar(title: String, onBack: () -> Unit) {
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
private fun LockPrefRow(title: String, summary: String, onClick: () -> Unit) {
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
private fun LockDivider() {
    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(HoloTheme.colors.divider))
}

@Composable
private fun relockLabel(after: RelockAfter): String = when (after) {
    RelockAfter.IMMEDIATELY -> stringResource(R.string.applock_relock_immediately)
    RelockAfter.ONE_MINUTE -> stringResource(R.string.applock_relock_1min)
    RelockAfter.FIVE_MINUTES -> stringResource(R.string.applock_relock_5min)
}
