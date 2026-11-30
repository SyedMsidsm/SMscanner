package io.github.syedmsidsm.smscanner.ui.screens.crop

import android.app.Activity
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.syedmsidsm.smscanner.R
import io.github.syedmsidsm.smscanner.data.files.ScanSession
import io.github.syedmsidsm.smscanner.data.files.ScanSessionPage
import io.github.syedmsidsm.smscanner.data.files.ScanSessionStore
import io.github.syedmsidsm.smscanner.data.settings.CropScreenMode
import io.github.syedmsidsm.smscanner.domain.scan.CropGeometry
import io.github.syedmsidsm.smscanner.domain.scan.CropHandle
import io.github.syedmsidsm.smscanner.domain.scan.ImageOrientation
import io.github.syedmsidsm.smscanner.domain.scan.PerspectiveWarper
import io.github.syedmsidsm.smscanner.domain.scan.Quad
import io.github.syedmsidsm.smscanner.ui.holo.HoloDialog
import io.github.syedmsidsm.smscanner.ui.holo.HoloFonts
import io.github.syedmsidsm.smscanner.ui.holo.HoloTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt

private val CropGreen = Color(0xFF1DB97F)
private val CropContinueBg = Color(0xFF0F7A55)
private val CropErrorRed = Color(0xFFEF5350)

/**
 * Full-screen Crop editor matching docs/design/03-crop boards 1–6 and SPEC Block 4.
 */
