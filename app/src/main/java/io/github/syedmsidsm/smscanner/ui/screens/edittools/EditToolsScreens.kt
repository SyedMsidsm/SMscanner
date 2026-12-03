package io.github.syedmsidsm.smscanner.ui.screens.edittools

import android.content.ClipData
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.syedmsidsm.smscanner.R
import io.github.syedmsidsm.smscanner.di.AppContainer
import io.github.syedmsidsm.smscanner.domain.edittools.CropPagesEngine
import io.github.syedmsidsm.smscanner.domain.edittools.EditToolResult
import io.github.syedmsidsm.smscanner.domain.edittools.EditToolSource
import io.github.syedmsidsm.smscanner.domain.edittools.EditToolsRunner
import io.github.syedmsidsm.smscanner.domain.edittools.PageNumbersEngine
import io.github.syedmsidsm.smscanner.domain.edittools.PdfFormEngine
import io.github.syedmsidsm.smscanner.domain.edittools.WatermarkToolEngine
import io.github.syedmsidsm.smscanner.domain.tools.OrganizeOps
import io.github.syedmsidsm.smscanner.ui.holo.HoloCheckbox
import io.github.syedmsidsm.smscanner.ui.holo.HoloDialog
import io.github.syedmsidsm.smscanner.ui.holo.HoloFonts
import io.github.syedmsidsm.smscanner.ui.holo.HoloTheme
import io.github.syedmsidsm.smscanner.ui.screens.viewer.FileViewerActivity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.hypot
import kotlin.math.roundToInt

private val EditGreen = Color(0xFF33D69B)
private val PreviewDark = Color(0xFF141414)

enum class Block23EditToolKind {
    PAGE_NUMBERS,
    WATERMARK,
    CROP_PAGES,
    FORMS,
}

// ── 23.1 Page numbers (08 Board 24) ─────────────────────────────────────────

@Composable
fun PageNumbersToolScreen(
    source: EditToolSource,
    container: AppContainer,
    onBack: () -> Unit,
    onOpenDocument: (String) -> Unit,
) {
    val c = HoloTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val failedMsg = stringResource(R.string.edit_tool_failed)

    var position by remember { mutableStateOf(PageNumbersEngine.Position.BOTTOM_CENTER) }
    var format by remember { mutableStateOf(PageNumbersEngine.NumberFormat.PAGE_X_OF_N) }
    var startNumber by remember { mutableIntStateOf(1) }
    var skipFirstPage by remember { mutableStateOf(true) }
    var arabicDigits by remember { mutableStateOf(false) }
    var fontSizePt by remember { mutableIntStateOf(11) }
    var showStartDialog by remember { mutableStateOf(false) }

    var previewBmp by remember { mutableStateOf<Bitmap?>(null) }
    var working by remember { mutableStateOf(false) }
    var doneResult by remember { mutableStateOf<EditToolResult?>(null) }

    val previewIdx = if (skipFirstPage && source.pageCount > 1) 1 else 0
    LaunchedEffect(source, previewIdx) {
        val bmp = withContext(Dispatchers.IO) {
            runCatching {
                val pdf = EditToolsRunner.resolveSourcePdf(context, container, source)
                EditToolsRunner.renderPdfPagePreview(pdf, previewIdx, maxWidthPx = 640)
            }.getOrNull()
        }
        previewBmp?.recycle()
        previewBmp = bmp
    }
    DisposableEffect(Unit) {
        onDispose { previewBmp?.recycle() }
    }

    val config = PageNumbersEngine.Config(
        position = position,
        format = format,
        startNumber = startNumber,
        skipFirstPage = skipFirstPage,
        arabicIndicDigits = arabicDigits,
        fontSizePt = fontSizePt,
    )
    val liveLabel = PageNumbersEngine.formatLabel(
        zeroBasedPageIdx = previewIdx,
        totalPages = source.pageCount.coerceAtLeast(1),
        config = config,
    ) ?: PageNumbersEngine.formatLabel(
        zeroBasedPageIdx = 0,
        totalPages = source.pageCount.coerceAtLeast(1),
        config = config.copy(skipFirstPage = false),
    ).orEmpty()

    BackHandler(enabled = !working) { onBack() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.page)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        EditToolTopBar(
            title = stringResource(R.string.edit_pn_title),
            subtitle = if (source.pageCount == 1) {
                stringResource(R.string.edit_tool_pages_sub_one, source.displayName)
            } else {
                stringResource(R.string.edit_tool_pages_sub, source.displayName, source.pageCount)
            },
            onBack = { if (!working) onBack() },
        )

        Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            // Live page preview (Board 24)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .background(PreviewDark)
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .aspectRatio(0.71f)
                        .background(Color.White)
                        .border(1.dp, Color(0xFF333333)),
                ) {
                    val bmp = previewBmp
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    val align = when (position) {
                        PageNumbersEngine.Position.TOP_LEFT -> Alignment.TopStart
                        PageNumbersEngine.Position.TOP_CENTER -> Alignment.TopCenter
                        PageNumbersEngine.Position.TOP_RIGHT -> Alignment.TopEnd
                        PageNumbersEngine.Position.BOTTOM_LEFT -> Alignment.BottomStart
                        PageNumbersEngine.Position.BOTTOM_CENTER -> Alignment.BottomCenter
                        PageNumbersEngine.Position.BOTTOM_RIGHT -> Alignment.BottomEnd
                    }
                    BasicText(
                        text = liveLabel,
                        maxLines = 1,
                        modifier = Modifier
                            .align(align)
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .background(Color(0xD9FFFFFF), RoundedCornerShape(2.dp))
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                        style = TextStyle(
                            fontFamily = if (arabicDigits) HoloFonts.NotoArabic else HoloFonts.Roboto,
                            fontSize = (fontSizePt * 0.72f).coerceIn(7f, 14f).sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF1E1E1E),
                        ),
                    )
                }
            }

            // 6 position tiles (Board 24)
            val positions = listOf(
                Triple(PageNumbersEngine.Position.TOP_LEFT, R.string.edit_pn_pos_tl, 0f to 0f),
                Triple(PageNumbersEngine.Position.TOP_CENTER, R.string.edit_pn_pos_tc, 0.5f to 0f),
                Triple(PageNumbersEngine.Position.TOP_RIGHT, R.string.edit_pn_pos_tr, 1f to 0f),
                Triple(PageNumbersEngine.Position.BOTTOM_LEFT, R.string.edit_pn_pos_bl, 0f to 1f),
                Triple(PageNumbersEngine.Position.BOTTOM_CENTER, R.string.edit_pn_pos_bc, 0.5f to 1f),
                Triple(PageNumbersEngine.Position.BOTTOM_RIGHT, R.string.edit_pn_pos_br, 1f to 1f),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                for ((pos, labelRes, anchor) in positions) {
                    val sel = pos == position
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .height(82.dp)
                            .background(if (sel) Color(0xFF12231D) else c.panel)
                            .border(if (sel) 1.5.dp else 1.dp, if (sel) EditGreen else c.divider)
                            .clickable(role = Role.RadioButton) { position = pos }
                            .padding(vertical = 6.dp, horizontal = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        // Mini white page glyph with position dot
                        Box(
                            modifier = Modifier
                                .size(width = 28.dp, height = 38.dp)
                                .background(Color.White)
                                .padding(3.dp),
                        ) {
                            val dotAlign = when {
                                anchor.second < 0.5f && anchor.first < 0.3f -> Alignment.TopStart
                                anchor.second < 0.5f && anchor.first > 0.7f -> Alignment.TopEnd
                                anchor.second < 0.5f -> Alignment.TopCenter
                                anchor.first < 0.3f -> Alignment.BottomStart
                                anchor.first > 0.7f -> Alignment.BottomEnd
                                else -> Alignment.BottomCenter
                            }
                            Box(
                                modifier = Modifier
                                    .align(dotAlign)
                                    .size(width = 8.dp, height = 3.5.dp)
                                    .background(if (sel) EditGreen else Color(0xFF666666)),
                            )
                        }
                        BasicText(
                            text = stringResource(labelRes),
                            maxLines = 2,
                            style = TextStyle(
                                fontFamily = HoloFonts.Roboto,
                                fontSize = 10.5.sp,
                                lineHeight = 12.sp,
                                textAlign = TextAlign.Center,
                                color = if (sel) EditGreen else c.text,
                            ),
                        )
                    }
                }
            }

            // 3 format segmented tabs (Board 24)
            HoloSegmentedTabs(
                labels = listOf(
                    stringResource(R.string.edit_pn_fmt_plain),
                    stringResource(R.string.edit_pn_fmt_page_of, source.pageCount.coerceAtLeast(1)),
                    stringResource(R.string.edit_pn_fmt_slash, source.pageCount.coerceAtLeast(1)),
                ),
                selectedIndex = format.ordinal,
                onSelect = { format = PageNumbersEngine.NumberFormat.entries[it] },
            )

            // Start at row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showStartDialog = true }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicText(
                    text = stringResource(R.string.edit_pn_start_at),
                    modifier = Modifier.weight(1f),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, color = c.textStrong),
                )
                BasicText(
                    text = startNumber.toString(),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = EditGreen),
                )
            }
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))

            // Skip first page checkbox
            EditCheckboxRow(
                title = stringResource(R.string.edit_pn_skip_first),
                subtitle = null,
                checked = skipFirstPage,
                onCheckedChange = { skipFirstPage = it },
            )
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))

            // Arabic-Indic digits checkbox
            EditCheckboxRow(
                title = stringResource(R.string.edit_pn_arabic_digits),
                subtitle = stringResource(R.string.edit_pn_arabic_digits_sub),
                checked = arabicDigits,
                onCheckedChange = { arabicDigits = it },
            )
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))

            // Font size slider (8..20 pt)
            HoloSliderRow(
                label = stringResource(R.string.edit_pn_size),
                valueText = stringResource(R.string.edit_pn_size_pt, fontSizePt),
                fraction = (fontSizePt - 8) / 12f,
                onFractionChange = { f -> fontSizePt = (8 + (f * 12f).roundToInt()).coerceIn(8, 20) },
            )
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))
        }

        // Bottom primary CTA
        EditPrimaryBottomButton(
            label = if (working) stringResource(R.string.edit_tool_working) else stringResource(R.string.edit_pn_btn),
            enabled = !working,
            onClick = {
                working = true
                scope.launch {
                    try {
                        val inPdf = EditToolsRunner.resolveSourcePdf(context, container, source)
                        val tmpOut = EditToolsRunner.tempWorkPdf(context, "numbered")
                        PageNumbersEngine.applyToPdfFile(context, inPdf, tmpOut, config)
                        val res = EditToolsRunner.finalizeEditedPdf(context, container, tmpOut, source.displayName, "numbered")
                        tmpOut.delete()
                        doneResult = res
                    } catch (e: CancellationException) {
                        throw e
                    } catch (t: Throwable) {
                        Toast.makeText(context, t.message ?: failedMsg, Toast.LENGTH_LONG).show()
                    } finally {
                        working = false
                    }
                }
            },
        )
    }

    if (showStartDialog) {
        var draft by remember { mutableStateOf(startNumber.toString()) }
        HoloDialog(
            title = stringResource(R.string.edit_pn_start_at),
            onDismissRequest = { showStartDialog = false },
            negativeText = stringResource(R.string.dialog_cancel),
            onNegative = { showStartDialog = false },
            positiveText = stringResource(R.string.dialog_ok),
            onPositive = {
                startNumber = (draft.trim().toIntOrNull() ?: 1).coerceIn(1, 9999)
                showStartDialog = false
            },
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp)) {
                BasicTextField(
                    value = draft,
                    onValueChange = { draft = it.filter { ch -> ch.isDigit() }.take(4) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    cursorBrush = SolidColor(EditGreen),
                    textStyle = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 18.sp, color = c.textStrong),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(6.dp))
                Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(EditGreen))
            }
        }
    }

    doneResult?.let { res ->
        EditToolDoneDialog(
            result = res,
            onOpen = {
                doneResult = null
                onBack()
                if (res.docId != null) onOpenDocument(res.docId) else openPdfExternally(context, res)
            },
            onShare = { shareEditResult(context, res) },
            onDone = {
                doneResult = null
                onBack()
            },
        )
    }
}

