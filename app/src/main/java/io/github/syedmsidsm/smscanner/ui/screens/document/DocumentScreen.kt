package io.github.syedmsidsm.smscanner.ui.screens.document

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.print.PrintManager
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.content.FileProvider
import io.github.syedmsidsm.smscanner.BuildConfig
import io.github.syedmsidsm.smscanner.R
import io.github.syedmsidsm.smscanner.data.db.DocumentEntity
import io.github.syedmsidsm.smscanner.data.db.PageEntity
import io.github.syedmsidsm.smscanner.data.files.FileStore
import io.github.syedmsidsm.smscanner.data.files.SafePaths
import io.github.syedmsidsm.smscanner.data.repo.DocumentRepository
import io.github.syedmsidsm.smscanner.data.settings.PageSize
import io.github.syedmsidsm.smscanner.domain.ocr.OcrWordStore
import io.github.syedmsidsm.smscanner.domain.ocr.ReadingOrderFormatter
import io.github.syedmsidsm.smscanner.domain.pdf.DocumentPrintAdapter
import io.github.syedmsidsm.smscanner.domain.pdf.LongImageBuilder
import io.github.syedmsidsm.smscanner.domain.scan.ImageOrientation
import io.github.syedmsidsm.smscanner.ui.holo.HoloCheckbox
import io.github.syedmsidsm.smscanner.ui.holo.HoloDialog
import io.github.syedmsidsm.smscanner.ui.holo.HoloFonts
import io.github.syedmsidsm.smscanner.ui.holo.HoloTheme
import io.github.syedmsidsm.smscanner.ui.holo.HoloUndoBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

private val DocGreen = Color(0xFF33D69B)
private val DocActionBarBg = Color(0xFF1C1C1C)
private val DocBg = Color(0xFF0C0C0C)

private enum class TransferMode { MOVE, COPY }

