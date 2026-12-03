package io.github.syedmsidsm.smscanner.ui.screens.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.syedmsidsm.smscanner.R
import io.github.syedmsidsm.smscanner.ui.holo.HoloCheckbox
import io.github.syedmsidsm.smscanner.ui.holo.HoloFonts
import kotlin.math.roundToInt

private val AnnotGreen = Color(0xFF33D69B)
private val AnnotPanelBg = Color(0xFF161616)
private val AnnotBorder = Color(0xFF2A2A2A)

enum class DrawMode { PEN, HIGHLIGHTER, ERASER }

object EditorPalette {
    val TEXT_INKS = listOf(
        0xFF111111L, // Black
        0xFF1F3A93L, // Blue
        0xFFC62828L, // Red
        0xFF1B7F4CL, // Green
    )
    val HIGHLIGHT_COLORS = listOf(
        0xFFFFD600L, // Yellow
        0xFF7CE0B5L, // Green
        0xFFFF8FB1L, // Pink
        0xFF8FB8FFL, // Blue
    )
}

fun editorScriptFontFamily(text: String): FontFamily {
    var hasUrdu = false
    var hasArabic = false
    var hasKannada = false
    for (ch in text) {
        val code = ch.code
        if (code in 0x0C80..0x0CFF) hasKannada = true
        if (code == 0x0679 || code == 0x0688 || code == 0x0691 || code == 0x06BA || code == 0x06BE || code == 0x06C1 || code == 0x06D2) {
            hasUrdu = true
        }
        if (code in 0x0600..0x06FF || code in 0x0750..0x077F) hasArabic = true
    }
    return when {
        hasUrdu -> HoloFonts.NotoUrdu
        hasArabic -> HoloFonts.NotoArabic
        hasKannada -> HoloFonts.NotoKannada
        else -> HoloFonts.Roboto
    }
}

/**
 * Block 15.4 Text panel (Page editor board 7):
 * Text input (auto LTR/RTL + script font), Size slider (6..36), 4 ink colours, "White box behind the text".
 */
@Composable
fun EditorTextPanel(
    text: String,
    fontSizeSp: Int,
    inkArgb: Long,
    whiteBox: Boolean,
    onTextChange: (String) -> Unit,
    onSizeChange: (Int) -> Unit,
    onInkChange: (Long) -> Unit,
    onWhiteBoxChange: (Boolean) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(AnnotPanelBg)
            .border(1.dp, AnnotBorder)
            .padding(bottom = 6.dp),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            BasicText(
                text = stringResource(R.string.editor_text_label),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.sp, color = Color(0xFFA8A8A8)),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 4.dp),
            ) {
                if (text.isEmpty()) {
                    BasicText(
                        text = stringResource(R.string.editor_text_hint),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, color = Color(0xFF666666)),
                    )
                }
                BasicTextField(
                    value = text,
                    onValueChange = onTextChange,
                    singleLine = true,
                    cursorBrush = SolidColor(AnnotGreen),
                    textStyle = TextStyle(
                        fontFamily = editorScriptFontFamily(text),
                        fontSize = 16.sp,
                        color = Color(0xFFF2F2F2),
                        textDirection = TextDirection.Content,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(AnnotGreen))
        }

        AnnotSliderRow(
            label = stringResource(R.string.editor_size_label),
            value = fontSizeSp,
            min = 6,
            max = 36,
            valueText = "$fontSizeSp",
            onValueChange = onSizeChange,
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BasicText(
                text = stringResource(R.string.editor_sign_ink),
                modifier = Modifier.width(36.dp),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.sp, color = Color(0xFFE6E6E6)),
            )
            // Active colour preview swatch
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .border(2.dp, AnnotGreen)
                    .padding(2.dp)
                    .background(Color(inkArgb.toInt())),
            )
            // Quick Black chip
            AnnotColorSwatch(
                color = Color(0xFF111111),
                selected = inkArgb == 0xFF111111L,
                onClick = { onInkChange(0xFF111111L) },
            )
            // Full-spectrum rainbow gradient picker (tap or drag for any colour)
            HueGradientColorBar(
                selectedColorArgb = inkArgb,
                isHighlighter = false,
                onColorChange = onInkChange,
                modifier = Modifier
                    .weight(1f)
                    .height(30.dp),
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .clickable(role = Role.Checkbox) { onWhiteBoxChange(!whiteBox) }
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HoloCheckbox(checked = whiteBox, onCheckedChange = onWhiteBoxChange)
            Spacer(modifier = Modifier.width(12.dp))
            BasicText(
                text = stringResource(R.string.editor_text_white_box),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.sp, color = Color(0xFFE6E6E6)),
            )
        }
    }
}

/**
 * Block 15.5 Draw panel (Page editor board 8):
 * PEN | HIGHLIGHTER | ERASER tabs, 4 colours, Size slider (1..20).
 */