// ── 23.2 Watermark tool (08 Board 25 — batch 1 or N documents/PDFs) ─────────

@Composable
fun WatermarkToolScreen(
    sources: List<EditToolSource>,
    allDocs: List<io.github.syedmsidsm.smscanner.data.db.DocumentEntity>,
    coverThumbs: Map<String, String>,
    phoneStagingDir: File,
    container: AppContainer,
    onBack: () -> Unit,
    onOpenDocument: (String) -> Unit,
) {
    val c = HoloTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val failedMsg = stringResource(R.string.edit_tool_failed)

    var batchSources by remember { mutableStateOf(sources) }
    var activePreviewIdx by remember { mutableIntStateOf(0) }
    var showAddSourceDialog by remember { mutableStateOf(false) }
    var showAddDocsPicker by remember { mutableStateOf(false) }
    var addPickedDocIds by remember { mutableStateOf<List<String>>(emptyList()) }

    var kind by remember { mutableStateOf(WatermarkToolEngine.Kind.TEXT) }
    var text by remember { mutableStateOf("COPY") }
    var strength by remember { mutableIntStateOf(15) } // 5..60
    var pictureSize by remember { mutableIntStateOf(55) } // 20..90
    var diagonal by remember { mutableStateOf(true) }
    var pagesSpec by remember { mutableStateOf("") } // blank = all pages
    var showPagesDialog by remember { mutableStateOf(false) }

    var pictureBmp by remember { mutableStateOf<Bitmap?>(null) }
    var previewBmp by remember { mutableStateOf<Bitmap?>(null) }
    var working by remember { mutableStateOf(false) }
    var doneResult by remember { mutableStateOf<EditToolResult?>(null) }

    val safePreviewIdx = activePreviewIdx.coerceIn(0, (batchSources.size - 1).coerceAtLeast(0))
    val activeSource = batchSources.getOrNull(safePreviewIdx)
    LaunchedEffect(activeSource) {
        val src = activeSource ?: return@LaunchedEffect
        val bmp = withContext(Dispatchers.IO) {
            runCatching {
                val pdf = EditToolsRunner.resolveSourcePdf(context, container, src)
                EditToolsRunner.renderPdfPagePreview(pdf, 0, maxWidthPx = 640)
            }.getOrNull()
        }
        previewBmp?.recycle()
        previewBmp = bmp
    }
    DisposableEffect(Unit) {
        onDispose {
            previewBmp?.recycle()
            pictureBmp?.recycle()
        }
    }

    val addPhonePdfsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            val added = ArrayList<EditToolSource>()
            for (u in uris) {
                when (val probe = io.github.syedmsidsm.smscanner.domain.tools.MergeEngine.stageAndProbePhonePdf(context, u, phoneStagingDir)) {
                    is io.github.syedmsidsm.smscanner.domain.tools.MergeEngine.PhonePdfProbeResult.Ready -> {
                        added.add(
                            EditToolSource.PhonePdf(
                                pdfFile = probe.pdf.unlockedFile,
                                displayName = probe.pdf.displayName,
                                pageCount = probe.pdf.pageCount,
                            ),
                        )
                    }
                    is io.github.syedmsidsm.smscanner.domain.tools.MergeEngine.PhonePdfProbeResult.Failed -> {
                        Toast.makeText(context, probe.reason, Toast.LENGTH_SHORT).show()
                    }
                    else -> Unit
                }
            }
            if (added.isNotEmpty()) {
                val existingNames = batchSources
                    .filterIsInstance<EditToolSource.PhonePdf>()
                    .map { it.displayName to it.pageCount }
                    .toSet()
                val fresh = added.filter {
                    it !is EditToolSource.PhonePdf || (it.displayName to it.pageCount) !in existingNames
                }
                if (fresh.isNotEmpty()) {
                    batchSources = batchSources + fresh
                    activePreviewIdx = batchSources.lastIndex
                }
            }
        }
    }

    val pickImageLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val loaded = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { ins ->
                        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        val bytes = ins.readBytes()
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
                        var sample = 1
                        while (opts.outWidth / sample > 1200 || opts.outHeight / sample > 1200) sample *= 2
                        val decOpts = BitmapFactory.Options().apply { inSampleSize = sample }
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decOpts)
                    }
                }.getOrNull()
            }
            if (loaded != null) {
                pictureBmp?.recycle()
                pictureBmp = loaded
            }
        }
    }

    BackHandler(enabled = !working) {
        when {
            showAddDocsPicker -> showAddDocsPicker = false
            showAddSourceDialog -> showAddSourceDialog = false
            else -> onBack()
        }
    }

    val canRun = !working && batchSources.isNotEmpty() && when (kind) {
        WatermarkToolEngine.Kind.TEXT -> text.isNotBlank()
        WatermarkToolEngine.Kind.PICTURE -> pictureBmp != null
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(c.page)
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            EditToolTopBar(
                title = stringResource(R.string.edit_wm_title),
                subtitle = if (batchSources.size > 1) {
                    stringResource(R.string.edit_tool_docs_count, batchSources.size)
                } else {
                    val s = activeSource
                    if (s == null) "" else if (s.pageCount == 1) {
                        stringResource(R.string.edit_tool_pages_sub_one, s.displayName)
                    } else {
                        stringResource(R.string.edit_tool_pages_sub, s.displayName, s.pageCount)
                    }
                },
                actionLabel = stringResource(R.string.edit_tool_add_more),
                onAction = { if (!working) showAddSourceDialog = true },
                onBack = { if (!working) onBack() },
            )

            Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                // Live watermark preview (Board 25)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .background(PreviewDark)
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .aspectRatio(0.71f)
                            .background(Color.White)
                            .border(1.dp, Color(0xFF333333)),
                        contentAlignment = Alignment.Center,
                    ) {
                        previewBmp?.let { bmp ->
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        val alphaVal = strength.coerceIn(5, 60) / 100f
                        val rotDeg = if (diagonal) -35f else 0f
                        if (kind == WatermarkToolEngine.Kind.TEXT && text.isNotBlank()) {
                            BasicText(
                                text = text.trim(),
                                maxLines = 2,
                                modifier = Modifier
                                    .graphicsLayer { rotationZ = rotDeg }
                                    .alpha(alphaVal)
                                    .padding(horizontal = 6.dp),
                                style = TextStyle(
                                    fontFamily = HoloFonts.Roboto,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = (32f / (text.trim().length.coerceAtLeast(4) / 4f).coerceIn(1f, 2.5f)).sp,
                                    color = Color.Black,
                                    textAlign = TextAlign.Center,
                                ),
                            )
                        } else if (kind == WatermarkToolEngine.Kind.PICTURE && pictureBmp != null) {
                            Image(
                                bitmap = pictureBmp!!.asImageBitmap(),
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth(pictureSize / 100f)
                                    .graphicsLayer { rotationZ = rotDeg }
                                    .alpha(alphaVal),
                            )
                        }
                    }
                }

                // Batch document chips — tap to preview that document, tap ✕ to remove when > 1
                if (batchSources.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(c.panel)
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        batchSources.forEachIndexed { idx, src ->
                            val isSel = idx == safePreviewIdx
                            Row(
                                modifier = Modifier
                                    .background(if (isSel) Color(0xFF13261F) else c.page, RoundedCornerShape(3.dp))
                                    .border(1.dp, if (isSel) EditGreen else c.divider, RoundedCornerShape(3.dp))
                                    .clickable { activePreviewIdx = idx }
                                    .padding(start = 10.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                BasicText(
                                    text = src.displayName.take(22),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = TextStyle(
                                        fontFamily = HoloFonts.Roboto,
                                        fontSize = 12.sp,
                                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isSel) EditGreen else c.textStrong,
                                    ),
                                )
                                BasicText(
                                    text = "✕",
                                    modifier = Modifier
                                        .clickable(role = Role.Button) {
                                            if (batchSources.size > 1) {
                                                batchSources = batchSources.filterIndexed { i, _ -> i != idx }
                                                activePreviewIdx = activePreviewIdx.coerceIn(0, (batchSources.size - 1).coerceAtLeast(0))
                                            }
                                        }
                                        .padding(horizontal = 4.dp),
                                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.sp, color = c.secondaryText),
                                )
                            }
                        }
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))
                }

            // TEXT | PICTURE tabs
            HoloSegmentedTabs(
                labels = listOf(
                    stringResource(R.string.edit_wm_tab_text),
                    stringResource(R.string.edit_wm_tab_picture),
                ),
                selectedIndex = kind.ordinal,
                onSelect = { kind = WatermarkToolEngine.Kind.entries[it] },
            )

            if (kind == WatermarkToolEngine.Kind.TEXT) {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                    BasicText(
                        text = stringResource(R.string.edit_wm_text_label),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.5.sp, color = c.secondaryText),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(modifier = Modifier.fillMaxWidth()) {
                        if (text.isEmpty()) {
                            BasicText(
                                text = stringResource(R.string.edit_wm_text_hint),
                                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 17.sp, color = c.secondaryText),
                            )
                        }
                        BasicTextField(
                            value = text,
                            onValueChange = { text = it.take(40) },
                            singleLine = true,
                            cursorBrush = SolidColor(EditGreen),
                            textStyle = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 17.sp, color = c.textStrong),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            pickImageLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        BasicText(
                            text = if (pictureBmp != null) stringResource(R.string.edit_wm_picture_ready) else stringResource(R.string.edit_wm_picture_none),
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.5.sp, color = c.textStrong),
                        )
                    }
                    BasicText(
                        text = if (pictureBmp != null) stringResource(R.string.edit_wm_change_picture) else stringResource(R.string.edit_wm_pick_picture),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = EditGreen),
                    )
                }
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))
                HoloSliderRow(
                    label = stringResource(R.string.edit_wm_picture_size),
                    valueText = stringResource(R.string.edit_wm_percent, pictureSize),
                    fraction = (pictureSize - 20) / 70f,
                    onFractionChange = { f -> pictureSize = (20 + (f * 70f).roundToInt()).coerceIn(20, 90) },
                )
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))
            }

            // Strength slider (5..60%)
            HoloSliderRow(
                label = stringResource(R.string.edit_wm_strength),
                valueText = stringResource(R.string.edit_wm_percent, strength),
                fraction = (strength - 5) / 55f,
                onFractionChange = { f -> strength = (5 + (f * 55f).roundToInt()).coerceIn(5, 60) },
            )
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))

            // DIAGONAL | STRAIGHT
            HoloSegmentedTabs(
                labels = listOf(
                    stringResource(R.string.edit_wm_diagonal),
                    stringResource(R.string.edit_wm_straight),
                ),
                selectedIndex = if (diagonal) 0 else 1,
                onSelect = { diagonal = it == 0 },
            )

            // Pages row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showPagesDialog = true }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    BasicText(
                        text = stringResource(R.string.edit_wm_pages),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, color = c.textStrong),
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    BasicText(
                        text = if (pagesSpec.isBlank()) {
                            stringResource(R.string.edit_wm_pages_all)
                        } else {
                            stringResource(R.string.edit_wm_pages_chosen, pagesSpec.trim())
                        },
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, color = c.secondaryText),
                    )
                }
                BasicText("›", style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 22.sp, color = c.secondaryText))
            }
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))
        }

        val btnLabel = when {
            working -> stringResource(R.string.edit_tool_working)
            batchSources.size > 1 -> stringResource(R.string.edit_wm_btn_many, batchSources.size)
            else -> stringResource(R.string.edit_wm_btn_one)
        }
        EditPrimaryBottomButton(
            label = btnLabel,
            enabled = canRun,
            onClick = {
                working = true
                scope.launch {
                    try {
                        val results = ArrayList<EditToolResult>(batchSources.size)
                        for (src in batchSources) {
                            val selectedSet = parseChosenPagesSet(pagesSpec, src.pageCount)
                            val cfg = WatermarkToolEngine.Config(
                                kind = kind,
                                text = text,
                                strengthPercent = strength,
                                pictureSizePercent = pictureSize,
                                diagonal = diagonal,
                                selectedPages = selectedSet,
                            )
                            val inPdf = EditToolsRunner.resolveSourcePdf(context, container, src)
                            val tmpOut = EditToolsRunner.tempWorkPdf(context, "watermarked")
                            WatermarkToolEngine.applyToPdfFile(context, inPdf, tmpOut, cfg, pictureBmp)
                            val r = EditToolsRunner.finalizeEditedPdf(context, container, tmpOut, src.displayName, "watermarked")
                            tmpOut.delete()
                            results.add(r)
                        }
                        val first = results.first()
                        doneResult = first.copy(
                            itemCount = results.size,
                            allShareUris = results.map { it.shareUri },
                        )
                    } catch (e: CancellationException) {
                        throw e
                    } catch (t: Throwable) {
                        Toast.makeText(context, t.message ?: failedMsg, Toast.LENGTH_LONG).show()
                    } finally {
                        working = false
                    }
                }
            },
        )
        }

        // In-place + ADD source dialog (never unmounts WatermarkToolScreen or loses user settings)
        if (showAddSourceDialog) {
            io.github.syedmsidsm.smscanner.ui.screens.tools.ToolSourceDialog(
                title = stringResource(R.string.edit_wm_title),
                onDismiss = { showAddSourceDialog = false },
                onPickSmscanner = {
                    showAddSourceDialog = false
                    addPickedDocIds = emptyList()
                    showAddDocsPicker = true
                },
                onPickPhonePdfs = {
                    showAddSourceDialog = false
                    addPhonePdfsLauncher.launch(arrayOf("application/pdf"))
                },
            )
        }

        // In-place SMscanner multi-doc picker overlay
        if (showAddDocsPicker) {
            val alreadyIds = remember(batchSources) {
                batchSources.filterIsInstance<EditToolSource.SmscannerDoc>().map { it.docId }.toSet()
            }
            val remainingDocs = remember(allDocs, alreadyIds) {
                allDocs.filter { it.kind != "EXPORT_FILE" && it.id !in alreadyIds }
            }
            io.github.syedmsidsm.smscanner.ui.screens.tools.ToolPickDocsScreen(
                docs = remainingDocs,
                coverThumbPaths = coverThumbs,
                fileStore = container.fileStore,
                selectedOrderedIds = addPickedDocIds,
                minSelection = 1,
                singlePick = false,
                onToggleDoc = { docId ->
                    addPickedDocIds = if (docId in addPickedDocIds) addPickedDocIds - docId else addPickedDocIds + docId
                },
                onCancel = { showAddDocsPicker = false },
                onNext = {
                    val chosen = addPickedDocIds.mapNotNull { id ->
                        remainingDocs.firstOrNull { it.id == id }?.let { doc ->
                            EditToolSource.SmscannerDoc(
                                docId = doc.id,
                                displayName = doc.name,
                                pageCount = doc.pageCount.coerceAtLeast(1),
                            )
                        }
                    }
                    if (chosen.isNotEmpty()) {
                        batchSources = batchSources + chosen
                        activePreviewIdx = batchSources.lastIndex
                    }
                    showAddDocsPicker = false
                },
            )
        }
    }

    if (showPagesDialog) {
        var draft by remember { mutableStateOf(pagesSpec) }
        HoloDialog(
            title = stringResource(R.string.edit_wm_pages_dialog_title),
            onDismissRequest = { showPagesDialog = false },
            negativeText = stringResource(R.string.dialog_cancel),
            onNegative = { showPagesDialog = false },
            positiveText = stringResource(R.string.dialog_ok),
            onPositive = {
                pagesSpec = draft.trim()
                showPagesDialog = false
            },
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp)) {
                BasicText(
                    text = stringResource(R.string.edit_wm_pages_dialog_hint),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, color = c.secondaryText),
                )
                Spacer(modifier = Modifier.height(10.dp))
                BasicTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    singleLine = true,
                    cursorBrush = SolidColor(EditGreen),
                    textStyle = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, color = c.textStrong),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(6.dp))
                Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(EditGreen))
            }
        }
    }

    doneResult?.let { res ->
        EditToolDoneDialog(
            result = res,
            onOpen = {
                doneResult = null
                onBack()
                if (res.docId != null) onOpenDocument(res.docId) else openPdfExternally(context, res)
            },
            onShare = { shareEditResult(context, res) },
            onDone = {
                doneResult = null
                onBack()
            },
        )
    }
}

