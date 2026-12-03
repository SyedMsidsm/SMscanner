package io.github.syedmsidsm.smscanner.ui.screens.security

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.syedmsidsm.smscanner.R
import io.github.syedmsidsm.smscanner.di.AppContainer
import io.github.syedmsidsm.smscanner.domain.convertfrom.ConvertFromSource
import io.github.syedmsidsm.smscanner.domain.convertfrom.ExtractedPage
import io.github.syedmsidsm.smscanner.domain.convertfrom.ExtractedWord
import io.github.syedmsidsm.smscanner.domain.convertfrom.PdfPageExtractor
import io.github.syedmsidsm.smscanner.domain.editor.SignatureStore
import io.github.syedmsidsm.smscanner.domain.edittools.EditToolResult
import io.github.syedmsidsm.smscanner.domain.edittools.EditToolSource
import io.github.syedmsidsm.smscanner.domain.edittools.EditToolsRunner
import io.github.syedmsidsm.smscanner.domain.security.PdfCompareEngine
import io.github.syedmsidsm.smscanner.domain.security.PdfRedactEngine
import io.github.syedmsidsm.smscanner.domain.security.PdfSecurityEngine
import io.github.syedmsidsm.smscanner.domain.security.PdfSignEngine
import io.github.syedmsidsm.smscanner.domain.viewer.IncomingFileValidator
import io.github.syedmsidsm.smscanner.ui.holo.HoloCheckbox
import io.github.syedmsidsm.smscanner.ui.holo.HoloDialog
import io.github.syedmsidsm.smscanner.ui.holo.HoloFonts
import io.github.syedmsidsm.smscanner.ui.holo.HoloTheme
import io.github.syedmsidsm.smscanner.ui.screens.editor.EditorSignPanel
import io.github.syedmsidsm.smscanner.ui.screens.editor.NewSignaturePadOverlay
import io.github.syedmsidsm.smscanner.ui.screens.viewer.FileViewerActivity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private val SecGreen = Color(0xFF33D69B)
private val SecAmber = Color(0xFFF0B05C)
private val SecRed = Color(0xFFFF5252)

enum class Block25SecurityKind {
    SIGN,
    PROTECT,
    UNLOCK,
    REDACT,
    COMPARE,
}

// ── 25.1 Sign PDF (reuses Block 15.3 Sign panel & signature pad) ────────────

