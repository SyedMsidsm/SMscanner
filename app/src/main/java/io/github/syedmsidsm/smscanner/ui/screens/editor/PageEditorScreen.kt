package io.github.syedmsidsm.smscanner.ui.screens.editor

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.syedmsidsm.smscanner.R
import io.github.syedmsidsm.smscanner.data.db.PageEntity
import io.github.syedmsidsm.smscanner.data.files.FileStore
import io.github.syedmsidsm.smscanner.data.repo.DocumentRepository
import io.github.syedmsidsm.smscanner.data.settings.PageFilter
import io.github.syedmsidsm.smscanner.domain.editor.EditorAnnotateOps
import io.github.syedmsidsm.smscanner.domain.editor.EditorUndoStack
import io.github.syedmsidsm.smscanner.domain.editor.MarkType
import io.github.syedmsidsm.smscanner.domain.editor.PageMark
import io.github.syedmsidsm.smscanner.domain.editor.PageMarkJson
import io.github.syedmsidsm.smscanner.domain.editor.PageMarkOps
import io.github.syedmsidsm.smscanner.domain.editor.SignatureStore
import io.github.syedmsidsm.smscanner.domain.imaging.RenderPipeline
import io.github.syedmsidsm.smscanner.domain.scan.ImageOrientation
import io.github.syedmsidsm.smscanner.ui.holo.HoloCheckbox
import io.github.syedmsidsm.smscanner.ui.holo.HoloDialog
import io.github.syedmsidsm.smscanner.ui.holo.HoloFonts
import io.github.syedmsidsm.smscanner.ui.holo.HoloTheme
import io.github.syedmsidsm.smscanner.ui.holo.SMscannerLogo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

private val EditorGreen = Color(0xFF33D69B)
private val EditorBg = Color(0xFF0C0C0C)
private val EditorBarBg = Color(0xFF1C1C1C)
private val EditorPanelBg = Color(0xFF161616)
private val EditorBorder = Color(0xFF2A2A2A)

private enum class EditorTool {
    NONE,
    FILTER,
    ADJUST,
    SIGN,
    TEXT,
    DRAW,
    WATERMARK,
    PAGES,
}

data class PageEditorExternalResult(
    val pageId: String,
    val cropQuad: List<Float>? = null,
    val croppedPreviewPath: String? = null,
    val retakeFilePath: String? = null,
    val seq: Int = 0,
)

private data class DraftSnapshot(
    val drafts: List<DocumentRepository.PageEditorDraft>,
    val pageIndex: Int,
)

/**
 * Block 15.1 Page editor (Edit PDF): Editor frame, Marks overlay/selection,
 * Undo stack, and Crop · Rotate · Filter · Adjust · Retake.
 */
