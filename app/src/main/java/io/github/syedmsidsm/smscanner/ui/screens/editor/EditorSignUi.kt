package io.github.syedmsidsm.smscanner.ui.screens.editor

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import io.github.syedmsidsm.smscanner.R
import io.github.syedmsidsm.smscanner.domain.editor.SignatureStore
import io.github.syedmsidsm.smscanner.ui.holo.HoloCheckbox
import io.github.syedmsidsm.smscanner.ui.holo.HoloDialog
import io.github.syedmsidsm.smscanner.ui.holo.HoloFonts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private val SignGreen = Color(0xFF33D69B)
private val SignPanelBg = Color(0xFF161616)
private val SignBarBg = Color(0xFF1C1C1C)
private val SignBorder = Color(0xFF2A2A2A)

/**
 * Block 15.3 Sign bottom panel (Page editor board 5):
 * Saved signatures (up to 5), dashed "+ NEW" tile, Black/Blue ink selector, and drag/resize hint.
 */
@Composable
fun EditorSignPanel(
    savedFiles: List<File>,
    activeInkArgb: Long,
    onSelectInk: (Long) -> Unit,
    onPlaceSignature: (File) -> Unit,
    onNewSignature: () -> Unit,
    onDeleteSignature: ((File) -> Unit)? = null,
) {
    val thumbMap = remember { mutableStateMapOf<String, Bitmap>() }
    var pendingDeleteFile by remember { mutableStateOf<File?>(null) }
    val placeSigCd = stringResource(R.string.editor_sign_place_cd)
    val deleteSigCd = stringResource(R.string.editor_sign_delete_cd)
    val newSigCd = stringResource(R.string.editor_sign_new_cd)

    LaunchedEffect(savedFiles) {
        val activePaths = savedFiles.mapTo(hashSetOf()) { it.absolutePath }
        thumbMap.keys.toList().filterNot { it in activePaths }.forEach { thumbMap.remove(it) }
        for (f in savedFiles) {
            if (thumbMap.containsKey(f.absolutePath)) continue
            val bmp = withContext(Dispatchers.IO) {
                BitmapFactory.decodeFile(f.absolutePath)
            }
            if (bmp != null) thumbMap[f.absolutePath] = bmp
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(SignPanelBg)
            .border(1.dp, SignBorder)
            .padding(bottom = 4.dp),
    ) {
        BasicText(
            text = stringResource(R.string.editor_sign_yours),
            modifier = Modifier.padding(start = 16.dp, top = 11.dp, bottom = 8.dp),
            style = TextStyle(
                fontFamily = HoloFonts.Roboto,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                letterSpacing = 0.9.sp,
                color = Color(0xFFA8A8A8),
            ),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (file in savedFiles) {
                val bmp = thumbMap[file.absolutePath]
                Box(
                    modifier = Modifier.size(width = 118.dp, height = 60.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .size(width = 112.dp, height = 54.dp)
                            .background(Color.White)
                            .border(2.dp, Color(0xFF3A3A3A))
                            .semantics { contentDescription = placeSigCd }
                            .clickable(role = Role.Button) { onPlaceSignature(file) }
                            .padding(5.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                colorFilter = ColorFilter.tint(Color(activeInkArgb.toInt())),
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                    if (onDeleteSignature != null) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF1C1C1C))
                                .border(1.2.dp, Color(0xFFEF5350), CircleShape)
                                .semantics { contentDescription = deleteSigCd }
                                .clickable(role = Role.Button) { pendingDeleteFile = file },
                            contentAlignment = Alignment.Center,
                        ) {
                            BasicText(
                                text = "✕",
                                style = TextStyle(
                                    fontFamily = HoloFonts.Roboto,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = Color(0xFFEF5350),
                                ),
                            )
                        }
                    }
                }
            }
            Box(
                modifier = Modifier
                    .size(width = 96.dp, height = 54.dp)
                    .semantics { contentDescription = newSigCd }
                    .clickable(role = Role.Button, onClick = onNewSignature),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(
                        color = Color(0xFF6A6A6A),
                        style = Stroke(
                            width = 1.5.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f)),
                        ),
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    BasicText("+", style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = SignGreen))
                    BasicText(
                        text = stringResource(R.string.editor_sign_new),
                        style = TextStyle(
                            fontFamily = HoloFonts.Roboto,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                            letterSpacing = 0.7.sp,
                            color = Color.White,
                        ),
                    )
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BasicText(
                text = stringResource(R.string.editor_sign_ink),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.sp, color = Color(0xFFE6E6E6)),
            )
            InkSwatchBox(
                color = Color(SignatureStore.INK_BLACK.toInt()),
                selected = activeInkArgb == SignatureStore.INK_BLACK,
                contentDesc = stringResource(R.string.editor_sign_ink_black),
                onClick = { onSelectInk(SignatureStore.INK_BLACK) },
            )
            InkSwatchBox(
                color = Color(SignatureStore.INK_BLUE.toInt()),
                selected = activeInkArgb == SignatureStore.INK_BLUE,
                contentDesc = stringResource(R.string.editor_sign_ink_blue),
                onClick = { onSelectInk(SignatureStore.INK_BLUE) },
            )
            HueGradientColorBar(
                selectedColorArgb = activeInkArgb,
                isHighlighter = false,
                onColorChange = onSelectInk,
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp),
            )
        }
    }

    val delTarget = pendingDeleteFile
    if (delTarget != null && onDeleteSignature != null) {
        HoloDialog(
            title = stringResource(R.string.editor_sign_delete_title),
            onDismissRequest = { pendingDeleteFile = null },
            negativeText = stringResource(R.string.dialog_cancel),
            onNegative = { pendingDeleteFile = null },
            positiveText = stringResource(R.string.editor_pages_delete),
            onPositive = {
                pendingDeleteFile = null
                thumbMap.remove(delTarget.absolutePath)
                onDeleteSignature(delTarget)
            },
        ) {
            BasicText(
                text = stringResource(R.string.editor_sign_delete_body),
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.sp, lineHeight = 21.sp, color = Color(0xFFF2F2F2)),
            )
        }
    }
}

