package io.github.syedmsidsm.smscanner.ui.holo

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.syedmsidsm.smscanner.R
import kotlin.math.roundToInt

/**
 * Android 2012 Holo components shared across SMscanner (SPEC 3.3).
 */
@Composable
fun HoloSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
) {
    val c = HoloTheme.colors
    Column(modifier = modifier.fillMaxWidth()) {
        BasicText(
            text = title.uppercase(),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            style = TextStyle(
                fontFamily = HoloFonts.Roboto,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                letterSpacing = 1.04.sp, // 0.08 em at 13 sp
                color = c.accent,
            ),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(c.accent),
        )
    }
}

@Composable
fun HoloCheckbox(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = HoloTheme.colors
    val borderColor = if (checked) c.accent else c.controlBorder
    Box(
        modifier = modifier
            .size(28.dp)
            .clickable(role = Role.Checkbox) { onCheckedChange(!checked) },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(22.dp)) {
            drawRect(
                color = borderColor,
                style = Stroke(width = 2.dp.toPx()),
            )
            if (checked) {
                // Holo tick overflows the top-right corner slightly
                val path = Path().apply {
                    moveTo(size.width * 0.16f, size.height * 0.52f)
                    lineTo(size.width * 0.44f, size.height * 0.80f)
                    lineTo(size.width * 1.08f, size.height * 0.08f)
                }
                drawPath(
                    path = path,
                    color = c.accent,
                    style = Stroke(
                        width = 3.2.dp.toPx(),
                        cap = StrokeCap.Square,
                        join = StrokeJoin.Miter,
                    ),
                )
            }
        }
    }
}

@Composable
fun HoloSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = HoloTheme.colors
    val label = stringResource(if (checked) R.string.switch_on else R.string.switch_off)
    val thumbBg = if (checked) c.accent else c.switchOffThumb
    val thumbText = if (checked) c.textOnGreen else Color.White
    Box(
        modifier = modifier
            .size(width = 88.dp, height = 30.dp)
            .background(c.panel)
            .border(1.dp, c.dividerStrong)
            .clickable(role = Role.Switch) { onCheckedChange(!checked) }
            .padding(2.dp),
    ) {
        Box(
            modifier = Modifier
                .align(if (checked) Alignment.CenterEnd else Alignment.CenterStart)
                .size(width = 42.dp, height = 26.dp)
                .background(thumbBg),
            contentAlignment = Alignment.Center,
        ) {
            BasicText(
                text = label,
                style = TextStyle(
                    fontFamily = HoloFonts.Roboto,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    letterSpacing = 0.6.sp,
                    color = thumbText,
                ),
            )
        }
    }
}

@Composable
fun HoloRadio(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = HoloTheme.colors
    Box(
        modifier = modifier
            .size(28.dp)
            .clickable(role = Role.RadioButton, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(24.dp)) {
            drawCircle(
                color = if (selected) c.accent else c.controlBorder,
                style = Stroke(width = 2.dp.toPx()),
            )
            if (selected) {
                drawCircle(
                    color = c.accent,
                    radius = 6.dp.toPx(),
                )
            }
        }
    }
}

@Composable
fun HoloDialog(
    title: String,
    onDismissRequest: () -> Unit,
    negativeText: String,
    onNegative: () -> Unit,
    positiveText: String? = null,
    onPositive: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = HoloTheme.colors
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .fillMaxWidth()
                .background(c.actionBar)
                .border(1.dp, c.dialogBorder),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                BasicText(
                    text = title,
                    modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 12.dp),
                    style = TextStyle(
                        fontFamily = HoloFonts.Roboto,
                        fontWeight = FontWeight.Normal,
                        fontSize = 20.sp,
                        lineHeight = 26.sp,
                        color = c.accent,
                    ),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(c.accent),
                )
            }
            content()
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(c.dividerStrong),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                HoloDialogButton(
                    text = negativeText,
                    color = c.textStrong,
                    onClick = onNegative,
                    modifier = Modifier.weight(1f),
                )
                if (positiveText != null && onPositive != null) {
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(c.dividerStrong),
                    )
                    HoloDialogButton(
                        text = positiveText,
                        color = c.textStrong,
                        onClick = onPositive,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun HoloDialogButton(
    text: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = text.uppercase(),
            style = TextStyle(
                fontFamily = HoloFonts.Roboto,
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp,
                letterSpacing = 0.84.sp,
                color = color,
            ),
        )
    }
}