@Composable
fun PageEditorScreen(
    docId: String,
    documentRepository: DocumentRepository,
    fileStore: FileStore,
    externalResult: PageEditorExternalResult? = null,
    onConsumeExternalResult: () -> Unit = {},
    onRequestCrop: (pageId: String, sourceImagePath: String, currentQuad: List<Float>?) -> Unit,
    onRequestRetake: (pageId: String) -> Unit,
    onRequestAddPages: () -> Unit = {},
    onClose: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val doc by documentRepository.observeDocument(docId).collectAsState(initial = null)
    val dbPages by documentRepository.observePages(docId).collectAsState(initial = emptyList())

    var drafts by remember { mutableStateOf<List<DocumentRepository.PageEditorDraft>>(emptyList()) }
    var initialized by remember { mutableStateOf(false) }
    var currentIndex by remember { mutableIntStateOf(0) }
    var activeTool by remember { mutableStateOf(EditorTool.NONE) }
    var selectedMarkId by remember { mutableStateOf<String?>(null) }

    // Undo stack covering every change since opening Edit PDF
    val undoStack = remember { EditorUndoStack<DraftSnapshot>(maxEntries = 40) }
    var undoCount by remember { mutableIntStateOf(0) }
    var hasUnsavedChanges by remember { mutableStateOf(false) }

    // Tool-mode staging (for Filter, Adjust & Sign CANCEL / DONE)
    var toolBackupDrafts by remember { mutableStateOf<List<DocumentRepository.PageEditorDraft>?>(null) }
    var applyFilterToAll by remember { mutableStateOf(false) }

    // Block 15.3: Saved signatures & New-signature pad state
    var savedSignatures by remember { mutableStateOf<List<File>>(emptyList()) }
    var activeSignInk by remember { mutableStateOf(SignatureStore.INK_BLUE) }
    var showNewSignaturePad by remember { mutableStateOf(false) }
    val sigBitmapCache = remember { mutableStateMapOf<String, Bitmap>() }

    // Block 15.4: Text tool state
    var activeTextInk by remember { mutableStateOf(EditorPalette.TEXT_INKS[1]) } // Blue
    var activeTextSize by remember { mutableIntStateOf(16) }
    var activeTextWhiteBox by remember { mutableStateOf(false) }

    // Block 15.5: Draw tool state
    var drawMode by remember { mutableStateOf(DrawMode.HIGHLIGHTER) }
    var drawPenColor by remember { mutableStateOf(EditorPalette.TEXT_INKS[2]) } // Red
    var drawHighlightColor by remember { mutableStateOf(EditorPalette.HIGHLIGHT_COLORS[0]) } // Yellow
    var drawSizeDp by remember { mutableIntStateOf(10) }
    var activeDrawStroke by remember { mutableStateOf<List<Pair<Float, Float>>>(emptyList()) }

    // Block 15.6: Watermark tool state
    var watermarkText by remember { mutableStateOf("COPY") }
    var watermarkStrength by remember { mutableIntStateOf(18) }
    var watermarkDiagonal by remember { mutableStateOf(true) }
    var watermarkAllPages by remember { mutableStateOf(true) }

    LaunchedEffect(activeTool, showNewSignaturePad) {
        if (activeTool == EditorTool.SIGN) {
            savedSignatures = withContext(Dispatchers.IO) {
                SignatureStore.listSaved(fileStore.filesDir)
            }
        }
    }

    // Dialogs & saving state
    var showDiscardDialog by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }

    // Initialize drafts once from Room pages
    LaunchedEffect(dbPages) {
        if (!initialized && dbPages.isNotEmpty()) {
            drafts = dbPages.map { it.toDraft() }
            initialized = true
        }
    }

    // Consume external Crop / Retake result returned from CropScreen / CameraScreen
    LaunchedEffect(externalResult?.seq, initialized) {
        val res = externalResult ?: return@LaunchedEffect
        if (!initialized || drafts.isEmpty()) return@LaunchedEffect
        val idx = drafts.indexOfFirst { it.pageId == res.pageId }
        if (idx >= 0) {
            undoStack.push(DraftSnapshot(drafts, currentIndex))
            undoCount = undoStack.size
            val updated = drafts.toMutableList()
            val cur = updated[idx]
            updated[idx] = when {
                res.retakeFilePath != null -> cur.copy(
                    retakeFilePath = res.retakeFilePath,
                    croppedPreviewPath = res.croppedPreviewPath,
                    cropQuad = res.cropQuad ?: listOf(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f),
                    rotation = 0,
                    brightness = 0,
                    contrast = 0,
                    saturation = 0,
                    warmth = 0,
                )
                res.cropQuad != null || res.croppedPreviewPath != null -> cur.copy(
                    cropQuad = res.cropQuad ?: cur.cropQuad,
                    croppedPreviewPath = res.croppedPreviewPath ?: cur.croppedPreviewPath,
                )
                else -> cur
            }
            drafts = updated
            currentIndex = idx
            hasUnsavedChanges = true
        }
        onConsumeExternalResult()
    }

    val safeIndex = currentIndex.coerceIn(0, (drafts.size - 1).coerceAtLeast(0))
    val currentDraft = drafts.getOrNull(safeIndex)
    val currentDbPage = dbPages.firstOrNull { it.id == currentDraft?.pageId }
    val dbPagesById = remember(dbPages) { dbPages.associateBy { it.id } }

    val pagerState = rememberPagerState(initialPage = 0, pageCount = { drafts.size })
    LaunchedEffect(pagerState.currentPage, drafts.size) {
        if (drafts.isNotEmpty() && pagerState.currentPage != currentIndex) {
            currentIndex = pagerState.currentPage.coerceIn(0, drafts.lastIndex)
            selectedMarkId = null
        }
    }
    LaunchedEffect(currentIndex, drafts.size) {
        if (drafts.isNotEmpty() && currentIndex in drafts.indices && pagerState.currentPage != currentIndex) {
            pagerState.animateScrollToPage(currentIndex)
        }
    }

    fun pushUndoAndUpdate(newDrafts: List<DocumentRepository.PageEditorDraft>) {
        undoStack.push(DraftSnapshot(drafts, safeIndex))
        undoCount = undoStack.size
        drafts = newDrafts
        hasUnsavedChanges = true
    }

    fun saveAndExit() {
        if (isSaving) return
        if (!hasUnsavedChanges) {
            onClose()
            return
        }
        isSaving = true
        scope.launch {
            documentRepository.applyPageEditorChanges(docId, drafts)
            isSaving = false
            onClose()
        }
    }

    BackHandler {
        when {
            isSaving -> Unit
            showNewSignaturePad -> showNewSignaturePad = false
            activeTool == EditorTool.PAGES -> {
                activeTool = EditorTool.NONE
            }
            activeTool != EditorTool.NONE -> {
                toolBackupDrafts?.let { drafts = it }
                toolBackupDrafts = null
                activeTool = EditorTool.NONE
            }
            hasUnsavedChanges -> showDiscardDialog = true
            else -> onClose()
        }
    }

    // Per-page cached filtered preview bitmaps so HorizontalPager slides smoothly at 60+ fps.
    // Brightness / Contrast / Saturation / Warmth apply in real time on the GPU via ColorMatrix!
    fun sourceFileForDraft(d: DocumentRepository.PageEditorDraft): File? {
        val dbP = dbPagesById[d.pageId] ?: dbPagesById[d.sourcePageId]
        return when {
            d.croppedPreviewPath != null && File(d.croppedPreviewPath).exists() -> File(d.croppedPreviewPath)
            d.retakeFilePath != null && File(d.retakeFilePath).exists() -> File(d.retakeFilePath)
            dbP != null -> fileStore.resolve(dbP.sourcePath)
            else -> null
        }
    }

    var basePreviewBmp by remember { mutableStateOf<Bitmap?>(null) }
    var filterThumbs by remember { mutableStateOf<Map<PageFilter, Bitmap>>(emptyMap()) }
    val pagePreviewCache = remember { mutableStateMapOf<String, Pair<String, Bitmap>>() }

    val baseSourceFile = remember(currentDraft?.pageId, currentDraft?.retakeFilePath, currentDraft?.croppedPreviewPath, currentDbPage?.sourcePath) {
        currentDraft?.let { sourceFileForDraft(it) }
    }

    LaunchedEffect(baseSourceFile?.absolutePath, baseSourceFile?.lastModified()) {
        val f = baseSourceFile
        if (f == null || !f.exists()) {
            basePreviewBmp = null
            return@LaunchedEffect
        }
        basePreviewBmp = withContext(Dispatchers.IO) {
            ImageOrientation.decodeThumbnail(f, maxSidePx = 1080)
        }
    }

    // Pre-render current page and its immediate neighbors for silky HorizontalPager swiping.
    // Marks render live in Compose on top so moving/resizing marks runs at 120 fps!
    LaunchedEffect(drafts, safeIndex, dbPagesById) {
        if (drafts.isEmpty()) return@LaunchedEffect
        val indices = listOf(safeIndex, safeIndex - 1, safeIndex + 1).filter { it in drafts.indices }.distinct()
        for (idx in indices) {
            val d = drafts[idx]
            val f = sourceFileForDraft(d) ?: continue
            if (!f.exists()) continue
            val key = "${f.absolutePath}|${f.lastModified()}|${d.filter}|${d.rotation}"
            if (pagePreviewCache[d.pageId]?.first == key) continue
            val rendered = withContext(Dispatchers.Default) {
                val src = ImageOrientation.decodeThumbnail(f, maxSidePx = 1080) ?: return@withContext null
                val filtered = RenderPipeline.applyFilterToBitmap(
                    src = src,
                    filter = d.filter,
                    rotationDeg = d.rotation,
                )
                if (filtered !== src) src.recycle()
                filtered
            }
            if (rendered != null) {
                pagePreviewCache[d.pageId] = key to rendered
            }
        }
        // Pre-decode any signature PNGs referenced by visible marks
        val sigPaths = drafts.flatMap { it.marks }
            .filter { it.type == MarkType.SIGNATURE && it.content.isNotBlank() }
            .map { it.content }
            .distinct()
        for (path in sigPaths) {
            if (sigBitmapCache.containsKey(path)) continue
            val bmp = withContext(Dispatchers.IO) {
                if (File(path).exists()) android.graphics.BitmapFactory.decodeFile(path) else null
            }
            if (bmp != null) sigBitmapCache[path] = bmp
        }
    }

    // Generate 7 filter thumbnails only when Filter tool is open
    LaunchedEffect(activeTool, basePreviewBmp, currentDraft?.rotation) {
        if (activeTool != EditorTool.FILTER) return@LaunchedEffect
        val src = basePreviewBmp ?: return@LaunchedEffect
        val rot = currentDraft?.rotation ?: 0
        val small = withContext(Dispatchers.Default) {
            val maxS = 140
            val scale = minOf(maxS.toFloat() / src.width, maxS.toFloat() / src.height, 1f)
            Bitmap.createScaledBitmap(
                src,
                (src.width * scale).roundToInt().coerceAtLeast(16),
                (src.height * scale).roundToInt().coerceAtLeast(16),
                true,
            )
        }
        filterThumbs = RenderPipeline.generateFilterThumbnails(small, rot)
        if (small !== src) small.recycle()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(EditorBg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // ── Top Bar (Normal mode vs Tool mode CANCEL | DONE) ───────────────
            if (activeTool != EditorTool.NONE) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .background(EditorBarBg),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable(role = Role.Button) {
                                toolBackupDrafts?.let { drafts = it }
                                toolBackupDrafts = null
                                activeTool = EditorTool.NONE
                            },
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
                            .clickable(role = Role.Button) {
                                val backup = toolBackupDrafts
                                if (backup != null && backup != drafts) {
                                    undoStack.push(DraftSnapshot(backup, safeIndex))
                                    undoCount = undoStack.size
                                    hasUnsavedChanges = true
                                }
                                toolBackupDrafts = null
                                activeTool = EditorTool.NONE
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
                                color = EditorGreen,
                            ),
                        )
                        BasicText(
                            text = stringResource(R.string.editor_done),
                            style = TextStyle(
                                fontFamily = HoloFonts.Roboto,
                                fontWeight = FontWeight.Medium,
                                fontSize = 14.sp,
                                letterSpacing = 0.8.sp,
                                color = Color.White,
                            ),
                        )
                    }
                }
                Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(EditorGreen))
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .background(EditorBarBg)
                        .padding(start = 4.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier
                            .height(48.dp)
                            .clickable(role = Role.Button) {
                                if (hasUnsavedChanges) showDiscardDialog = true else onClose()
                            }
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BasicText(
                            text = "‹",
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 24.sp, color = Color.White),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        SMscannerLogo(modifier = Modifier.size(30.dp).clip(RoundedCornerShape(6.dp)))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        BasicText(
                            text = stringResource(R.string.editor_title),
                            maxLines = 1,
                            style = TextStyle(
                                fontFamily = HoloFonts.Roboto,
                                fontWeight = FontWeight.Light,
                                fontSize = 19.sp,
                                color = Color.White,
                            ),
                        )
                        BasicText(
                            text = doc?.name.orEmpty(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.sp, color = Color(0xFFA8A8A8)),
                        )
                    }
                    // Undo button
                    val canUndo = undoCount > 0
                    val undoCd = stringResource(R.string.editor_undo)
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .semantics { contentDescription = undoCd }
                            .clickable(enabled = canUndo, role = Role.Button) {
                                val prev = undoStack.pop() ?: return@clickable
                                drafts = prev.drafts
                                currentIndex = prev.pageIndex
                                undoCount = undoStack.size
                                selectedMarkId = null
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        UndoIcon(tint = if (canUndo) Color.White else Color(0xFF555555))
                    }
                    // Save / DONE button
                    Box(
                        modifier = Modifier
                            .height(44.dp)
                            .clickable(enabled = !isSaving, role = Role.Button) { saveAndExit() }
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        BasicText(
                            text = "✓ ${stringResource(R.string.editor_done)}",
                            style = TextStyle(
                                fontFamily = HoloFonts.Roboto,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                letterSpacing = 0.6.sp,
                                color = EditorGreen,
                            ),
                        )
                    }
                    // More (⋮) button
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clickable(role = Role.Button) { showMoreMenu = true },
                        contentAlignment = Alignment.Center,
                    ) {
                        BasicText("⋮", style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = Color.White))
                    }
                }
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(EditorBorder))
            }

            // ── Smooth HorizontalPager page preview + Mark selection overlay ──
            if (drafts.isNotEmpty()) {
                HorizontalPager(
                    state = pagerState,
                    beyondViewportPageCount = 1,
                    pageSpacing = 16.dp,
                    userScrollEnabled = selectedMarkId == null && activeTool == EditorTool.NONE,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                ) { pageIdx ->
                    val pageDraft = drafts.getOrNull(pageIdx)
                    val bmp = pageDraft?.let { pagePreviewCache[it.pageId]?.second }
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (bmp != null && pageDraft != null) {
                            val aspect = (bmp.width.toFloat() / bmp.height.toFloat()).coerceIn(0.45f, 2.2f)
                            BoxWithConstraints(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center,
                            ) {
                                val density = LocalDensity.current
                                val maxW = with(density) { maxWidth.toPx() }
                                val maxH = with(density) { maxHeight.toPx() }
                                val (boxWpx, boxHpx) = if (maxW / maxH > aspect) {
                                    (maxH * aspect) to maxH
                                } else {
                                    maxW to (maxW / aspect)
                                }
                                val boxWdp = with(density) { boxWpx.toDp() }
                                val boxHdp = with(density) { boxHpx.toDp() }

                                Box(
                                    modifier = Modifier
                                        .size(boxWdp, boxHdp)
                                        .background(Color.White)
                                        .border(1.dp, Color(0xFF3A3A3A))
                                        .pointerInput(pageDraft.marks, pageIdx) {
                                            detectTapGestures { tap ->
                                                if (pageIdx != safeIndex) return@detectTapGestures
                                                val nx = tap.x / boxWpx
                                                val ny = tap.y / boxHpx
                                                val hit = pageDraft.marks.lastOrNull { m ->
                                                    nx in m.x..(m.x + m.width) && ny in m.y..(m.y + m.height)
                                                }
                                                selectedMarkId = hit?.id
                                            }
                                        },
                                ) {
                                    val liveColorFilter = remember(
                                        pageDraft.brightness,
                                        pageDraft.contrast,
                                        pageDraft.saturation,
                                        pageDraft.warmth,
                                    ) {
                                        if (pageDraft.brightness == 0 && pageDraft.contrast == 0 &&
                                            pageDraft.saturation == 0 && pageDraft.warmth == 0
                                        ) {
                                            null
                                        } else {
                                            ColorFilter.colorMatrix(
                                                buildAdjustColorMatrix(
                                                    pageDraft.brightness,
                                                    pageDraft.contrast,
                                                    pageDraft.saturation,
                                                    pageDraft.warmth,
                                                ),
                                            )
                                        }
                                    }
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = null,
                                        contentScale = ContentScale.FillBounds,
                                        colorFilter = liveColorFilter,
                                        modifier = Modifier.fillMaxSize(),
                                    )

                                    // Live 120fps marks overlay (signatures, text, draw, highlighter, watermark)
                                    val drawMarks = pageDraft.marks.filter { it.type == MarkType.DRAW || it.type == MarkType.HIGHLIGHT }
                                    if (drawMarks.isNotEmpty() || (pageIdx == safeIndex && activeDrawStroke.isNotEmpty())) {
                                        Canvas(modifier = Modifier.fillMaxSize()) {
                                            val scaleRef = minOf(size.width, size.height) / 360f
                                            for (m in drawMarks) {
                                                val pts = EditorAnnotateOps.parseStroke(m.content)
                                                if (pts.size < 2) continue
                                                val path = Path().apply {
                                                    moveTo(pts[0].first * size.width, pts[0].second * size.height)
                                                    for (i in 1 until pts.size) {
                                                        lineTo(pts[i].first * size.width, pts[i].second * size.height)
                                                    }
                                                }
                                                val baseColor = Color(m.colorArgb.toInt())
                                                val c = if (m.type == MarkType.HIGHLIGHT) baseColor.copy(alpha = 0.42f) else baseColor
                                                drawPath(
                                                    path = path,
                                                    color = c,
                                                    style = Stroke(
                                                        width = (m.strokeWidthDp * scaleRef).coerceAtLeast(2f),
                                                        cap = StrokeCap.Round,
                                                        join = StrokeJoin.Round,
                                                    ),
                                                )
                                            }
                                            if (pageIdx == safeIndex && activeDrawStroke.size >= 2 && drawMode != DrawMode.ERASER) {
                                                val path = Path().apply {
                                                    moveTo(activeDrawStroke[0].first * size.width, activeDrawStroke[0].second * size.height)
                                                    for (i in 1 until activeDrawStroke.size) {
                                                        lineTo(activeDrawStroke[i].first * size.width, activeDrawStroke[i].second * size.height)
                                                    }
                                                }
                                                val col = if (drawMode == DrawMode.HIGHLIGHTER) {
                                                    Color(drawHighlightColor.toInt()).copy(alpha = 0.42f)
                                                } else {
                                                    Color(drawPenColor.toInt())
                                                }
                                                drawPath(
                                                    path = path,
                                                    color = col,
                                                    style = Stroke(
                                                        width = (drawSizeDp * scaleRef).coerceAtLeast(2f),
                                                        cap = StrokeCap.Round,
                                                        join = StrokeJoin.Round,
                                                    ),
                                                )
                                            }
                                        }
                                    }

                                    for (m in pageDraft.marks) {
                                        when (m.type) {
                                            MarkType.SIGNATURE -> {
                                                val sigBmp = sigBitmapCache[m.content]
                                                if (sigBmp != null) {
                                                    val mLeft = (m.x * boxWpx).roundToInt()
                                                    val mTop = (m.y * boxHpx).roundToInt()
                                                    val mW = with(density) { (m.width * boxWpx).toDp() }
                                                    val mH = with(density) { (m.height * boxHpx).toDp() }
                                                    Image(
                                                        bitmap = sigBmp.asImageBitmap(),
                                                        contentDescription = null,
                                                        contentScale = ContentScale.FillBounds,
                                                        colorFilter = ColorFilter.tint(Color(m.colorArgb.toInt())),
                                                        modifier = Modifier
                                                            .offset { IntOffset(mLeft, mTop) }
                                                            .size(mW, mH),
                                                    )
                                                }
                                            }
                                            MarkType.TEXT -> {
                                                val mLeft = (m.x * boxWpx).roundToInt()
                                                val mTop = (m.y * boxHpx).roundToInt()
                                                val mW = with(density) { (m.width * boxWpx).toDp() }
                                                val mH = with(density) { (m.height * boxHpx).toDp() }
                                                val scaleRef = minOf(boxWpx, boxHpx) / with(density) { 360.dp.toPx() }
                                                Box(
                                                    modifier = Modifier
                                                        .offset { IntOffset(mLeft, mTop) }
                                                        .width(mW)
                                                        .background(if (m.whiteBox) Color.White else Color.Transparent)
                                                        .padding(horizontal = 4.dp, vertical = 2.dp),
                                                ) {
                                                    BasicText(
                                                        text = m.content,
                                                        style = TextStyle(
                                                            fontFamily = editorScriptFontFamily(m.content),
                                                            fontWeight = FontWeight.Medium,
                                                            fontSize = (m.fontSizeSp * scaleRef).coerceAtLeast(8f).sp,
                                                            color = Color(m.colorArgb.toInt()),
                                                            textDirection = TextDirection.Content,
                                                        ),
                                                        modifier = Modifier.fillMaxWidth(),
                                                    )
                                                }
                                            }
                                            MarkType.WATERMARK -> {
                                                if (m.content.isNotBlank()) {
                                                    val scaleRef = minOf(boxWpx, boxHpx) / with(density) { 360.dp.toPx() }
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxSize()
                                                            .graphicsLayer {
                                                                rotationZ = if (m.diagonal) -35f else 0f
                                                            },
                                                        contentAlignment = Alignment.Center,
                                                    ) {
                                                        BasicText(
                                                            text = m.content,
                                                            maxLines = 1,
                                                            style = TextStyle(
                                                                fontFamily = editorScriptFontFamily(m.content),
                                                                fontWeight = FontWeight.Bold,
                                                                fontSize = (m.fontSizeSp * 2.2f * scaleRef).coerceAtLeast(22f).sp,
                                                                letterSpacing = 3.sp,
                                                                color = Color(m.colorArgb.toInt()).copy(alpha = m.opacity.coerceIn(0f, 1f)),
                                                                textAlign = TextAlign.Center,
                                                            ),
                                                        )
                                                    }
                                                }
                                            }
                                            else -> Unit
                                        }
                                    }

                                    // Block 15.5: Direct finger drawing / erasing layer when in DRAW mode
                                    if (activeTool == EditorTool.DRAW && pageIdx == safeIndex) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .pointerInput(drawMode, drawPenColor, drawHighlightColor, drawSizeDp, boxWpx, boxHpx) {
                                                    detectDragGestures(
                                                        onDragStart = { start ->
                                                            val nx = (start.x / boxWpx).coerceIn(0f, 1f)
                                                            val ny = (start.y / boxHpx).coerceIn(0f, 1f)
                                                            if (drawMode == DrawMode.ERASER) {
                                                                val updated = drafts.mapIndexed { i, d ->
                                                                    if (i == safeIndex) {
                                                                        d.copy(marks = EditorAnnotateOps.eraseIntersectingStrokes(d.marks, nx, ny))
                                                                    } else {
                                                                        d
                                                                    }
                                                                }
                                                                drafts = updated
                                                            } else {
                                                                activeDrawStroke = listOf(nx to ny)
                                                            }
                                                        },
                                                        onDrag = { change, _ ->
                                                            change.consume()
                                                            val nx = (change.position.x / boxWpx).coerceIn(0f, 1f)
                                                            val ny = (change.position.y / boxHpx).coerceIn(0f, 1f)
                                                            if (drawMode == DrawMode.ERASER) {
                                                                val updated = drafts.mapIndexed { i, d ->
                                                                    if (i == safeIndex) {
                                                                        d.copy(marks = EditorAnnotateOps.eraseIntersectingStrokes(d.marks, nx, ny))
                                                                    } else {
                                                                        d
                                                                    }
                                                                }
                                                                drafts = updated
                                                            } else {
                                                                activeDrawStroke = activeDrawStroke + (nx to ny)
                                                            }
                                                        },
                                                        onDragEnd = {
                                                            if (drawMode != DrawMode.ERASER && activeDrawStroke.size >= 2) {
                                                                val markType = if (drawMode == DrawMode.HIGHLIGHTER) MarkType.HIGHLIGHT else MarkType.DRAW
                                                                val col = if (drawMode == DrawMode.HIGHLIGHTER) drawHighlightColor else drawPenColor
                                                                val strokeMark = PageMark(
                                                                    type = markType,
                                                                    x = 0f,
                                                                    y = 0f,
                                                                    width = 1f,
                                                                    height = 1f,
                                                                    colorArgb = col,
                                                                    strokeWidthDp = drawSizeDp.toFloat(),
                                                                    content = EditorAnnotateOps.serializeStroke(activeDrawStroke),
                                                                )
                                                                drafts = drafts.mapIndexed { i, d ->
                                                                    if (i == safeIndex) d.copy(marks = PageMarkOps.add(d.marks, strokeMark)) else d
                                                                }
                                                            }
                                                            activeDrawStroke = emptyList()
                                                        },
                                                        onDragCancel = {
                                                            activeDrawStroke = emptyList()
                                                        },
                                                    )
                                                },
                                        )
                                    }

                                    // Selected mark dashed green box with drag, resize, and ✕ delete
                                    val selMark = if (pageIdx == safeIndex) {
                                        pageDraft.marks.firstOrNull {
                                            it.id == selectedMarkId && (it.type == MarkType.SIGNATURE || it.type == MarkType.TEXT)
                                        }
                                    } else {
                                        null
                                    }
                                    if (selMark != null && (activeTool == EditorTool.NONE || activeTool == EditorTool.SIGN || activeTool == EditorTool.TEXT)) {
                                        val leftPx = (selMark.x * boxWpx).roundToInt()
                                        val topPx = (selMark.y * boxHpx).roundToInt()
                                        val wDp = with(density) { (selMark.width * boxWpx).toDp() }
                                        val hDp = with(density) { (selMark.height * boxHpx).toDp() }

                                        Box(
                                            modifier = Modifier
                                                .offset { IntOffset(leftPx, topPx) }
                                                .size(wDp, hDp)
                                                .pointerInput(selMark.id, boxWpx, boxHpx) {
                                                    detectDragGestures(
                                                        onDragStart = {
                                                            undoStack.push(DraftSnapshot(drafts, safeIndex))
                                                            undoCount = undoStack.size
                                                            hasUnsavedChanges = true
                                                        },
                                                        onDrag = { change, drag ->
                                                            change.consume()
                                                            val dx = drag.x / boxWpx
                                                            val dy = drag.y / boxHpx
                                                            val updated = drafts.toMutableList()
                                                            val d = updated[safeIndex]
                                                            updated[safeIndex] = d.copy(
                                                                marks = PageMarkOps.move(d.marks, selMark.id, dx, dy),
                                                            )
                                                            drafts = updated
                                                        },
                                                    )
                                                },
                                        ) {
                                            Canvas(modifier = Modifier.fillMaxSize()) {
                                                drawRect(
                                                    color = EditorGreen,
                                                    style = Stroke(
                                                        width = 1.8.dp.toPx(),
                                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f)),
                                                    ),
                                                )
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .offset(x = 10.dp, y = (-10).dp)
                                                    .size(22.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(0xFFC62828))
                                                    .clickable(role = Role.Button) {
                                                        val updated = drafts.toMutableList()
                                                        val d = updated[safeIndex]
                                                        updated[safeIndex] = d.copy(
                                                            marks = PageMarkOps.delete(d.marks, selMark.id),
                                                        )
                                                        selectedMarkId = null
                                                        pushUndoAndUpdate(updated)
                                                    },
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                BasicText("✕", style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 11.sp, color = Color.White))
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.BottomEnd)
                                                    .offset(x = 12.dp, y = 12.dp)
                                                    .size(20.dp)
                                                    .clip(CircleShape)
                                                    .background(EditorGreen)
                                                    .pointerInput(selMark.id, boxWpx, boxHpx) {
                                                        detectDragGestures(
                                                            onDragStart = {
                                                                undoStack.push(DraftSnapshot(drafts, safeIndex))
                                                                undoCount = undoStack.size
                                                                hasUnsavedChanges = true
                                                            },
                                                            onDrag = { change, drag ->
                                                                change.consume()
                                                                val updated = drafts.toMutableList()
                                                                val d = updated[safeIndex]
                                                                val m = d.marks.firstOrNull { it.id == selMark.id } ?: return@detectDragGestures
                                                                val newW = (m.width + drag.x / boxWpx).coerceIn(0.12f, (1f - m.x).coerceAtLeast(0.12f))
                                                                val newH = (m.height + drag.y / boxHpx).coerceIn(0.05f, (1f - m.y).coerceAtLeast(0.05f))
                                                                val resized = if (m.type == MarkType.TEXT) {
                                                                    val scaledSp = (m.fontSizeSp * (newH / m.height.coerceAtLeast(0.04f))).coerceIn(8f, 36f)
                                                                    PageMarkOps.update(d.marks, selMark.id) {
                                                                        it.copy(width = newW, height = newH, fontSizeSp = scaledSp)
                                                                    }
                                                                } else {
                                                                    PageMarkOps.resize(d.marks, selMark.id, newW, newH)
                                                                }
                                                                updated[safeIndex] = d.copy(marks = resized)
                                                                drafts = updated
                                                            },
                                                        )
                                                    },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }

            // ── Pager row: ‹  1 / N  › (visible when no tool panel is open) ───
            if (activeTool == EditorTool.NONE && drafts.isNotEmpty()) {
                val prevCd = stringResource(R.string.editor_prev_page)
                val nextCd = stringResource(R.string.editor_next_page)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val canPrev = safeIndex > 0
                    val canNext = safeIndex < drafts.lastIndex
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .semantics { contentDescription = prevCd }
                            .clickable(enabled = canPrev, role = Role.Button) {
                                selectedMarkId = null
                                currentIndex = (safeIndex - 1).coerceAtLeast(0)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        BasicText(
                            text = "‹",
                            style = TextStyle(
                                fontFamily = HoloFonts.Roboto,
                                fontSize = 24.sp,
                                color = if (canPrev) Color.White else Color(0xFF555555),
                            ),
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    BasicText(
                        text = stringResource(R.string.editor_page_counter, safeIndex + 1, drafts.size),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.sp, color = Color(0xFFE6E6E6)),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .semantics { contentDescription = nextCd }
                            .clickable(enabled = canNext, role = Role.Button) {
                                selectedMarkId = null
                                currentIndex = (safeIndex + 1).coerceAtMost(drafts.lastIndex)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        BasicText(
                            text = "›",
                            style = TextStyle(
                                fontFamily = HoloFonts.Roboto,
                                fontSize = 24.sp,
                                color = if (canNext) Color.White else Color(0xFF555555),
                            ),
                        )
                    }
                }
            }

            // ── Active Tool Panel (Filter / Adjust) ────────────────────────────
            if (activeTool == EditorTool.FILTER && currentDraft != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(EditorPanelBg)
                        .border(1.dp, EditorBorder)
                        .padding(bottom = 10.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                            .clickable(role = Role.Checkbox) {
                                val next = !applyFilterToAll
                                applyFilterToAll = next
                                if (next) {
                                    val f = currentDraft.filter
                                    drafts = drafts.map { it.copy(filter = f) }
                                }
                            }
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        HoloCheckbox(
                            checked = applyFilterToAll,
                            onCheckedChange = { next ->
                                applyFilterToAll = next
                                if (next) {
                                    val f = currentDraft.filter
                                    drafts = drafts.map { it.copy(filter = f) }
                                }
                            },
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        BasicText(
                            text = stringResource(R.string.editor_apply_all_pages),
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.sp, color = Color(0xFFE6E6E6)),
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        for (filter in PageFilter.entries) {
                            val selected = currentDraft.filter == filter
                            val thumb = filterThumbs[filter]
                            Box(
                                modifier = Modifier
                                    .size(width = 68.dp, height = 76.dp)
                                    .border(2.dp, if (selected) EditorGreen else EditorBorder)
                                    .background(Color(0xFF222222))
                                    .clickable(role = Role.Button) {
                                        drafts = if (applyFilterToAll) {
                                            drafts.map { it.copy(filter = filter) }
                                        } else {
                                            drafts.mapIndexed { i, d -> if (i == safeIndex) d.copy(filter = filter) else d }
                                        }
                                    },
                            ) {
                                if (thumb != null) {
                                    Image(
                                        bitmap = thumb.asImageBitmap(),
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                                if (filter == PageFilter.NO_SHADOW) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .background(Color(0xFFC62828))
                                            .padding(horizontal = 4.dp, vertical = 1.dp),
                                    ) {
                                        BasicText(
                                            text = stringResource(R.string.editor_filter_beta),
                                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Bold, fontSize = 9.sp, color = Color.White),
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                        .height(19.dp)
                                        .background(if (selected) Color(0xFF0F7A55) else Color(0xA0000000)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    BasicText(
                                        text = editorFilterLabel(filter),
                                        maxLines = 1,
                                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 10.sp, color = Color.White),
                                    )
                                }
                            }
                        }
                    }
                }
            } else if (activeTool == EditorTool.ADJUST && currentDraft != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(EditorPanelBg)
                        .border(1.dp, EditorBorder)
                        .padding(top = 6.dp, bottom = 6.dp),
                ) {
                    HoloRangeSliderRow(
                        label = stringResource(R.string.editor_adjust_brightness),
                        value = currentDraft.brightness,
                        onValueChange = { v ->
                            drafts = drafts.mapIndexed { i, d -> if (i == safeIndex) d.copy(brightness = v) else d }
                        },
                    )
                    HoloRangeSliderRow(
                        label = stringResource(R.string.editor_adjust_contrast),
                        value = currentDraft.contrast,
                        onValueChange = { v ->
                            drafts = drafts.mapIndexed { i, d -> if (i == safeIndex) d.copy(contrast = v) else d }
                        },
                    )
                    HoloRangeSliderRow(
                        label = stringResource(R.string.editor_adjust_saturation),
                        value = currentDraft.saturation,
                        onValueChange = { v ->
                            drafts = drafts.mapIndexed { i, d -> if (i == safeIndex) d.copy(saturation = v) else d }
                        },
                    )
                    HoloRangeSliderRow(
                        label = stringResource(R.string.editor_adjust_warmth),
                        value = currentDraft.warmth,
                        onValueChange = { v ->
                            drafts = drafts.mapIndexed { i, d -> if (i == safeIndex) d.copy(warmth = v) else d }
                        },
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(36.dp)
                            .padding(start = 16.dp, end = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BasicText(
                            text = stringResource(R.string.editor_adjust_note),
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.5.sp, color = Color(0xFFA8A8A8)),
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .height(36.dp)
                                    .clickable(role = Role.Button) {
                                        drafts = drafts.mapIndexed { i, d ->
                                            if (i == safeIndex) d.copy(brightness = 8, contrast = 18, saturation = 10, warmth = 0) else d
                                        }
                                    }
                                    .padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                BasicText(
                                    text = stringResource(R.string.editor_adjust_auto),
                                    style = TextStyle(
                                        fontFamily = HoloFonts.Roboto,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 13.sp,
                                        letterSpacing = 0.7.sp,
                                        color = EditorGreen,
                                    ),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .height(36.dp)
                                    .clickable(role = Role.Button) {
                                        drafts = drafts.mapIndexed { i, d ->
                                            if (i == safeIndex) d.copy(brightness = 0, contrast = 0, saturation = 0, warmth = 0) else d
                                        }
                                    }
                                    .padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                BasicText(
                                    text = stringResource(R.string.editor_adjust_reset),
                                    style = TextStyle(
                                        fontFamily = HoloFonts.Roboto,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 13.sp,
                                        letterSpacing = 0.7.sp,
                                        color = Color.White,
                                    ),
                                )
                            }
                        }
                    }
                }
            } else if (activeTool == EditorTool.SIGN && currentDraft != null) {
                EditorSignPanel(
                    savedFiles = savedSignatures,
                    activeInkArgb = activeSignInk,
                    onSelectInk = { ink ->
                        activeSignInk = ink
                        val selId = selectedMarkId
                        if (selId != null) {
                            drafts = drafts.mapIndexed { i, d ->
                                if (i == safeIndex) {
                                    d.copy(
                                        marks = PageMarkOps.update(d.marks, selId) { m ->
                                            if (m.type == MarkType.SIGNATURE) m.copy(colorArgb = ink) else m
                                        },
                                    )
                                } else {
                                    d
                                }
                            }
                        }
                    },
                    onPlaceSignature = { file ->
                        val newMark = PageMark(
                            type = MarkType.SIGNATURE,
                            x = 0.42f,
                            y = 0.72f,
                            width = 0.40f,
                            height = 0.14f,
                            colorArgb = activeSignInk,
                            content = file.absolutePath,
                        )
                        drafts = drafts.mapIndexed { i, d ->
                            if (i == safeIndex) d.copy(marks = PageMarkOps.add(d.marks, newMark)) else d
                        }
                        selectedMarkId = newMark.id
                    },
                    onNewSignature = { showNewSignaturePad = true },
                    onDeleteSignature = { file ->
                        scope.launch(Dispatchers.IO) {
                            SignatureStore.deleteSaved(fileStore.filesDir, file)
                            val updated = SignatureStore.listSaved(fileStore.filesDir)
                            withContext(Dispatchers.Main) { savedSignatures = updated }
                        }
                    },
                )
            } else if (activeTool == EditorTool.TEXT && currentDraft != null) {
                val selTextMark = currentDraft.marks.firstOrNull { it.id == selectedMarkId && it.type == MarkType.TEXT }
                EditorTextPanel(
                    text = selTextMark?.content.orEmpty(),
                    fontSizeSp = (selTextMark?.fontSizeSp ?: activeTextSize.toFloat()).roundToInt().coerceIn(6, 36),
                    inkArgb = selTextMark?.colorArgb ?: activeTextInk,
                    whiteBox = selTextMark?.whiteBox ?: activeTextWhiteBox,
                    onTextChange = { newTxt ->
                        val targetId = selTextMark?.id
                        if (targetId != null) {
                            drafts = drafts.mapIndexed { i, d ->
                                if (i == safeIndex) d.copy(marks = PageMarkOps.update(d.marks, targetId) { it.copy(content = newTxt) }) else d
                            }
                        } else {
                            val created = PageMark(
                                type = MarkType.TEXT,
                                x = 0.15f,
                                y = 0.42f,
                                width = 0.65f,
                                height = 0.10f,
                                colorArgb = activeTextInk,
                                fontSizeSp = activeTextSize.toFloat(),
                                whiteBox = activeTextWhiteBox,
                                content = newTxt,
                            )
                            drafts = drafts.mapIndexed { i, d ->
                                if (i == safeIndex) d.copy(marks = PageMarkOps.add(d.marks, created)) else d
                            }
                            selectedMarkId = created.id
                        }
                    },
                    onSizeChange = { sz ->
                        activeTextSize = sz
                        selTextMark?.id?.let { tid ->
                            drafts = drafts.mapIndexed { i, d ->
                                if (i == safeIndex) d.copy(marks = PageMarkOps.update(d.marks, tid) { it.copy(fontSizeSp = sz.toFloat()) }) else d
                            }
                        }
                    },
                    onInkChange = { ink ->
                        activeTextInk = ink
                        selTextMark?.id?.let { tid ->
                            drafts = drafts.mapIndexed { i, d ->
                                if (i == safeIndex) d.copy(marks = PageMarkOps.update(d.marks, tid) { it.copy(colorArgb = ink) }) else d
                            }
                        }
                    },
                    onWhiteBoxChange = { wb ->
                        activeTextWhiteBox = wb
                        selTextMark?.id?.let { tid ->
                            drafts = drafts.mapIndexed { i, d ->
                                if (i == safeIndex) d.copy(marks = PageMarkOps.update(d.marks, tid) { it.copy(whiteBox = wb) }) else d
                            }
                        }
                    },
                )
            } else if (activeTool == EditorTool.DRAW && currentDraft != null) {
                EditorDrawPanel(
                    mode = drawMode,
                    colorArgb = if (drawMode == DrawMode.HIGHLIGHTER) drawHighlightColor else drawPenColor,
                    sizeDp = drawSizeDp,
                    onModeChange = { drawMode = it },
                    onColorChange = { col ->
                        if (drawMode == DrawMode.HIGHLIGHTER) drawHighlightColor = col else drawPenColor = col
                    },
                    onSizeChange = { drawSizeDp = it },
                )
            } else if (activeTool == EditorTool.WATERMARK && currentDraft != null) {
                EditorWatermarkPanel(
                    text = watermarkText,
                    strengthPct = watermarkStrength,
                    diagonal = watermarkDiagonal,
                    allPages = watermarkAllPages,
                    pageCount = drafts.size,
                    onTextChange = { t ->
                        watermarkText = t
                        drafts = EditorAnnotateOps.applyWatermark(drafts, safeIndex, t, watermarkStrength, watermarkDiagonal, watermarkAllPages)
                    },
                    onStrengthChange = { s ->
                        watermarkStrength = s
                        drafts = EditorAnnotateOps.applyWatermark(drafts, safeIndex, watermarkText, s, watermarkDiagonal, watermarkAllPages)
                    },
                    onDiagonalChange = { diag ->
                        watermarkDiagonal = diag
                        drafts = EditorAnnotateOps.applyWatermark(drafts, safeIndex, watermarkText, watermarkStrength, diag, watermarkAllPages)
                    },
                    onAllPagesChange = { all ->
                        watermarkAllPages = all
                        drafts = EditorAnnotateOps.applyWatermark(drafts, safeIndex, watermarkText, watermarkStrength, watermarkDiagonal, all)
                    },
                )
            }

            // ── Bottom Sideways Tool Strip (Board 1) ───────────────────────────
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(70.dp)
                    .background(EditorBarBg)
                    .border(1.dp, EditorBorder),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    EditorStripButton(
                        label = stringResource(R.string.editor_tool_crop),
                        active = false,
                        icon = { CropStripIcon(it) },
                        onClick = {
                            val d = currentDraft ?: return@EditorStripButton
                            val dbP = currentDbPage ?: return@EditorStripButton
                            val origPath = d.retakeFilePath
                                ?: dbP.originalPath?.let { fileStore.resolve(it).absolutePath }
                                ?: fileStore.resolve(dbP.sourcePath).absolutePath
                            onRequestCrop(d.pageId, origPath, d.cropQuad)
                        },
                    )
                    EditorStripButton(
                        label = stringResource(R.string.editor_tool_rotate),
                        active = false,
                        icon = { RotateStripIcon(it) },
                        onClick = {
                            val d = currentDraft ?: return@EditorStripButton
                            val nextRot = (d.rotation + 90) % 360
                            val updated = drafts.mapIndexed { i, item ->
                                if (i == safeIndex) item.copy(rotation = nextRot) else item
                            }
                            pushUndoAndUpdate(updated)
                        },
                    )
                    EditorStripButton(
                        label = stringResource(R.string.editor_tool_filter),
                        active = activeTool == EditorTool.FILTER,
                        icon = { FilterStripIcon(it) },
                        onClick = {
                            if (activeTool == EditorTool.FILTER) {
                                toolBackupDrafts?.let { drafts = it }
                                toolBackupDrafts = null
                                activeTool = EditorTool.NONE
                            } else {
                                toolBackupDrafts = drafts
                                applyFilterToAll = false
                                selectedMarkId = null
                                activeTool = EditorTool.FILTER
                            }
                        },
                    )
                    EditorStripButton(
                        label = stringResource(R.string.editor_tool_adjust),
                        active = activeTool == EditorTool.ADJUST,
                        icon = { AdjustStripIcon(it) },
                        onClick = {
                            if (activeTool == EditorTool.ADJUST) {
                                toolBackupDrafts?.let { drafts = it }
                                toolBackupDrafts = null
                                activeTool = EditorTool.NONE
                            } else {
                                toolBackupDrafts = drafts
                                selectedMarkId = null
                                activeTool = EditorTool.ADJUST
                            }
                        },
                    )
                    EditorStripButton(
                        label = stringResource(R.string.editor_tool_sign),
                        active = activeTool == EditorTool.SIGN,
                        icon = { SignStripIcon(it) },
                        onClick = {
                            if (activeTool == EditorTool.SIGN) {
                                toolBackupDrafts?.let { drafts = it }
                                toolBackupDrafts = null
                                selectedMarkId = null
                                activeTool = EditorTool.NONE
                            } else {
                                toolBackupDrafts = drafts
                                activeTool = EditorTool.SIGN
                            }
                        },
                    )
                    EditorStripButton(
                        label = stringResource(R.string.editor_tool_text),
                        active = activeTool == EditorTool.TEXT,
                        icon = { TextStripIcon(it) },
                        onClick = {
                            if (activeTool == EditorTool.TEXT) {
                                toolBackupDrafts?.let { drafts = it }
                                toolBackupDrafts = null
                                selectedMarkId = null
                                activeTool = EditorTool.NONE
                            } else {
                                toolBackupDrafts = drafts
                                val existingText = currentDraft?.marks?.firstOrNull { it.id == selectedMarkId && it.type == MarkType.TEXT }
                                if (existingText == null && currentDraft != null) {
                                    val created = PageMark(
                                        type = MarkType.TEXT,
                                        x = 0.15f,
                                        y = 0.42f,
                                        width = 0.65f,
                                        height = 0.10f,
                                        colorArgb = activeTextInk,
                                        fontSizeSp = activeTextSize.toFloat(),
                                        whiteBox = activeTextWhiteBox,
                                        content = "",
                                    )
                                    drafts = drafts.mapIndexed { i, d ->
                                        if (i == safeIndex) d.copy(marks = PageMarkOps.add(d.marks, created)) else d
                                    }
                                    selectedMarkId = created.id
                                }
                                activeTool = EditorTool.TEXT
                            }
                        },
                    )
                    EditorStripButton(
                        label = stringResource(R.string.editor_tool_draw),
                        active = activeTool == EditorTool.DRAW,
                        icon = { DrawStripIcon(it) },
                        onClick = {
                            if (activeTool == EditorTool.DRAW) {
                                toolBackupDrafts?.let { drafts = it }
                                toolBackupDrafts = null
                                activeDrawStroke = emptyList()
                                activeTool = EditorTool.NONE
                            } else {
                                toolBackupDrafts = drafts
                                selectedMarkId = null
                                activeDrawStroke = emptyList()
                                activeTool = EditorTool.DRAW
                            }
                        },
                    )
                    EditorStripButton(
                        label = stringResource(R.string.editor_tool_watermark),
                        active = activeTool == EditorTool.WATERMARK,
                        icon = { WatermarkStripIcon(it) },
                        onClick = {
                            if (activeTool == EditorTool.WATERMARK) {
                                toolBackupDrafts?.let { drafts = it }
                                toolBackupDrafts = null
                                activeTool = EditorTool.NONE
                            } else {
                                toolBackupDrafts = drafts
                                selectedMarkId = null
                                val existingWm = currentDraft?.marks?.firstOrNull { it.type == MarkType.WATERMARK }
                                if (existingWm != null) {
                                    watermarkText = existingWm.content
                                    watermarkStrength = (existingWm.opacity * 100f).roundToInt().coerceIn(0, 100)
                                    watermarkDiagonal = existingWm.diagonal
                                } else {
                                    drafts = EditorAnnotateOps.applyWatermark(
                                        drafts,
                                        safeIndex,
                                        watermarkText,
                                        watermarkStrength,
                                        watermarkDiagonal,
                                        watermarkAllPages,
                                    )
                                }
                                activeTool = EditorTool.WATERMARK
                            }
                        },
                    )
                    EditorStripButton(
                        label = stringResource(R.string.editor_tool_pages),
                        active = activeTool == EditorTool.PAGES,
                        icon = { PagesStripIcon(it) },
                        onClick = {
                            toolBackupDrafts = null
                            selectedMarkId = null
                            activeTool = EditorTool.PAGES
                        },
                    )
                    EditorStripButton(
                        label = stringResource(R.string.editor_tool_retake),
                        active = false,
                        icon = { RetakeStripIcon(it) },
                        onClick = {
                            val d = currentDraft ?: return@EditorStripButton
                            onRequestRetake(d.pageId)
                        },
                    )
                }
                // Right-edge fade indicator (Board 1)
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .width(24.dp)
                        .fillMaxHeight()
                        .background(Brush.horizontalGradient(listOf(Color.Transparent, EditorBarBg))),
                )
            }
        }

        // Block 15.2: Full-screen Pages view overlay (Board 4)
        if (activeTool == EditorTool.PAGES) {
            EditorPagesOverlay(
                docId = docId,
                docName = doc?.name.orEmpty(),
                drafts = drafts,
                dbPagesById = dbPagesById,
                fileStore = fileStore,
                documentRepository = documentRepository,
                canUndo = undoCount > 0,
                onUndo = {
                    val prev = undoStack.pop() ?: return@EditorPagesOverlay
                    drafts = prev.drafts
                    currentIndex = prev.pageIndex.coerceIn(0, (prev.drafts.size - 1).coerceAtLeast(0))
                    undoCount = undoStack.size
                },
                onCommitDrafts = { newDrafts ->
                    pushUndoAndUpdate(newDrafts)
                    if (currentIndex >= newDrafts.size) {
                        currentIndex = (newDrafts.size - 1).coerceAtLeast(0)
                    }
                },
                onAddPages = {
                    if (hasUnsavedChanges) {
                        isSaving = true
                        scope.launch {
                            documentRepository.applyPageEditorChanges(docId, drafts)
                            isSaving = false
                            onRequestAddPages()
                        }
                    } else {
                        onRequestAddPages()
                    }
                },
                onBack = { activeTool = EditorTool.NONE },
            )
        }

        // Block 15.3: Full-screen New-signature pad overlay (Board 6)
        if (showNewSignaturePad) {
            NewSignaturePadOverlay(
                initialInkArgb = activeSignInk,
                onCancel = { showNewSignaturePad = false },
                onConfirm = { strokes, inkArgb, saveForNextTime ->
                    activeSignInk = inkArgb
                    showNewSignaturePad = false
                    scope.launch {
                        val savedFile = withContext(Dispatchers.IO) {
                            SignatureStore.saveTransparentPng(
                                filesDir = fileStore.filesDir,
                                strokes = strokes,
                                inkArgb = inkArgb,
                                keepForNextTime = saveForNextTime,
                            )
                        }
                        if (savedFile != null) {
                            if (saveForNextTime) {
                                savedSignatures = withContext(Dispatchers.IO) {
                                    SignatureStore.listSaved(fileStore.filesDir)
                                }
                            }
                            val newMark = PageMark(
                                type = MarkType.SIGNATURE,
                                x = 0.42f,
                                y = 0.72f,
                                width = 0.40f,
                                height = 0.14f,
                                colorArgb = inkArgb,
                                content = savedFile.absolutePath,
                            )
                            drafts = drafts.mapIndexed { i, d ->
                                if (i == safeIndex) d.copy(marks = PageMarkOps.add(d.marks, newMark)) else d
                            }
                            selectedMarkId = newMark.id
                        }
                    }
                },
            )
        }

        // Saving overlay
        if (isSaving) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xBB000000)),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .background(EditorBarBg)
                        .border(1.dp, Color(0xFF3A3A3A))
                        .padding(horizontal = 24.dp, vertical = 18.dp),
                ) {
                    BasicText(
                        text = stringResource(R.string.editor_saving),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.sp, color = Color.White),
                    )
                }
            }
        }

        // More (⋮) dialog
        if (showMoreMenu) {
            HoloDialog(
                title = stringResource(R.string.editor_title),
                onDismissRequest = { showMoreMenu = false },
                negativeText = stringResource(R.string.dialog_cancel),
                onNegative = { showMoreMenu = false },
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.Button) {
                                showMoreMenu = false
                                val dbP = currentDbPage ?: return@clickable
                                val updated = drafts.mapIndexed { i, item ->
                                    if (i == safeIndex) dbP.toDraft() else item
                                }
                                pushUndoAndUpdate(updated)
                            }
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                    ) {
                        BasicText(
                            text = stringResource(R.string.editor_reset_page),
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, color = HoloTheme.colors.textStrong),
                        )
                    }
                }
            }
        }

        // Discard unsaved changes dialog
        if (showDiscardDialog) {
            HoloDialog(
                title = stringResource(R.string.editor_discard_title),
                onDismissRequest = { showDiscardDialog = false },
                negativeText = stringResource(R.string.editor_discard_action),
                onNegative = {
                    showDiscardDialog = false
                    onClose()
                },
                positiveText = stringResource(R.string.editor_save_action),
                onPositive = {
                    showDiscardDialog = false
                    saveAndExit()
                },
            ) {
                BasicText(
                    text = stringResource(R.string.editor_discard_body),
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.sp, lineHeight = 22.sp, color = HoloTheme.colors.text),
                )
            }
        }
    }
}