@Composable
fun SignPdfToolScreen(
    source: EditToolSource,
    container: AppContainer,
    onBack: () -> Unit,
    onOpenDocument: (String) -> Unit,
) {
    val c = HoloTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val failedMsg = stringResource(R.string.sec_failed)

    var resolvedPdf by remember { mutableStateOf<File?>(null) }
    var pageIndex by remember { mutableIntStateOf(0) }
    var pageBmp by remember { mutableStateOf<Bitmap?>(null) }
    var savedSigFiles by remember { mutableStateOf<List<File>>(emptyList()) }
    var activeInkArgb by remember { mutableStateOf(SignatureStore.INK_BLACK) }
    var showNewSigPad by remember { mutableStateOf(false) }

    val placements = remember { mutableStateListOf<PdfSignEngine.SignaturePlacement>() }
    var selectedPlacementId by remember { mutableStateOf<String?>(null) }
    val sigBitmaps = remember { mutableStateMapOf<String, Bitmap>() }

    var activeJob by remember { mutableStateOf<Job?>(null) }
    var progressPair by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var doneResult by remember { mutableStateOf<EditToolResult?>(null) }

    fun refreshSavedSignatures() {
        savedSigFiles = SignatureStore.listSaved(context.filesDir)
    }

    fun placeSignatureFile(file: File, ink: Long) {
        val id = UUID.randomUUID().toString()
        val raw = BitmapFactory.decodeFile(file.absolutePath)
        val aspect = if (raw != null && raw.height > 0) {
            (raw.width.toFloat() / raw.height.toFloat()).coerceIn(1.2f, 5.0f)
        } else {
            2.6f
        }
        if (raw != null) sigBitmaps[file.absolutePath] = raw
        val wFrac = 0.34f
        val hFrac = (wFrac / aspect).coerceIn(0.06f, 0.28f)
        placements.add(
            PdfSignEngine.SignaturePlacement(
                id = id,
                pageIndex = pageIndex,
                pngPath = file.absolutePath,
                centerX = 0.50f,
                centerY = 0.78f,
                widthFrac = wFrac,
                heightFrac = hFrac,
                inkArgb = ink,
            ),
        )
        selectedPlacementId = id
    }

    LaunchedEffect(source) {
        refreshSavedSignatures()
        val pdf = withContext(Dispatchers.IO) {
            runCatching { EditToolsRunner.resolveSourcePdf(context, container, source) }.getOrNull()
        }
        resolvedPdf = pdf
    }

    LaunchedEffect(resolvedPdf, pageIndex) {
        val f = resolvedPdf ?: return@LaunchedEffect
        val bmp = EditToolsRunner.renderPdfPagePreview(f, pageIndex, maxWidthPx = 1200)
        pageBmp?.recycle()
        pageBmp = bmp
    }

    DisposableEffect(Unit) {
        onDispose {
            activeJob?.cancel()
            pageBmp?.recycle()
        }
    }

    val working = progressPair != null
    BackHandler(enabled = true) {
        when {
            showNewSigPad -> showNewSigPad = false
            working -> {
                activeJob?.cancel()
                progressPair = null
            }
            else -> onBack()
        }
    }

    if (showNewSigPad) {
        Box(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            NewSignaturePadOverlay(
                initialInkArgb = activeInkArgb,
                onCancel = { showNewSigPad = false },
                onConfirm = { strokes, ink, keep ->
                    activeInkArgb = ink
                    val saved = SignatureStore.saveTransparentPng(
                        filesDir = context.filesDir,
                        strokes = strokes,
                        inkArgb = ink,
                        keepForNextTime = keep,
                    )
                    refreshSavedSignatures()
                    showNewSigPad = false
                    if (saved != null) {
                        placeSignatureFile(saved, ink)
                    }
                },
            )
        }
        return
    }

    val totalPages = source.pageCount.coerceAtLeast(1)
    val pagePlacements = placements.filter { it.pageIndex == pageIndex }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0C0C0C))
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Top CANCEL | SAVE bar
        SecDoneBar(
            cancelLabel = stringResource(R.string.sec_cancel),
            doneLabel = stringResource(R.string.sec_sign_save),
            doneEnabled = !working && resolvedPdf != null && placements.isNotEmpty(),
            onCancel = { if (!working) onBack() },
            onDone = {
                val inPdf = resolvedPdf ?: return@SecDoneBar
                progressPair = 1 to totalPages
                activeJob = scope.launch {
                    val tmpOut = EditToolsRunner.tempWorkPdf(context, "signed")
                    try {
                        PdfSignEngine.stampSignatures(
                            context = context,
                            inputPdf = inPdf,
                            outputPdf = tmpOut,
                            placements = placements.toList(),
                            onProgress = { cur, tot -> progressPair = cur to tot },
                        )
                        val saved = EditToolsRunner.finalizeEditedPdf(
                            context = context,
                            container = container,
                            tempPdf = tmpOut,
                            sourceName = source.displayName,
                            suffix = "signed",
                        )
                        progressPair = null
                        doneResult = saved
                    } catch (_: CancellationException) {
                        progressPair = null
                    } catch (t: Throwable) {
                        progressPair = null
                        Toast.makeText(context, t.message ?: failedMsg, Toast.LENGTH_LONG).show()
                    } finally {
                        tmpOut.delete()
                    }
                }
            },
        )

        // Page switcher when multi-page
        if (totalPages > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF141414))
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                BasicText(
                    text = "‹",
                    modifier = Modifier
                        .clickable(enabled = pageIndex > 0) {
                            selectedPlacementId = null
                            pageIndex--
                        }
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    style = TextStyle(
                        fontFamily = HoloFonts.Roboto,
                        fontSize = 20.sp,
                        color = if (pageIndex > 0) SecGreen else Color(0xFF555555),
                    ),
                )
                BasicText(
                    text = "${pageIndex + 1} / $totalPages",
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, color = Color(0xFFE0E0E0)),
                )
                BasicText(
                    text = "›",
                    modifier = Modifier
                        .clickable(enabled = pageIndex + 1 < totalPages) {
                            selectedPlacementId = null
                            pageIndex++
                        }
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    style = TextStyle(
                        fontFamily = HoloFonts.Roboto,
                        fontSize = 20.sp,
                        color = if (pageIndex + 1 < totalPages) SecGreen else Color(0xFF555555),
                    ),
                )
            }
        }

        // Page canvas with draggable/resizable signatures
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color(0xFF141414))
                .pointerInput(Unit) {
                    detectTapGestures { selectedPlacementId = null }
                }
                .padding(14.dp),
            contentAlignment = Alignment.Center,
        ) {
            val bmp = pageBmp
            if (bmp != null) {
                val ratio = (bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()).coerceIn(0.45f, 1.8f)
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxHeight()
                        .aspectRatio(ratio, matchHeightConstraintsFirst = true)
                        .background(Color.White),
                ) {
                    val pageWpx = with(LocalDensity.current) { maxWidth.toPx() }.coerceAtLeast(1f)
                    val pageHpx = with(LocalDensity.current) { maxHeight.toPx() }.coerceAtLeast(1f)

                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier.fillMaxSize(),
                    )

                    for (item in pagePlacements) {
                        val isSel = item.id == selectedPlacementId
                        val sigBmp = sigBitmaps[item.pngPath]
                            ?: remember(item.pngPath) { BitmapFactory.decodeFile(item.pngPath) }
                        val wPx = item.widthFrac * pageWpx
                        val hPx = item.heightFrac * pageHpx
                        val leftPx = (item.centerX * pageWpx - wPx * 0.5f).roundToInt()
                        val topPx = (item.centerY * pageHpx - hPx * 0.5f).roundToInt()

                        Box(
                            modifier = Modifier
                                .offset { IntOffset(leftPx, topPx) }
                                .size(
                                    width = with(LocalDensity.current) { wPx.toDp() },
                                    height = with(LocalDensity.current) { hPx.toDp() },
                                )
                                .pointerInput(item.id) {
                                    detectTapGestures { selectedPlacementId = item.id }
                                }
                                .pointerInput(item.id, pageWpx, pageHpx) {
                                    detectDragGestures { change, dragAmount ->
                                        change.consume()
                                        selectedPlacementId = item.id
                                        val idx = placements.indexOfFirst { it.id == item.id }
                                        if (idx >= 0) {
                                            val cur = placements[idx]
                                            placements[idx] = cur.copy(
                                                centerX = (cur.centerX + dragAmount.x / pageWpx).coerceIn(0.05f, 0.95f),
                                                centerY = (cur.centerY + dragAmount.y / pageHpx).coerceIn(0.05f, 0.95f),
                                            )
                                        }
                                    }
                                },
                        ) {
                            if (sigBmp != null) {
                                Image(
                                    bitmap = sigBmp.asImageBitmap(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Fit,
                                    colorFilter = ColorFilter.tint(Color(item.inkArgb.toInt())),
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            if (isSel) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    drawRect(
                                        color = SecGreen,
                                        style = Stroke(
                                            width = 1.6.dp.toPx(),
                                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f)),
                                        ),
                                    )
                                }
                                // Top-right delete X
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .offset(x = 10.dp, y = (-10).dp)
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF1F1F1F))
                                        .border(1.dp, Color(0xFF555555), CircleShape)
                                        .clickable {
                                            placements.removeAll { it.id == item.id }
                                            selectedPlacementId = null
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    BasicText("✕", style = TextStyle(fontSize = 11.sp, color = Color.White))
                                }
                                // Bottom-right resize handle
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .offset(x = 8.dp, y = 8.dp)
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(SecGreen)
                                        .pointerInput(item.id, pageWpx) {
                                            detectDragGestures { change, dragAmount ->
                                                change.consume()
                                                val idx = placements.indexOfFirst { it.id == item.id }
                                                if (idx >= 0) {
                                                    val cur = placements[idx]
                                                    val aspect = (cur.widthFrac / cur.heightFrac.coerceAtLeast(0.01f))
                                                    val newW = (cur.widthFrac + dragAmount.x / pageWpx).coerceIn(0.10f, 0.85f)
                                                    val newH = (newW / aspect).coerceIn(0.04f, 0.60f)
                                                    placements[idx] = cur.copy(widthFrac = newW, heightFrac = newH)
                                                }
                                            }
                                        },
                                )
                            }
                        }
                    }
                }
            }
        }

        // Reused Block 15.3 Sign bottom panel
        EditorSignPanel(
            savedFiles = savedSigFiles,
            activeInkArgb = activeInkArgb,
            onSelectInk = { ink ->
                activeInkArgb = ink
                val selId = selectedPlacementId
                if (selId != null) {
                    val idx = placements.indexOfFirst { it.id == selId }
                    if (idx >= 0) placements[idx] = placements[idx].copy(inkArgb = ink)
                }
            },
            onPlaceSignature = { file -> placeSignatureFile(file, activeInkArgb) },
            onNewSignature = { showNewSigPad = true },
            onDeleteSignature = { file ->
                scope.launch(Dispatchers.IO) {
                    SignatureStore.deleteSaved(container.fileStore.filesDir, file)
                    val updated = SignatureStore.listSaved(container.fileStore.filesDir)
                    withContext(Dispatchers.Main) { savedSigFiles = updated }
                }
            },
        )
    }

    progressPair?.let { (done, total) ->
        SecProgressDialog(
            title = stringResource(R.string.sec_sign_working),
            done = done,
            total = total,
            onCancel = {
                activeJob?.cancel()
                progressPair = null
            },
        )
    }

    doneResult?.let { saved ->
        SecDoneDialog(
            title = stringResource(R.string.sec_sign_done_title),
            body = stringResource(R.string.sec_saved_in, saved.outputName, saved.savedDisplayPath),
            onDismiss = {
                doneResult = null
                onBack()
            },
            onShare = { shareSecPdf(context, saved) },
            onOpen = {
                doneResult = null
                openSecPdf(context, saved, onOpenDocument, onBack)
            },
        )
    }
}

// ── 25.2 Protect PDF (08 Board 32) ──────────────────────────────────────────