private fun parseChosenPagesSet(spec: String, pageCount: Int): Set<Int> {
    if (spec.isBlank() || pageCount <= 0) return emptySet()
    val res = OrganizeOps.parseSplitRanges(spec, pageCount)
    return if (res is OrganizeOps.SplitPlanResult.Valid) {
        res.parts.flatMap { it.zeroBasedIndices }.toSet()
    } else {
        emptySet()
    }
}

// ── 23.3 Crop pages (08 Board 26 — 8 draggable handles, ALL / THIS PAGE) ───

private enum class CropDragHandle {
    NONE, TL, T, TR, R, BR, B, BL, L, MOVE
}

@Composable
fun CropPagesToolScreen(
    source: EditToolSource,
    container: AppContainer,
    onBack: () -> Unit,
    onOpenDocument: (String) -> Unit,
) {
    val c = HoloTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val failedMsg = stringResource(R.string.edit_tool_failed)

    var pageIndex by remember { mutableIntStateOf(0) }
    var applyToAll by remember { mutableStateOf(true) }
    var allBox by remember { mutableStateOf(CropPagesEngine.NormalizedCropBox(0.08f, 0.08f, 0.92f, 0.92f)) }
    val perPageBoxes = remember { mutableStateMapOf<Int, CropPagesEngine.NormalizedCropBox>() }

    var resolvedPdf by remember { mutableStateOf<File?>(null) }
    var pageBmp by remember { mutableStateOf<Bitmap?>(null) }
    var working by remember { mutableStateOf(false) }
    var doneResult by remember { mutableStateOf<EditToolResult?>(null) }

    val activeBox = if (applyToAll) allBox else (perPageBoxes[pageIndex] ?: allBox)
    fun updateActiveBox(next: CropPagesEngine.NormalizedCropBox) {
        val clamped = next.clamped(minSpan = 0.12f)
        if (applyToAll) {
            allBox = clamped
        } else {
            perPageBoxes[pageIndex] = clamped
        }
    }

    LaunchedEffect(source) {
        resolvedPdf = withContext(Dispatchers.IO) {
            runCatching { EditToolsRunner.resolveSourcePdf(context, container, source) }.getOrNull()
        }
    }
    LaunchedEffect(resolvedPdf, pageIndex) {
        val pdf = resolvedPdf ?: return@LaunchedEffect
        val bmp = EditToolsRunner.renderPdfPagePreview(pdf, pageIndex, maxWidthPx = 1080)
        pageBmp?.recycle()
        pageBmp = bmp
    }
    DisposableEffect(Unit) {
        onDispose { pageBmp?.recycle() }
    }

    BackHandler(enabled = !working) { onBack() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.page)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Board 26 done-bar: ✕ CANCEL | ✓ CROP
        EditCancelDoneBar(
            cancelLabel = stringResource(R.string.edit_crop_cancel),
            doneLabel = if (working) stringResource(R.string.edit_tool_working) else stringResource(R.string.edit_crop_done),
            doneEnabled = !working && resolvedPdf != null,
            onCancel = { if (!working) onBack() },
            onDone = {
                val pdf = resolvedPdf ?: return@EditCancelDoneBar
                working = true
                scope.launch {
                    try {
                        val tmpOut = EditToolsRunner.tempWorkPdf(context, "cropped")
                        CropPagesEngine.cropPdfFile(
                            context = context,
                            inputPdf = pdf,
                            outputPdf = tmpOut,
                            applyToAll = applyToAll,
                            allPagesBox = allBox,
                            perPageBoxes = perPageBoxes.toMap(),
                        )
                        val res = EditToolsRunner.finalizeEditedPdf(context, container, tmpOut, source.displayName, "cropped")
                        tmpOut.delete()
                        doneResult = res
                    } catch (e: CancellationException) {
                        throw e
                    } catch (t: Throwable) {
                        Toast.makeText(context, t.message ?: failedMsg, Toast.LENGTH_LONG).show()
                    } finally {
                        working = false
                    }
                }
            },
        )

        // Interactive page crop area (#141414)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(PreviewDark)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                val bmp = pageBmp
                val pageAspect = if (bmp != null && bmp.height > 0) bmp.width.toFloat() / bmp.height.toFloat() else 0.707f
                val maxW = maxWidth
                val maxH = maxHeight
                val fitW = if (maxW / maxH > pageAspect) maxH * pageAspect else maxW
                val fitH = fitW / pageAspect
                val density = LocalDensity.current
                val boxWPx = with(density) { fitW.toPx() }.coerceAtLeast(1f)
                val boxHPx = with(density) { fitH.toPx() }.coerceAtLeast(1f)
                val hitRadiusPx = with(density) { 28.dp.toPx() }

                var dragHandle by remember { mutableStateOf(CropDragHandle.NONE) }
                val latestBoxState = remember { mutableStateOf(activeBox) }
                latestBoxState.value = activeBox

                Box(
                    modifier = Modifier
                        .size(width = fitW, height = fitH)
                        .background(Color.White)
                        .pointerInput(pageIndex, applyToAll, boxWPx, boxHPx) {
                            detectDragGestures(
                                onDragStart = { start ->
                                    val b = latestBoxState.value
                                    val lx = b.left * boxWPx
                                    val rx = b.right * boxWPx
                                    val ty = b.top * boxHPx
                                    val by = b.bottom * boxHPx
                                    val mx = (lx + rx) / 2f
                                    val my = (ty + by) / 2f
                                    val handles = listOf(
                                        CropDragHandle.TL to Offset(lx, ty),
                                        CropDragHandle.TR to Offset(rx, ty),
                                        CropDragHandle.BL to Offset(lx, by),
                                        CropDragHandle.BR to Offset(rx, by),
                                        CropDragHandle.T to Offset(mx, ty),
                                        CropDragHandle.B to Offset(mx, by),
                                        CropDragHandle.L to Offset(lx, my),
                                        CropDragHandle.R to Offset(rx, my),
                                    )
                                    val nearest = handles.minByOrNull { hypot(start.x - it.second.x, start.y - it.second.y) }
                                    dragHandle = when {
                                        nearest != null && hypot(start.x - nearest.second.x, start.y - nearest.second.y) <= hitRadiusPx -> nearest.first
                                        start.x in lx..rx && start.y in ty..by -> CropDragHandle.MOVE
                                        else -> CropDragHandle.NONE
                                    }
                                },
                                onDragEnd = { dragHandle = CropDragHandle.NONE },
                                onDragCancel = { dragHandle = CropDragHandle.NONE },
                                onDrag = { change, dragAmount ->
                                    if (dragHandle == CropDragHandle.NONE) return@detectDragGestures
                                    change.consume()
                                    val dx = dragAmount.x / boxWPx
                                    val dy = dragAmount.y / boxHPx
                                    val b = latestBoxState.value
                                    val next = when (dragHandle) {
                                        CropDragHandle.TL -> b.copy(left = b.left + dx, top = b.top + dy)
                                        CropDragHandle.T -> b.copy(top = b.top + dy)
                                        CropDragHandle.TR -> b.copy(right = b.right + dx, top = b.top + dy)
                                        CropDragHandle.R -> b.copy(right = b.right + dx)
                                        CropDragHandle.BR -> b.copy(right = b.right + dx, bottom = b.bottom + dy)
                                        CropDragHandle.B -> b.copy(bottom = b.bottom + dy)
                                        CropDragHandle.BL -> b.copy(left = b.left + dx, bottom = b.bottom + dy)
                                        CropDragHandle.L -> b.copy(left = b.left + dx)
                                        CropDragHandle.MOVE -> {
                                            val w = b.right - b.left
                                            val h = b.bottom - b.top
                                            val nl = (b.left + dx).coerceIn(0f, 1f - w)
                                            val nt = (b.top + dy).coerceIn(0f, 1f - h)
                                            CropPagesEngine.NormalizedCropBox(nl, nt, nl + w, nt + h)
                                        }
                                        CropDragHandle.NONE -> b
                                    }
                                    updateActiveBox(next)
                                },
                            )
                        },
                ) {
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    // Darkened exterior + green crop border + 8 handles (Board 26)
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val lx = activeBox.left * size.width
                        val rx = activeBox.right * size.width
                        val ty = activeBox.top * size.height
                        val by = activeBox.bottom * size.height
                        val shade = Color(0x8C000000)

                        drawRect(shade, Offset(0f, 0f), Size(size.width, ty))
                        drawRect(shade, Offset(0f, by), Size(size.width, size.height - by))
                        drawRect(shade, Offset(0f, ty), Size(lx, by - ty))
                        drawRect(shade, Offset(rx, ty), Size(size.width - rx, by - ty))

                        drawRect(
                            color = EditGreen,
                            topLeft = Offset(lx, ty),
                            size = Size(rx - lx, by - ty),
                            style = Stroke(width = 2.dp.toPx()),
                        )

                        val r = 6.dp.toPx()
                        val mx = (lx + rx) / 2f
                        val my = (ty + by) / 2f
                        val pts = listOf(
                            Offset(lx, ty), Offset(mx, ty), Offset(rx, ty),
                            Offset(rx, my), Offset(rx, by), Offset(mx, by),
                            Offset(lx, by), Offset(lx, my),
                        )
                        for (pt in pts) {
                            drawCircle(color = EditGreen, radius = r, center = pt)
                        }
                    }
                }
            }

            // ‹ 1 / N › page pager
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                BasicText(
                    text = "‹",
                    modifier = Modifier
                        .clickable(enabled = pageIndex > 0) { pageIndex-- }
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    style = TextStyle(
                        fontFamily = HoloFonts.Roboto,
                        fontSize = 24.sp,
                        color = if (pageIndex > 0) Color(0xFFE0E0E0) else Color(0xFF555555),
                    ),
                )
                BasicText(
                    text = "${pageIndex + 1} / ${source.pageCount.coerceAtLeast(1)}",
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.sp, color = Color(0xFFE0E0E0)),
                )
                BasicText(
                    text = "›",
                    modifier = Modifier
                        .clickable(enabled = pageIndex < source.pageCount - 1) { pageIndex++ }
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    style = TextStyle(
                        fontFamily = HoloFonts.Roboto,
                        fontSize = 24.sp,
                        color = if (pageIndex < source.pageCount - 1) Color(0xFFE0E0E0) else Color(0xFF555555),
                    ),
                )
            }
        }

        // ALL PAGES | THIS PAGE tabs + right-aligned RESET (Board 26)
        HoloSegmentedTabs(
            labels = listOf(
                stringResource(R.string.edit_crop_all_pages),
                stringResource(R.string.edit_crop_this_page),
            ),
            selectedIndex = if (applyToAll) 0 else 1,
            onSelect = { applyToAll = it == 0 },
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.page)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.End,
        ) {
            BasicText(
                text = stringResource(R.string.edit_crop_reset),
                modifier = Modifier
                    .clickable(role = Role.Button) {
                        val full = CropPagesEngine.NormalizedCropBox(0f, 0f, 1f, 1f)
                        if (applyToAll) {
                            allBox = full
                        } else {
                            perPageBoxes[pageIndex] = full
                        }
                    }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = EditGreen),
            )
        }
    }

    doneResult?.let { res ->
        EditToolDoneDialog(
            result = res,
            onOpen = {
                doneResult = null
                onBack()
                if (res.docId != null) onOpenDocument(res.docId) else openPdfExternally(context, res)
            },
            onShare = { shareEditResult(context, res) },
            onDone = {
                doneResult = null
                onBack()
            },
        )
    }
}