@Composable
fun EditorDrawPanel(
    mode: DrawMode,
    colorArgb: Long,
    sizeDp: Int,
    onModeChange: (DrawMode) -> Unit,
    onColorChange: (Long) -> Unit,
    onSizeChange: (Int) -> Unit,
) {
    val swatches = if (mode == DrawMode.HIGHLIGHTER) EditorPalette.HIGHLIGHT_COLORS else EditorPalette.TEXT_INKS
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(AnnotPanelBg)
            .border(1.dp, AnnotBorder)
            .padding(bottom = 6.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp),
        ) {
            AnnotModeTab(
                label = stringResource(R.string.editor_draw_pen),
                active = mode == DrawMode.PEN,
                modifier = Modifier.weight(1f),
                onClick = { onModeChange(DrawMode.PEN) },
            )
            AnnotModeTab(
                label = stringResource(R.string.editor_draw_highlighter),
                active = mode == DrawMode.HIGHLIGHTER,
                modifier = Modifier.weight(1f),
                onClick = { onModeChange(DrawMode.HIGHLIGHTER) },
            )
            AnnotModeTab(
                label = stringResource(R.string.editor_draw_eraser),
                active = mode == DrawMode.ERASER,
                modifier = Modifier.weight(1f),
                onClick = { onModeChange(DrawMode.ERASER) },
            )
        }
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(AnnotBorder))

        if (mode != DrawMode.ERASER) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Active colour preview swatch
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .border(2.dp, AnnotGreen)
                        .padding(2.dp)
                        .background(Color(colorArgb.toInt())),
                )
                // Quick Black chip for Pen mode
                if (mode == DrawMode.PEN) {
                    AnnotColorSwatch(
                        color = Color(0xFF111111),
                        selected = colorArgb == 0xFF111111L,
                        onClick = { onColorChange(0xFF111111L) },
                    )
                }
                // Full-spectrum rainbow gradient picker (tap or drag for any colour)
                HueGradientColorBar(
                    selectedColorArgb = colorArgb,
                    isHighlighter = mode == DrawMode.HIGHLIGHTER,
                    onColorChange = onColorChange,
                    modifier = Modifier
                        .weight(1f)
                        .height(30.dp),
                )
            }
        } else {
            BasicText(
                text = stringResource(R.string.editor_draw_eraser_hint),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, color = Color(0xFFA8A8A8)),
            )
        }

        AnnotSliderRow(
            label = stringResource(R.string.editor_size_label),
            value = sizeDp,
            min = 1,
            max = 20,
            valueText = "$sizeDp",
            onValueChange = onSizeChange,
        )
    }
}

/**
 * Block 15.6 Watermark panel (Page editor board 9):
 * Watermark text, Strength % (0..100), DIAGONAL | STRAIGHT, "All N pages".
 */
@Composable
fun EditorWatermarkPanel(
    text: String,
    strengthPct: Int,
    diagonal: Boolean,
    allPages: Boolean,
    pageCount: Int,
    onTextChange: (String) -> Unit,
    onStrengthChange: (Int) -> Unit,
    onDiagonalChange: (Boolean) -> Unit,
    onAllPagesChange: (Boolean) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(AnnotPanelBg)
            .border(1.dp, AnnotBorder)
            .padding(bottom = 4.dp),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            BasicText(
                text = stringResource(R.string.editor_watermark_label),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.sp, color = Color(0xFFA8A8A8)),
            )
            Box(modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 4.dp)) {
                if (text.isEmpty()) {
                    BasicText(
                        text = stringResource(R.string.editor_watermark_hint),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, color = Color(0xFF666666)),
                    )
                }
                BasicTextField(
                    value = text,
                    onValueChange = onTextChange,
                    singleLine = true,
                    cursorBrush = SolidColor(AnnotGreen),
                    textStyle = TextStyle(
                        fontFamily = editorScriptFontFamily(text),
                        fontSize = 16.sp,
                        color = Color(0xFFF2F2F2),
                        textDirection = TextDirection.Content,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(AnnotGreen))
        }

        AnnotSliderRow(
            label = stringResource(R.string.editor_watermark_strength),
            value = strengthPct,
            min = 0,
            max = 100,
            valueText = "$strengthPct%",
            onValueChange = onStrengthChange,
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(40.dp),
        ) {
            AnnotModeTab(
                label = stringResource(R.string.editor_watermark_diagonal),
                active = diagonal,
                modifier = Modifier.weight(1f),
                onClick = { onDiagonalChange(true) },
            )
            AnnotModeTab(
                label = stringResource(R.string.editor_watermark_straight),
                active = !diagonal,
                modifier = Modifier.weight(1f),
                onClick = { onDiagonalChange(false) },
            )
        }
        Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(1.dp).background(AnnotBorder))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clickable(role = Role.Checkbox) { onAllPagesChange(!allPages) }
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HoloCheckbox(checked = allPages, onCheckedChange = onAllPagesChange)
            Spacer(modifier = Modifier.width(12.dp))
            BasicText(
                text = if (pageCount > 1) {
                    stringResource(R.string.editor_watermark_all_pages_n, pageCount)
                } else {
                    stringResource(R.string.editor_watermark_all_pages)
                },
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.sp, color = Color(0xFFE6E6E6)),
            )
        }
    }
}