@Composable
fun ProtectPdfScreen(
    source: EditToolSource,
    container: AppContainer,
    onChangeSource: () -> Unit,
    onBack: () -> Unit,
) {
    val c = HoloTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val failedMsg = stringResource(R.string.sec_failed)

    var resolvedPdf by remember { mutableStateOf<File?>(null) }
    var thumbBmp by remember { mutableStateOf<Bitmap?>(null) }
    var sizeBytes by remember { mutableStateOf(0L) }

    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var blockPrinting by remember { mutableStateOf(false) }
    var blockCopying by remember { mutableStateOf(true) }
    var validationError by remember { mutableStateOf<String?>(null) }

    var activeJob by remember { mutableStateOf<Job?>(null) }
    var working by remember { mutableStateOf(false) }
    var doneResult by remember { mutableStateOf<EditToolResult?>(null) }

    LaunchedEffect(source) {
        val triple = withContext(Dispatchers.IO) {
            val f = runCatching { EditToolsRunner.resolveSourcePdf(context, container, source) }.getOrNull()
            val bmp = if (f != null) EditToolsRunner.renderPdfPagePreview(f, 0, maxWidthPx = 220) else null
            Triple(f, bmp, f?.length() ?: 0L)
        }
        resolvedPdf = triple.first
        thumbBmp?.recycle()
        thumbBmp = triple.second
        sizeBytes = triple.third
    }

    DisposableEffect(Unit) {
        onDispose {
            activeJob?.cancel()
            thumbBmp?.recycle()
        }
    }

    BackHandler(enabled = true) {
        if (working) {
            activeJob?.cancel()
            working = false
        } else {
            onBack()
        }
    }

    val shortErr = stringResource(R.string.sec_protect_err_short)
    val mismatchErr = stringResource(R.string.sec_protect_err_mismatch)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.page)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        SecTopBar(title = stringResource(R.string.sec_protect_title), onBack = { if (!working) onBack() })

        Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            SecSectionHeader(stringResource(R.string.sec_hdr_document))
            val sub = if (sizeBytes > 0L) {
                if (source.pageCount == 1) {
                    stringResource(R.string.opt_compress_doc_sub_one, io.github.syedmsidsm.smscanner.domain.optimize.PdfCompressEngine.formatBytes(sizeBytes))
                } else {
                    stringResource(R.string.opt_compress_doc_sub, source.pageCount, io.github.syedmsidsm.smscanner.domain.optimize.PdfCompressEngine.formatBytes(sizeBytes))
                }
            } else {
                if (source.pageCount == 1) "1 page" else "${source.pageCount} pages"
            }
            SecChosenDocRow(
                title = source.displayName,
                subtitle = sub,
                thumb = thumbBmp,
                lockedIcon = false,
                onChange = { if (!working) onChangeSource() },
            )
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))

            SecSectionHeader(stringResource(R.string.sec_hdr_password))
            SecPasswordField(
                label = stringResource(R.string.sec_password_label),
                value = password,
                onValueChange = { password = it; validationError = null },
                showText = showPassword,
                onToggleShow = { showPassword = !showPassword },
                showEye = true,
            )
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))
            SecPasswordField(
                label = stringResource(R.string.sec_password_confirm_label),
                value = confirmPassword,
                onValueChange = { confirmPassword = it; validationError = null },
                showText = showPassword,
                onToggleShow = null,
                showEye = false,
            )
            if (validationError != null) {
                BasicText(
                    text = validationError.orEmpty(),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, color = SecRed),
                )
            }
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))

            SecSectionHeader(stringResource(R.string.sec_hdr_also))
            SecCheckRow(
                title = stringResource(R.string.sec_block_printing),
                checked = blockPrinting,
                onCheckedChange = { blockPrinting = it },
            )
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))
            SecCheckRow(
                title = stringResource(R.string.sec_block_copying),
                checked = blockCopying,
                onCheckedChange = { blockCopying = it },
            )
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))

            BasicText(
                text = stringResource(R.string.sec_protect_warning),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, lineHeight = 19.sp, color = SecAmber),
            )
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))
        }

        SecBottomActionButton(
            label = stringResource(R.string.sec_protect_btn),
            iconKind = SecBtnIcon.LOCK,
            enabled = !working && resolvedPdf != null && password.isNotEmpty() && confirmPassword.isNotEmpty(),
            onClick = {
                if (password.length < PdfSecurityEngine.MIN_PASSWORD_LENGTH) {
                    validationError = shortErr
                    return@SecBottomActionButton
                }
                if (password != confirmPassword) {
                    validationError = mismatchErr
                    return@SecBottomActionButton
                }
                val inPdf = resolvedPdf ?: return@SecBottomActionButton
                val typedPw = password
                working = true
                activeJob = scope.launch {
                    val tmpOut = EditToolsRunner.tempWorkPdf(context, "protected")
                    try {
                        val protectRes = PdfSecurityEngine.protectPdf(
                            context = context,
                            inputPdf = inPdf,
                            outputPdf = tmpOut,
                            password = typedPw,
                            blockPrinting = blockPrinting,
                            blockCopying = blockCopying,
                        )
                        val saved = EditToolsRunner.finalizeProtectedPdf(
                            context = context,
                            container = container,
                            tempPdf = tmpOut,
                            sourceName = source.displayName,
                            pageCount = protectRes.pageCount,
                            suffix = "protected",
                        )
                        password = ""
                        confirmPassword = ""
                        working = false
                        doneResult = saved
                    } catch (_: CancellationException) {
                        working = false
                    } catch (t: Throwable) {
                        working = false
                        Toast.makeText(context, t.message ?: failedMsg, Toast.LENGTH_LONG).show()
                    } finally {
                        tmpOut.delete()
                    }
                }
            },
        )
    }

    if (working) {
        SecIndeterminateDialog(
            title = stringResource(R.string.sec_protect_working),
            onCancel = {
                activeJob?.cancel()
                working = false
            },
        )
    }

    doneResult?.let { saved ->
        SecDoneDialog(
            title = stringResource(R.string.sec_protect_done_title),
            body = stringResource(R.string.sec_protect_done_body, saved.outputName, saved.savedDisplayPath),
            onDismiss = {
                doneResult = null
                onBack()
            },
            onShare = { shareSecPdf(context, saved) },
            onOpen = {
                doneResult = null
                openExternalPdfChooser(context, saved)
                onBack()
            },
        )
    }
}

// ── 25.3 Unlock PDF (08 Board 33) ───────────────────────────────────────────

@Composable
fun UnlockPdfScreen(
    stagedFile: File,
    displayName: String,
    container: AppContainer,
    onChangeFile: () -> Unit,
    onBack: () -> Unit,
    onOpenDocument: (String) -> Unit,
) {
    val c = HoloTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val wrongPwMsg = stringResource(R.string.sec_unlock_wrong_pw)
    val failedMsg = stringResource(R.string.sec_failed)

    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    var activeJob by remember { mutableStateOf<Job?>(null) }
    var working by remember { mutableStateOf(false) }
    var doneResult by remember { mutableStateOf<EditToolResult?>(null) }

    DisposableEffect(Unit) {
        onDispose { activeJob?.cancel() }
    }

    BackHandler(enabled = true) {
        if (working) {
            activeJob?.cancel()
            working = false
        } else {
            onBack()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.page)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        SecTopBar(title = stringResource(R.string.sec_unlock_title), onBack = { if (!working) onBack() })

        Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            SecSectionHeader(stringResource(R.string.sec_hdr_document))
            SecChosenDocRow(
                title = displayName,
                subtitle = stringResource(
                    R.string.sec_unlock_file_sub,
                    io.github.syedmsidsm.smscanner.domain.optimize.PdfCompressEngine.formatBytes(stagedFile.length()),
                ),
                thumb = null,
                lockedIcon = true,
                onChange = { if (!working) onChangeFile() },
            )
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))

            SecPasswordField(
                label = stringResource(R.string.sec_unlock_pw_label),
                value = password,
                onValueChange = { password = it; errorMsg = null },
                showText = showPassword,
                onToggleShow = { showPassword = !showPassword },
                showEye = true,
            )
            if (errorMsg != null) {
                BasicText(
                    text = errorMsg.orEmpty(),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, color = SecRed),
                )
            }
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))

            BasicText(
                text = stringResource(R.string.sec_unlock_note),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, lineHeight = 19.sp, color = c.secondaryText),
            )
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))
        }

        SecBottomActionButton(
            label = stringResource(R.string.sec_unlock_btn),
            iconKind = SecBtnIcon.UNLOCK,
            enabled = !working && password.isNotEmpty(),
            onClick = {
                val typed = password
                working = true
                errorMsg = null
                activeJob = scope.launch {
                    val tmpOut = EditToolsRunner.tempWorkPdf(context, "unlocked")
                    try {
                        when (val out = PdfSecurityEngine.unlockPdf(context, stagedFile, tmpOut, typed)) {
                            is PdfSecurityEngine.UnlockOutcome.Success -> {
                                val saved = EditToolsRunner.finalizeEditedPdf(
                                    context = context,
                                    container = container,
                                    tempPdf = tmpOut,
                                    sourceName = displayName,
                                    suffix = "unlocked",
                                )
                                password = ""
                                working = false
                                doneResult = saved
                            }
                            PdfSecurityEngine.UnlockOutcome.WrongPassword -> {
                                working = false
                                errorMsg = wrongPwMsg
                            }
                            is PdfSecurityEngine.UnlockOutcome.Failed -> {
                                working = false
                                errorMsg = out.reason.ifBlank { failedMsg }
                            }
                        }
                    } catch (_: CancellationException) {
                        working = false
                    } catch (t: Throwable) {
                        working = false
                        errorMsg = t.message ?: failedMsg
                    } finally {
                        tmpOut.delete()
                    }
                }
            },
        )
    }

    if (working) {
        SecIndeterminateDialog(
            title = stringResource(R.string.sec_unlock_working),
            onCancel = {
                activeJob?.cancel()
                working = false
            },
        )
    }

    doneResult?.let { saved ->
        SecDoneDialog(
            title = stringResource(R.string.sec_unlock_done_title),
            body = stringResource(R.string.sec_saved_in, saved.outputName, saved.savedDisplayPath),
            onDismiss = {
                doneResult = null
                onBack()
            },
            onShare = { shareSecPdf(context, saved) },
            onOpen = {
                doneResult = null
                openSecPdf(context, saved, onOpenDocument, onBack)
            },
        )
    }
}