// ── 23.4 Fill a form (08 Board 27) ──────────────────────────────────────────

@Composable
fun FormsToolScreen(
    source: EditToolSource,
    container: AppContainer,
    onOpenPageEditor: (String) -> Unit,
    onBack: () -> Unit,
    onOpenDocument: (String) -> Unit,
) {
    val c = HoloTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val failedMsg = stringResource(R.string.edit_tool_failed)

    var resolvedPdf by remember { mutableStateOf<File?>(null) }
    var loading by remember { mutableStateOf(true) }
    var fields by remember { mutableStateOf<List<PdfFormEngine.FormFieldItem>>(emptyList()) }
    val values = remember { mutableStateMapOf<String, String>() }
    var activeFieldIdx by remember { mutableIntStateOf(0) }
    var flatten by remember { mutableStateOf(false) }

    var pageBmp by remember { mutableStateOf<Bitmap?>(null) }
    var working by remember { mutableStateOf(false) }
    var doneResult by remember { mutableStateOf<EditToolResult?>(null) }

    LaunchedEffect(source) {
        loading = true
        val (pdf, found) = withContext(Dispatchers.IO) {
            val f = runCatching { EditToolsRunner.resolveSourcePdf(context, container, source) }.getOrNull()
            val list = if (f != null) runCatching { PdfFormEngine.inspectForm(context, f) }.getOrDefault(emptyList()) else emptyList()
            f to list
        }
        resolvedPdf = pdf
        fields = found
        values.clear()
        found.forEach { values[it.name] = it.initialValue }
        activeFieldIdx = 0
        loading = false
    }

    val activeField = fields.getOrNull(activeFieldIdx)
    val currentPageIdx = activeField?.pageIndex ?: 0

    LaunchedEffect(resolvedPdf, currentPageIdx) {
        val pdf = resolvedPdf ?: return@LaunchedEffect
        val bmp = EditToolsRunner.renderPdfPagePreview(pdf, currentPageIdx, maxWidthPx = 1080)
        pageBmp?.recycle()
        pageBmp = bmp
    }
    DisposableEffect(Unit) {
        onDispose { pageBmp?.recycle() }
    }

    BackHandler(enabled = !working) { onBack() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.page)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        EditCancelDoneBar(
            cancelLabel = stringResource(R.string.edit_form_cancel),
            doneLabel = if (working) stringResource(R.string.edit_tool_working) else stringResource(R.string.edit_form_save),
            doneEnabled = !working && !loading && fields.isNotEmpty() && resolvedPdf != null,
            onCancel = { if (!working) onBack() },
            onDone = {
                val pdf = resolvedPdf ?: return@EditCancelDoneBar
                working = true
                scope.launch {
                    try {
                        val tmpOut = EditToolsRunner.tempWorkPdf(context, "filled")
                        PdfFormEngine.fillAndSaveForm(
                            context = context,
                            inputPdf = pdf,
                            outputPdf = tmpOut,
                            valuesByFieldName = values.toMap(),
                            flatten = flatten,
                        )
                        val res = EditToolsRunner.finalizeEditedPdf(context, container, tmpOut, source.displayName, "filled")
                        tmpOut.delete()
                        doneResult = res
                    } catch (e: CancellationException) {
                        throw e
                    } catch (t: Throwable) {
                        Toast.makeText(context, t.message ?: failedMsg, Toast.LENGTH_LONG).show()
                    } finally {
                        working = false
                    }
                }
            },
        )

        when {
            loading -> {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    BasicText(
                        text = stringResource(R.string.edit_form_loading),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.sp, color = c.secondaryText),
                    )
                }
            }
            fields.isEmpty() -> {
                // Exact SPEC line 2533 message
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(28.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    BasicText(
                        text = stringResource(R.string.edit_form_none),
                        style = TextStyle(
                            fontFamily = HoloFonts.Roboto,
                            fontSize = 16.sp,
                            lineHeight = 23.sp,
                            textAlign = TextAlign.Center,
                            color = c.textStrong,
                        ),
                    )
                    if (source is EditToolSource.SmscannerDoc) {
                        Spacer(modifier = Modifier.height(18.dp))
                        Box(
                            modifier = Modifier
                                .background(Color(0xFF13261F), RoundedCornerShape(3.dp))
                                .border(1.dp, EditGreen, RoundedCornerShape(3.dp))
                                .clickable(role = Role.Button) {
                                    onBack()
                                    onOpenPageEditor(source.docId)
                                }
                                .padding(horizontal = 18.dp, vertical = 11.dp),
                        ) {
                            BasicText(
                                text = stringResource(R.string.edit_form_open_edit_pdf),
                                style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = EditGreen),
                            )
                        }
                    }
                }
            }
            else -> {
                // Top page with highlighted tappable form fields (Board 27)
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(PreviewDark)
                        .padding(14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val bmp = pageBmp
                    val pageAspect = if (bmp != null && bmp.height > 0) bmp.width.toFloat() / bmp.height.toFloat() else 0.707f
                    val fitW = if (maxWidth / maxHeight > pageAspect) maxHeight * pageAspect else maxWidth
                    val fitH = fitW / pageAspect
                    val pageFields = remember(fields, currentPageIdx) {
                        fields.mapIndexedNotNull { idx, f -> if (f.pageIndex == currentPageIdx) idx to f else null }
                    }

                    Box(
                        modifier = Modifier
                            .size(width = fitW, height = fitH)
                            .background(Color.White),
                    ) {
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = null,
                                contentScale = ContentScale.FillBounds,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        val density = LocalDensity.current
                        val wPx = with(density) { fitW.toPx() }
                        val hPx = with(density) { fitH.toPx() }
                        for ((idx, f) in pageFields) {
                            val isSel = idx == activeFieldIdx
                            val fx = (f.normLeft * wPx).roundToInt()
                            val fy = (f.normTop * hPx).roundToInt()
                            val fw = ((f.normRight - f.normLeft) * wPx).coerceAtLeast(with(density) { 18.dp.toPx() })
                            val fh = ((f.normBottom - f.normTop) * hPx).coerceAtLeast(with(density) { 16.dp.toPx() })
                            val curVal = values[f.name].orEmpty()
                            Box(
                                modifier = Modifier
                                    .offset { IntOffset(fx, fy) }
                                    .size(width = with(density) { fw.toDp() }, height = with(density) { fh.toDp() })
                                    .background(if (isSel) Color(0xDCE8FFF5) else Color(0xCCEEF6FF))
                                    .border(if (isSel) 2.dp else 1.dp, if (isSel) EditGreen else Color(0xFF90A4AE))
                                    .clickable { activeFieldIdx = idx }
                                    .padding(horizontal = 3.dp),
                                contentAlignment = if (f.kind == PdfFormEngine.FieldKind.CHECKBOX) Alignment.Center else Alignment.CenterStart,
                            ) {
                                val display = when (f.kind) {
                                    PdfFormEngine.FieldKind.CHECKBOX -> if (curVal == "true") "✓" else ""
                                    else -> curVal
                                }
                                if (display.isNotEmpty()) {
                                    BasicText(
                                        text = display,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = TextStyle(
                                            fontFamily = HoloFonts.Roboto,
                                            fontWeight = if (f.kind == PdfFormEngine.FieldKind.CHECKBOX) FontWeight.Bold else FontWeight.Normal,
                                            fontSize = 10.sp,
                                            color = if (f.kind == PdfFormEngine.FieldKind.CHECKBOX) Color(0xFF0F7A55) else Color(0xFF1E1E1E),
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }

                // Bottom field editor + ‹ › navigation + Flatten checkbox (Board 27)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(c.page)
                        .verticalScroll(rememberScrollState()),
                ) {
                    val f = activeField
                    if (f != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            BasicText(
                                text = stringResource(R.string.edit_form_field_header, activeFieldIdx + 1, fields.size),
                                style = TextStyle(
                                    fontFamily = HoloFonts.Roboto,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.5.sp,
                                    letterSpacing = 0.6.sp,
                                    color = EditGreen,
                                ),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            BasicText(
                                text = f.label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.5.sp, color = c.secondaryText, textAlign = TextAlign.End),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            BasicText(
                                text = "‹",
                                modifier = Modifier
                                    .clickable(enabled = fields.size > 1) {
                                        activeFieldIdx = (activeFieldIdx - 1 + fields.size) % fields.size
                                    }
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 20.sp, color = c.textStrong),
                            )
                            BasicText(
                                text = "›",
                                modifier = Modifier
                                    .clickable(enabled = fields.size > 1) {
                                        activeFieldIdx = (activeFieldIdx + 1) % fields.size
                                    }
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 20.sp, color = c.textStrong),
                            )
                        }
                        Box(modifier = Modifier.fillMaxWidth().height(1.5.dp).background(EditGreen))

                        val curVal = values[f.name].orEmpty()
                        when (f.kind) {
                            PdfFormEngine.FieldKind.TEXT -> {
                                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                                    BasicText(
                                        text = f.label,
                                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.sp, color = EditGreen),
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Box(modifier = Modifier.fillMaxWidth()) {
                                        if (curVal.isEmpty()) {
                                            BasicText(
                                                text = stringResource(R.string.edit_form_type_hint),
                                                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, color = c.secondaryText),
                                            )
                                        }
                                        BasicTextField(
                                            value = curVal,
                                            onValueChange = { if (!f.readOnly) values[f.name] = it },
                                            singleLine = !f.multiline,
                                            maxLines = if (f.multiline) 4 else 1,
                                            keyboardOptions = KeyboardOptions(
                                                imeAction = if (activeFieldIdx < fields.lastIndex) ImeAction.Next else ImeAction.Done,
                                            ),
                                            keyboardActions = KeyboardActions(
                                                onNext = { activeFieldIdx = (activeFieldIdx + 1) % fields.size },
                                            ),
                                            cursorBrush = SolidColor(EditGreen),
                                            textStyle = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, color = c.textStrong),
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(EditGreen))
                                }
                            }
                            PdfFormEngine.FieldKind.CHECKBOX -> {
                                val checked = curVal == "true"
                                EditCheckboxRow(
                                    title = f.label,
                                    subtitle = if (checked) stringResource(R.string.edit_form_checked) else stringResource(R.string.edit_form_unchecked),
                                    checked = checked,
                                    onCheckedChange = { if (!f.readOnly) values[f.name] = if (it) "true" else "false" },
                                )
                            }
                            PdfFormEngine.FieldKind.RADIO, PdfFormEngine.FieldKind.CHOICE -> {
                                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                                    BasicText(
                                        text = f.label,
                                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.sp, color = EditGreen),
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        for (opt in f.options) {
                                            val sel = curVal == opt
                                            Box(
                                                modifier = Modifier
                                                    .background(if (sel) Color(0xFF13261F) else c.panel, RoundedCornerShape(3.dp))
                                                    .border(1.dp, if (sel) EditGreen else c.divider, RoundedCornerShape(3.dp))
                                                    .clickable(enabled = !f.readOnly) { values[f.name] = opt }
                                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                            ) {
                                                BasicText(
                                                    text = opt,
                                                    style = TextStyle(
                                                        fontFamily = HoloFonts.Roboto,
                                                        fontSize = 14.sp,
                                                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal,
                                                        color = if (sel) EditGreen else c.textStrong,
                                                    ),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))
                    }

                    // Flatten when saving checkbox (Board 27)
                    EditCheckboxRow(
                        title = stringResource(R.string.edit_form_flatten),
                        subtitle = stringResource(R.string.edit_form_flatten_sub),
                        checked = flatten,
                        onCheckedChange = { flatten = it },
                    )
                }
            }
        }
    }

    doneResult?.let { res ->
        EditToolDoneDialog(
            result = res,
            onOpen = {
                doneResult = null
                onBack()
                if (res.docId != null) onOpenDocument(res.docId) else openPdfExternally(context, res)
            },
            onShare = { shareEditResult(context, res) },
            onDone = {
                doneResult = null
                onBack()
            },
        )
    }
}

// ── Shared Holo UI building blocks for Block 23 ─────────────────────────────

@Composable
private fun EditToolTopBar(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    onBack: () -> Unit,
) {
    val c = HoloTheme.colors
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .background(c.actionBar)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.size(48.dp).clickable(role = Role.Button, onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                BasicText("←", style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 22.sp, color = c.textStrong))
            }
            Column(modifier = Modifier.weight(1f).padding(horizontal = 6.dp)) {
                BasicText(
                    text = title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Light, fontSize = 20.sp, color = c.textStrong),
                )
                if (subtitle.isNotBlank()) {
                    BasicText(
                        text = subtitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.sp, color = c.secondaryText),
                    )
                }
            }
            if (actionLabel != null && onAction != null) {
                Box(
                    modifier = Modifier
                        .height(40.dp)
                        .clickable(role = Role.Button, onClick = onAction)
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText(
                        text = actionLabel,
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = EditGreen),
                    )
                }
            }
        }
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.actionBarEdge))
    }
}