private fun PageEntity.toDraft(): DocumentRepository.PageEditorDraft {
    val parsedFilter = runCatching { PageFilter.valueOf(filter) }.getOrDefault(PageFilter.ORIGINAL)
    val parsedQuad = cropQuad?.trim()?.removePrefix("[")?.removeSuffix("]")
        ?.split(',')
        ?.mapNotNull { it.trim().toFloatOrNull() }
        ?.takeIf { it.size == 8 }
    return DocumentRepository.PageEditorDraft(
        pageId = id,
        filter = parsedFilter,
        rotation = ((rotation % 360) + 360) % 360,
        brightness = brightness.coerceIn(-100, 100),
        contrast = contrast.coerceIn(-100, 100),
        cropQuad = parsedQuad,
        marks = PageMarkJson.decode(marks),
    )
}

@Composable
private fun editorFilterLabel(filter: PageFilter): String = when (filter) {
    PageFilter.NO_SHADOW -> stringResource(R.string.camera_filter_no_shadow)
    PageFilter.ORIGINAL -> stringResource(R.string.camera_filter_original)
    PageFilter.LIGHTEN -> stringResource(R.string.camera_filter_lighten)
    PageFilter.MAGIC_COLOR -> stringResource(R.string.camera_filter_magic_color)
    PageFilter.GRAYSCALE -> stringResource(R.string.camera_filter_grayscale)
    PageFilter.BW -> stringResource(R.string.camera_filter_bw)
    PageFilter.ECO -> stringResource(R.string.camera_filter_eco)
}