// ── 25.4 Redact PDF (08 Boards 34–35) ───────────────────────────────────────

private enum class RedactDrawMode { MARK_TEXT, DRAW_BOX }

@Composable
fun RedactPdfScreen(
    source: EditToolSource,
    container: AppContainer,
    onBack: () -> Unit,
    onOpenDocument: (String) -> Unit,
) {
    val c = HoloTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val failedMsg = stringResource(R.string.sec_failed)

    var resolvedPdf by remember { mutableStateOf<File?>(null) }
    var pageIndex by remember { mutableIntStateOf(0) }
    var pageBmp by remember { mutableStateOf<Bitmap?>(null) }
    var drawMode by remember { mutableStateOf(RedactDrawMode.MARK_TEXT) }

    val wordsByPage = remember { mutableStateMapOf<Int, Triple<Float, Float, List<ExtractedWord>>>() }
    val boxes = remember { mutableStateListOf<PdfRedactEngine.RedactionBox>() }
    var selectedBoxId by remember { mutableStateOf<String?>(null) }

    // Live drag preview rectangle (normalized 0..1)
    var dragStart by remember { mutableStateOf<Offset?>(null) }
    var dragEnd by remember { mutableStateOf<Offset?>(null) }

    var showConfirmDialog by remember { mutableStateOf(false) }
    var activeJob by remember { mutableStateOf<Job?>(null) }
    var progressPair by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var donePair by remember { mutableStateOf<Pair<PdfRedactEngine.RedactResult, EditToolResult>?>(null) }

    LaunchedEffect(source) {
        val (pdf, extracted) = withContext(Dispatchers.IO) {
            val f = runCatching { EditToolsRunner.resolveSourcePdf(context, container, source) }.getOrNull()
            val cfSrc = when (source) {
                is EditToolSource.SmscannerDoc -> ConvertFromSource.SmscannerDoc(
                    docId = source.docId,
                    displayName = source.displayName,
                    pageCount = source.pageCount,
                    sizeBytes = f?.length() ?: 0L,
                )
                is EditToolSource.PhonePdf -> ConvertFromSource.PhonePdf(
                    pdfFile = source.pdfFile,
                    displayName = source.displayName,
                    pageCount = source.pageCount,
                    sizeBytes = source.pdfFile.length(),
                )
            }
            val pages = runCatching {
                PdfPageExtractor.extractPages(context, container, cfSrc, runOcrIfMissing = true)
            }.getOrDefault(emptyList())
            f to pages
        }
        resolvedPdf = pdf
        for (ep in extracted) {
            val allWords = ep.lines.flatMap { it.words }
            wordsByPage[ep.pageIndex] = Triple(ep.width, ep.height, allWords)
        }
    }

    LaunchedEffect(resolvedPdf, pageIndex) {
        val f = resolvedPdf ?: return@LaunchedEffect
        val bmp = EditToolsRunner.renderPdfPagePreview(f, pageIndex, maxWidthPx = 1200)
        pageBmp?.recycle()
        pageBmp = bmp
    }

    DisposableEffect(Unit) {
        onDispose {
            activeJob?.cancel()
            pageBmp?.recycle()
        }
    }

    val working = progressPair != null
    BackHandler(enabled = true) {
        when {
            showConfirmDialog -> showConfirmDialog = false
            working -> {
                activeJob?.cancel()
                progressPair = null
            }
            else -> onBack()
        }
    }

    val totalPages = source.pageCount.coerceAtLeast(1)
    val pageBoxes = boxes.filter { it.pageIndex == pageIndex }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0C0C0C))
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Board 34 top bar: ✕ CANCEL | ✓ REDACT
        SecDoneBar(
            cancelLabel = stringResource(R.string.sec_cancel),
            doneLabel = stringResource(R.string.sec_redact_action),
            doneEnabled = !working && resolvedPdf != null && boxes.isNotEmpty(),
            onCancel = { if (!working) onBack() },
            onDone = { showConfirmDialog = true },
        )

        // Amber warning banner (Board 34)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF281F12))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Canvas(modifier = Modifier.size(22.dp)) {
                val p = Path().apply {
                    moveTo(size.width * 0.5f, size.height * 0.12f)
                    lineTo(size.width * 0.92f, size.height * 0.88f)
                    lineTo(size.width * 0.08f, size.height * 0.88f)
                    close()
                }
                drawPath(p, SecAmber, style = Stroke(width = 1.8.dp.toPx(), join = StrokeJoin.Round))
                drawLine(SecAmber, Offset(size.width * 0.5f, size.height * 0.40f), Offset(size.width * 0.5f, size.height * 0.65f), strokeWidth = 1.8.dp.toPx())
                drawCircle(SecAmber, radius = 1.3.dp.toPx(), center = Offset(size.width * 0.5f, size.height * 0.77f))
            }
            BasicText(
                text = stringResource(R.string.sec_redact_banner),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, lineHeight = 18.sp, color = Color(0xFFF3E2C6)),
            )
        }
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF3E301B)))

        // Page preview with MARK TEXT / DRAW BOX gestures + selectable black boxes
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color(0xFF141414))
                .pointerInput(totalPages, pageIndex) {
                    if (totalPages > 1) {
                        var accum = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { accum = 0f },
                            onHorizontalDrag = { _, dx -> accum += dx },
                            onDragEnd = {
                                if (accum < -90f && pageIndex + 1 < totalPages) {
                                    selectedBoxId = null
                                    pageIndex++
                                } else if (accum > 90f && pageIndex > 0) {
                                    selectedBoxId = null
                                    pageIndex--
                                }
                            },
                        )
                    }
                }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            val bmp = pageBmp
            if (bmp != null) {
                val ratio = (bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()).coerceIn(0.45f, 1.8f)
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxHeight()
                        .aspectRatio(ratio, matchHeightConstraintsFirst = true)
                        .background(Color.White),
                ) {
                    val pageWpx = with(LocalDensity.current) { maxWidth.toPx() }.coerceAtLeast(1f)
                    val pageHpx = with(LocalDensity.current) { maxHeight.toPx() }.coerceAtLeast(1f)

                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(pageIndex, drawMode, pageWpx, pageHpx) {
                                detectTapGestures { selectedBoxId = null }
                            }
                            .pointerInput(pageIndex, drawMode, pageWpx, pageHpx) {
                                detectDragGestures(
                                    onDragStart = { start ->
                                        selectedBoxId = null
                                        val norm = Offset(
                                            (start.x / pageWpx).coerceIn(0f, 1f),
                                            (start.y / pageHpx).coerceIn(0f, 1f),
                                        )
                                        dragStart = norm
                                        dragEnd = norm
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        dragEnd = Offset(
                                            (change.position.x / pageWpx).coerceIn(0f, 1f),
                                            (change.position.y / pageHpx).coerceIn(0f, 1f),
                                        )
                                    },
                                    onDragCancel = {
                                        dragStart = null
                                        dragEnd = null
                                    },
                                    onDragEnd = {
                                        val s = dragStart
                                        val e = dragEnd
                                        dragStart = null
                                        dragEnd = null
                                        if (s != null && e != null) {
                                            val created = if (drawMode == RedactDrawMode.MARK_TEXT) {
                                                val triple = wordsByPage[pageIndex]
                                                if (triple != null && triple.third.isNotEmpty()) {
                                                    PdfRedactEngine.snapDragToWordBoxes(
                                                        pageIndex = pageIndex,
                                                        words = triple.third,
                                                        pageWidth = triple.first,
                                                        pageHeight = triple.second,
                                                        dragLeft = s.x,
                                                        dragTop = s.y,
                                                        dragRight = e.x,
                                                        dragBottom = e.y,
                                                    )
                                                } else {
                                                    listOf(
                                                        PdfRedactEngine.RedactionBox(
                                                            pageIndex = pageIndex,
                                                            left = min(s.x, e.x),
                                                            top = min(s.y, e.y),
                                                            right = max(s.x, e.x),
                                                            bottom = max(s.y, e.y),
                                                        ),
                                                    ).filter { (it.right - it.left) > 0.015f && (it.bottom - it.top) > 0.01f }
                                                }
                                            } else {
                                                listOf(
                                                    PdfRedactEngine.RedactionBox(
                                                        pageIndex = pageIndex,
                                                        left = min(s.x, e.x),
                                                        top = min(s.y, e.y),
                                                        right = max(s.x, e.x),
                                                        bottom = max(s.y, e.y),
                                                    ),
                                                ).filter { (it.right - it.left) > 0.015f && (it.bottom - it.top) > 0.01f }
                                            }
                                            if (created.isNotEmpty()) {
                                                boxes.addAll(created)
                                                selectedBoxId = created.last().id
                                            }
                                        }
                                    },
                                )
                            },
                    )

                    // Live drag preview box
                    val ds = dragStart
                    val de = dragEnd
                    if (ds != null && de != null) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val l = min(ds.x, de.x) * size.width
                            val t = min(ds.y, de.y) * size.height
                            val w = abs(de.x - ds.x) * size.width
                            val h = abs(de.y - ds.y) * size.height
                            drawRect(
                                color = Color.Black.copy(alpha = 0.72f),
                                topLeft = Offset(l, t),
                                size = Size(w, h),
                            )
                            drawRect(
                                color = SecGreen,
                                topLeft = Offset(l, t),
                                size = Size(w, h),
                                style = Stroke(width = 1.5.dp.toPx()),
                            )
                        }
                    }

                    // Placed black redaction boxes (selectable, draggable, 4-corner resizable, deletable)
                    for (box in pageBoxes) {
                        val b = box.normalized()
                        val isSel = b.id == selectedBoxId
                        val bxPx = (b.left * pageWpx).roundToInt()
                        val byPx = (b.top * pageHpx).roundToInt()
                        val bwPx = ((b.right - b.left) * pageWpx).coerceAtLeast(18f)
                        val bhPx = ((b.bottom - b.top) * pageHpx).coerceAtLeast(14f)

                        Box(
                            modifier = Modifier
                                .offset { IntOffset(bxPx, byPx) }
                                .size(
                                    width = with(LocalDensity.current) { bwPx.toDp() },
                                    height = with(LocalDensity.current) { bhPx.toDp() },
                                )
                                .background(Color.Black)
                                .pointerInput(b.id) {
                                    detectTapGestures { selectedBoxId = b.id }
                                }
                                .pointerInput(b.id, pageWpx, pageHpx) {
                                    detectDragGestures { change, drag ->
                                        change.consume()
                                        selectedBoxId = b.id
                                        val idx = boxes.indexOfFirst { it.id == b.id }
                                        if (idx >= 0) {
                                            val cur = boxes[idx].normalized()
                                            val w = cur.right - cur.left
                                            val h = cur.bottom - cur.top
                                            val nl = (cur.left + drag.x / pageWpx).coerceIn(0f, (1f - w).coerceAtLeast(0f))
                                            val nt = (cur.top + drag.y / pageHpx).coerceIn(0f, (1f - h).coerceAtLeast(0f))
                                            boxes[idx] = cur.copy(left = nl, top = nt, right = nl + w, bottom = nt + h)
                                        }
                                    }
                                },
                        ) {
                            if (isSel) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    drawRect(
                                        color = SecGreen,
                                        style = Stroke(
                                            width = 1.8.dp.toPx(),
                                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f)),
                                        ),
                                    )
                                }
                                // 4 green corner resize handles (Board 34)
                                RedactCornerHandle(Alignment.TopStart, -7, -7, b.id, boxes, pageWpx, pageHpx, isLeft = true, isTop = true)
                                RedactCornerHandle(Alignment.TopEnd, 7, -7, b.id, boxes, pageWpx, pageHpx, isLeft = false, isTop = true)
                                RedactCornerHandle(Alignment.BottomStart, -7, 7, b.id, boxes, pageWpx, pageHpx, isLeft = true, isTop = false)
                                RedactCornerHandle(Alignment.BottomEnd, 7, 7, b.id, boxes, pageWpx, pageHpx, isLeft = false, isTop = false)

                                // Delete ✕ pill outside top-right corner (Board 34)
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .offset(x = 24.dp, y = (-18).dp)
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF1F1F1F))
                                        .border(1.dp, Color(0xFF555555), CircleShape)
                                        .clickable {
                                            boxes.removeAll { it.id == b.id }
                                            selectedBoxId = null
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    BasicText("✕", style = TextStyle(fontSize = 11.sp, color = Color.White))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom mode tabs: MARK TEXT | DRAW BOX (Board 34)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .background(c.actionBar),
        ) {
            RedactModeTab(
                label = stringResource(R.string.sec_redact_mark_text),
                selected = drawMode == RedactDrawMode.MARK_TEXT,
                modifier = Modifier.weight(1f),
                onClick = { drawMode = RedactDrawMode.MARK_TEXT },
            )
            RedactModeTab(
                label = stringResource(R.string.sec_redact_draw_box),
                selected = drawMode == RedactDrawMode.DRAW_BOX,
                modifier = Modifier.weight(1f),
                onClick = { drawMode = RedactDrawMode.DRAW_BOX },
            )
        }
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))

        // Status line + page arrows
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0E0E0E))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val statusStr = if (totalPages > 1) {
                stringResource(R.string.sec_redact_status_multi, pageBoxes.size, pageIndex + 1, totalPages)
            } else {
                stringResource(R.string.sec_redact_status_single, pageBoxes.size)
            }
            BasicText(
                text = statusStr,
                modifier = Modifier.weight(1f),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.5.sp, color = Color(0xFFA8A8A8)),
            )
            if (totalPages > 1) {
                BasicText(
                    text = "‹",
                    modifier = Modifier
                        .clickable(enabled = pageIndex > 0) { selectedBoxId = null; pageIndex-- }
                        .padding(horizontal = 10.dp, vertical = 2.dp),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 18.sp, color = if (pageIndex > 0) SecGreen else Color(0xFF555555)),
                )
                BasicText(
                    text = "›",
                    modifier = Modifier
                        .clickable(enabled = pageIndex + 1 < totalPages) { selectedBoxId = null; pageIndex++ }
                        .padding(horizontal = 10.dp, vertical = 2.dp),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 18.sp, color = if (pageIndex + 1 < totalPages) SecGreen else Color(0xFF555555)),
                )
            }
        }
    }

    // Board 35: Confirm redaction dialog
    if (showConfirmDialog) {
        val count = boxes.size
        HoloDialog(
            title = if (count == 1) {
                stringResource(R.string.sec_redact_confirm_title_one)
            } else {
                stringResource(R.string.sec_redact_confirm_title_many, count)
            },
            onDismissRequest = { showConfirmDialog = false },
            negativeText = stringResource(R.string.sec_cancel),
            onNegative = { showConfirmDialog = false },
            positiveText = stringResource(R.string.sec_redact_action),
            onPositive = {
                showConfirmDialog = false
                val inPdf = resolvedPdf ?: return@HoloDialog
                val grouped = boxes.groupBy { it.pageIndex }
                val wordSnap = wordsByPage.toMap()
                progressPair = 1 to totalPages
                activeJob = scope.launch {
                    val tmpOut = EditToolsRunner.tempWorkPdf(context, "redacted")
                    try {
                        val res = PdfRedactEngine.redactPdf(
                            context = context,
                            inputPdf = inPdf,
                            outputPdf = tmpOut,
                            boxesByPage = grouped,
                            wordsByPage = wordSnap,
                            onProgress = { cur, tot -> progressPair = cur to tot },
                        )
                        val saved = EditToolsRunner.finalizeEditedPdf(
                            context = context,
                            container = container,
                            tempPdf = tmpOut,
                            sourceName = source.displayName,
                            suffix = "redacted",
                        )
                        progressPair = null
                        donePair = res to saved
                    } catch (_: CancellationException) {
                        progressPair = null
                    } catch (t: Throwable) {
                        progressPair = null
                        Toast.makeText(context, t.message ?: failedMsg, Toast.LENGTH_LONG).show()
                    } finally {
                        tmpOut.delete()
                    }
                }
            },
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp)) {
                BasicText(
                    text = stringResource(R.string.sec_redact_confirm_body),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.5.sp, lineHeight = 20.sp, color = c.textStrong),
                )
                Spacer(modifier = Modifier.height(10.dp))
                BasicText(
                    text = stringResource(R.string.sec_redact_confirm_sub),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, color = c.secondaryText),
                )
            }
        }
    }

    progressPair?.let { (done, total) ->
        SecProgressDialog(
            title = stringResource(R.string.sec_redact_working),
            done = done,
            total = total,
            onCancel = {
                activeJob?.cancel()
                progressPair = null
            },
        )
    }

    donePair?.let { (res, saved) ->
        SecDoneDialog(
            title = stringResource(R.string.sec_redact_done_title),
            body = stringResource(R.string.sec_redact_done_body, res.totalBoxesApplied, saved.outputName, saved.savedDisplayPath),
            onDismiss = {
                donePair = null
                onBack()
            },
            onShare = { shareSecPdf(context, saved) },
            onOpen = {
                donePair = null
                openSecPdf(context, saved, onOpenDocument, onBack)
            },
        )
    }
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.RedactCornerHandle(
    alignment: Alignment,
    offsetXdp: Int,
    offsetYdp: Int,
    boxId: String,
    boxes: MutableList<PdfRedactEngine.RedactionBox>,
    pageWpx: Float,
    pageHpx: Float,
    isLeft: Boolean,
    isTop: Boolean,
) {
    Box(
        modifier = Modifier
            .align(alignment)
            .offset(x = offsetXdp.dp, y = offsetYdp.dp)
            .size(14.dp)
            .clip(CircleShape)
            .background(SecGreen)
            .pointerInput(boxId, pageWpx, pageHpx) {
                detectDragGestures { change, drag ->
                    change.consume()
                    val idx = boxes.indexOfFirst { it.id == boxId }
                    if (idx >= 0) {
                        val cur = boxes[idx].normalized()
                        val minSpan = 0.025f
                        val nl = if (isLeft) (cur.left + drag.x / pageWpx).coerceIn(0f, cur.right - minSpan) else cur.left
                        val nr = if (!isLeft) (cur.right + drag.x / pageWpx).coerceIn(cur.left + minSpan, 1f) else cur.right
                        val nt = if (isTop) (cur.top + drag.y / pageHpx).coerceIn(0f, cur.bottom - minSpan) else cur.top
                        val nb = if (!isTop) (cur.bottom + drag.y / pageHpx).coerceIn(cur.top + minSpan, 1f) else cur.bottom
                        boxes[idx] = cur.copy(left = nl, top = nt, right = nr, bottom = nb)
                    }
                }
            },
    )
}