@Composable
private fun EditCancelDoneBar(
    cancelLabel: String,
    doneLabel: String,
    doneEnabled: Boolean,
    onCancel: () -> Unit,
    onDone: () -> Unit,
) {
    val c = HoloTheme.colors
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .background(c.actionBar),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable(role = Role.Button, onClick = onCancel),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    text = "✕   $cancelLabel",
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Medium, fontSize = 13.5.sp, letterSpacing = 0.6.sp, color = c.textStrong),
                )
            }
            Box(modifier = Modifier.width(1.dp).height(28.dp).background(c.divider))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable(enabled = doneEnabled, role = Role.Button, onClick = onDone),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    text = "✓   $doneLabel",
                    style = TextStyle(
                        fontFamily = HoloFonts.Roboto,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.5.sp,
                        letterSpacing = 0.6.sp,
                        color = if (doneEnabled) EditGreen else Color(0xFF666666),
                    ),
                )
            }
        }
        Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(EditGreen))
    }
}

@Composable
private fun HoloSegmentedTabs(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    val c = HoloTheme.colors
    Column {
        Row(modifier = Modifier.fillMaxWidth().height(46.dp)) {
            labels.forEachIndexed { idx, label ->
                val sel = idx == selectedIndex
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(role = Role.Tab) { onSelect(idx) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        BasicText(
                            text = label,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = TextStyle(
                                fontFamily = HoloFonts.Roboto,
                                fontWeight = FontWeight.Medium,
                                fontSize = 12.5.sp,
                                letterSpacing = 0.6.sp,
                                color = if (sel) EditGreen else c.secondaryText,
                            ),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (sel) 2.5.dp else 1.dp)
                            .background(if (sel) EditGreen else c.divider),
                    )
                }
            }
        }
    }
}