@Composable
fun CropScreen(
    sessionId: String,
    pageId: String,
    cropScreenMode: CropScreenMode,
    scanSessionStore: ScanSessionStore,
    onRetakeOrDiscard: () -> Unit,
    onContinue: (openReview: Boolean) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    DisposableEffect(Unit) {
        val activity = context as? Activity
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    var session by remember { mutableStateOf<ScanSession?>(null) }
    var page by remember { mutableStateOf<ScanSessionPage?>(null) }
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var detectedQuad by remember { mutableStateOf<Quad?>(null) }
    var currentQuad by remember { mutableStateOf(CropGeometry.FULL_PHOTO_QUAD) }
    var autoCropOn by remember { mutableStateOf(true) }
    var activeHandle by remember { mutableStateOf<CropHandle?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }

    // Top pill message (fades after 3s unless corners are crossed)
    val msgUnsure = stringResource(R.string.crop_msg_unsure)
    val msgNoPage = stringResource(R.string.crop_msg_no_page)
    val msgAutoOff = stringResource(R.string.crop_msg_auto_off)
    val msgCrossed = stringResource(R.string.crop_msg_crossed)
    var transientMessage by remember { mutableStateOf<String?>(null) }
    var messageSeq by remember { mutableLongStateOf(0L) }

    fun showTransient(msg: String) {
        transientMessage = msg
        messageSeq = System.currentTimeMillis()
    }

    LaunchedEffect(messageSeq) {
        if (transientMessage != null) {
            delay(3000)
            transientMessage = null
        }
    }

    LaunchedEffect(sessionId, pageId) {
        val loaded = withContext(Dispatchers.IO) { scanSessionStore.loadSession(sessionId) }
        val target = loaded?.pages?.firstOrNull { it.id == pageId }
        session = loaded
        page = target
        if (loaded != null && target != null) {
            val file = scanSessionStore.pageFile(loaded.sessionId, target.fileName)
            val bmp = withContext(Dispatchers.IO) { ImageOrientation.decodeThumbnail(file, 1440) }
            bitmap = bmp
            val found = CropGeometry.fromNormalizedList(target.corners)
            detectedQuad = found
            if (found != null) {
                currentQuad = found
                autoCropOn = !CropGeometry.isFullPhoto(found)
                if (target.unsure) showTransient(msgUnsure)
            } else {
                currentQuad = CropGeometry.FULL_PHOTO_QUAD
                autoCropOn = false
                showTransient(msgNoPage)
            }
        }
    }

    val isCrossed = CropGeometry.isCrossedOrInvalid(currentQuad)
    val outlineColor = if (isCrossed) CropErrorRed else CropGreen
    val activeBanner = if (isCrossed) msgCrossed else transientMessage

    fun deleteThisPageAndExit() {
        val s = session
        scope.launch {
            if (s != null) {
                withContext(Dispatchers.IO) { scanSessionStore.removePage(s, pageId) }
            }
            onRetakeOrDiscard()
        }
    }

    BackHandler {
        showDiscardDialog = true
    }

    // Track fitted image rectangle inside the photo container so touch & draw coordinates are 1:1
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Spacer(modifier = Modifier.height(16.dp))

            // Full-bleed touch container so touches above/outside the top corners still grab cleanly
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .systemGestureExclusion()
                    .onSizeChanged { containerSize = it },
                contentAlignment = Alignment.Center,
            ) {
                val bmp = bitmap
                if (bmp != null && containerSize.width > 0 && containerSize.height > 0) {
                    val padH = with(density) { 24.dp.toPx() }
                    val padV = with(density) { 22.dp.toPx() }
                    val imgAspect = bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()
                    val availW = (containerSize.width.toFloat() - 2f * padH).coerceAtLeast(1f)
                    val availH = (containerSize.height.toFloat() - 2f * padV).coerceAtLeast(1f)
                    val availAspect = availW / availH
                    val dispW: Float
                    val dispH: Float
                    if (imgAspect > availAspect) {
                        dispW = availW
                        dispH = availW / imgAspect
                    } else {
                        dispH = availH
                        dispW = availH * imgAspect
                    }
                    val leftOff = (containerSize.width.toFloat() - dispW) * 0.5f
                    val topOff = (containerSize.height.toFloat() - dispH) * 0.5f

                    val hitRadiusPx = with(density) { 52.dp.toPx() }
                    val cornerPriorityPx = with(density) { 28.dp.toPx() }
                    val snapRadiusNorm = (with(density) { 8.dp.toPx() } / min(dispW, dispH).coerceAtLeast(1f))

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(bmp, containerSize, detectedQuad) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    val start = down.position
                                    val corners = listOf(CropHandle.TL, CropHandle.TR, CropHandle.BR, CropHandle.BL)
                                    var bestHandle: CropHandle? = null
                                    var bestDist = hitRadiusPx
                                    // Give corners priority when finger lands close to a corner
                                    for (h in corners) {
                                        val pt = CropGeometry.handlePoint(currentQuad, h)
                                        val d = hypot(start.x - (leftOff + pt.x * dispW), start.y - (topOff + pt.y * dispH))
                                        if (d < bestDist && d <= cornerPriorityPx) {
                                            bestDist = d
                                            bestHandle = h
                                        }
                                    }
                                    if (bestHandle == null) {
                                        for (h in CropHandle.entries) {
                                            val pt = CropGeometry.handlePoint(currentQuad, h)
                                            val d = hypot(start.x - (leftOff + pt.x * dispW), start.y - (topOff + pt.y * dispH))
                                            if (d < bestDist) {
                                                bestDist = d
                                                bestHandle = h
                                            }
                                        }
                                    }
                                    val grabbed = bestHandle ?: return@awaitEachGesture
                                    down.consume()
                                    activeHandle = grabbed
                                    val initPt = CropGeometry.handlePoint(currentQuad, grabbed)
                                    val grabOffX = start.x - (leftOff + initPt.x * dispW)
                                    val grabOffY = start.y - (topOff + initPt.y * dispH)
                                    var prevPos = start

                                    val completed = drag(down.id) { change ->
                                        change.consume()
                                        val pos = change.position
                                        if (grabbed in corners) {
                                            val nx = ((pos.x - grabOffX - leftOff) / dispW.coerceAtLeast(1f)).coerceIn(0f, 1f)
                                            val ny = ((pos.y - grabOffY - topOff) / dispH.coerceAtLeast(1f)).coerceIn(0f, 1f)
                                            val np = io.github.syedmsidsm.smscanner.domain.scan.QuadPoint(nx, ny)
                                            currentQuad = when (grabbed) {
                                                CropHandle.TL -> currentQuad.copy(tl = np)
                                                CropHandle.TR -> currentQuad.copy(tr = np)
                                                CropHandle.BR -> currentQuad.copy(br = np)
                                                CropHandle.BL -> currentQuad.copy(bl = np)
                                                else -> currentQuad
                                            }
                                        } else {
                                            val dx = (pos.x - prevPos.x) / dispW.coerceAtLeast(1f)
                                            val dy = (pos.y - prevPos.y) / dispH.coerceAtLeast(1f)
                                            currentQuad = CropGeometry.dragHandle(
                                                quad = currentQuad,
                                                handle = grabbed,
                                                deltaX = dx,
                                                deltaY = dy,
                                                snapTarget = null,
                                            )
                                        }
                                        prevPos = pos
                                        autoCropOn = !CropGeometry.isFullPhoto(currentQuad)
                                    }
                                    if (completed && detectedQuad != null) {
                                        currentQuad = CropGeometry.dragHandle(
                                            quad = currentQuad,
                                            handle = grabbed,
                                            deltaX = 0f,
                                            deltaY = 0f,
                                            snapTarget = detectedQuad,
                                            snapRadius = snapRadiusNorm,
                                        )
                                    }
                                    activeHandle = null
                                }
                            },
                    ) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 24.dp, vertical = 22.dp),
                        )

                        // Crop polygon & 8 handles
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            fun toPx(nx: Float, ny: Float) = Offset(leftOff + nx * dispW, topOff + ny * dispH)
                            val tl = toPx(currentQuad.tl.x, currentQuad.tl.y)
                            val tr = toPx(currentQuad.tr.x, currentQuad.tr.y)
                            val br = toPx(currentQuad.br.x, currentQuad.br.y)
                            val bl = toPx(currentQuad.bl.x, currentQuad.bl.y)

                            val path = Path().apply {
                                moveTo(tl.x, tl.y)
                                lineTo(tr.x, tr.y)
                                lineTo(br.x, br.y)
                                lineTo(bl.x, bl.y)
                                close()
                            }
                            drawPath(
                                path = path,
                                color = outlineColor,
                                style = Stroke(width = 3.dp.toPx(), join = StrokeJoin.Round),
                            )

                            val handleRadius = 10.dp.toPx()
                            val handleStroke = 2.5.dp.toPx()
                            for (h in CropHandle.entries) {
                                val pt = CropGeometry.handlePoint(currentQuad, h)
                                val center = toPx(pt.x, pt.y)
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.92f),
                                    radius = handleRadius,
                                    center = center,
                                )
                                drawCircle(
                                    color = outlineColor,
                                    radius = handleRadius,
                                    center = center,
                                    style = Stroke(width = handleStroke),
                                )
                            }
                        }

                        // 2.6x circular magnifier positioned away from finger while dragging (03 Crop board 2)
                        val dragging = activeHandle
                        if (dragging != null) {
                            val pt = CropGeometry.handlePoint(currentQuad, dragging)
                            val loupeAlignment = when {
                                pt.y < 0.35f && pt.x < 0.5f -> Alignment.BottomEnd
                                pt.y < 0.35f -> Alignment.BottomStart
                                pt.x < 0.5f -> Alignment.TopEnd
                                else -> Alignment.TopStart
                            }
                            val imgBmp = remember(bmp) { bmp.asImageBitmap() }
                            Box(
                                modifier = Modifier
                                    .align(loupeAlignment)
                                    .padding(14.dp)
                                    .size(108.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black)
                                    .border(2.5.dp, outlineColor, CircleShape),
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    // 2.6x zoom window centered on the handle in source bitmap coordinates
                                    val srcSide = (min(bmp.width, bmp.height) / 2.6f * 0.42f).roundToInt().coerceAtLeast(32)
                                    val cx = (pt.x * bmp.width).roundToInt()
                                    val cy = (pt.y * bmp.height).roundToInt()
                                    val srcLeft = (cx - srcSide / 2).coerceIn(0, (bmp.width - srcSide).coerceAtLeast(0))
                                    val srcTop = (cy - srcSide / 2).coerceIn(0, (bmp.height - srcSide).coerceAtLeast(0))
                                    val clampedW = min(srcSide, bmp.width - srcLeft).coerceAtLeast(1)
                                    val clampedH = min(srcSide, bmp.height - srcTop).coerceAtLeast(1)
                                    drawImage(
                                        image = imgBmp,
                                        srcOffset = IntOffset(srcLeft, srcTop),
                                        srcSize = IntSize(clampedW, clampedH),
                                        dstOffset = IntOffset.Zero,
                                        dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                                    )
                                    // Crosshair at center
                                    val midX = size.width * 0.5f
                                    val midY = size.height * 0.5f
                                    val arm = 12.dp.toPx()
                                    val sw = 1.8.dp.toPx()
                                    drawLine(outlineColor, Offset(midX - arm, midY), Offset(midX + arm, midY), sw)
                                    drawLine(outlineColor, Offset(midX, midY - arm), Offset(midX, midY + arm), sw)
                                }
                            }
                        }
                    }
                }

                // Top pill message (03 Crop boards 1, 3, 4, 5) — crossing warning stays visible even while dragging
                if (activeBanner != null && (isCrossed || activeHandle == null)) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 12.dp, start = 20.dp, end = 20.dp)
                            .background(
                                if (isCrossed) Color(0xDD4A1212) else Color(0xBD000000),
                                RoundedCornerShape(18.dp),
                            )
                            .padding(horizontal = 18.dp, vertical = 9.dp),
                    ) {
                        BasicText(
                            text = activeBanner,
                            style = TextStyle(
                                fontFamily = HoloFonts.Roboto,
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                                textAlign = TextAlign.Center,
                                color = Color.White,
                            ),
                        )
                    }
                }
            }

            // Helper line (03 Crop board 1)
            BasicText(
                text = stringResource(R.string.crop_helper_line),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 14.dp),
                style = TextStyle(
                    fontFamily = HoloFonts.Roboto,
                    fontSize = 14.5.sp,
                    lineHeight = 22.sp,
                    color = Color(0xFFE6E6E6),
                ),
            )

            // Bottom action row: Auto Crop · Retake · Continue (exact OKEN layout from Main.html)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 22.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                // Auto Crop radio-dot switch
                Row(
                    modifier = Modifier
                        .height(44.dp)
                        .clickable(role = Role.Switch) {
                            if (autoCropOn) {
                                autoCropOn = false
                                currentQuad = CropGeometry.FULL_PHOTO_QUAD
                                showTransient(msgAutoOff)
                            } else {
                                val found = detectedQuad
                                if (found != null) {
                                    autoCropOn = true
                                    currentQuad = found
                                } else {
                                    autoCropOn = false
                                    showTransient(msgNoPage)
                                }
                            }
                        }
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .border(2.dp, if (autoCropOn) CropGreen else Color(0xFF9E9E9E), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (autoCropOn) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(CropGreen),
                            )
                        }
                    }
                    BasicText(
                        text = stringResource(R.string.crop_auto_crop),
                        style = TextStyle(
                            fontFamily = HoloFonts.Roboto,
                            fontSize = 16.sp,
                            color = Color.White,
                        ),
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // Retake
                    Box(
                        modifier = Modifier
                            .height(44.dp)
                            .clickable(enabled = !isSaving, role = Role.Button) { deleteThisPageAndExit() }
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        BasicText(
                            text = stringResource(R.string.crop_retake),
                            style = TextStyle(
                                fontFamily = HoloFonts.Roboto,
                                fontWeight = FontWeight.Medium,
                                fontSize = 16.sp,
                                color = CropGreen,
                            ),
                        )
                    }

                    // Continue
                    val canContinue = !isCrossed && !isSaving && page != null
                    Box(
                        modifier = Modifier
                            .height(44.dp)
                            .width(116.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (canContinue) CropContinueBg else Color(0xFF2B2B2B))
                            .clickable(enabled = canContinue, role = Role.Button) {
                                val s = session ?: return@clickable
                                val p = page ?: return@clickable
                                isSaving = true
                                scope.launch {
                                    try {
                                        val origFile = scanSessionStore.pageFile(s.sessionId, p.fileName)
                                        val cropFile = scanSessionStore.croppedPageFile(s.sessionId, p.id)
                                        val warped = if (CropGeometry.isFullPhoto(currentQuad)) {
                                            withContext(Dispatchers.IO) {
                                                origFile.copyTo(cropFile, overwrite = true)
                                                true
                                            }
                                        } else {
                                            PerspectiveWarper.warpToFile(origFile, cropFile, currentQuad)
                                        }
                                        val updated = p.copy(
                                            corners = CropGeometry.toNormalizedList(currentQuad),
                                            unsure = false,
                                            croppedFileName = if (warped) cropFile.name else p.croppedFileName,
                                        )
                                        withContext(Dispatchers.IO) {
                                            scanSessionStore.updatePage(s, updated)
                                        }
                                        onContinue(cropScreenMode == CropScreenMode.AFTER_EVERY_PHOTO)
                                    } finally {
                                        isSaving = false
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        BasicText(
                            text = stringResource(R.string.crop_continue),
                            style = TextStyle(
                                fontFamily = HoloFonts.Roboto,
                                fontWeight = FontWeight.Medium,
                                fontSize = 17.sp,
                                color = if (canContinue) Color.White else Color(0xFF7A7A7A),
                            ),
                        )
                    }
                }
            }
        }

        // Back -> Discard this photo? dialog (03 Crop board 6)
        if (showDiscardDialog) {
            HoloDialog(
                title = stringResource(R.string.crop_discard_title),
                onDismissRequest = { showDiscardDialog = false },
                negativeText = stringResource(R.string.crop_discard_keep),
                onNegative = { showDiscardDialog = false },
                positiveText = stringResource(R.string.crop_discard_confirm),
                onPositive = {
                    showDiscardDialog = false
                    deleteThisPageAndExit()
                },
            ) {
                BasicText(
                    text = stringResource(R.string.crop_discard_body),
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                    style = TextStyle(
                        fontFamily = HoloFonts.Roboto,
                        fontSize = 15.sp,
                        lineHeight = 22.sp,
                        color = HoloTheme.colors.text,
                    ),
                )
            }
        }
    }
}