@Composable
private fun RedactModeTab(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clickable(role = Role.Tab, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = label,
            style = TextStyle(
                fontFamily = HoloFonts.Roboto,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                letterSpacing = 0.7.sp,
                color = if (selected) SecGreen else Color(0xFFBDBDBD),
            ),
        )
        if (selected) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(SecGreen),
            )
        }
    }
}

// ── 25.5 Compare Documents (08 Board 36) ────────────────────────────────────

@Composable
fun CompareDocsScreen(
    leftSource: EditToolSource,
    rightSource: EditToolSource,
    container: AppContainer,
    onBack: () -> Unit,
) {
    val c = HoloTheme.colors
    val context = LocalContext.current

    var leftPdf by remember { mutableStateOf<File?>(null) }
    var rightPdf by remember { mutableStateOf<File?>(null) }
    var report by remember { mutableStateOf<PdfCompareEngine.CompareReport?>(null) }
    var loading by remember { mutableStateOf(true) }

    var activeChangeIndex by remember { mutableIntStateOf(0) }
    var activePageIndex by remember { mutableIntStateOf(0) }

    var leftBmp by remember { mutableStateOf<Bitmap?>(null) }
    var rightBmp by remember { mutableStateOf<Bitmap?>(null) }
    val listState = rememberLazyListState()

    LaunchedEffect(leftSource, rightSource) {
        loading = true
        val res = withContext(Dispatchers.IO) {
            val lf = runCatching { EditToolsRunner.resolveSourcePdf(context, container, leftSource) }.getOrNull()
            val rf = runCatching { EditToolsRunner.resolveSourcePdf(context, container, rightSource) }.getOrNull()
            val lCf = toConvertSource(leftSource, lf)
            val rCf = toConvertSource(rightSource, rf)
            val lPages: List<ExtractedPage> = runCatching {
                PdfPageExtractor.extractPages(context, container, lCf, runOcrIfMissing = true)
            }.getOrDefault(emptyList())
            val rPages: List<ExtractedPage> = runCatching {
                PdfPageExtractor.extractPages(context, container, rCf, runOcrIfMissing = true)
            }.getOrDefault(emptyList())
            val cmp = PdfCompareEngine.comparePages(
                leftName = IncomingFileValidator.stripExtension(leftSource.displayName),
                rightName = IncomingFileValidator.stripExtension(rightSource.displayName),
                leftPages = lPages,
                rightPages = rPages,
            )
            Triple(lf, rf, cmp)
        }
        leftPdf = res.first
        rightPdf = res.second
        report = res.third
        val firstChange = res.third.allChanges.firstOrNull()
        activeChangeIndex = 0
        activePageIndex = firstChange?.pageIndex ?: 0
        loading = false
    }

    LaunchedEffect(leftPdf, rightPdf, activePageIndex) {
        val (lb, rb) = withContext(Dispatchers.IO) {
            val l = leftPdf?.let { EditToolsRunner.renderPdfPagePreview(it, activePageIndex, maxWidthPx = 760) }
            val r = rightPdf?.let { EditToolsRunner.renderPdfPagePreview(it, activePageIndex, maxWidthPx = 760) }
            l to r
        }
        leftBmp?.recycle()
        rightBmp?.recycle()
        leftBmp = lb
        rightBmp = rb
    }

    DisposableEffect(Unit) {
        onDispose {
            leftBmp?.recycle()
            rightBmp?.recycle()
        }
    }

    BackHandler(enabled = true) { onBack() }

    val rpt = report
    val allChanges = rpt?.allChanges.orEmpty()
    val selectedChange = allChanges.getOrNull(activeChangeIndex)
    val pageChanges = rpt?.pages?.getOrNull(activePageIndex)?.changes.orEmpty()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.page)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Board 36 top bar: Compare + "Doc A ↔ Doc B"
        val sub = "${IncomingFileValidator.stripExtension(leftSource.displayName)} ↔ ${IncomingFileValidator.stripExtension(rightSource.displayName)}"
        SecTopBar(
            title = stringResource(R.string.sec_compare_title),
            subtitle = sub,
            onBack = onBack,
        )

        if (loading) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                BasicText(
                    text = stringResource(R.string.sec_compare_loading),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.sp, color = c.secondaryText),
                )
            }
        } else {
            // Side-by-side preview stage (Board 36)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF141414))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().height(255.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ComparePagePane(
                        label = "${abbreviateName(leftSource.displayName, 14)} · page ${activePageIndex + 1}",
                        bitmap = leftBmp,
                        highlights = pageChanges.mapNotNull { ch ->
                            ch.leftRect?.let { Triple(it, ch.kind, ch.globalIndex == selectedChange?.globalIndex) }
                        },
                        modifier = Modifier.weight(1f),
                    )
                    ComparePagePane(
                        label = "${abbreviateName(rightSource.displayName, 14)} · page ${activePageIndex + 1}",
                        bitmap = rightBmp,
                        highlights = pageChanges.mapNotNull { ch ->
                            ch.rightRect?.let { Triple(it, ch.kind, ch.globalIndex == selectedChange?.globalIndex) }
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                BasicText(
                    text = stringResource(R.string.sec_compare_legend),
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.sp, color = Color(0xFFB0B0B0)),
                )
            }
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))

            // Section header: "N CHANGES ON THIS PAGE" | "M in total"
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicText(
                    text = if (pageChanges.size == 1) {
                        stringResource(R.string.sec_compare_page_one)
                    } else {
                        stringResource(R.string.sec_compare_page_many, pageChanges.size)
                    },
                    modifier = Modifier.weight(1f),
                    style = TextStyle(
                        fontFamily = HoloFonts.Roboto,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp,
                        letterSpacing = 0.8.sp,
                        color = SecGreen,
                    ),
                )
                BasicText(
                    text = stringResource(R.string.sec_compare_total, allChanges.size),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.5.sp, color = c.secondaryText),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(2.dp)
                    .background(SecGreen),
            )

            // List of changes on this page (or empty message)
            if (allChanges.isEmpty()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    BasicText(
                        text = stringResource(R.string.sec_compare_identical),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.sp, color = c.secondaryText),
                    )
                }
            } else if (pageChanges.isEmpty()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    BasicText(
                        text = stringResource(R.string.sec_compare_no_changes_page),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.sp, color = c.secondaryText),
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                ) {
                    itemsIndexed(pageChanges, key = { _, ch -> ch.globalIndex }) { idx, ch ->
                        val isSel = ch.globalIndex == selectedChange?.globalIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (isSel) Color(0xFF13261F) else Color.Transparent)
                                .clickable {
                                    activeChangeIndex = ch.globalIndex
                                    activePageIndex = ch.pageIndex
                                }
                                .padding(horizontal = 16.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val badgeColor = when (ch.kind) {
                                PdfCompareEngine.ChangeKind.CHANGED -> SecGreen
                                PdfCompareEngine.ChangeKind.ADDED -> SecGreen
                                PdfCompareEngine.ChangeKind.REMOVED -> SecGreen
                            }
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .background(badgeColor, RoundedCornerShape(2.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                BasicText(
                                    text = "${idx + 1}",
                                    style = TextStyle(
                                        fontFamily = HoloFonts.Roboto,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = Color(0xFF06281C),
                                    ),
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                BasicText(
                                    text = ch.title,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, color = c.textStrong),
                                )
                                BasicText(
                                    text = ch.detail,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, color = c.secondaryText),
                                )
                            }
                        }
                        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))
                    }
                }
            }

            // Bottom bar: < PREVIOUS | NEXT CHANGE > (Board 36)
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.actionBarEdge))
            val hasPrev = activeChangeIndex > 0
            val hasNext = activeChangeIndex + 1 < allChanges.size
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .background(c.actionBar),
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(enabled = hasPrev, role = Role.Button) {
                            activeChangeIndex--
                            activePageIndex = allChanges[activeChangeIndex].pageIndex
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    BasicText(
                        text = "‹",
                        style = TextStyle(
                            fontFamily = HoloFonts.Roboto,
                            fontSize = 20.sp,
                            color = if (hasPrev) c.textStrong else Color(0xFF555555),
                        ),
                    )
                    BasicText(
                        text = stringResource(R.string.sec_compare_prev),
                        style = TextStyle(
                            fontFamily = HoloFonts.Roboto,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.sp,
                            letterSpacing = 0.7.sp,
                            color = if (hasPrev) c.textStrong else Color(0xFF555555),
                        ),
                    )
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(enabled = hasNext, role = Role.Button) {
                            activeChangeIndex++
                            activePageIndex = allChanges[activeChangeIndex].pageIndex
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    BasicText(
                        text = "›",
                        style = TextStyle(
                            fontFamily = HoloFonts.Roboto,
                            fontSize = 20.sp,
                            color = if (hasNext) SecGreen else Color(0xFF555555),
                        ),
                    )
                    BasicText(
                        text = stringResource(R.string.sec_compare_next),
                        style = TextStyle(
                            fontFamily = HoloFonts.Roboto,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.sp,
                            letterSpacing = 0.7.sp,
                            color = if (hasNext) SecGreen else Color(0xFF555555),
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun ComparePagePane(
    label: String,
    bitmap: Bitmap?,
    highlights: List<Triple<PdfCompareEngine.NormRect, PdfCompareEngine.ChangeKind, Boolean>>,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxHeight(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BasicText(
            text = label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.sp, color = Color(0xFFB5B5B5)),
        )
        Spacer(modifier = Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(if (bitmap != null) Color.White else Color(0xFF202020))
                .border(1.dp, Color(0xFF333333)),
            contentAlignment = Alignment.Center,
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier.fillMaxSize(),
                )
                Canvas(modifier = Modifier.fillMaxSize()) {
                    for ((rect, kind, isActive) in highlights) {
                        val base = when (kind) {
                            PdfCompareEngine.ChangeKind.CHANGED -> SecAmber
                            PdfCompareEngine.ChangeKind.REMOVED -> SecRed
                            PdfCompareEngine.ChangeKind.ADDED -> SecGreen
                        }
                        val tl = Offset(rect.left * size.width, rect.top * size.height)
                        val sz = Size(
                            ((rect.right - rect.left) * size.width).coerceAtLeast(8f),
                            ((rect.bottom - rect.top) * size.height).coerceAtLeast(6f),
                        )
                        drawRect(color = base.copy(alpha = if (isActive) 0.42f else 0.24f), topLeft = tl, size = sz)
                        if (isActive) {
                            drawRect(color = base, topLeft = tl, size = sz, style = Stroke(width = 1.6.dp.toPx()))
                        }
                    }
                }
            } else {
                BasicText(
                    text = "—",
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 18.sp, color = Color(0xFF666666)),
                )
            }
        }
    }
}