@Composable
private fun AnnotModeTab(
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .height(44.dp)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = label,
            style = TextStyle(
                fontFamily = HoloFonts.Roboto,
                fontWeight = FontWeight.Medium,
                fontSize = 12.5.sp,
                letterSpacing = 0.7.sp,
                color = if (active) AnnotGreen else Color(0xFFE6E6E6),
            ),
        )
        if (active) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 20.dp)
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(AnnotGreen),
            )
        }
    }
}

@Composable
internal fun HueGradientColorBar(
    selectedColorArgb: Long,
    isHighlighter: Boolean,
    onColorChange: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(selectedColorArgb.toInt(), hsv)
    val selectedFrac = (hsv[0] / 360f).coerceIn(0f, 1f)
    val sat = if (isHighlighter) 0.72f else 0.92f
    val value = if (isHighlighter) 1.0f else 0.86f
    val spectrumColors = listOf(
        Color(0xFFFF0000),
        Color(0xFFFF8800),
        Color(0xFFFFFF00),
        Color(0xFF00DD44),
        Color(0xFF00CCFF),
        Color(0xFF2244FF),
        Color(0xFF9922FF),
        Color(0xFFFF22AA),
        Color(0xFFFF0000),
    )

    fun pickAtFraction(frac: Float) {
        val hue = (frac.coerceIn(0f, 1f) * 359f)
        val argb = android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, value)).toLong() and 0xFFFFFFFFL
        onColorChange(argb)
    }

    Box(
        modifier = modifier
            .pointerInput(isHighlighter) {
                detectTapGestures { tap ->
                    pickAtFraction(tap.x / size.width.toFloat())
                }
            }
            .pointerInput(isHighlighter) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    pickAtFraction(change.position.x / size.width.toFloat())
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val barTop = size.height * 0.22f
            val barH = size.height * 0.56f
            drawRect(
                brush = Brush.horizontalGradient(spectrumColors),
                topLeft = Offset(0f, barTop),
                size = androidx.compose.ui.geometry.Size(size.width, barH),
            )
            drawRect(
                color = Color(0xFF4A4A4A),
                topLeft = Offset(0f, barTop),
                size = androidx.compose.ui.geometry.Size(size.width, barH),
                style = Stroke(width = 1.dp.toPx()),
            )
            val tx = selectedFrac * size.width
            val cy = size.height / 2f
            drawCircle(Color(selectedColorArgb.toInt()), 9.dp.toPx(), Offset(tx, cy))
            drawCircle(Color.White, 9.dp.toPx(), Offset(tx, cy), style = Stroke(width = 2.dp.toPx()))
        }
    }
}

@Composable
private fun AnnotColorSwatch(
    color: Color,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val cd = stringResource(R.string.editor_draw_colour)
    Box(
        modifier = Modifier
            .size(32.dp)
            .border(if (selected) 2.dp else 1.dp, if (selected) AnnotGreen else Color(0xFF4A4A4A))
            .padding(3.dp)
            .background(color)
            .semantics { contentDescription = cd }
            .clickable(role = Role.Button, onClick = onClick),
    )
}

@Composable
private fun AnnotSliderRow(
    label: String,
    value: Int,
    min: Int,
    max: Int,
    valueText: String,
    onValueChange: (Int) -> Unit,
) {
    val span = (max - min).coerceAtLeast(1).toFloat()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            text = label,
            modifier = Modifier.width(68.dp),
            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.sp, color = Color(0xFFE6E6E6)),
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(32.dp)
                .pointerInput(min, max) {
                    detectTapGestures { tap ->
                        val frac = (tap.x / size.width.toFloat()).coerceIn(0f, 1f)
                        onValueChange((min + frac * span).roundToInt().coerceIn(min, max))
                    }
                }
                .pointerInput(min, max) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        val frac = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                        onValueChange((min + frac * span).roundToInt().coerceIn(min, max))
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            val frac = ((value - min) / span).coerceIn(0f, 1f)
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cy = size.height / 2f
                val tx = frac * size.width
                drawLine(Color(0xFF4A4A4A), Offset(0f, cy), Offset(size.width, cy), strokeWidth = 2.dp.toPx())
                drawLine(AnnotGreen, Offset(0f, cy), Offset(tx, cy), strokeWidth = 2.dp.toPx())
                drawCircle(AnnotGreen.copy(alpha = 0.22f), 13.dp.toPx(), Offset(tx, cy))
                drawCircle(AnnotGreen, 8.dp.toPx(), Offset(tx, cy))
            }
        }
        BasicText(
            text = valueText,
            modifier = Modifier.width(38.dp),
            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, color = Color(0xFFA8A8A8), textAlign = TextAlign.End),
        )
    }
}