@Composable
private fun HoloRangeSliderRow(
    label: String,
    value: Int,
    onValueChange: (Int) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            text = label,
            modifier = Modifier.width(84.dp),
            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.sp, color = Color(0xFFE6E6E6)),
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(34.dp)
                .pointerInput(Unit) {
                    detectTapGestures { tap ->
                        val frac = (tap.x / size.width.toFloat()).coerceIn(0f, 1f)
                        onValueChange(((frac * 200f) - 100f).roundToInt().coerceIn(-100, 100))
                    }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        val frac = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                        onValueChange(((frac * 200f) - 100f).roundToInt().coerceIn(-100, 100))
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            val frac = (value + 100f) / 200f
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cy = size.height / 2f
                val thumbX = frac * size.width
                val midX = size.width / 2f
                drawLine(Color(0xFF4A4A4A), Offset(0f, cy), Offset(size.width, cy), strokeWidth = 2.dp.toPx())
                drawLine(EditorGreen, Offset(minOf(midX, thumbX), cy), Offset(maxOf(midX, thumbX), cy), strokeWidth = 2.dp.toPx())
                drawCircle(EditorGreen.copy(alpha = 0.22f), 14.dp.toPx(), Offset(thumbX, cy))
                drawCircle(EditorGreen, 8.dp.toPx(), Offset(thumbX, cy))
            }
        }
        val signText = if (value > 0) "+$value" else "$value"
        BasicText(
            text = signText,
            modifier = Modifier.width(38.dp),
            style = TextStyle(
                fontFamily = HoloFonts.Roboto,
                fontSize = 13.sp,
                color = Color(0xFFA8A8A8),
                textAlign = TextAlign.End,
            ),
        )
    }
}

