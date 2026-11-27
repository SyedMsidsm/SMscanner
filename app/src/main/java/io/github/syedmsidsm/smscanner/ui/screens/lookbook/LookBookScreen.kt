package io.github.syedmsidsm.smscanner.ui.screens.lookbook

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.syedmsidsm.smscanner.R
import io.github.syedmsidsm.smscanner.data.settings.AppTheme
import io.github.syedmsidsm.smscanner.ui.holo.HoloBottomBar
import io.github.syedmsidsm.smscanner.ui.holo.HoloCheckbox
import io.github.syedmsidsm.smscanner.ui.holo.HoloDialog
import io.github.syedmsidsm.smscanner.ui.holo.HoloDoneBar
import io.github.syedmsidsm.smscanner.ui.holo.HoloFonts
import io.github.syedmsidsm.smscanner.ui.holo.HoloPreferenceRow
import io.github.syedmsidsm.smscanner.ui.holo.HoloRadio
import io.github.syedmsidsm.smscanner.ui.holo.HoloSectionHeader
import io.github.syedmsidsm.smscanner.ui.holo.HoloSlider
import io.github.syedmsidsm.smscanner.ui.holo.HoloSwitch
import io.github.syedmsidsm.smscanner.ui.holo.HoloTheme
import io.github.syedmsidsm.smscanner.ui.holo.HoloUndoBar

/**
 * Debug-only Look book screen showing every Holo component in both Dark and Light themes (SPEC Block 0 step 8).
 */
@Composable
fun LookBookScreen(
    onClose: () -> Unit,
    onOpenBenchmark: () -> Unit,
    onTriggerTestCrash: () -> Unit,
) {
    var darkTheme by remember { mutableStateOf(true) }
    var checked by remember { mutableStateOf(true) }
    var switched by remember { mutableStateOf(true) }
    var radioIndex by remember { mutableIntStateOf(0) }
    var sliderValue by remember { mutableFloatStateOf(0.65f) }
    var showDialog by remember { mutableStateOf(false) }

    HoloTheme(appTheme = if (darkTheme) AppTheme.DARK else AppTheme.LIGHT) {
        val c = HoloTheme.colors
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(c.page)
                .statusBarsPadding(),
        ) {
            HoloDoneBar(onCancel = onClose, onDone = onClose)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
            ) {
                HoloSectionHeader(title = stringResource(R.string.lookbook_theme_section))
                HoloPreferenceRow(
                    title = stringResource(R.string.lookbook_dark_mode),
                    summary = if (darkTheme) stringResource(R.string.lookbook_dark_summary) else stringResource(R.string.lookbook_light_summary),
                    onClick = { darkTheme = !darkTheme },
                    trailing = { HoloSwitch(checked = darkTheme, onCheckedChange = { darkTheme = it }) },
                )

                HoloSectionHeader(title = stringResource(R.string.lookbook_controls_section))
                HoloPreferenceRow(
                    title = stringResource(R.string.lookbook_checkbox_row),
                    summary = stringResource(R.string.lookbook_checkbox_summary),
                    onClick = { checked = !checked },
                    trailing = { HoloCheckbox(checked = checked, onCheckedChange = { checked = it }) },
                )
                HoloPreferenceRow(
                    title = stringResource(R.string.lookbook_switch_row),
                    summary = stringResource(R.string.lookbook_switch_summary),
                    onClick = { switched = !switched },
                    trailing = { HoloSwitch(checked = switched, onCheckedChange = { switched = it }) },
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    (0..2).forEach { i ->
                        HoloRadio(selected = radioIndex == i, onClick = { radioIndex = i })
                    }
                }

                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    HoloSlider(value = sliderValue, onValueChange = { sliderValue = it })
                }

                HoloSectionHeader(title = stringResource(R.string.lookbook_dialogs_section))
                HoloPreferenceRow(
                    title = stringResource(R.string.benchmark_title),
                    summary = stringResource(R.string.benchmark_row_summary),
                    onClick = onOpenBenchmark,
                )
                HoloPreferenceRow(
                    title = stringResource(R.string.lookbook_open_dialog),
                    onClick = { showDialog = true },
                )
                HoloPreferenceRow(
                    title = stringResource(R.string.lookbook_test_crash),
                    summary = stringResource(R.string.lookbook_test_crash_summary),
                    onClick = onTriggerTestCrash,
                )

                Spacer(modifier = Modifier.height(8.dp))
                HoloUndoBar(
                    message = stringResource(R.string.lookbook_undo_sample),
                    onUndo = {},
                )
            }

            HoloBottomBar {
                BasicText(
                    text = stringResource(R.string.lookbook_title).uppercase(),
                    modifier = Modifier.padding(horizontal = 16.dp),
                    style = TextStyle(
                        fontFamily = HoloFonts.Roboto,
                        fontSize = 11.sp,
                        letterSpacing = 0.88.sp,
                        color = c.accent,
                    ),
                )
            }
        }

        if (showDialog) {
            HoloDialog(
                title = stringResource(R.string.lookbook_dialog_title),
                onDismissRequest = { showDialog = false },
                negativeText = stringResource(R.string.dialog_cancel),
                onNegative = { showDialog = false },
                positiveText = stringResource(R.string.dialog_ok),
                onPositive = { showDialog = false },
            ) {
                BasicText(
                    text = stringResource(R.string.lookbook_dialog_body),
                    modifier = Modifier.padding(18.dp),
                    style = TextStyle(
                        fontFamily = HoloFonts.Roboto,
                        fontSize = 15.sp,
                        lineHeight = 22.sp,
                        color = c.text,
                    ),
                )
            }
        }
    }
}