@Composable
private fun EditCheckboxRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val c = HoloTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Checkbox) { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            BasicText(
                text = title,
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.5.sp, color = c.textStrong),
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                BasicText(
                    text = subtitle,
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.5.sp, lineHeight = 17.sp, color = c.secondaryText),
                )
            }
        }
        HoloCheckbox(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun HoloSliderRow(
    label: String,
    valueText: String,
    fraction: Float,
    onFractionChange: (Float) -> Unit,
) {
    val c = HoloTheme.colors
    val clamped = fraction.coerceIn(0f, 1f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            text = label,
            modifier = Modifier.width(86.dp),
            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.sp, color = c.textStrong),
        )
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .height(34.dp)
                .padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            val density = LocalDensity.current
            val widthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
            var currentFrac by remember { mutableFloatStateOf(clamped) }
            currentFrac = clamped
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(widthPx) {
                        detectTapGestures { pos ->
                            onFractionChange((pos.x / widthPx).coerceIn(0f, 1f))
                        }
                    }
                    .pointerInput(widthPx) {
                        detectHorizontalDragGestures { change, dragAmount ->
                            change.consume()
                            val next = (currentFrac + dragAmount / widthPx).coerceIn(0f, 1f)
                            currentFrac = next
                            onFractionChange(next)
                        }
                    },
            ) {
                val cy = size.height / 2f
                val tx = size.width * clamped
                drawLine(Color(0xFF4A4A4A), Offset(0f, cy), Offset(size.width, cy), strokeWidth = 2.5.dp.toPx())
                drawLine(EditGreen, Offset(0f, cy), Offset(tx, cy), strokeWidth = 3.dp.toPx())
                drawCircle(EditGreen.copy(alpha = 0.22f), radius = 14.dp.toPx(), center = Offset(tx, cy))
                drawCircle(EditGreen, radius = 8.dp.toPx(), center = Offset(tx, cy))
            }
        }
        BasicText(
            text = valueText,
            modifier = Modifier.width(46.dp),
            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.5.sp, color = c.secondaryText, textAlign = TextAlign.End),
        )
    }
}

