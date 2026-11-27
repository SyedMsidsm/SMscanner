package io.github.syedmsidsm.smscanner.ui.screens.crash

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.syedmsidsm.smscanner.R
import io.github.syedmsidsm.smscanner.ui.holo.HoloDialog
import io.github.syedmsidsm.smscanner.ui.holo.HoloFonts
import io.github.syedmsidsm.smscanner.ui.holo.HoloTheme

/**
 * Opt-in crash report dialog matching docs/design/07-everyday/boards/CrashReport.html (SPEC Block 0 step 11, S12).
 */
@Composable
fun CrashReportDialog(
    onDismiss: () -> Unit,
    onSend: () -> Unit,
) {
    val c = HoloTheme.colors
    HoloDialog(
        title = stringResource(R.string.crash_dialog_title),
        onDismissRequest = onDismiss,
        negativeText = stringResource(R.string.crash_dialog_no),
        onNegative = onDismiss,
        positiveText = stringResource(R.string.crash_dialog_send),
        onPositive = onSend,
    ) {
        BasicText(
            text = stringResource(R.string.crash_dialog_body_1),
            modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 12.dp),
            style = TextStyle(
                fontFamily = HoloFonts.Roboto,
                fontSize = 15.sp,
                lineHeight = 22.sp,
                color = c.text,
            ),
        )
        BasicText(
            text = stringResource(R.string.crash_dialog_body_2),
            modifier = Modifier.padding(start = 18.dp, end = 18.dp, bottom = 14.dp),
            style = TextStyle(
                fontFamily = HoloFonts.Roboto,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = c.secondaryText,
            ),
        )
    }
}