private fun toConvertSource(source: EditToolSource, resolvedPdf: File?): ConvertFromSource = when (source) {
    is EditToolSource.SmscannerDoc -> ConvertFromSource.SmscannerDoc(
        docId = source.docId,
        displayName = source.displayName,
        pageCount = source.pageCount,
        sizeBytes = resolvedPdf?.length() ?: 0L,
    )
    is EditToolSource.PhonePdf -> ConvertFromSource.PhonePdf(
        pdfFile = source.pdfFile,
        displayName = source.displayName,
        pageCount = source.pageCount,
        sizeBytes = source.pdfFile.length(),
    )
}

private fun abbreviateName(name: String, maxChars: Int): String {
    val clean = IncomingFileValidator.stripExtension(name).trim()
    return if (clean.length <= maxChars) clean else clean.take(maxChars - 1).trimEnd() + "…"
}

// ── Shared Holo Security UI Primitives ──────────────────────────────────────

private enum class SecBtnIcon { LOCK, UNLOCK }

@Composable
private fun SecTopBar(
    title: String,
    subtitle: String? = null,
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
        Box(
            modifier = Modifier
                .size(48.dp)
                .clickable(role = Role.Button, onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            BasicText("‹", style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 26.sp, color = c.textStrong))
        }
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            BasicText(
                text = title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Light, fontSize = 20.sp, color = c.textStrong),
            )
            if (!subtitle.isNullOrBlank()) {
                BasicText(
                    text = subtitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.sp, color = c.secondaryText),
                )
            }
        }
    }
    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.actionBarEdge))
}