@Composable
private fun EditPrimaryBottomButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val c = HoloTheme.colors
    Column {
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.actionBarEdge))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .background(c.actionBar)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            BasicText(
                text = "✓   $label",
                style = TextStyle(
                    fontFamily = HoloFonts.Roboto,
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.sp,
                    letterSpacing = 0.7.sp,
                    color = if (enabled) EditGreen else Color(0xFF666666),
                ),
            )
        }
    }
}

@Composable
private fun EditToolDoneDialog(
    result: EditToolResult,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onDone: () -> Unit,
) {
    val c = HoloTheme.colors
    HoloDialog(
        title = stringResource(R.string.edit_tool_done_title),
        onDismissRequest = onDone,
        negativeText = stringResource(R.string.edit_tool_done_btn),
        onNegative = onDone,
        positiveText = stringResource(R.string.edit_tool_open_btn),
        onPositive = onOpen,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp)) {
            if (result.itemCount > 1) {
                BasicText(
                    text = stringResource(R.string.edit_tool_done_multi, result.itemCount),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.5.sp, lineHeight = 20.sp, color = c.textStrong),
                )
            } else {
                BasicText(
                    text = result.outputName,
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Medium, fontSize = 15.sp, color = c.textStrong),
                )
                Spacer(modifier = Modifier.height(4.dp))
                val kb = (result.sizeBytes / 1024L).coerceAtLeast(1L)
                val sizeLabel = if (kb >= 1024L) String.format("%.1f MB", result.sizeBytes / (1024.0 * 1024.0)) else "$kb KB"
                BasicText(
                    text = "$sizeLabel · ${result.savedDisplayPath}",
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.5.sp, color = c.secondaryText),
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF13261F), RoundedCornerShape(3.dp))
                    .border(1.dp, EditGreen, RoundedCornerShape(3.dp))
                    .clickable(role = Role.Button, onClick = onShare)
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    text = stringResource(R.string.edit_tool_share_btn),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = EditGreen),
                )
            }
        }
    }
}

private fun openPdfExternally(context: android.content.Context, res: EditToolResult) {
    val intent = Intent(context, FileViewerActivity::class.java).apply {
        action = Intent.ACTION_VIEW
        setDataAndType(res.shareUri, "application/pdf")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching { context.startActivity(intent) }
}

private fun shareEditResult(context: android.content.Context, res: EditToolResult) {
    val intent = if (res.allShareUris.size > 1) {
        Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "application/pdf"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(res.allShareUris))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    } else {
        Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, res.shareUri)
            clipData = ClipData.newRawUri(res.outputName, res.shareUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
    val chooser = Intent.createChooser(intent, res.outputName).apply {
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching { context.startActivity(chooser) }
}