/**
 * Block 15.3 New-signature pad (Page editor board 6):
 * Sign above the line, Black/Blue ink, CLEAR, "Save for next time" (up to 5), transparent PNG output.
 */
@Composable
fun NewSignaturePadOverlay(
    initialInkArgb: Long,
    onCancel: () -> Unit,
    onConfirm: (strokes: List<List<Pair<Float, Float>>>, inkArgb: Long, saveForNextTime: Boolean) -> Unit,
) {
    var inkArgb by remember { mutableStateOf(initialInkArgb) }
    var saveForNextTime by remember { mutableStateOf(true) }
    val strokes = remember { mutableStateListOf<List<Pair<Float, Float>>>() }
    var activeStroke by remember { mutableStateOf<List<Pair<Float, Float>>>(emptyList()) }

    val hasInk = strokes.isNotEmpty() || activeStroke.isNotEmpty()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0C0C0C)),
    ) {
        // Top CANCEL | DONE bar (Board 6)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .background(SignBarBg),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable(role = Role.Button, onClick = onCancel),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicText(
                    text = "✕  ${stringResource(R.string.editor_cancel)}",
                    style = TextStyle(
                        fontFamily = HoloFonts.Roboto,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp,
                        letterSpacing = 0.8.sp,
                        color = Color.White,
                    ),
                )
            }
            Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(Color(0xFF3A3A3A)))
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable(enabled = hasInk, role = Role.Button) {
                        val all = strokes.toList() + if (activeStroke.isNotEmpty()) listOf(activeStroke) else emptyList()
                        if (all.isNotEmpty()) {
                            onConfirm(all, inkArgb, saveForNextTime)
                        }
                    },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicText(
                    text = "✓  ",
                    style = TextStyle(
                        fontFamily = HoloFonts.Roboto,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = if (hasInk) SignGreen else Color(0xFF555555),
                    ),
                )
                BasicText(
                    text = stringResource(R.string.editor_done),
                    style = TextStyle(
                        fontFamily = HoloFonts.Roboto,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp,
                        letterSpacing = 0.8.sp,
                        color = if (hasInk) Color.White else Color(0xFF666666),
                    ),
                )
            }
        }
        Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(SignGreen))

        BasicText(
            text = stringResource(R.string.editor_sign_pad_hint),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.sp, color = Color(0xFFA8A8A8)),
        )

        // White drawing pad with baseline
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(260.dp)
                .background(Color.White)
                .pointerInput(Unit) {
                    detectTapGestures { pos ->
                        strokes.add(listOf(pos.x to pos.y))
                    }
                }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { start ->
                            activeStroke = listOf(start.x to start.y)
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            activeStroke = activeStroke + (change.position.x to change.position.y)
                        },
                        onDragEnd = {
                            if (activeStroke.isNotEmpty()) {
                                strokes.add(activeStroke)
                                activeStroke = emptyList()
                            }
                        },
                        onDragCancel = {
                            if (activeStroke.isNotEmpty()) {
                                strokes.add(activeStroke)
                                activeStroke = emptyList()
                            }
                        },
                    )
                },
        ) {
            // Signature baseline & × mark
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 20.dp, end = 20.dp, bottom = 38.dp)
                    .fillMaxWidth(),
            ) {
                BasicText(
                    text = "×",
                    modifier = Modifier.padding(bottom = 4.dp),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 18.sp, color = Color(0xFF9E9E9E)),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Color(0xFFBDBDBD)),
                )
            }
            // Live finger strokes
            Canvas(modifier = Modifier.fillMaxSize()) {
                val inkColor = Color(inkArgb.toInt())
                val strokeStyle = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                val all = strokes + if (activeStroke.isNotEmpty()) listOf(activeStroke) else emptyList()
                for (pts in all) {
                    if (pts.isEmpty()) continue
                    if (pts.size == 1) {
                        drawCircle(inkColor, 1.8.dp.toPx(), Offset(pts[0].first, pts[0].second))
                    } else {
                        val path = Path().apply {
                            moveTo(pts[0].first, pts[0].second)
                            for (i in 1 until pts.size) {
                                val p = pts[i - 1]
                                val c = pts[i]
                                quadraticTo(p.first, p.second, (p.first + c.first) * 0.5f, (p.second + c.second) * 0.5f)
                            }
                            lineTo(pts.last().first, pts.last().second)
                        }
                        drawPath(path, inkColor, style = strokeStyle)
                    }
                }
            }
        }

        // Ink (Black, Blue + full HSV spectrum) & CLEAR row (Board 6)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(start = 16.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BasicText(
                text = stringResource(R.string.editor_sign_ink),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.sp, color = Color(0xFFE6E6E6)),
            )
            InkSwatchBox(
                color = Color(SignatureStore.INK_BLACK.toInt()),
                selected = inkArgb == SignatureStore.INK_BLACK,
                contentDesc = stringResource(R.string.editor_sign_ink_black),
                onClick = { inkArgb = SignatureStore.INK_BLACK },
            )
            InkSwatchBox(
                color = Color(SignatureStore.INK_BLUE.toInt()),
                selected = inkArgb == SignatureStore.INK_BLUE,
                contentDesc = stringResource(R.string.editor_sign_ink_blue),
                onClick = { inkArgb = SignatureStore.INK_BLUE },
            )
            HueGradientColorBar(
                selectedColorArgb = inkArgb,
                isHighlighter = false,
                onColorChange = { inkArgb = it },
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp),
            )
            Box(
                modifier = Modifier
                    .height(44.dp)
                    .clickable(enabled = hasInk, role = Role.Button) {
                        strokes.clear()
                        activeStroke = emptyList()
                    }
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    text = stringResource(R.string.editor_sign_clear),
                    style = TextStyle(
                        fontFamily = HoloFonts.Roboto,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp,
                        letterSpacing = 0.7.sp,
                        color = if (hasInk) Color.White else Color(0xFF555555),
                    ),
                )
            }
        }

        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF222222)))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Checkbox) { saveForNextTime = !saveForNextTime }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                BasicText(
                    text = stringResource(R.string.editor_sign_save_next),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 17.sp, color = Color(0xFFF2F2F2)),
                )
                Spacer(modifier = Modifier.height(2.dp))
                BasicText(
                    text = stringResource(R.string.editor_sign_save_next_sub),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, color = Color(0xFFA8A8A8)),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            HoloCheckbox(
                checked = saveForNextTime,
                onCheckedChange = { saveForNextTime = it },
            )
        }
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF222222)))
    }
}

@Composable
private fun InkSwatchBox(
    color: Color,
    selected: Boolean,
    contentDesc: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .border(if (selected) 2.dp else 1.dp, if (selected) SignGreen else Color(0xFF4A4A4A))
            .padding(3.dp)
            .background(color)
            .semantics { contentDescription = contentDesc }
            .clickable(role = Role.Button, onClick = onClick),
    )
}