@Composable
private fun SecDoneBar(
    cancelLabel: String,
    doneLabel: String,
    doneEnabled: Boolean,
    onCancel: () -> Unit,
    onDone: () -> Unit,
) {
    val c = HoloTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .background(c.actionBar),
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
                text = "✕   $cancelLabel",
                style = TextStyle(
                    fontFamily = HoloFonts.Roboto,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.5.sp,
                    letterSpacing = 0.8.sp,
                    color = c.textStrong,
                ),
            )
        }
        Box(modifier = Modifier.width(1.dp).height(26.dp).background(c.divider))
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clickable(enabled = doneEnabled, role = Role.Button, onClick = onDone),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText(
                text = "✓",
                style = TextStyle(
                    fontFamily = HoloFonts.Roboto,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = if (doneEnabled) SecGreen else Color(0xFF555555),
                ),
            )
            Spacer(modifier = Modifier.width(8.dp))
            BasicText(
                text = doneLabel,
                style = TextStyle(
                    fontFamily = HoloFonts.Roboto,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.5.sp,
                    letterSpacing = 0.8.sp,
                    color = if (doneEnabled) c.textStrong else Color(0xFF555555),
                ),
            )
        }
    }
    Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(SecGreen))
}

@Composable
private fun SecSectionHeader(label: String) {
    Column(modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 6.dp)) {
        BasicText(
            text = label,
            style = TextStyle(
                fontFamily = HoloFonts.Roboto,
                fontWeight = FontWeight.Bold,
                fontSize = 12.5.sp,
                letterSpacing = 0.9.sp,
                color = SecGreen,
            ),
        )
        Spacer(modifier = Modifier.height(6.dp))
        Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(SecGreen))
    }
}