/**
 * Full Holo Document screen matching 05-document boards 1-6 (SPEC Block 6 steps 3-6).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DocumentScreen(
    docId: String,
    documentRepository: DocumentRepository,
    fileStore: FileStore,
    onBack: () -> Unit,
    onAddPages: (docId: String) -> Unit,
    onEditDocument: (docId: String) -> Unit = {},
    onOpenDocument: (docId: String) -> Unit = {},
    onOpenCollage: (docId: String) -> Unit = {},
    onOpenTextView: (docId: String) -> Unit = {},
    onOpenPageViewer: (docId: String, pageIndex: Int) -> Unit,
) {
    val c = HoloTheme.colors
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val doc by documentRepository.observeDocument(docId).collectAsState(initial = null)
    val dbPages by documentRepository.observePages(docId).collectAsState(initial = emptyList())

    // Local display order so drag-to-reorder stays glued to finger with zero 1-frame jitter
    var localPages by remember { mutableStateOf<List<PageEntity>>(emptyList()) }
    var draggingPageId by remember { mutableStateOf<String?>(null) }
    var dragAnchorX by remember { mutableFloatStateOf(0f) }
    var dragAnchorY by remember { mutableFloatStateOf(0f) }
    var dragItemW by remember { mutableFloatStateOf(0f) }
    var dragItemH by remember { mutableFloatStateOf(0f) }
    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(dbPages) {
        if (draggingPageId == null) {
            localPages = dbPages
        }
    }

    var isSelectMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showShareDialog by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showSelectMoreMenu by remember { mutableStateOf(false) }
    var showCompressOverlay by remember { mutableStateOf(false) }
    var showPageSizeDialog by remember { mutableStateOf(false) }
    var transferMode by remember { mutableStateOf<TransferMode?>(null) }
    var otherDocs by remember { mutableStateOf<List<DocumentEntity>>(emptyList()) }
    var pendingDeletedPages by remember { mutableStateOf<List<PageEntity>?>(null) }
    var isBuildingShare by remember { mutableStateOf(false) }
    var pdfSizeLabel by remember { mutableStateOf<String?>(null) }
    var dismissedNameOffer by remember(docId) { mutableStateOf(false) }
    var suggestedDocName by remember(docId) { mutableStateOf<String?>(null) }

    // Compute "Name from this page" suggestion once page 1 OCR finishes (SPEC Block 8 step 10)
    val firstPage = localPages.firstOrNull()
    val isDraggingAny = draggingPageId != null
    LaunchedEffect(firstPage?.ocrWordsPath, firstPage?.ocrText, doc?.name, isDraggingAny) {
        if (isDraggingAny) return@LaunchedEffect
        val currentName = doc?.name.orEmpty()
        if (dismissedNameOffer || !currentName.startsWith("New Doc", ignoreCase = true) || firstPage == null) {
            suggestedDocName = null
            return@LaunchedEffect
        }
        suggestedDocName = withContext(Dispatchers.IO) {
            val fromBoxes = firstPage.ocrWordsPath?.let { path ->
                val data = OcrWordStore.load(fileStore.resolve(path))
                if (data != null) ReadingOrderFormatter.suggestNameFromPage(data.words, data.imageHeight) else null
            }
            fromBoxes?.takeIf { it.any { ch -> ch.isLetter() } }
                ?: firstPage.ocrText
                    ?.lineSequence()
                    ?.map { it.trim() }
                    ?.firstOrNull { line -> line.length >= 3 && line.any { ch -> ch.isLetter() } }
                    ?.take(60)
                    ?.trim()
        }
    }

    val thumbCache = remember { mutableStateMapOf<String, Bitmap>() }
    val thumbStamps = remember { mutableMapOf<String, Long>() }
    val gridState = rememberLazyGridState()

    // Load thumbnails off main thread (refresh automatically whenever a page file is re-rendered)
    LaunchedEffect(localPages, doc?.updatedAt) {
        val currentIds = localPages.map { it.id }.toSet()
        thumbCache.keys.filterNot { it in currentIds }.forEach {
            thumbCache.remove(it)
            thumbStamps.remove(it)
        }
        for (p in localPages) {
            val rf = fileStore.resolve(p.renderedPath)
            val src = if (rf.exists()) rf else fileStore.resolve(p.thumbPath)
            val stamp = src.lastModified()
            if (thumbCache.containsKey(p.id) && thumbStamps[p.id] == stamp) continue
            val bmp = withContext(Dispatchers.IO) {
                ImageOrientation.decodeThumbnail(src, maxSidePx = 960)
            }
            if (bmp != null) {
                thumbCache[p.id] = bmp
                thumbStamps[p.id] = stamp
            }
        }
    }

    // Auto-expire 5 s Undo bar and purge files
    LaunchedEffect(pendingDeletedPages) {
        val deleted = pendingDeletedPages ?: return@LaunchedEffect
        delay(5000)
        if (pendingDeletedPages == deleted) {
            documentRepository.purgeDeletedPageFiles(deleted)
            pendingDeletedPages = null
        }
    }

    // Refresh measured PDF size when Share dialog opens
    LaunchedEffect(showShareDialog, doc?.updatedAt, doc?.pdfBuiltAt, selectedIds) {
        if (!showShareDialog) return@LaunchedEffect
        val d = doc ?: return@LaunchedEffect
        val subset = if (isSelectMode && selectedIds.isNotEmpty() && selectedIds.size < localPages.size) selectedIds else null
        if (subset != null) {
            pdfSizeLabel = null
        } else {
            val f = fileStore.pdfFile(docId)
            val fresh = f.exists() && d.pdfBuiltAt != null && d.pdfBuiltAt >= d.updatedAt
            if (fresh) {
                pdfSizeLabel = formatBytes(f.length())
            } else {
                pdfSizeLabel = null
                val built = documentRepository.ensurePdfUpToDate(docId)
                if (built != null && built.exists()) {
                    pdfSizeLabel = formatBytes(built.length())
                }
            }
        }
    }

    val savedPdfMsg = stringResource(R.string.doc_saved_pdf_to_phone)
    val savedGalleryMsg = stringResource(R.string.doc_saved_to_gallery)
    val shareTitleText = stringResource(R.string.doc_share_title)

    // Save PDF to phone via Android's CreateDocument screen (no storage permission needed)
    val savePdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf"),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val pdf = documentRepository.ensurePdfUpToDate(docId)
            if (pdf != null && pdf.exists()) {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            pdf.inputStream().use { input -> input.copyTo(out) }
                        }
                        true
                    }.getOrDefault(false)
                }
                if (ok) {
                    Toast.makeText(context, savedPdfMsg, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    BackHandler {
        when {
            showMoreMenu -> showMoreMenu = false
            showSelectMoreMenu -> showSelectMoreMenu = false
            isSelectMode -> {
                isSelectMode = false
                selectedIds = emptySet()
            }
            else -> onBack()
        }
    }

    val activePagesForShare: List<PageEntity> = remember(isSelectMode, selectedIds, localPages) {
        if (isSelectMode && selectedIds.isNotEmpty()) {
            localPages.filter { it.id in selectedIds }
        } else {
            localPages
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.page)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 56 dp Holo Action Bar (Normal vs Select mode)
            if (!isSelectMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .background(c.actionBar)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val backCd = stringResource(R.string.doc_cd_back)
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .semantics { contentDescription = backCd }
                            .clickable(role = Role.Button, onClick = onBack),
                        contentAlignment = Alignment.Center,
                    ) {
                        BackArrowIcon(tint = c.textStrong)
                    }
                    BasicText(
                        text = doc?.name.orEmpty(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp),
                        style = TextStyle(
                            fontFamily = HoloFonts.Roboto,
                            fontWeight = FontWeight.Light,
                            fontSize = 20.sp,
                            color = c.textStrong,
                        ),
                    )
                    val renameCd = stringResource(R.string.doc_cd_rename)
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .semantics { contentDescription = renameCd }
                            .clickable(role = Role.Button) { showRenameDialog = true },
                        contentAlignment = Alignment.Center,
                    ) {
                        PencilIcon(tint = c.textStrong)
                    }
                    val selectCd = stringResource(R.string.doc_cd_select)
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .semantics { contentDescription = selectCd }
                            .clickable(enabled = localPages.isNotEmpty(), role = Role.Button) {
                                isSelectMode = true
                                selectedIds = emptySet()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        SelectPagesIcon(tint = c.textStrong)
                    }
                }
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.actionBarEdge))
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .background(c.actionBar)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val backCd = stringResource(R.string.doc_cd_back)
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .semantics { contentDescription = backCd }
                            .clickable(role = Role.Button) {
                                isSelectMode = false
                                selectedIds = emptySet()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        BackArrowIcon()
                    }
                    BasicText(
                        text = stringResource(R.string.doc_selected_count, selectedIds.size),
                        modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
                        style = TextStyle(
                            fontFamily = HoloFonts.Roboto,
                            fontWeight = FontWeight.Light,
                            fontSize = 20.sp,
                            color = Color.White,
                        ),
                    )
                    val allSelected = selectedIds.size == localPages.size && localPages.isNotEmpty()
                    Box(
                        modifier = Modifier
                            .height(44.dp)
                            .clickable(role = Role.Button) {
                                selectedIds = if (allSelected) emptySet() else localPages.map { it.id }.toSet()
                            }
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        BasicText(
                            text = stringResource(if (allSelected) R.string.doc_deselect_all else R.string.doc_select_all),
                            style = TextStyle(
                                fontFamily = HoloFonts.Roboto,
                                fontWeight = FontWeight.Medium,
                                fontSize = 13.sp,
                                letterSpacing = 0.8.sp,
                                color = DocGreen,
                            ),
                        )
                    }
                }
                // Holo green underline under select bar (05-document Selecting board)
                Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(DocGreen))
            }

            // Reading-text progress banner while background OCR runs (05 Document Main board, SPEC Block 8 step 1)
            val pendingOcrCount = localPages.count { it.ocrStatus == "PENDING" }
            var sawOcrRunning by remember(docId) { mutableStateOf(false) }
            var showTextReadyBanner by remember(docId) { mutableStateOf(false) }
            var kickedPendingOcr by remember(docId) { mutableStateOf(false) }
            LaunchedEffect(docId, pendingOcrCount) {
                if (pendingOcrCount > 0 && !kickedPendingOcr) {
                    kickedPendingOcr = true
                    io.github.syedmsidsm.smscanner.work.ReadTextWorker.enqueue(
                        context = context,
                        docId = docId,
                        keepExisting = true,
                        ignoreSetting = true,
                    )
                }
            }
            LaunchedEffect(pendingOcrCount, localPages.size, isDraggingAny) {
                if (isDraggingAny) return@LaunchedEffect
                if (pendingOcrCount > 0) {
                    sawOcrRunning = true
                    showTextReadyBanner = false
                } else if (sawOcrRunning && localPages.any { !it.ocrText.isNullOrBlank() }) {
                    showTextReadyBanner = true
                    delay(3500)
                    if (draggingPageId == null) {
                        showTextReadyBanner = false
                        sawOcrRunning = false
                    }
                }
            }
            if (pendingOcrCount > 0 && localPages.isNotEmpty()) {
                val doneCount = (localPages.size - pendingOcrCount).coerceAtLeast(0)
                val currentReadingPage = (doneCount + 1).coerceAtMost(localPages.size)
                val frac = (doneCount.toFloat() / localPages.size.toFloat()).coerceIn(0.08f, 1f)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF15241E)),
                ) {
                    BasicText(
                        text = stringResource(R.string.doc_reading_banner, currentReadingPage, localPages.size),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.5.sp, color = Color(0xFFD5F5E8)),
                    )
                    Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(Color(0xFF233830))) {
                        Box(modifier = Modifier.fillMaxWidth(frac).fillMaxHeight().background(DocGreen))
                    }
                }
            } else if (showTextReadyBanner && !isSelectMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF15241E))
                        .clickable(role = Role.Button) {
                            showTextReadyBanner = false
                            onOpenTextView(docId)
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    BasicText(
                        text = stringResource(R.string.doc_text_ready),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.5.sp, color = DocGreen),
                    )
                    BasicText(
                        text = stringResource(R.string.doc_more_text).uppercase(Locale.ROOT),
                        style = TextStyle(
                            fontFamily = HoloFonts.Roboto,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = DocGreen,
                        ),
                    )
                }
            }

            // "Name from this page" suggestion bar (SPEC Block 8 step 10)
            val nameOffer = suggestedDocName
            if (!isSelectMode && !dismissedNameOffer && nameOffer != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF182520))
                        .border(1.dp, DocGreen.copy(alpha = 0.35f))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        BasicText(
                            text = stringResource(R.string.doc_name_from_page),
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 11.sp, color = DocGreen),
                        )
                        BasicText(
                            text = nameOffer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.sp, color = Color.White),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clickable(role = Role.Button) {
                                dismissedNameOffer = true
                                suggestedDocName = null
                                scope.launch { documentRepository.renameDocument(docId, nameOffer) }
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        BasicText(
                            text = stringResource(R.string.doc_name_use),
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = DocGreen),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clickable(role = Role.Button) {
                                dismissedNameOffer = true
                                suggestedDocName = null
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    ) {
                        BasicText(
                            text = "✕",
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.sp, color = Color(0xFFAAAAAA)),
                        )
                    }
                }
            }

            // 2-column page grid with drag-to-reorder + dashed "Tap to add new pages" tile
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                state = gridState,
                userScrollEnabled = draggingPageId == null,
                contentPadding = PaddingValues(14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .pointerInput(isSelectMode) {
                        if (isSelectMode) return@pointerInput
                        var movedDuringDrag = false
                        var lastSwapAtMs = 0L
                        detectDragGesturesAfterLongPress(
                            onDragStart = { offset ->
                                movedDuringDrag = false
                                lastSwapAtMs = 0L
                                val pad = gridState.layoutInfo.beforeContentPadding.toFloat()
                                val px = offset.x - pad
                                val py = offset.y - pad
                                val hit = gridState.layoutInfo.visibleItemsInfo.firstOrNull { item ->
                                    item.index in localPages.indices &&
                                        px >= item.offset.x && px <= item.offset.x + item.size.width &&
                                        py >= item.offset.y && py <= item.offset.y + item.size.height
                                }
                                if (hit != null) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    draggingPageId = localPages[hit.index].id
                                    dragAnchorX = hit.offset.x.toFloat()
                                    dragAnchorY = hit.offset.y.toFloat()
                                    dragItemW = hit.size.width.toFloat()
                                    dragItemH = hit.size.height.toFloat()
                                    dragOffsetX = 0f
                                    dragOffsetY = 0f
                                }
                            },
                            onDrag = { change, dragAmount ->
                                val activeId = draggingPageId ?: return@detectDragGesturesAfterLongPress
                                change.consume()
                                dragOffsetX += dragAmount.x
                                dragOffsetY += dragAmount.y
                                val now = android.os.SystemClock.uptimeMillis()
                                if (now - lastSwapAtMs < 100L) return@detectDragGesturesAfterLongPress
                                val curIdx = localPages.indexOfFirst { it.id == activeId }
                                if (curIdx == -1) return@detectDragGesturesAfterLongPress
                                val centerX = dragAnchorX + dragOffsetX + dragItemW * 0.5f
                                val centerY = dragAnchorY + dragOffsetY + dragItemH * 0.5f
                                val target = gridState.layoutInfo.visibleItemsInfo.firstOrNull { item ->
                                    if (item.index !in localPages.indices || item.index == curIdx) return@firstOrNull false
                                    val mx = item.size.width * 0.12f
                                    val my = item.size.height * 0.12f
                                    centerX >= item.offset.x + mx && centerX <= item.offset.x + item.size.width - mx &&
                                        centerY >= item.offset.y + my && centerY <= item.offset.y + item.size.height - my
                                }
                                if (target != null) {
                                    movedDuringDrag = true
                                    lastSwapAtMs = now
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    val mutable = localPages.toMutableList()
                                    val moved = mutable.removeAt(curIdx)
                                    mutable.add(target.index, moved)
                                    localPages = mutable
                                }
                            },
                            onDragEnd = {
                                val activeId = draggingPageId
                                draggingPageId = null
                                dragOffsetX = 0f
                                dragOffsetY = 0f
                                if (movedDuringDrag) {
                                    val ordered = localPages.map { it.id }
                                    scope.launch { documentRepository.reorderPages(docId, ordered) }
                                } else if (activeId != null) {
                                    // Long-press without dragging starts select mode on that page
                                    isSelectMode = true
                                    selectedIds = setOf(activeId)
                                }
                            },
                            onDragCancel = {
                                draggingPageId = null
                                dragOffsetX = 0f
                                dragOffsetY = 0f
                                if (movedDuringDrag) {
                                    val ordered = localPages.map { it.id }
                                    scope.launch { documentRepository.reorderPages(docId, ordered) }
                                } else {
                                    localPages = dbPages
                                }
                            },
                        )
                    },
            ) {
                itemsIndexed(localPages, key = { _, p -> p.id }) { idx, page ->
                    val isDragging = draggingPageId == page.id
                    val isSelected = page.id in selectedIds
                    val bmp = thumbCache[page.id]
                    val dragScale by animateFloatAsState(
                        targetValue = if (isDragging) 1.06f else 1f,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "pageDragScale",
                    )
                    Box(
                        modifier = Modifier
                            .then(
                                if (!isDragging) {
                                    Modifier.animateItem(
                                        placementSpec = spring(
                                            stiffness = Spring.StiffnessMediumLow,
                                            visibilityThreshold = IntOffset.VisibilityThreshold,
                                        ),
                                    )
                                } else {
                                    Modifier
                                },
                            )
                            .zIndex(if (isDragging) 10f else 0f)
                            .graphicsLayer {
                                if (isDragging) {
                                    val slotInfo = gridState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == page.id }
                                    val slotX = slotInfo?.offset?.x?.toFloat() ?: dragAnchorX
                                    val slotY = slotInfo?.offset?.y?.toFloat() ?: dragAnchorY
                                    translationX = (dragAnchorX + dragOffsetX) - slotX
                                    translationY = (dragAnchorY + dragOffsetY) - slotY
                                    shadowElevation = 18f
                                    alpha = 0.95f
                                }
                                scaleX = dragScale
                                scaleY = dragScale
                            }
                            .aspectRatio(0.72f)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color(0xFF1F1F1F))
                            .border(
                                width = if (isDragging || isSelected) 2.dp else 1.dp,
                                color = if (isDragging || isSelected) DocGreen else Color(0xFF2D2D2D),
                                shape = RoundedCornerShape(3.dp),
                            )
                            .clickable(
                                onClick = {
                                    if (isSelectMode) {
                                        selectedIds = if (isSelected) selectedIds - page.id else selectedIds + page.id
                                    } else {
                                        onOpenPageViewer(docId, idx)
                                    }
                                },
                            ),
                    ) {
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        // 01, 02 badge bottom-left (05-document Main board)
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(6.dp)
                                .background(Color(0xCC121212), RoundedCornerShape(2.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        ) {
                            BasicText(
                                text = String.format(Locale.US, "%02d", idx + 1),
                                style = TextStyle(
                                    fontFamily = HoloFonts.Roboto,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 11.sp,
                                    color = Color.White,
                                ),
                            )
                        }
                        if (isSelectMode) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp),
                            ) {
                                HoloCheckbox(
                                    checked = isSelected,
                                    onCheckedChange = { checked ->
                                        selectedIds = if (checked) selectedIds + page.id else selectedIds - page.id
                                    },
                                )
                            }
                        }
                    }
                }

                // Dashed "Tap to add new pages" tile (normal mode)
                if (!isSelectMode) {
                    item(key = "add_tile") {
                        Box(
                            modifier = Modifier
                                .aspectRatio(0.72f)
                                .clickable(role = Role.Button) { onAddPages(docId) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawRoundRect(
                                    color = Color(0xFF4A4A4A),
                                    cornerRadius = CornerRadius(4.dp.toPx()),
                                    style = Stroke(
                                        width = 1.5.dp.toPx(),
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f)),
                                    ),
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                AddPlusIcon(tint = DocGreen)
                                Spacer(modifier = Modifier.height(8.dp))
                                BasicText(
                                    text = stringResource(R.string.doc_tap_to_add),
                                    style = TextStyle(
                                        fontFamily = HoloFonts.Roboto,
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp,
                                        color = Color(0xFFA8A8A8),
                                        textAlign = TextAlign.Center,
                                    ),
                                )
                            }
                        }
                    }
                }
            }

            // Bottom action bar (64 dp Holo)
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.actionBarEdge))
            if (!isSelectMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .background(c.actionBar),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DocBottomAction(
                        label = stringResource(R.string.doc_add),
                        modifier = Modifier.weight(1f),
                        onClick = { onAddPages(docId) },
                        icon = { AddPlusIcon(tint = c.textStrong) },
                    )
                    DocBottomAction(
                        label = stringResource(R.string.doc_share),
                        modifier = Modifier.weight(1f),
                        enabled = localPages.isNotEmpty(),
                        onClick = { showShareDialog = true },
                        icon = { ShareIcon(tint = c.textStrong) },
                    )
                    DocBottomAction(
                        label = stringResource(R.string.doc_edit),
                        modifier = Modifier.weight(1f),
                        enabled = localPages.isNotEmpty(),
                        onClick = { onEditDocument(docId) },
                        icon = { PencilIcon(tint = c.textStrong) },
                    )
                    DocBottomAction(
                        label = stringResource(R.string.doc_action_collage),
                        modifier = Modifier.weight(1f),
                        enabled = localPages.size >= 2,
                        onClick = { onOpenCollage(docId) },
                        icon = {
                            Canvas(modifier = Modifier.size(20.dp)) {
                                val sw = 1.6.dp.toPx()
                                val tint = if (localPages.size >= 2) c.textStrong else c.secondaryText
                                drawRect(tint, Offset(2f, 2f), Size(size.width * 0.42f, size.height * 0.52f), style = Stroke(sw))
                                drawRect(tint, Offset(size.width * 0.54f, 2f), Size(size.width * 0.42f, size.height * 0.34f), style = Stroke(sw))
                                drawRect(tint, Offset(2f, size.height * 0.62f), Size(size.width * 0.42f, size.height * 0.34f), style = Stroke(sw))
                                drawRect(tint, Offset(size.width * 0.54f, size.height * 0.44f), Size(size.width * 0.42f, size.height * 0.52f), style = Stroke(sw))
                            }
                        },
                    )
                    DocBottomAction(
                        label = stringResource(R.string.doc_more),
                        modifier = Modifier.weight(1f),
                        onClick = { showMoreMenu = true },
                        icon = { MoreDotsIcon(tint = c.textStrong) },
                    )
                }
            } else {
                val hasSelection = selectedIds.isNotEmpty()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .background(c.actionBar),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DocBottomAction(
                        label = stringResource(R.string.doc_share),
                        modifier = Modifier.weight(1f),
                        enabled = hasSelection,
                        onClick = { showShareDialog = true },
                        icon = { ShareIcon(tint = if (hasSelection) Color.White else Color(0xFF666666)) },
                    )
                    DocBottomAction(
                        label = stringResource(R.string.doc_save_gallery),
                        modifier = Modifier.weight(1f),
                        enabled = hasSelection,
                        onClick = {
                            val chosen = localPages.filter { it.id in selectedIds }
                            scope.launch {
                                val saved = savePagesToGallery(context, fileStore, doc?.name.orEmpty(), chosen)
                                if (saved > 0) {
                                    Toast.makeText(context, savedGalleryMsg, Toast.LENGTH_SHORT).show()
                                }
                                isSelectMode = false
                                selectedIds = emptySet()
                            }
                        },
                        icon = { SaveGalleryIcon(tint = if (hasSelection) Color.White else Color(0xFF666666)) },
                    )
                    DocBottomAction(
                        label = stringResource(R.string.doc_move),
                        modifier = Modifier.weight(1f),
                        enabled = hasSelection,
                        onClick = {
                            scope.launch {
                                otherDocs = documentRepository.getLiveDocuments().filter { it.id != docId }
                                transferMode = TransferMode.MOVE
                            }
                        },
                        icon = { MoveIcon(tint = if (hasSelection) Color.White else Color(0xFF666666)) },
                    )
                    DocBottomAction(
                        label = stringResource(R.string.doc_delete),
                        modifier = Modifier.weight(1f),
                        enabled = hasSelection,
                        onClick = {
                            val toDelete = localPages.filter { it.id in selectedIds }
                            val ids = selectedIds
                            isSelectMode = false
                            selectedIds = emptySet()
                            scope.launch {
                                val movedWholeDoc = documentRepository.removePagesForUndo(docId, ids)
                                if (movedWholeDoc) {
                                    onBack()
                                } else {
                                    pendingDeletedPages = toDelete
                                }
                            }
                        },
                        icon = { DeleteBinIcon(tint = if (hasSelection) Color.White else Color(0xFF666666)) },
                    )
                    DocBottomAction(
                        label = stringResource(R.string.doc_more),
                        modifier = Modifier.weight(1f),
                        enabled = hasSelection,
                        onClick = { showSelectMoreMenu = true },
                        icon = { MoreDotsIcon(tint = if (hasSelection) Color.White else Color(0xFF666666)) },
                    )
                }
            }
        }

        // More popup menu (square Holo menu with dividers, exact SPEC Block 6 step 6 order)
        if (showMoreMenu) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x66000000))
                    .clickable { showMoreMenu = false },
            ) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 8.dp, bottom = 70.dp)
                        .width(220.dp)
                        .background(c.actionBar)
                        .border(1.dp, c.dialogBorder),
                ) {
                    HoloPopupRow(stringResource(R.string.doc_more_text)) {
                        showMoreMenu = false
                        onOpenTextView(docId)
                    }
                    HoloPopupDivider()
                    HoloPopupRow(stringResource(R.string.doc_more_rename)) {
                        showMoreMenu = false
                        showRenameDialog = true
                    }
                    HoloPopupDivider()
                    HoloPopupRow(stringResource(R.string.doc_more_save_pdf)) {
                        showMoreMenu = false
                        val name = SafePaths.sanitizeFileName((doc?.name ?: "Document") + ".pdf")
                        savePdfLauncher.launch(name)
                    }
                    HoloPopupDivider()
                    HoloPopupRow(stringResource(R.string.doc_more_print)) {
                        showMoreMenu = false
                        scope.launch {
                            val pdf = documentRepository.ensurePdfUpToDate(docId)
                            if (pdf != null && pdf.exists()) {
                                val pm = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                                val title = doc?.name.orEmpty().ifBlank { "SMscanner" }
                                pm?.print(title, DocumentPrintAdapter(pdf, title, localPages.size), null)
                            }
                        }
                    }
                    HoloPopupDivider()
                    HoloPopupRow(stringResource(R.string.doc_more_compress)) {
                        showMoreMenu = false
                        showCompressOverlay = true
                    }
                    HoloPopupDivider()
                    HoloPopupRow(stringResource(R.string.doc_more_page_size)) {
                        showMoreMenu = false
                        showPageSizeDialog = true
                    }
                    HoloPopupDivider()
                    HoloPopupRow(stringResource(R.string.doc_more_recycle_bin), color = Color(0xFFFF6B6B)) {
                        showMoreMenu = false
                        scope.launch {
                            documentRepository.moveToRecycleBin(docId)
                            onBack()
                        }
                    }
                }
            }
        }

        if (showCompressOverlay) {
            val appContainer = (context.applicationContext as? io.github.syedmsidsm.smscanner.SMscannerApp)?.container
            val currentDoc = doc
            if (appContainer != null && currentDoc != null) {
                io.github.syedmsidsm.smscanner.ui.screens.optimize.CompressToolScreen(
                    source = io.github.syedmsidsm.smscanner.domain.edittools.EditToolSource.SmscannerDoc(
                        docId = currentDoc.id,
                        displayName = currentDoc.name,
                        pageCount = localPages.size.coerceAtLeast(1),
                    ),
                    container = appContainer,
                    onChangeSource = { showCompressOverlay = false },
                    onBack = { showCompressOverlay = false },
                    onOpenDocument = { newId ->
                        showCompressOverlay = false
                        onOpenDocument(newId)
                    },
                )
            }
        }

        // Select-mode More popup (Copy)
        if (showSelectMoreMenu) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x66000000))
                    .clickable { showSelectMoreMenu = false },
            ) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 8.dp, bottom = 70.dp)
                        .width(230.dp)
                        .background(c.actionBar)
                        .border(1.dp, c.dialogBorder),
                ) {
                    HoloPopupRow(stringResource(R.string.doc_copy)) {
                        showSelectMoreMenu = false
                        scope.launch {
                            otherDocs = documentRepository.getLiveDocuments()
                            transferMode = TransferMode.COPY
                        }
                    }
                }
            }
        }

        // 5 s Undo bar after deleting pages
        val deleted = pendingDeletedPages
        if (deleted != null) {
            val msg = if (deleted.size == 1) {
                stringResource(R.string.doc_pages_deleted_one)
            } else {
                stringResource(R.string.doc_pages_deleted_many, deleted.size)
            }
            HoloUndoBar(
                message = msg,
                onUndo = {
                    val toRestore = deleted
                    pendingDeletedPages = null
                    scope.launch { documentRepository.restoreDeletedPages(docId, toRestore) }
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 76.dp),
            )
        }

        // Share Holo dialog (PDF, Pictures, Long image — Word & Text hidden until Blocks 22 & 8)
        if (showShareDialog) {
            val count = activePagesForShare.size
            val picSub = if (count == 1) {
                stringResource(R.string.doc_share_pictures_sub_one)
            } else {
                stringResource(R.string.doc_share_pictures_sub, count)
            }
            HoloDialog(
                title = stringResource(R.string.doc_share_title),
                onDismissRequest = { if (!isBuildingShare) showShareDialog = false },
                negativeText = stringResource(R.string.dialog_cancel),
                onNegative = { if (!isBuildingShare) showShareDialog = false },
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    ShareOptionRow(
                        title = stringResource(R.string.doc_share_pdf),
                        subtitle = if (isBuildingShare) {
                            stringResource(R.string.doc_share_pdf_updating)
                        } else {
                            pdfSizeLabel ?: stringResource(R.string.doc_share_pdf_updating)
                        },
                        enabled = !isBuildingShare,
                        onClick = {
                            isBuildingShare = true
                            scope.launch {
                                try {
                                    val subset = if (isSelectMode && selectedIds.isNotEmpty()) selectedIds else null
                                    val pdf = documentRepository.ensurePdfUpToDate(docId, subset)
                                    if (pdf != null && pdf.exists()) {
                                        val shareFile = withContext(Dispatchers.IO) {
                                            fileStore.copyToShareCache(pdf, "${doc?.name ?: "Document"}.pdf")
                                        }
                                        launchShareSingle(context, shareFile, "application/pdf")
                                    }
                                    showShareDialog = false
                                    isSelectMode = false
                                    selectedIds = emptySet()
                                } catch (e: Exception) {
                                    if (e is kotlinx.coroutines.CancellationException) throw e
                                    Toast.makeText(context, e.message ?: "Could not share PDF", Toast.LENGTH_SHORT).show()
                                } finally {
                                    isBuildingShare = false
                                }
                            }
                        },
                    )
                    HoloPopupDivider()
                    ShareOptionRow(
                        title = stringResource(R.string.doc_share_text),
                        subtitle = stringResource(R.string.doc_share_text_sub),
                        enabled = !isBuildingShare,
                        onClick = {
                            val combinedText = activePagesForShare
                                .mapNotNull { it.ocrText?.takeIf { t -> t.isNotBlank() } }
                                .joinToString("\n\n")
                            if (combinedText.isNotEmpty()) {
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, doc?.name.orEmpty())
                                    putExtra(Intent.EXTRA_TEXT, combinedText)
                                }
                                context.startActivity(Intent.createChooser(intent, shareTitleText))
                            }
                            showShareDialog = false
                            isSelectMode = false
                            selectedIds = emptySet()
                        },
                    )
                    HoloPopupDivider()
                    ShareOptionRow(
                        title = stringResource(R.string.doc_share_pictures),
                        subtitle = picSub,
                        enabled = !isBuildingShare,
                        onClick = {
                            isBuildingShare = true
                            scope.launch {
                                try {
                                    val base = SafePaths.sanitizeFileName(doc?.name ?: "Document")
                                    val files = withContext(Dispatchers.IO) {
                                        activePagesForShare.mapIndexedNotNull { idx, p ->
                                            val src = fileStore.resolve(p.renderedPath)
                                            if (src.exists()) {
                                                fileStore.copyToShareCache(src, "${base}_page_${idx + 1}.jpg")
                                            } else {
                                                null
                                            }
                                        }
                                    }
                                    if (files.size == 1) {
                                        launchShareSingle(context, files.first(), "image/jpeg")
                                    } else if (files.size > 1) {
                                        launchShareMultiple(context, files, "image/jpeg")
                                    }
                                    showShareDialog = false
                                    isSelectMode = false
                                    selectedIds = emptySet()
                                } finally {
                                    isBuildingShare = false
                                }
                            }
                        },
                    )
                    HoloPopupDivider()
                    ShareOptionRow(
                        title = stringResource(R.string.doc_share_long_image),
                        subtitle = stringResource(R.string.doc_share_long_image_sub),
                        enabled = !isBuildingShare,
                        onClick = {
                            isBuildingShare = true
                            scope.launch {
                                try {
                                    val base = SafePaths.sanitizeFileName(doc?.name ?: "Document")
                                    val out = SafePaths.child(fileStore.shareCacheDir, "${base}_long.jpg")
                                    val srcFiles = activePagesForShare.map { fileStore.resolve(it.renderedPath) }
                                    val ok = LongImageBuilder.buildLongImage(srcFiles, out)
                                    if (ok && out.exists()) {
                                        launchShareSingle(context, out, "image/jpeg")
                                    }
                                    showShareDialog = false
                                    isSelectMode = false
                                    selectedIds = emptySet()
                                } finally {
                                    isBuildingShare = false
                                }
                            }
                        },
                    )
                }
            }
        }

        // Rename Holo dialog
        if (showRenameDialog && doc != null) {
            var draft by remember(showRenameDialog) { mutableStateOf(doc!!.name) }
            HoloDialog(
                title = stringResource(R.string.review_rename_title),
                onDismissRequest = { showRenameDialog = false },
                negativeText = stringResource(R.string.dialog_cancel),
                onNegative = { showRenameDialog = false },
                positiveText = stringResource(R.string.review_save_btn),
                onPositive = {
                    val clean = draft.trim()
                    if (clean.isNotEmpty()) {
                        scope.launch { documentRepository.renameDocument(docId, clean) }
                    }
                    showRenameDialog = false
                },
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 18.dp)) {
                    BasicTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        singleLine = true,
                        cursorBrush = SolidColor(HoloTheme.colors.accent),
                        textStyle = TextStyle(
                            fontFamily = HoloFonts.Roboto,
                            fontSize = 16.sp,
                            color = HoloTheme.colors.textStrong,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(HoloTheme.colors.accent))
                }
            }
        }

        // Page size Holo radio dialog (A4 / Letter / Auto)
        if (showPageSizeDialog && doc != null) {
            val currentSize = runCatching { PageSize.valueOf(doc!!.pageSize) }.getOrDefault(PageSize.A4)
            HoloDialog(
                title = stringResource(R.string.doc_page_size_title),
                onDismissRequest = { showPageSizeDialog = false },
                negativeText = stringResource(R.string.dialog_cancel),
                onNegative = { showPageSizeDialog = false },
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    val options = listOf(
                        PageSize.AUTO to R.string.doc_page_size_auto,
                        PageSize.A4 to R.string.doc_page_size_a4,
                        PageSize.A3 to R.string.doc_page_size_a3,
                        PageSize.A5 to R.string.doc_page_size_a5,
                        PageSize.B5 to R.string.doc_page_size_b5,
                        PageSize.LETTER to R.string.doc_page_size_letter,
                        PageSize.LEGAL to R.string.doc_page_size_legal,
                        PageSize.BUSINESS_CARD to R.string.doc_page_size_business_card,
                    )
                    for ((idx, pair) in options.withIndex()) {
                        val (preset, labelRes) = pair
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(role = Role.RadioButton) {
                                    showPageSizeDialog = false
                                    scope.launch { documentRepository.updatePageSize(docId, preset) }
                                }
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            BasicText(
                                text = stringResource(labelRes),
                                modifier = Modifier.weight(1f),
                                style = TextStyle(
                                    fontFamily = HoloFonts.Roboto,
                                    fontSize = 15.sp,
                                    color = if (preset == currentSize) DocGreen else Color.White,
                                ),
                            )
                            if (preset == currentSize) {
                                BasicText(
                                    text = "✓",
                                    style = TextStyle(
                                        fontFamily = HoloFonts.Roboto,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp,
                                        color = DocGreen,
                                    ),
                                )
                            }
                        }
                        if (idx < options.lastIndex) HoloPopupDivider()
                    }
                }
            }
        }

        // Move / Copy target document dialog (07 Everyday board 10)
        val mode = transferMode
        if (mode != null) {
            HoloDialog(
                title = stringResource(if (mode == TransferMode.MOVE) R.string.doc_move_title else R.string.doc_copy_title),
                onDismissRequest = { transferMode = null },
                negativeText = stringResource(R.string.dialog_cancel),
                onNegative = { transferMode = null },
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HoloPopupRow(stringResource(R.string.doc_new_document), color = DocGreen) {
                        val ids = selectedIds
                        transferMode = null
                        isSelectMode = false
                        selectedIds = emptySet()
                        scope.launch {
                            if (mode == TransferMode.MOVE) {
                                val empty = documentRepository.movePagesToDocument(docId, ids, null)
                                if (empty) onBack()
                            } else {
                                documentRepository.copyPagesToDocument(docId, ids, null)
                            }
                        }
                    }
                    for (target in otherDocs) {
                        HoloPopupDivider()
                        HoloPopupRow(target.name) {
                            val ids = selectedIds
                            transferMode = null
                            isSelectMode = false
                            selectedIds = emptySet()
                            scope.launch {
                                if (mode == TransferMode.MOVE) {
                                    val empty = documentRepository.movePagesToDocument(docId, ids, target.id)
                                    if (empty) onBack()
                                } else {
                                    documentRepository.copyPagesToDocument(docId, ids, target.id)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DocBottomAction(
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
) {
    val c = HoloTheme.colors
    Column(
        modifier = modifier
            .fillMaxHeight()
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        icon()
        Spacer(modifier = Modifier.height(4.dp))
        BasicText(
            text = label,
            maxLines = 1,
            style = TextStyle(
                fontFamily = HoloFonts.Roboto,
                fontWeight = FontWeight.Medium,
                fontSize = 10.5.sp,
                letterSpacing = 0.6.sp,
                color = if (enabled) c.textStrong else c.secondaryText.copy(alpha = 0.45f),
            ),
        )
    }
}

@Composable
private fun ShareOptionRow(
    title: String,
    subtitle: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val c = HoloTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp),
    ) {
        BasicText(
            text = title,
            style = TextStyle(
                fontFamily = HoloFonts.Roboto,
                fontSize = 16.sp,
                color = if (enabled) c.textStrong else c.secondaryText.copy(alpha = 0.5f),
            ),
        )
        Spacer(modifier = Modifier.height(2.dp))
        BasicText(
            text = subtitle,
            style = TextStyle(
                fontFamily = HoloFonts.Roboto,
                fontSize = 12.5.sp,
                color = c.secondaryText,
            ),
        )
    }
}

@Composable
private fun HoloPopupRow(
    text: String,
    color: Color = HoloTheme.colors.textStrong,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        BasicText(
            text = text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.sp, color = color),
        )
    }
}

@Composable
private fun HoloPopupDivider() {
    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(HoloTheme.colors.divider))
}

private fun launchShareSingle(context: Context, file: File, mimeType: String) {
    val uri = FileProvider.getUriForFile(context, "${BuildConfig.APPLICATION_ID}.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = mimeType
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, context.getString(R.string.doc_share_title)))
}

private fun launchShareMultiple(context: Context, files: List<File>, mimeType: String) {
    val uris = ArrayList<Uri>(files.size)
    for (f in files) {
        uris.add(FileProvider.getUriForFile(context, "${BuildConfig.APPLICATION_ID}.fileprovider", f))
    }
    val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
        type = mimeType
        putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, context.getString(R.string.doc_share_title)))
}

private suspend fun savePagesToGallery(
    context: Context,
    fileStore: FileStore,
    docName: String,
    pages: List<PageEntity>,
): Int = withContext(Dispatchers.IO) {
    var count = 0
    val base = SafePaths.sanitizeFileName(docName.ifBlank { "SMscanner" })
    val resolver = context.contentResolver
    for ((idx, p) in pages.withIndex()) {
        val src = fileStore.resolve(p.renderedPath)
        if (!src.exists()) continue
        val fileName = "${base}_${idx + 1}.jpg"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
                put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/SMscanner")
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: continue
            val ok = runCatching {
                resolver.openOutputStream(uri)?.use { out -> src.inputStream().use { it.copyTo(out) } }
                true
            }.getOrDefault(false)
            if (ok) count++ else resolver.delete(uri, null, null)
        } else {
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "SMscanner")
            dir.mkdirs()
            runCatching { src.copyTo(File(dir, fileName), overwrite = true); count++ }
        }
    }
    count
}

private fun formatBytes(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.0f KB", kb)
    return String.format(Locale.US, "%.1f MB", kb / 1024.0)
}

@Composable
private fun BackArrowIcon(tint: Color = HoloTheme.colors.textStrong) {
    Canvas(modifier = Modifier.size(22.dp)) {
        val w = size.width; val h = size.height; val sw = 2.dp.toPx()
        drawLine(tint, Offset(w * 0.85f, h * 0.50f), Offset(w * 0.18f, h * 0.50f), sw, StrokeCap.Round)
        val p = Path().apply {
            moveTo(w * 0.45f, h * 0.22f)
            lineTo(w * 0.18f, h * 0.50f)
            lineTo(w * 0.45f, h * 0.78f)
        }
        drawPath(p, tint, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun PencilIcon(tint: Color = HoloTheme.colors.textStrong) {
    Canvas(modifier = Modifier.size(21.dp)) {
        val w = size.width; val h = size.height; val sw = 1.7.dp.toPx()
        val p = Path().apply {
            moveTo(w * 0.16f, h * 0.84f)
            lineTo(w * 0.20f, h * 0.64f)
            lineTo(w * 0.70f, h * 0.14f)
            lineTo(w * 0.86f, h * 0.30f)
            lineTo(w * 0.36f, h * 0.80f)
            close()
        }
        drawPath(p, tint, style = Stroke(sw, join = StrokeJoin.Round))
        drawLine(tint, Offset(w * 0.16f, h * 0.94f), Offset(w * 0.84f, h * 0.94f), sw, StrokeCap.Round)
    }
}

@Composable
private fun SelectPagesIcon(tint: Color = HoloTheme.colors.textStrong) {
    Canvas(modifier = Modifier.size(22.dp)) {
        val w = size.width; val h = size.height; val sw = 1.8.dp.toPx()
        val box = Path().apply {
            moveTo(w * 0.68f, h * 0.46f)
            lineTo(w * 0.68f, h * 0.16f)
            lineTo(w * 0.16f, h * 0.16f)
            lineTo(w * 0.16f, h * 0.84f)
            lineTo(w * 0.46f, h * 0.84f)
        }
        drawPath(box, tint, style = Stroke(sw, join = StrokeJoin.Round, cap = StrokeCap.Round))
        val tick = Path().apply {
            moveTo(w * 0.54f, h * 0.70f)
            lineTo(w * 0.66f, h * 0.82f)
            lineTo(w * 0.88f, h * 0.58f)
        }
        drawPath(tick, tint, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun AddPlusIcon(tint: Color) {
    Canvas(modifier = Modifier.size(22.dp)) {
        val w = size.width; val h = size.height; val sw = 2.dp.toPx()
        drawLine(tint, Offset(w * 0.50f, h * 0.18f), Offset(w * 0.50f, h * 0.82f), sw, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.18f, h * 0.50f), Offset(w * 0.82f, h * 0.50f), sw, StrokeCap.Round)
    }
}

@Composable
private fun ShareIcon(tint: Color = Color.White) {
    Canvas(modifier = Modifier.size(22.dp)) {
        val w = size.width; val h = size.height; val sw = 1.8.dp.toPx(); val r = 2.6.dp.toPx()
        val p1 = Offset(w * 0.74f, h * 0.24f)
        val p2 = Offset(w * 0.26f, h * 0.50f)
        val p3 = Offset(w * 0.74f, h * 0.76f)
        drawLine(tint, p2, p1, sw)
        drawLine(tint, p2, p3, sw)
        drawCircle(tint, r, p1)
        drawCircle(tint, r, p2)
        drawCircle(tint, r, p3)
    }
}

@Composable
private fun MoreDotsIcon(tint: Color = Color.White) {
    Canvas(modifier = Modifier.size(22.dp)) {
        val w = size.width; val h = size.height; val r = 2.dp.toPx()
        drawCircle(tint, r, Offset(w * 0.50f, h * 0.22f))
        drawCircle(tint, r, Offset(w * 0.50f, h * 0.50f))
        drawCircle(tint, r, Offset(w * 0.50f, h * 0.78f))
    }
}

@Composable
private fun SaveGalleryIcon(tint: Color) {
    Canvas(modifier = Modifier.size(22.dp)) {
        val w = size.width; val h = size.height; val sw = 1.8.dp.toPx()
        drawLine(tint, Offset(w * 0.50f, h * 0.16f), Offset(w * 0.50f, h * 0.68f), sw, StrokeCap.Round)
        val arrow = Path().apply {
            moveTo(w * 0.28f, h * 0.48f)
            lineTo(w * 0.50f, h * 0.70f)
            lineTo(w * 0.72f, h * 0.48f)
        }
        drawPath(arrow, tint, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(tint, Offset(w * 0.20f, h * 0.84f), Offset(w * 0.80f, h * 0.84f), sw, StrokeCap.Round)
    }
}

@Composable
private fun MoveIcon(tint: Color) {
    Canvas(modifier = Modifier.size(22.dp)) {
        val w = size.width; val h = size.height; val sw = 1.8.dp.toPx()
        drawRoundRect(tint, Offset(w * 0.14f, h * 0.24f), Size(w * 0.72f, h * 0.56f), CornerRadius(2.dp.toPx()), style = Stroke(sw))
        drawLine(tint, Offset(w * 0.34f, h * 0.52f), Offset(w * 0.66f, h * 0.52f), sw, StrokeCap.Round)
        val arr = Path().apply {
            moveTo(w * 0.54f, h * 0.40f)
            lineTo(w * 0.66f, h * 0.52f)
            lineTo(w * 0.54f, h * 0.64f)
        }
        drawPath(arr, tint, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun DeleteBinIcon(tint: Color) {
    Canvas(modifier = Modifier.size(22.dp)) {
        val w = size.width; val h = size.height; val sw = 1.8.dp.toPx()
        drawLine(tint, Offset(w * 0.20f, h * 0.28f), Offset(w * 0.80f, h * 0.28f), sw, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.38f, h * 0.16f), Offset(w * 0.62f, h * 0.16f), sw, StrokeCap.Round)
        val body = Path().apply {
            moveTo(w * 0.26f, h * 0.28f)
            lineTo(w * 0.32f, h * 0.84f)
            lineTo(w * 0.68f, h * 0.84f)
            lineTo(w * 0.74f, h * 0.28f)
        }
        drawPath(body, tint, style = Stroke(sw, join = StrokeJoin.Round))
    }
}