@Composable
private fun EditorStripButton(
    label: String,
    active: Boolean,
    icon: @Composable (Color) -> Unit,
    onClick: () -> Unit,
) {
    val tint = if (active) EditorGreen else Color.White
    Box(
        modifier = Modifier
            .width(76.dp)
            .fillMaxHeight()
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            icon(tint)
            Spacer(modifier = Modifier.height(5.dp))
            BasicText(
                text = label,
                maxLines = 1,
                style = TextStyle(
                    fontFamily = HoloFonts.Roboto,
                    fontWeight = FontWeight.Medium,
                    fontSize = 10.5.sp,
                    letterSpacing = 0.6.sp,
                    color = tint,
                ),
            )
        }
        if (active) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 14.dp)
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(EditorGreen),
            )
        }
    }
}

@Composable
private fun UndoIcon(tint: Color) {
    Canvas(modifier = Modifier.size(22.dp)) {
        val w = size.width; val h = size.height; val sw = 2.dp.toPx()
        val p = Path().apply {
            moveTo(w * 0.38f, h * 0.58f); lineTo(w * 0.17f, h * 0.37f); lineTo(w * 0.38f, h * 0.17f)
            moveTo(w * 0.17f, h * 0.37f); lineTo(w * 0.58f, h * 0.37f)
        }
        drawPath(p, tint, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawArc(tint, -90f, 180f, false, Offset(w * 0.33f, h * 0.37f), Size(w * 0.50f, h * 0.50f), style = Stroke(sw, cap = StrokeCap.Round))
    }
}

@Composable
private fun CropStripIcon(tint: Color) {
    Canvas(modifier = Modifier.size(23.dp)) {
        val w = size.width; val h = size.height; val sw = 1.8.dp.toPx()
        val p = Path().apply {
            moveTo(w * 0.29f, h * 0.10f); lineTo(w * 0.29f, h * 0.71f); lineTo(w * 0.90f, h * 0.71f)
            moveTo(w * 0.10f, h * 0.29f); lineTo(w * 0.71f, h * 0.29f); lineTo(w * 0.71f, h * 0.90f)
        }
        drawPath(p, tint, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun RotateStripIcon(tint: Color) {
    Canvas(modifier = Modifier.size(23.dp)) {
        val w = size.width; val h = size.height; val sw = 1.9.dp.toPx()
        // Clockwise 310° circular arrow matching Board 1 (starts at 3 o'clock, ends at ~1:30 with arrowhead)
        drawArc(
            color = tint,
            startAngle = 0f,
            sweepAngle = 310f,
            useCenter = false,
            topLeft = Offset(w * 0.18f, h * 0.18f),
            size = Size(w * 0.64f, h * 0.64f),
            style = Stroke(sw, cap = StrokeCap.Round),
        )
        val p = Path().apply {
            moveTo(w * 0.80f, h * 0.14f)
            lineTo(w * 0.80f, h * 0.34f)
            lineTo(w * 0.60f, h * 0.34f)
        }
        drawPath(p, tint, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

private fun buildAdjustColorMatrix(
    brightness: Int,
    contrast: Int,
    saturation: Int,
    warmth: Int,
): ColorMatrix {
    val bOffset = brightness * 1.28f
    val factor = (100f + contrast) / 100f
    val translate = (1f - factor) * 128f + bOffset
    val warmShift = warmth * 0.45f

    val bcw = ColorMatrix(
        floatArrayOf(
            factor, 0f, 0f, 0f, translate + warmShift,
            0f, factor, 0f, 0f, translate,
            0f, 0f, factor, 0f, translate - warmShift,
            0f, 0f, 0f, 1f, 0f,
        ),
    )
    if (saturation == 0) return bcw
    val satMatrix = ColorMatrix().apply { setToSaturation(((100f + saturation) / 100f).coerceAtLeast(0f)) }
    satMatrix.timesAssign(bcw)
    return satMatrix
}

@Composable
private fun FilterStripIcon(tint: Color) {
    Canvas(modifier = Modifier.size(23.dp)) {
        val w = size.width; val h = size.height; val sw = 1.6.dp.toPx(); val r = w * 0.21f
        drawCircle(tint, r, Offset(w * 0.38f, h * 0.40f), style = Stroke(sw))
        drawCircle(tint, r, Offset(w * 0.62f, h * 0.40f), style = Stroke(sw))
        drawCircle(tint, r, Offset(w * 0.50f, h * 0.60f), style = Stroke(sw))
    }
}

@Composable
private fun AdjustStripIcon(tint: Color) {
    Canvas(modifier = Modifier.size(23.dp)) {
        val w = size.width; val h = size.height; val sw = 1.8.dp.toPx()
        drawLine(tint, Offset(w * 0.16f, h * 0.30f), Offset(w * 0.84f, h * 0.30f), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.16f, h * 0.70f), Offset(w * 0.84f, h * 0.70f), strokeWidth = sw, cap = StrokeCap.Round)
        drawCircle(EditorBarBg, 3.dp.toPx(), Offset(w * 0.38f, h * 0.30f))
        drawCircle(tint, 3.dp.toPx(), Offset(w * 0.38f, h * 0.30f), style = Stroke(sw))
        drawCircle(EditorBarBg, 3.dp.toPx(), Offset(w * 0.63f, h * 0.70f))
        drawCircle(tint, 3.dp.toPx(), Offset(w * 0.63f, h * 0.70f), style = Stroke(sw))
    }
}

@Composable
private fun SignStripIcon(tint: Color) {
    Canvas(modifier = Modifier.size(23.dp)) {
        val w = size.width; val h = size.height; val sw = 1.8.dp.toPx()
        val p = Path().apply {
            moveTo(w * 0.12f, h * 0.70f)
            cubicTo(w * 0.25f, h * 0.70f, w * 0.27f, h * 0.36f, w * 0.38f, h * 0.36f)
            cubicTo(w * 0.48f, h * 0.36f, w * 0.40f, h * 0.70f, w * 0.52f, h * 0.70f)
            cubicTo(w * 0.60f, h * 0.70f, w * 0.62f, h * 0.54f, w * 0.70f, h * 0.54f)
            cubicTo(w * 0.76f, h * 0.54f, w * 0.75f, h * 0.66f, w * 0.88f, h * 0.66f)
        }
        drawPath(p, tint, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(tint, Offset(w * 0.12f, h * 0.85f), Offset(w * 0.88f, h * 0.85f), strokeWidth = sw, cap = StrokeCap.Round)
    }
}

@Composable
private fun TextStripIcon(tint: Color) {
    Canvas(modifier = Modifier.size(23.dp)) {
        val w = size.width; val h = size.height; val sw = 1.9.dp.toPx()
        val p = Path().apply {
            moveTo(w * 0.20f, h * 0.28f); lineTo(w * 0.20f, h * 0.18f); lineTo(w * 0.80f, h * 0.18f); lineTo(w * 0.80f, h * 0.28f)
            moveTo(w * 0.50f, h * 0.18f); lineTo(w * 0.50f, h * 0.82f)
            moveTo(w * 0.36f, h * 0.82f); lineTo(w * 0.64f, h * 0.82f)
        }
        drawPath(p, tint, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun DrawStripIcon(tint: Color) {
    Canvas(modifier = Modifier.size(23.dp)) {
        val w = size.width; val h = size.height; val sw = 1.8.dp.toPx()
        val p = Path().apply {
            moveTo(w * 0.17f, h * 0.83f); lineTo(w * 0.22f, h * 0.63f); lineTo(w * 0.65f, h * 0.20f)
            lineTo(w * 0.80f, h * 0.35f); lineTo(w * 0.37f, h * 0.78f); close()
            moveTo(w * 0.56f, h * 0.29f); lineTo(w * 0.71f, h * 0.44f)
        }
        drawPath(p, tint, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun WatermarkStripIcon(tint: Color) {
    Canvas(modifier = Modifier.size(23.dp)) {
        val w = size.width; val h = size.height; val sw = 1.8.dp.toPx()
        val p = Path().apply {
            moveTo(w * 0.50f, h * 0.15f)
            cubicTo(w * 0.50f, h * 0.15f, w * 0.24f, h * 0.44f, w * 0.24f, h * 0.61f)
            cubicTo(w * 0.24f, h * 0.76f, w * 0.36f, h * 0.86f, w * 0.50f, h * 0.86f)
            cubicTo(w * 0.64f, h * 0.86f, w * 0.76f, h * 0.76f, w * 0.76f, h * 0.61f)
            cubicTo(w * 0.76f, h * 0.44f, w * 0.50f, h * 0.15f, w * 0.50f, h * 0.15f)
            close()
        }
        drawPath(p, tint, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun PagesStripIcon(tint: Color) {
    Canvas(modifier = Modifier.size(23.dp)) {
        val w = size.width; val h = size.height; val sw = 1.8.dp.toPx()
        drawRect(tint, Offset(w * 0.16f, h * 0.16f), Size(w * 0.27f, h * 0.27f), style = Stroke(sw))
        drawRect(tint, Offset(w * 0.57f, h * 0.16f), Size(w * 0.27f, h * 0.27f), style = Stroke(sw))
        drawRect(tint, Offset(w * 0.16f, h * 0.57f), Size(w * 0.27f, h * 0.27f), style = Stroke(sw))
        drawRect(tint, Offset(w * 0.57f, h * 0.57f), Size(w * 0.27f, h * 0.27f), style = Stroke(sw))
    }
}

@Composable
private fun RetakeStripIcon(tint: Color) {
    Canvas(modifier = Modifier.size(23.dp)) {
        val w = size.width; val h = size.height; val sw = 1.7.dp.toPx()
        drawRoundRect(tint, Offset(w * 0.12f, h * 0.32f), Size(w * 0.76f, h * 0.48f), CornerRadius(2.dp.toPx()), style = Stroke(sw))
        drawCircle(tint, w * 0.13f, Offset(w * 0.50f, h * 0.56f), style = Stroke(sw))
    }
}