@Composable
private fun SecChosenDocRow(
    title: String,
    subtitle: String,
    thumb: Bitmap?,
    lockedIcon: Boolean,
    onChange: () -> Unit,
) {
    val c = HoloTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(width = 40.dp, height = 52.dp)
                .background(if (lockedIcon) Color(0xFF8C8C8C) else Color(0xFFE6E6E6))
                .border(1.dp, c.divider),
            contentAlignment = Alignment.Center,
        ) {
            if (thumb != null && !lockedIcon) {
                Image(
                    bitmap = thumb.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else if (lockedIcon) {
                Canvas(modifier = Modifier.size(20.dp)) {
                    val s = Stroke(width = 1.7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    drawRect(Color.White, Offset(size.width * 0.22f, size.height * 0.45f), Size(size.width * 0.56f, size.height * 0.44f), style = s)
                    val shackle = Path().apply {
                        moveTo(size.width * 0.33f, size.height * 0.45f)
                        lineTo(size.width * 0.33f, size.height * 0.30f)
                        cubicTo(size.width * 0.33f, size.height * 0.14f, size.width * 0.67f, size.height * 0.14f, size.width * 0.67f, size.height * 0.30f)
                        lineTo(size.width * 0.67f, size.height * 0.45f)
                    }
                    drawPath(shackle, Color.White, style = s)
                }
            } else {
                BasicText("PDF", style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = Color(0xFF222222)))
            }
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            BasicText(
                text = title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, color = c.textStrong),
            )
            Spacer(modifier = Modifier.height(2.dp))
            BasicText(
                text = subtitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, color = c.secondaryText),
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        BasicText(
            text = stringResource(R.string.opt_change),
            modifier = Modifier
                .clickable(role = Role.Button, onClick = onChange)
                .padding(horizontal = 6.dp, vertical = 6.dp),
            style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, letterSpacing = 0.7.sp, color = SecGreen),
        )
    }
}

@Composable
private fun SecPasswordField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    showText: Boolean,
    onToggleShow: (() -> Unit)?,
    showEye: Boolean,
) {
    val c = HoloTheme.colors
    var focused by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        BasicText(
            text = label,
            style = TextStyle(
                fontFamily = HoloFonts.Roboto,
                fontSize = 12.5.sp,
                color = if (focused) SecGreen else c.secondaryText,
            ),
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                visualTransformation = if (showText) VisualTransformation.None else PasswordVisualTransformation(),
                cursorBrush = SolidColor(SecGreen),
                textStyle = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.5.sp, color = c.textStrong),
                modifier = Modifier
                    .weight(1f)
                    .onFocusChanged { focused = it.isFocused },
            )
            if (showEye && onToggleShow != null) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clickable(role = Role.Button, onClick = onToggleShow),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.size(20.dp)) {
                        val stroke = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                        val tint = if (showText) SecGreen else c.secondaryText
                        val eye = Path().apply {
                            moveTo(size.width * 0.08f, size.height * 0.50f)
                            quadraticTo(size.width * 0.50f, size.height * 0.14f, size.width * 0.92f, size.height * 0.50f)
                            quadraticTo(size.width * 0.50f, size.height * 0.86f, size.width * 0.08f, size.height * 0.50f)
                        }
                        drawPath(eye, tint, style = stroke)
                        drawCircle(tint, radius = size.minDimension * 0.14f, center = Offset(size.width * 0.5f, size.height * 0.5f), style = stroke)
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (focused) 2.dp else 1.dp)
                .background(if (focused) SecGreen else c.divider),
        )
    }
}

@Composable
private fun SecCheckRow(
    title: String,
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
        BasicText(
            text = title,
            modifier = Modifier.weight(1f),
            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, color = c.textStrong),
        )
        HoloCheckbox(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SecBottomActionButton(
    label: String,
    iconKind: SecBtnIcon,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val c = HoloTheme.colors
    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.actionBarEdge))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .background(c.actionBar)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val tint = if (enabled) SecGreen else Color(0xFF555555)
        Canvas(modifier = Modifier.size(18.dp)) {
            val s = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            drawRect(tint, Offset(size.width * 0.18f, size.height * 0.44f), Size(size.width * 0.64f, size.height * 0.46f), style = s)
            val shackle = Path().apply {
                moveTo(size.width * 0.30f, size.height * 0.44f)
                lineTo(size.width * 0.30f, size.height * 0.28f)
                if (iconKind == SecBtnIcon.LOCK) {
                    cubicTo(size.width * 0.30f, size.height * 0.10f, size.width * 0.70f, size.height * 0.10f, size.width * 0.70f, size.height * 0.28f)
                    lineTo(size.width * 0.70f, size.height * 0.44f)
                } else {
                    cubicTo(size.width * 0.30f, size.height * 0.10f, size.width * 0.68f, size.height * 0.08f, size.width * 0.72f, size.height * 0.22f)
                }
            }
            drawPath(shackle, tint, style = s)
        }
        Spacer(modifier = Modifier.width(10.dp))
        BasicText(
            text = label,
            style = TextStyle(
                fontFamily = HoloFonts.Roboto,
                fontWeight = FontWeight.Bold,
                fontSize = 13.5.sp,
                letterSpacing = 0.8.sp,
                color = if (enabled) c.textStrong else Color(0xFF666666),
            ),
        )
    }
}

@Composable
private fun SecProgressDialog(
    title: String,
    done: Int,
    total: Int,
    onCancel: () -> Unit,
) {
    val c = HoloTheme.colors
    val safeTot = total.coerceAtLeast(1)
    val frac = (done.toFloat() / safeTot.toFloat()).coerceIn(0.08f, 1f)
    HoloDialog(
        title = title,
        onDismissRequest = onCancel,
        negativeText = stringResource(R.string.sec_cancel),
        onNegative = onCancel,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp)) {
            BasicText(
                text = stringResource(R.string.opt_working_page, done.coerceAtMost(safeTot), safeTot),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.sp, color = c.textStrong),
            )
            Spacer(modifier = Modifier.height(10.dp))
            Box(modifier = Modifier.fillMaxWidth().height(4.dp).background(Color(0xFF2B2B2B))) {
                Box(modifier = Modifier.fillMaxWidth(frac).fillMaxHeight().background(SecGreen))
            }
        }
    }
}

@Composable
private fun SecIndeterminateDialog(
    title: String,
    onCancel: () -> Unit,
) {
    val c = HoloTheme.colors
    HoloDialog(
        title = title,
        onDismissRequest = onCancel,
        negativeText = stringResource(R.string.sec_cancel),
        onNegative = onCancel,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp)) {
            BasicText(
                text = stringResource(R.string.edit_tool_working),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.sp, color = c.textStrong),
            )
            Spacer(modifier = Modifier.height(10.dp))
            Box(modifier = Modifier.fillMaxWidth().height(4.dp).background(Color(0xFF2B2B2B))) {
                Box(modifier = Modifier.fillMaxWidth(0.55f).fillMaxHeight().background(SecGreen))
            }
        }
    }
}

@Composable
private fun SecDoneDialog(
    title: String,
    body: String,
    onDismiss: () -> Unit,
    onShare: () -> Unit,
    onOpen: () -> Unit,
) {
    val c = HoloTheme.colors
    HoloDialog(
        title = title,
        onDismissRequest = onDismiss,
        negativeText = stringResource(R.string.opt_share),
        onNegative = onShare,
        positiveText = stringResource(R.string.opt_open),
        onPositive = onOpen,
    ) {
        BasicText(
            text = body,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.5.sp, lineHeight = 20.sp, color = c.textStrong),
        )
    }
}

private fun shareSecPdf(context: Context, saved: EditToolResult) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        putExtra(Intent.EXTRA_STREAM, saved.shareUri)
        clipData = ClipData.newRawUri(saved.outputName, saved.shareUri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, saved.outputName).apply {
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    })
}

private fun openSecPdf(
    context: Context,
    saved: EditToolResult,
    onOpenDocument: (String) -> Unit,
    onBack: () -> Unit,
) {
    if (saved.docId != null) {
        onOpenDocument(saved.docId)
    } else {
        val intent = Intent(context, FileViewerActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            setDataAndType(saved.shareUri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(intent)
        onBack()
    }
}

private fun openExternalPdfChooser(context: Context, saved: EditToolResult) {
    val view = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(saved.shareUri, "application/pdf")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching {
        context.startActivity(Intent.createChooser(view, saved.outputName).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        })
    }.onFailure {
        val fallback = Intent(context, FileViewerActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            setDataAndType(saved.shareUri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(fallback)
    }
}