@Composable
fun HoloDoneBar(
    onCancel: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = HoloTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(c.actionBar),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable(role = Role.Button, onClick = onCancel),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    text = stringResource(R.string.done_bar_cancel),
                    style = TextStyle(
                        fontFamily = HoloFonts.Roboto,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp,
                        letterSpacing = 0.84.sp,
                        color = c.textStrong,
                    ),
                )
            }
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .padding(vertical = 10.dp)
                    .background(c.dialogBorder),
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable(role = Role.Button, onClick = onDone),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    text = stringResource(R.string.done_bar_done),
                    style = TextStyle(
                        fontFamily = HoloFonts.Roboto,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp,
                        letterSpacing = 0.84.sp,
                        color = c.accent,
                    ),
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(c.accent),
        )
    }
}

@Composable
fun HoloBottomBar(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    val c = HoloTheme.colors
    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(c.actionBarEdge),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(70.dp)
                .background(c.actionBar),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

@Composable
fun HoloPreferenceRow(
    title: String,
    summary: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    val c = HoloTheme.colors
    val minHeight: Dp = if (summary != null) 72.dp else 56.dp
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = minHeight)
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                BasicText(
                    text = title,
                    style = TextStyle(
                        fontFamily = HoloFonts.Roboto,
                        fontWeight = FontWeight.Normal,
                        fontSize = 17.sp,
                        lineHeight = 22.sp,
                        color = c.text,
                    ),
                )
                if (summary != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    BasicText(
                        text = summary,
                        style = TextStyle(
                            fontFamily = HoloFonts.Roboto,
                            fontWeight = FontWeight.Normal,
                            fontSize = 13.5.sp,
                            lineHeight = 18.sp,
                            color = c.secondaryText,
                        ),
                    )
                }
            }
            if (trailing != null) {
                Spacer(modifier = Modifier.width(12.dp))
                trailing()
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(c.divider),
        )
    }
}

@Composable
fun HoloSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = HoloTheme.colors
    var widthPx by remember { mutableFloatStateOf(1f) }
    val clamped = value.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(32.dp)
            .onSizeChanged { widthPx = it.width.coerceAtLeast(1).toFloat() }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    onValueChange((offset.x / widthPx).coerceIn(0f, 1f))
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    onValueChange((change.position.x / widthPx).coerceIn(0f, 1f))
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp),
        ) {
            drawLine(
                color = c.dividerStrong,
                start = Offset(0f, center.y),
                end = Offset(size.width, center.y),
                strokeWidth = 3.dp.toPx(),
            )
            drawLine(
                color = c.accent,
                start = Offset(0f, center.y),
                end = Offset(size.width * clamped, center.y),
                strokeWidth = 3.dp.toPx(),
            )
        }
        Box(
            modifier = Modifier
                .offset { IntOffset(((widthPx - 16.dp.toPx()) * clamped).roundToInt(), 0) }
                .size(width = 16.dp, height = 22.dp)
                .background(c.accent)
                .border(1.dp, c.textOnGreen),
        )
    }
}

@Composable
fun HoloUndoBar(
    message: String,
    onUndo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = HoloTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .height(IntrinsicSize.Min)
            .background(Color(0xFF2B2B2B))
            .border(1.dp, Color(0xFF424242))
            .padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            text = message,
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 14.dp),
            style = TextStyle(
                fontFamily = HoloFonts.Roboto,
                fontWeight = FontWeight.Normal,
                fontSize = 14.sp,
                color = Color.White,
            ),
        )
        Box(
            modifier = Modifier
                .width(1.dp)
                .fillMaxHeight()
                .padding(vertical = 10.dp)
                .background(Color(0xFF555555)),
        )
        Box(
            modifier = Modifier
                .clickable(role = Role.Button, onClick = onUndo)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            BasicText(
                text = stringResource(R.string.undo_action),
                style = TextStyle(
                    fontFamily = HoloFonts.Roboto,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    letterSpacing = 0.8.sp,
                    color = c.accent,
                ),
            )
        }
    }
}
