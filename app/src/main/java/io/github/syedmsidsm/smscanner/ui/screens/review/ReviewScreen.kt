package io.github.syedmsidsm.smscanner.ui.screens.review

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.geometry.Size as ComposeSize
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.github.syedmsidsm.smscanner.R
import io.github.syedmsidsm.smscanner.data.files.ScanSession
import io.github.syedmsidsm.smscanner.data.files.ScanSessionPage
import io.github.syedmsidsm.smscanner.data.files.ScanSessionStore
import io.github.syedmsidsm.smscanner.data.repo.AddPagesUseCase
import io.github.syedmsidsm.smscanner.data.settings.AppSettings
import io.github.syedmsidsm.smscanner.data.settings.PageFilter
import io.github.syedmsidsm.smscanner.domain.imaging.RenderPipeline
import io.github.syedmsidsm.smscanner.domain.ocr.OcrCoordinator
import io.github.syedmsidsm.smscanner.domain.ocr.ReadingOrderFormatter
import io.github.syedmsidsm.smscanner.domain.ocr.StoredOcrWord
import io.github.syedmsidsm.smscanner.domain.scan.CropGeometry
import io.github.syedmsidsm.smscanner.domain.scan.ImageOrientation
import io.github.syedmsidsm.smscanner.work.PdfRebuildWorker
import io.github.syedmsidsm.smscanner.work.ReadTextWorker
import androidx.compose.ui.platform.LocalContext
import io.github.syedmsidsm.smscanner.ui.holo.HoloCheckbox
import io.github.syedmsidsm.smscanner.ui.holo.HoloDialog
import io.github.syedmsidsm.smscanner.ui.holo.HoloFonts
import io.github.syedmsidsm.smscanner.ui.holo.HoloTheme
import io.github.syedmsidsm.smscanner.ui.holo.HoloUndoBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val ReviewGreen = Color(0xFF33D69B)
private val ReviewDeepGreen = Color(0xFF0F7A55)
private val ReviewActionBarBg = Color(0xFF1C1C1C)
private val ReviewStageBg = Color(0xFF111111)
private val ReviewAmber = Color(0xFFF0A020)

private data class DeletedPageUndo(
    val page: ScanSessionPage,
    val index: Int,
    val displayNumber: Int,
)

/**
 * OKEN-matched Holo Review & Filters screen (docs/design/04-review boards 1 & 3–6, SPEC Block 5).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ReviewScreen(
    sessionId: String,
    settings: AppSettings,
    scanSessionStore: ScanSessionStore,
    addPagesUseCase: AddPagesUseCase,
    targetDocumentId: String? = null,
    replaceExistingPages: Boolean = false,
    onBackToCamera: () -> Unit,
    onAddPages: () -> Unit = onBackToCamera,
    onRetakePage: (pageId: String) -> Unit,
    onOpenCrop: (sessionId: String, pageId: String) -> Unit,
    onDoneSaved: (docId: String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var session by remember { mutableStateOf<ScanSession?>(null) }
    var applyToAll by remember { mutableStateOf(false) }
    var isSavingDone by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showArrangeMode by remember { mutableStateOf(false) }
    var pendingUndo by remember { mutableStateOf<DeletedPageUndo?>(null) }
    var reviewNameOffer by remember(sessionId) { mutableStateOf<String?>(null) }
    var reviewNameDismissed by remember(sessionId) { mutableStateOf(false) }
    var isReadingPage1 by remember(sessionId) { mutableStateOf(false) }

    val pages = session?.pages.orEmpty()
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { pages.size.coerceAtLeast(1) })
    val currentIndex = pagerState.currentPage.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
    val currentPage = pages.getOrNull(currentIndex)

    val previewCache = remember { mutableStateMapOf<String, Bitmap>() }
    var filterThumbs by remember { mutableStateOf<Map<PageFilter, Bitmap>>(emptyMap()) }

    fun pageRenderKey(p: ScanSessionPage): String =
        "${p.id}_${p.filter}_${p.rotationDeg}_${p.croppedFileName ?: p.fileName}"

    fun reloadSession() {
        scope.launch {
            val loaded = withContext(Dispatchers.IO) {
                val s = scanSessionStore.loadSession(sessionId) ?: scanSessionStore.findUnfinishedSession()
                if (s != null && s.docName.isBlank()) {
                    val named = s.copy(docName = RenderPipeline.formatDefaultDocName(settings.namePattern, s.createdAt))
                    scanSessionStore.saveSession(named)
                    named
                } else {
                    s
                }
            }
            session = loaded
            val count = loaded?.pages?.size ?: 0
            if (count == 0) {
                onBackToCamera()
            } else if (pagerState.currentPage >= count) {
                pagerState.scrollToPage(count - 1)
            }
        }
    }

    LaunchedEffect(sessionId) { reloadSession() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { reloadSession() }

    // Background page-1 OCR on Review so "Reading page 1…" and "Name from this page" appear right on Review (04 Review board 2, SPEC Block 8 step 10)
    val firstReviewPage = pages.firstOrNull()
    LaunchedEffect(firstReviewPage?.id, settings.readText) {
        val s = session ?: return@LaunchedEffect
        val p = firstReviewPage ?: return@LaunchedEffect
        if (!settings.readText || reviewNameDismissed || !s.docName.startsWith("New Doc", ignoreCase = true)) return@LaunchedEffect
        isReadingPage1 = true
        val startMs = System.currentTimeMillis()
        try {
            val srcName = p.croppedFileName ?: p.fileName
            val srcFile = scanSessionStore.pageFile(s.sessionId, srcName)
            val suggestion = withContext(Dispatchers.IO) {
                val base = ImageOrientation.decodeThumbnail(srcFile, maxSidePx = 1800) ?: return@withContext null
                val rotated = RenderPipeline.rotateBitmap(base, p.rotationDeg)
                if (rotated !== base) base.recycle()
                try {
                    val res = OcrCoordinator(context).recognize(rotated, settings.ocrLanguages)
                    val stored = res.words.map { StoredOcrWord(it.text, it.left, it.top, it.right, it.bottom, it.confidence) }
                    ReadingOrderFormatter.suggestNameFromPage(stored, rotated.height)
                        ?.takeIf { it.any { ch -> ch.isLetter() } }
                        ?: res.text.lineSequence()
                            .map { it.trim() }
                            .firstOrNull { it.length >= 3 && it.any { ch -> ch.isLetter() } }
                            ?.take(60)
                            ?.trim()
                } finally {
                    rotated.recycle()
                }
            }
            // Keep "Reading page 1 of N…" visible briefly (~650ms) so fast phones don't flash past it unseen
            val elapsed = System.currentTimeMillis() - startMs
            if (elapsed < 650L) delay(650L - elapsed)
            if (!reviewNameDismissed && suggestion != null) {
                reviewNameOffer = suggestion
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
        } finally {
            isReadingPage1 = false
        }
    }

    // Auto-expire 5s Undo bar and clean up deleted page files
    LaunchedEffect(pendingUndo) {
        val u = pendingUndo ?: return@LaunchedEffect
        delay(5000)
        if (pendingUndo == u) {
            val s = session
            if (s != null) {
                withContext(Dispatchers.IO) {
                    scanSessionStore.pageFile(s.sessionId, u.page.fileName).delete()
                    u.page.croppedFileName?.let { scanSessionStore.pageFile(s.sessionId, it).delete() }
                    u.page.renderedFileName?.let { scanSessionStore.pageFile(s.sessionId, it).delete() }
                }
            }
            pendingUndo = null
        }
    }

    // Pre-render current page and its immediate neighbors so HorizontalPager slides with zero blank frames
    LaunchedEffect(
        pages.map { pageRenderKey(it) },
        currentIndex,
    ) {
        val s = session ?: return@LaunchedEffect
        val indicesToKeep = listOf(currentIndex, currentIndex - 1, currentIndex + 1)
            .filter { it in pages.indices }
        val keepKeys = indicesToKeep.map { pageRenderKey(pages[it]) }.toSet()
        // Drop stale entries outside +/- 1 window
        previewCache.keys.filterNot { it in keepKeys }.forEach { previewCache.remove(it) }
        for (idx in indicesToKeep) {
            val p = pages[idx]
            val key = pageRenderKey(p)
            if (previewCache.containsKey(key)) continue
            val srcName = p.croppedFileName ?: p.fileName
            val srcFile = scanSessionStore.pageFile(s.sessionId, srcName)
            val bmp = withContext(Dispatchers.Default) {
                val base = ImageOrientation.decodeThumbnail(srcFile, maxSidePx = 1100) ?: return@withContext null
                try {
                    RenderPipeline.applyFilterToBitmap(base, p.filter, p.rotationDeg)
                } finally {
                    base.recycle()
                }
            }
            if (bmp != null) {
                previewCache[key] = bmp
            }
        }
    }

    // Generate all 7 live filter strip thumbnails whenever the page or rotation/crop changes (< 250 ms)
    LaunchedEffect(
        currentPage?.id,
        currentPage?.rotationDeg,
        currentPage?.croppedFileName,
        currentPage?.fileName,
    ) {
        val s = session ?: return@LaunchedEffect
        val p = currentPage ?: return@LaunchedEffect
        val srcName = p.croppedFileName ?: p.fileName
        val srcFile = scanSessionStore.pageFile(s.sessionId, srcName)
        filterThumbs = withContext(Dispatchers.Default) {
            val small = ImageOrientation.decodeThumbnail(srcFile, maxSidePx = 140) ?: return@withContext emptyMap()
            try {
                RenderPipeline.generateFilterThumbnails(small, p.rotationDeg)
            } finally {
                small.recycle()
            }
        }
    }

    fun applyFilter(filter: PageFilter) {
        val s = session ?: return
        val p = currentPage ?: return
        val updatedSession = if (applyToAll) {
            s.copy(pages = s.pages.map { it.copy(filter = filter) })
        } else {
            s.copy(pages = s.pages.map { if (it.id == p.id) it.copy(filter = filter) else it })
        }
        session = updatedSession
        scope.launch(Dispatchers.IO) { scanSessionStore.saveSession(updatedSession) }
    }

    fun rotateLeft() {
        val s = session ?: return
        val p = currentPage ?: return
        val nextRot = (p.rotationDeg + 270) % 360
        val updated = p.copy(rotationDeg = nextRot)
        val updatedSession = s.copy(pages = s.pages.map { if (it.id == p.id) updated else it })
        session = updatedSession
        scope.launch(Dispatchers.IO) { scanSessionStore.saveSession(updatedSession) }
    }

    fun deleteCurrentPage(withUndo: Boolean, exitIfEmpty: Boolean = false) {
        val s = session ?: return
        val p = currentPage ?: return
        val idx = currentIndex
        val updatedSession = s.copy(pages = s.pages.filterNot { it.id == p.id })
        session = updatedSession
        if (withUndo) {
            pendingUndo = DeletedPageUndo(page = p, index = idx, displayNumber = idx + 1)
        }
        scope.launch(Dispatchers.IO) {
            scanSessionStore.removePage(s, p.id, deleteFiles = !withUndo)
        }
        if (updatedSession.pages.isEmpty()) {
            previewCache.clear()
            filterThumbs = emptyMap()
            if (exitIfEmpty) onBackToCamera()
        } else if (pagerState.currentPage >= updatedSession.pages.size) {
            scope.launch { pagerState.scrollToPage(updatedSession.pages.size - 1) }
        }
    }

    BackHandler {
        if (showArrangeMode) {
            showArrangeMode = false
        } else {
            onBackToCamera()
        }
    }

    if (showArrangeMode && session != null) {
        ArrangePagesOverlay(
            session = session!!,
            scanSessionStore = scanSessionStore,
            onMove = { from, to ->
                val s = session ?: return@ArrangePagesOverlay
                val reordered = scanSessionStore.reorderPages(s, from, to)
                session = reordered
                val target = to.coerceIn(0, (reordered.pages.size - 1).coerceAtLeast(0))
                scope.launch { pagerState.scrollToPage(target) }
            },
            onDone = { showArrangeMode = false },
        )
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 56 dp Holo Action Bar: Back · Editable Name · Divider · ✓ DONE (04 Review board 1)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .background(ReviewActionBarBg),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clickable(role = Role.Button, onClick = onBackToCamera),
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText(
                        text = "←",
                        style = TextStyle(
                            fontFamily = HoloFonts.Roboto,
                            fontSize = 22.sp,
                            color = Color.White,
                        ),
                    )
                }

                // Editable document name with Holo underline
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(role = Role.Button) { showRenameDialog = true }
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                ) {
                    BasicText(
                        text = session?.docName.orEmpty().ifBlank {
                            RenderPipeline.formatDefaultDocName(settings.namePattern)
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(
                            fontFamily = HoloFonts.Roboto,
                            fontWeight = FontWeight.Light,
                            fontSize = 18.sp,
                            color = Color.White,
                        ),
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(Color(0xFF8A8A8A)),
                    )
                }

                // Vertical divider + ✓ DONE
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(Color(0xFF3A3A3A)),
                )
                Row(
                    modifier = Modifier
                        .width(104.dp)
                        .fillMaxHeight()
                        .clickable(enabled = !isSavingDone && pages.isNotEmpty(), role = Role.Button) {
                            val s = session ?: return@clickable
                            isSavingDone = true
                            scope.launch {
                                try {
                                    var updated = s
                                    for (p in s.pages) {
                                        val origFile = scanSessionStore.pageFile(s.sessionId, p.fileName)
                                        val croppedFile = p.croppedFileName?.let { scanSessionStore.pageFile(s.sessionId, it) }
                                        val renderFile = scanSessionStore.renderedPageFile(s.sessionId, p.id)
                                        val quad = CropGeometry.fromNormalizedList(p.corners)
                                        val ok = RenderPipeline.renderToFile(
                                            origFile = origFile,
                                            cropQuad = quad,
                                            rotationDeg = p.rotationDeg,
                                            filter = p.filter,
                                            destFile = renderFile,
                                            croppedFile = croppedFile,
                                        )
                                        if (ok) {
                                            updated = withContext(Dispatchers.IO) {
                                                scanSessionStore.updatePage(
                                                    updated,
                                                    p.copy(renderedFileName = renderFile.name),
                                                )
                                            }
                                        }
                                    }
                                    session = updated
                                    val savedDocId = addPagesUseCase.saveSession(
                                        session = updated,
                                        settings = settings,
                                        targetDocumentId = targetDocumentId,
                                        replaceExistingPages = replaceExistingPages,
                                    )
                                    PdfRebuildWorker.enqueue(context, savedDocId)
                                    if (settings.readText) {
                                        ReadTextWorker.enqueue(context, savedDocId)
                                    }
                                    onDoneSaved(savedDocId)
                                } finally {
                                    isSavingDone = false
                                }
                            }
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    if (!isSavingDone) {
                        BasicText(
                            text = "✓",
                            style = TextStyle(
                                fontFamily = HoloFonts.Roboto,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = ReviewGreen,
                            ),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    BasicText(
                        text = stringResource(if (isSavingDone) R.string.review_saving else R.string.review_done),
                        style = TextStyle(
                            fontFamily = HoloFonts.Roboto,
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp,
                            letterSpacing = 0.84.sp,
                            color = if (isSavingDone) ReviewGreen else Color.White,
                        ),
                    )
                }
            }

            // Main dark review stage (#111111)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(ReviewStageBg),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // "Name from this page" offer bar on Review (04 Review board 2, SPEC Block 8 step 10)
                val offer = reviewNameOffer
                if (!reviewNameDismissed && offer != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF182520))
                            .border(1.dp, ReviewGreen.copy(alpha = 0.4f))
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            BasicText(
                                text = stringResource(R.string.doc_name_from_page),
                                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 11.sp, color = ReviewGreen),
                            )
                            BasicText(
                                text = offer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.sp, color = Color.White),
                            )
                        }
                        BasicText(
                            text = stringResource(R.string.doc_name_use),
                            modifier = Modifier
                                .clickable(role = Role.Button) {
                                    reviewNameDismissed = true
                                    reviewNameOffer = null
                                    val s = session ?: return@clickable
                                    val updated = s.copy(docName = offer)
                                    session = updated
                                    scope.launch(Dispatchers.IO) { scanSessionStore.saveSession(updated) }
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ReviewGreen),
                        )
                        BasicText(
                            text = "✕",
                            modifier = Modifier
                                .clickable(role = Role.Button) {
                                    reviewNameDismissed = true
                                    reviewNameOffer = null
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.sp, color = Color(0xFFAAAAAA)),
                        )
                    }
                } else if (isReadingPage1 && !reviewNameDismissed) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF15241E))
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                    ) {
                        BasicText(
                            text = stringResource(R.string.text_reading_status, 1, pages.size.coerceAtLeast(1)),
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.sp, color = Color(0xFFD5F5E8)),
                        )
                    }
                }
                // Blurry page amber warning bar (04 Review board 4)
                if (currentPage != null && currentPage.blurry && !currentPage.blurryDismissed) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF2C210B))
                            .border(1.dp, ReviewAmber.copy(alpha = 0.5f))
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        BasicText(
                            text = stringResource(R.string.review_blurry_warning),
                            style = TextStyle(
                                fontFamily = HoloFonts.Roboto,
                                fontSize = 13.5.sp,
                                color = ReviewAmber,
                            ),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            BasicText(
                                text = stringResource(R.string.review_retake),
                                modifier = Modifier.clickable(role = Role.Button) {
                                    onRetakePage(currentPage.id)
                                },
                                style = TextStyle(
                                    fontFamily = HoloFonts.Roboto,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.5.sp,
                                    color = ReviewAmber,
                                ),
                            )
                            BasicText(
                                text = stringResource(R.string.review_blurry_keep),
                                modifier = Modifier.clickable(role = Role.Button) {
                                    val s = session ?: return@clickable
                                    val updated = currentPage.copy(blurryDismissed = true)
                                    session = s.copy(pages = s.pages.map { if (it.id == updated.id) updated else it })
                                    scope.launch(Dispatchers.IO) { scanSessionStore.updatePage(s, updated) }
                                },
                                style = TextStyle(
                                    fontFamily = HoloFonts.Roboto,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.5.sp,
                                    color = Color.White,
                                ),
                            )
                        }
                    }
                }

                // Smooth sliding HorizontalPager with corner Bin button outside pager gestures
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (pages.isNotEmpty()) {
                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier.fillMaxSize(),
                            pageSpacing = 16.dp,
                            beyondViewportPageCount = 1,
                        ) { pageIdx ->
                            val page = pages.getOrNull(pageIdx)
                            val bmp = page?.let { previewCache[pageRenderKey(it)] }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .combinedClickable(
                                        onClick = {},
                                        onLongClick = { if (pages.size > 1) showArrangeMode = true },
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = null,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                        }
                    }

                    // Corner Bin button (top-left of page area, 40 dp hit target outside pager)
                    if (currentPage != null) {
                        val delCd = stringResource(R.string.review_cd_delete_page)
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color(0xE6787878))
                                .semantics { contentDescription = delCd }
                                .clickable(role = Role.Button) { deleteCurrentPage(withUndo = true, exitIfEmpty = false) },
                            contentAlignment = Alignment.Center,
                        ) {
                            TrashIcon()
                        }
                    }
                }

                // Page switcher ‹  1/3  ›
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(36.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    val prevCd = stringResource(R.string.review_cd_prev_page)
                    val nextCd = stringResource(R.string.review_cd_next_page)
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .semantics { contentDescription = prevCd }
                            .clickable(enabled = currentIndex > 0, role = Role.Button) {
                                scope.launch { pagerState.animateScrollToPage((currentIndex - 1).coerceAtLeast(0)) }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        BasicText(
                            text = "‹",
                            style = TextStyle(
                                fontFamily = HoloFonts.Roboto,
                                fontSize = 24.sp,
                                color = if (currentIndex > 0) Color.White else Color(0xFF555555),
                            ),
                        )
                    }
                    Spacer(modifier = Modifier.width(18.dp))
                    BasicText(
                        text = "${(currentIndex + 1).coerceAtMost(pages.size.coerceAtLeast(1))}/${pages.size.coerceAtLeast(1)}",
                        style = TextStyle(
                            fontFamily = HoloFonts.Roboto,
                            fontWeight = FontWeight.Light,
                            fontSize = 18.sp,
                            color = Color.White,
                        ),
                    )
                    Spacer(modifier = Modifier.width(18.dp))
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .semantics { contentDescription = nextCd }
                            .clickable(enabled = currentIndex < pages.lastIndex, role = Role.Button) {
                                scope.launch { pagerState.animateScrollToPage((currentIndex + 1).coerceAtMost(pages.lastIndex)) }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        BasicText(
                            text = "›",
                            style = TextStyle(
                                fontFamily = HoloFonts.Roboto,
                                fontSize = 24.sp,
                                color = if (currentIndex < pages.lastIndex) Color.White else Color(0xFF555555),
                            ),
                        )
                    }
                }

                // Right-aligned "Apply to all pages" checkbox row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.clickable(role = Role.Checkbox) {
                            val next = !applyToAll
                            applyToAll = next
                            if (next && currentPage != null) {
                                applyFilter(currentPage.filter)
                            }
                        },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        HoloCheckbox(
                            checked = applyToAll,
                            onCheckedChange = { next ->
                                applyToAll = next
                                if (next && currentPage != null) {
                                    applyFilter(currentPage.filter)
                                }
                            },
                        )
                        BasicText(
                            text = stringResource(R.string.review_apply_all),
                            style = TextStyle(
                                fontFamily = HoloFonts.Roboto,
                                fontSize = 14.sp,
                                color = Color.White,
                            ),
                        )
                    }
                }
            }

            // 70 dp live 7-filter strip in OKEN order (04 Review board 1)
            val filtersInOrder = listOf(
                PageFilter.NO_SHADOW to R.string.camera_filter_no_shadow,
                PageFilter.ORIGINAL to R.string.camera_filter_original,
                PageFilter.LIGHTEN to R.string.camera_filter_lighten,
                PageFilter.MAGIC_COLOR to R.string.camera_filter_magic_color,
                PageFilter.GRAYSCALE to R.string.camera_filter_grayscale,
                PageFilter.BW to R.string.camera_filter_bw,
                PageFilter.ECO to R.string.camera_filter_eco,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(70.dp)
                    .background(Color.Black)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                for ((filter, labelRes) in filtersInOrder) {
                    val isSelected = currentPage?.filter == filter
                    Box(
                        modifier = Modifier
                            .size(width = 68.dp, height = 60.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .border(
                                width = 2.dp,
                                color = if (isSelected) ReviewGreen else Color.Transparent,
                                shape = RoundedCornerShape(3.dp),
                            )
                            .background(Color(0xFF202020))
                            .clickable(role = Role.Button) { applyFilter(filter) },
                    ) {
                        val thumb = filterThumbs[filter]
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
                                    .background(Color(0xFFC62828), RoundedCornerShape(bottomStart = 3.dp))
                                    .padding(horizontal = 4.dp, vertical = 1.dp),
                            ) {
                                BasicText(
                                    text = stringResource(R.string.camera_filter_beta),
                                    style = TextStyle(
                                        fontFamily = HoloFonts.Roboto,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 9.sp,
                                        color = Color.White,
                                    ),
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .height(17.dp)
                                .background(if (isSelected) ReviewDeepGreen else Color(0x9E000000)),
                            contentAlignment = Alignment.Center,
                        ) {
                            BasicText(
                                text = stringResource(labelRes),
                                maxLines = 1,
                                style = TextStyle(
                                    fontFamily = HoloFonts.Roboto,
                                    fontSize = 10.sp,
                                    color = Color.White,
                                ),
                            )
                        }
                    }
                }
            }

            // 68 dp bottom action bar: RETAKE · ADD · LEFT · CROP (04 Review board 1)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color(0xFF2A2A2A)),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp)
                    .background(ReviewActionBarBg),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ReviewBottomAction(
                    label = stringResource(R.string.review_retake),
                    modifier = Modifier.weight(1f),
                    onClick = {
                        val p = currentPage ?: return@ReviewBottomAction
                        onRetakePage(p.id)
                    },
                    icon = { RetakeIcon() },
                )
                ReviewBottomAction(
                    label = stringResource(R.string.review_add),
                    modifier = Modifier.weight(1f),
                    onClick = onAddPages,
                    icon = { AddPageIcon() },
                )
                ReviewBottomAction(
                    label = stringResource(R.string.review_left),
                    modifier = Modifier.weight(1f),
                    onClick = { rotateLeft() },
                    icon = { RotateLeftIcon() },
                )
                ReviewBottomAction(
                    label = stringResource(R.string.review_crop),
                    modifier = Modifier.weight(1f),
                    onClick = {
                        val s = session ?: return@ReviewBottomAction
                        val p = currentPage ?: return@ReviewBottomAction
                        onOpenCrop(s.sessionId, p.id)
                    },
                    icon = { CropIcon() },
                )
            }
        }

        // Gmail-style Undo bar after deleting a page (04 Review board 5)
        val undo = pendingUndo
        if (undo != null) {
            HoloUndoBar(
                message = stringResource(R.string.review_page_deleted, undo.displayNumber),
                onUndo = {
                    val s = session
                    if (s != null) {
                        scope.launch {
                            val restored = withContext(Dispatchers.IO) {
                                scanSessionStore.insertPageAt(s, undo.page, undo.index)
                            }
                            session = restored
                            val target = undo.index.coerceIn(0, (restored.pages.size - 1).coerceAtLeast(0))
                            pagerState.scrollToPage(target)
                        }
                    }
                    pendingUndo = null
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 148.dp),
            )
        }

        // Rename document Holo dialog
        if (showRenameDialog && session != null) {
            var draft by remember(showRenameDialog) { mutableStateOf(session!!.docName) }
            HoloDialog(
                title = stringResource(R.string.review_rename_title),
                onDismissRequest = { showRenameDialog = false },
                negativeText = stringResource(R.string.dialog_cancel),
                onNegative = { showRenameDialog = false },
                positiveText = stringResource(R.string.review_save_btn),
                onPositive = {
                    val clean = draft.trim()
                    if (clean.isNotEmpty()) {
                        val updated = session!!.copy(docName = clean)
                        session = updated
                        scope.launch(Dispatchers.IO) { scanSessionStore.saveSession(updated) }
                    }
                    showRenameDialog = false
                },
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 18.dp),
                ) {
                    Column {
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
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                                .background(HoloTheme.colors.accent),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReviewBottomAction(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .clickable(role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        icon()
        Spacer(modifier = Modifier.height(5.dp))
        BasicText(
            text = label,
            style = TextStyle(
                fontFamily = HoloFonts.Roboto,
                fontWeight = FontWeight.Medium,
                fontSize = 11.sp,
                letterSpacing = 0.66.sp,
                color = Color.White,
            ),
        )
    }
}

@Composable
private fun RetakeIcon() {
    Canvas(modifier = Modifier.size(24.dp)) {
        val w = size.width
        val h = size.height
        val sw = 1.8.dp.toPx()
        // Camera body + lens
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(w * 0.12f, h * 0.30f),
            size = ComposeSize(w * 0.76f, h * 0.52f),
            cornerRadius = CornerRadius(2.dp.toPx()),
            style = Stroke(sw),
        )
        drawLine(Color.White, Offset(w * 0.34f, h * 0.30f), Offset(w * 0.40f, h * 0.18f), sw, StrokeCap.Round)
        drawLine(Color.White, Offset(w * 0.40f, h * 0.18f), Offset(w * 0.60f, h * 0.18f), sw, StrokeCap.Round)
        drawLine(Color.White, Offset(w * 0.60f, h * 0.18f), Offset(w * 0.66f, h * 0.30f), sw, StrokeCap.Round)
        drawCircle(Color.White, radius = w * 0.14f, center = Offset(w * 0.50f, h * 0.56f), style = Stroke(sw))
    }
}

@Composable
private fun AddPageIcon() {
    Canvas(modifier = Modifier.size(24.dp)) {
        val w = size.width
        val h = size.height
        val sw = 1.8.dp.toPx()
        // Page outline with plus inside
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(w * 0.18f, h * 0.10f),
            size = ComposeSize(w * 0.64f, h * 0.80f),
            cornerRadius = CornerRadius(2.dp.toPx()),
            style = Stroke(sw),
        )
        drawLine(Color.White, Offset(w * 0.50f, h * 0.34f), Offset(w * 0.50f, h * 0.66f), sw, StrokeCap.Round)
        drawLine(Color.White, Offset(w * 0.34f, h * 0.50f), Offset(w * 0.66f, h * 0.50f), sw, StrokeCap.Round)
    }
}

@Composable
private fun RotateLeftIcon() {
    Canvas(modifier = Modifier.size(24.dp)) {
        val w = size.width
        val h = size.height
        val sw = 1.9.dp.toPx()
        // 270-degree circular arc from 12 o'clock clockwise around to 9 o'clock
        drawArc(
            color = Color.White,
            startAngle = -90f,
            sweepAngle = 270f,
            useCenter = false,
            topLeft = Offset(w * 0.20f, h * 0.26f),
            size = ComposeSize(w * 0.60f, h * 0.60f),
            style = Stroke(sw, cap = StrokeCap.Round),
        )
        // Left-pointing chevron arrowhead anchored cleanly at 12 o'clock
        val arrow = Path().apply {
            moveTo(w * 0.56f, h * 0.13f)
            lineTo(w * 0.41f, h * 0.26f)
            lineTo(w * 0.56f, h * 0.39f)
        }
        drawPath(arrow, color = Color.White, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun CropIcon() {
    Canvas(modifier = Modifier.size(24.dp)) {
        val w = size.width
        val h = size.height
        val sw = 1.9.dp.toPx()
        // Interlocking crop brackets (matches 03-crop / 04-review SVG)
        val p1 = Path().apply {
            moveTo(w * 0.26f, h * 0.10f)
            lineTo(w * 0.26f, h * 0.74f)
            lineTo(w * 0.90f, h * 0.74f)
        }
        val p2 = Path().apply {
            moveTo(w * 0.10f, h * 0.26f)
            lineTo(w * 0.74f, h * 0.26f)
            lineTo(w * 0.74f, h * 0.90f)
        }
        drawPath(p1, color = Color.White, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(p2, color = Color.White, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun TrashIcon() {
    Canvas(modifier = Modifier.size(18.dp)) {
        val w = size.width
        val h = size.height
        val sw = 1.6.dp.toPx()
        val path = Path().apply {
            moveTo(w * 0.20f, h * 0.28f)
            lineTo(w * 0.80f, h * 0.28f)
            moveTo(w * 0.38f, h * 0.28f)
            lineTo(w * 0.38f, h * 0.16f)
            lineTo(w * 0.62f, h * 0.16f)
            lineTo(w * 0.62f, h * 0.28f)
            moveTo(w * 0.28f, h * 0.28f)
            lineTo(w * 0.33f, h * 0.84f)
            lineTo(w * 0.67f, h * 0.84f)
            lineTo(w * 0.72f, h * 0.28f)
        }
        drawPath(
            path = path,
            color = Color.White,
            style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
private fun ArrangePagesOverlay(
    session: ScanSession,
    scanSessionStore: ScanSessionStore,
    onMove: (from: Int, to: Int) -> Unit,
    onDone: () -> Unit,
) {
    val c = HoloTheme.colors
    var thumbs by remember { mutableStateOf<Map<String, Bitmap>>(emptyMap()) }
    LaunchedEffect(session.pages.map { it.id }) {
        thumbs = withContext(Dispatchers.IO) {
            session.pages.mapNotNull { p ->
                val f = scanSessionStore.pageFile(session.sessionId, p.croppedFileName ?: p.fileName)
                ImageOrientation.decodeThumbnail(f, 240)?.let { p.id to it }
            }.toMap()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.page)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .background(c.actionBar)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            BasicText(
                text = stringResource(R.string.review_arrange_title),
                style = TextStyle(
                    fontFamily = HoloFonts.Roboto,
                    fontSize = 20.sp,
                    color = c.textStrong,
                ),
            )
            BasicText(
                text = "✓ ${stringResource(R.string.review_done)}",
                modifier = Modifier
                    .clickable(role = Role.Button, onClick = onDone)
                    .padding(8.dp),
                style = TextStyle(
                    fontFamily = HoloFonts.Roboto,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = c.accent,
                ),
            )
        }
        BasicText(
            text = stringResource(R.string.review_arrange_hint),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            style = TextStyle(
                fontFamily = HoloFonts.Roboto,
                fontSize = 13.5.sp,
                color = c.secondaryText,
            ),
        )
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            itemsIndexed(session.pages, key = { _, p -> p.id }) { idx, page ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(c.card)
                        .border(1.dp, c.cardBorder)
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val bmp = thumbs[page.id]
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .size(width = 54.dp, height = 72.dp)
                                    .background(Color.Black),
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        BasicText(
                            text = "#${idx + 1}",
                            style = TextStyle(
                                fontFamily = HoloFonts.Roboto,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = c.accent,
                            ),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .border(1.dp, c.dividerStrong)
                                .clickable(enabled = idx > 0, role = Role.Button) { onMove(idx, idx - 1) },
                            contentAlignment = Alignment.Center,
                        ) {
                            BasicText(
                                text = "↑",
                                style = TextStyle(
                                    fontSize = 18.sp,
                                    color = if (idx > 0) c.textStrong else c.secondaryText,
                                ),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .border(1.dp, c.dividerStrong)
                                .clickable(enabled = idx < session.pages.lastIndex, role = Role.Button) { onMove(idx, idx + 1) },
                            contentAlignment = Alignment.Center,
                        ) {
                            BasicText(
                                text = "↓",
                                style = TextStyle(
                                    fontSize = 18.sp,
                                    color = if (idx < session.pages.lastIndex) c.textStrong else c.secondaryText,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}
