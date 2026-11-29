package io.github.syedmsidsm.smscanner.ui.screens.viewer

import android.content.ClipData
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.window.Popup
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
import androidx.compose.ui.draw.clipToBounds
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.syedmsidsm.smscanner.R
import io.github.syedmsidsm.smscanner.di.AppContainer
import io.github.syedmsidsm.smscanner.domain.viewer.ExternalFileSession
import io.github.syedmsidsm.smscanner.domain.viewer.IncomingFileValidator
import io.github.syedmsidsm.smscanner.ui.holo.HoloDialog
import io.github.syedmsidsm.smscanner.ui.holo.HoloFonts
import kotlinx.coroutines.launch

private val ViewerBg = Color(0xFF111111)
private val ViewerBarBg = Color(0xFF181818)
private val ViewerBorder = Color(0xFF2B2B2B)
private val ViewerGreen = Color(0xFF33D69B)
private val ViewerDanger = Color(0xFFFF4444)
private val ViewerMatchAmber = Color(0x88F5B041)
private val ViewerMatchGreen = Color(0xAA33D69B)

/**
 * External PDF & image viewer matching 07 Everyday screens boards 36–40 (SPEC Block 16).
 */
@Composable
fun FileViewerScreen(
    uris: List<Uri>,
    sourceAppLabel: String?,
    container: AppContainer,
    onBack: () -> Unit,
    onOpenInDocs: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var loading by remember { mutableStateOf(true) }
    var session by remember { mutableStateOf<ExternalFileSession?>(null) }
    var passwordPrompt by remember { mutableStateOf<ExternalFileSession.OpenResult.PasswordRequired?>(null) }
    var passwordInput by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var passwordError by remember { mutableStateOf(false) }
    var unlocking by remember { mutableStateOf(false) }
    var failedName by remember { mutableStateOf<String?>(null) }

    // Find-in-file state (Board 37)
    var findOpen by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var indexedWords by remember { mutableStateOf<List<IncomingFileValidator.IndexedWord>?>(null) }
    var ocrProgress by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var activeMatchIdx by remember { mutableIntStateOf(0) }

    // Overflow & dialogs
    var menuExpanded by remember { mutableStateOf(false) }
    var showDetailsDialog by remember { mutableStateOf(false) }
    var showJumpDialog by remember { mutableStateOf(false) }
    var jumpInput by remember { mutableStateOf("") }

    // Add to SMscanner state (Board 40)
    var addingToDocs by remember { mutableStateOf(false) }
    var addedDocId by remember { mutableStateOf<String?>(null) }
    var addedDocName by remember { mutableStateOf<String?>(null) }

    // Page bitmap cache
    val pageBitmaps = remember { mutableStateMapOf<Int, Bitmap>() }

    // Clean up renderer & temp files on exit
    DisposableEffect(session) {
        val current = session
        onDispose {
            current?.close()
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            passwordPrompt?.tempDir?.deleteRecursively()
        }
    }

    LaunchedEffect(uris) {
        loading = true
        when (val res = ExternalFileSession.openUris(context, uris, sourceAppLabel)) {
            is ExternalFileSession.OpenResult.Ready -> {
                session = res.session
                loading = false
            }
            is ExternalFileSession.OpenResult.PasswordRequired -> {
                passwordPrompt = res
                loading = false
            }
            is ExternalFileSession.OpenResult.Failed -> {
                failedName = res.displayName
                loading = false
            }
            ExternalFileSession.OpenResult.WrongPassword -> {
                failedName = "File"
                loading = false
            }
        }
    }

    val activeSession = session
    val pageCount = activeSession?.pageCount ?: 1
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { pageCount })

    // Load words lazily when Find is opened
    LaunchedEffect(findOpen, activeSession) {
        if (findOpen && activeSession != null && indexedWords == null) {
            val words = activeSession.loadSearchableWords(container) { cur, tot ->
                ocrProgress = cur to tot
            }
            ocrProgress = null
            indexedWords = words
        }
    }

    val matches = remember(indexedWords, findQuery) {
        IncomingFileValidator.findMatches(indexedWords.orEmpty(), findQuery)
    }
    LaunchedEffect(matches.size, findQuery) {
        activeMatchIdx = 0
        val first = matches.firstOrNull()
        if (first != null && first.pageIndex != pagerState.currentPage) {
            pagerState.animateScrollToPage(first.pageIndex)
        }
    }

    // Pre-render current page and neighbors off the main thread
    LaunchedEffect(activeSession, pagerState.currentPage) {
        val s = activeSession ?: return@LaunchedEffect
        val targets = listOf(pagerState.currentPage, pagerState.currentPage + 1, pagerState.currentPage - 1)
            .filter { it in 0 until s.pageCount }
        for (idx in targets) {
            if (pageBitmaps[idx] == null) {
                val bmp = s.renderPage(idx, targetWidthPx = 1440)
                if (bmp != null) pageBitmaps[idx] = bmp
            }
        }
        // Keep cache bounded to 5 pages around current
        val stale = pageBitmaps.keys.filter { kotlin.math.abs(it - pagerState.currentPage) > 2 }
        for (k in stale) {
            pageBitmaps.remove(k)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ViewerBg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        if (loading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                BasicText(
                    text = stringResource(R.string.viewer_opening),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.sp, color = Color(0xFFB5B5B5)),
                )
            }
        } else if (activeSession != null) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top bar: normal (Board 36) or Find mode (Board 37)
                if (findOpen) {
                    ViewerFindTopBar(
                        query = findQuery,
                        matchCount = matches.size,
                        activeIndex = activeMatchIdx,
                        onQueryChange = { findQuery = it },
                        onClose = {
                            findOpen = false
                            findQuery = ""
                        },
                        onPrev = {
                            if (matches.isNotEmpty()) {
                                val next = (activeMatchIdx - 1 + matches.size) % matches.size
                                activeMatchIdx = next
                                val targetPage = matches[next].pageIndex
                                if (targetPage != pagerState.currentPage) {
                                    scope.launch { pagerState.animateScrollToPage(targetPage) }
                                }
                            }
                        },
                        onNext = {
                            if (matches.isNotEmpty()) {
                                val next = (activeMatchIdx + 1) % matches.size
                                activeMatchIdx = next
                                val targetPage = matches[next].pageIndex
                                if (targetPage != pagerState.currentPage) {
                                    scope.launch { pagerState.animateScrollToPage(targetPage) }
                                }
                            }
                        },
                    )
                } else {
                    ViewerNormalTopBar(
                        session = activeSession,
                        menuExpanded = menuExpanded,
                        onBack = onBack,
                        onFind = { findOpen = true },
                        onShare = {
                            menuExpanded = false
                            scope.launch {
                                val shareUri = activeSession.prepareShareUri(context) ?: return@launch
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = activeSession.shareMimeType()
                                    putExtra(Intent.EXTRA_STREAM, shareUri)
                                    clipData = ClipData.newRawUri(activeSession.displayName, shareUri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                val chooser = Intent.createChooser(send, activeSession.displayName).apply {
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(chooser)
                            }
                        },
                        onToggleMenu = { menuExpanded = !menuExpanded },
                        onDismissMenu = { menuExpanded = false },
                        onOpenInOtherApp = {
                            menuExpanded = false
                            scope.launch {
                                val shareUri = activeSession.prepareShareUri(context) ?: return@launch
                                val view = Intent(Intent.ACTION_VIEW).apply {
                                    setDataAndType(shareUri, activeSession.shareMimeType())
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(view, activeSession.displayName))
                            }
                        },
                        onShowDetails = {
                            menuExpanded = false
                            showDetailsDialog = true
                        },
                    )
                }

                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(ViewerBorder))

                // Page canvas with pinch-to-zoom and swipe
                var currentZoom by remember(pagerState.currentPage) { mutableFloatStateOf(1f) }
                var currentPan by remember(pagerState.currentPage) { mutableStateOf(Offset.Zero) }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clipToBounds(),
                ) {
                    HorizontalPager(
                        state = pagerState,
                        userScrollEnabled = currentZoom <= 1.02f,
                        modifier = Modifier.fillMaxSize(),
                    ) { pageIdx ->
                        val bmp = pageBitmaps[pageIdx]
                        val pageMatches = if (findOpen && findQuery.isNotBlank()) {
                            matches.mapIndexedNotNull { idx, box ->
                                if (box.pageIndex == pageIdx) idx to box else null
                            }
                        } else {
                            emptyList()
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 20.dp, vertical = 18.dp)
                                .pointerInput(pageIdx) {
                                    detectTapGestures(
                                        onDoubleTap = {
                                            if (currentZoom > 1.05f) {
                                                currentZoom = 1f
                                                currentPan = Offset.Zero
                                            } else {
                                                currentZoom = 2.4f
                                            }
                                        },
                                    )
                                }
                                .pointerInput(pageIdx) {
                                    awaitEachGesture {
                                        awaitFirstDown(requireUnconsumed = false)
                                        do {
                                            val event = awaitPointerEvent()
                                            val pressedCount = event.changes.count { it.pressed }
                                            if (pressedCount >= 2 || currentZoom > 1.02f) {
                                                val zoomChange = event.calculateZoom()
                                                val panChange = event.calculatePan()
                                                val nextZoom = (currentZoom * zoomChange).coerceIn(1f, 4f)
                                                currentZoom = nextZoom
                                                if (nextZoom <= 1.02f) {
                                                    currentPan = Offset.Zero
                                                } else {
                                                    val maxX = size.width * (nextZoom - 1f) / 2f
                                                    val maxY = size.height * (nextZoom - 1f) / 2f
                                                    currentPan = Offset(
                                                        (currentPan.x + panChange.x).coerceIn(-maxX, maxX),
                                                        (currentPan.y + panChange.y).coerceIn(-maxY, maxY),
                                                    )
                                                }
                                                event.changes.forEach { it.consume() }
                                            }
                                            // When at 1x zoom with 1 finger, leave unconsumed so HorizontalPager swipes!
                                        } while (event.changes.any { it.pressed })
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (bmp != null) {
                                val ratio = (bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat())
                                    .coerceIn(0.4f, 2.5f)
                                Box(
                                    modifier = Modifier
                                        .graphicsLayer(
                                            scaleX = currentZoom,
                                            scaleY = currentZoom,
                                            translationX = currentPan.x,
                                            translationY = currentPan.y,
                                        )
                                        .aspectRatio(ratio)
                                        .background(Color.White)
                                        .border(1.dp, Color(0xFF2A2A2A)),
                                ) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = null,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    if (pageMatches.isNotEmpty()) {
                                        Canvas(modifier = Modifier.fillMaxSize()) {
                                            for ((globalIdx, box) in pageMatches) {
                                                val isActive = globalIdx == activeMatchIdx
                                                drawRect(
                                                    color = if (isActive) ViewerMatchGreen else ViewerMatchAmber,
                                                    topLeft = Offset(box.left * size.width, box.top * size.height),
                                                    size = Size(
                                                        ((box.right - box.left) * size.width).coerceAtLeast(6f),
                                                        ((box.bottom - box.top) * size.height).coerceAtLeast(6f),
                                                    ),
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.85f)
                                        .aspectRatio(0.707f)
                                        .background(Color(0xFF1E1E1E)),
                                )
                            }
                        }
                    }

                    // Bottom pager indicator + hint (Boards 36 & 37) + Added toast (Board 40)
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(bottom = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            BasicText(
                                text = "‹",
                                style = TextStyle(
                                    fontFamily = HoloFonts.Roboto,
                                    fontSize = 18.sp,
                                    color = if (pagerState.currentPage > 0) Color(0xFFE6E6E6) else Color(0xFF555555),
                                ),
                                modifier = Modifier
                                    .clickable(enabled = pagerState.currentPage > 0) {
                                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                                    }
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                            BasicText(
                                text = stringResource(
                                    R.string.editor_page_counter,
                                    pagerState.currentPage + 1,
                                    activeSession.pageCount,
                                ),
                                style = TextStyle(
                                    fontFamily = HoloFonts.Roboto,
                                    fontSize = 15.sp,
                                    color = Color(0xFFF2F2F2),
                                ),
                                modifier = Modifier
                                    .clickable(enabled = activeSession.pageCount > 1) {
                                        jumpInput = "${pagerState.currentPage + 1}"
                                        showJumpDialog = true
                                    }
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                            )
                            BasicText(
                                text = "›",
                                style = TextStyle(
                                    fontFamily = HoloFonts.Roboto,
                                    fontSize = 18.sp,
                                    color = if (pagerState.currentPage < activeSession.pageCount - 1) {
                                        Color(0xFFE6E6E6)
                                    } else {
                                        Color(0xFF555555)
                                    },
                                ),
                                modifier = Modifier
                                    .clickable(enabled = pagerState.currentPage < activeSession.pageCount - 1) {
                                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                                    }
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }

                        if (addedDocId != null && addedDocName != null) {
                            // Board 40 toast bar: "Added to Docs as “Lease agreement”" | OPEN
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp)
                                    .background(Color(0xFF1F1F1F))
                                    .border(1.dp, Color(0xFF333333))
                                    .height(48.dp)
                                    .padding(start = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                BasicText(
                                    text = stringResource(R.string.viewer_added_toast, addedDocName!!),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = TextStyle(
                                        fontFamily = HoloFonts.Roboto,
                                        fontSize = 14.sp,
                                        color = Color(0xFFF2F2F2),
                                    ),
                                    modifier = Modifier.weight(1f),
                                )
                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .height(28.dp)
                                        .background(Color(0xFF383838)),
                                )
                                Box(
                                    modifier = Modifier
                                        .clickable { onOpenInDocs(addedDocId!!) }
                                        .padding(horizontal = 18.dp, vertical = 12.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    BasicText(
                                        text = stringResource(R.string.viewer_added_open),
                                        style = TextStyle(
                                            fontFamily = HoloFonts.Roboto,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = ViewerGreen,
                                        ),
                                    )
                                }
                            }
                        } else {
                            Spacer(modifier = Modifier.height(4.dp))
                            val hintText = when {
                                ocrProgress != null -> stringResource(
                                    R.string.viewer_hint_reading_ocr,
                                    ocrProgress!!.first,
                                    ocrProgress!!.second,
                                )
                                findOpen && findQuery.isNotBlank() && matches.isEmpty() ->
                                    stringResource(R.string.viewer_hint_no_matches)
                                findOpen -> stringResource(R.string.viewer_hint_find_matches)
                                else -> stringResource(R.string.viewer_hint_zoom_swipe)
                            }
                            BasicText(
                                text = hintText,
                                style = TextStyle(
                                    fontFamily = HoloFonts.Roboto,
                                    fontSize = 12.sp,
                                    color = Color(0xFF8C8C8C),
                                ),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(ViewerBorder))

                // Bottom action bar: "+ ADD TO SMSCANNER" (Board 36) -> "✓ ADDED TO SMSCANNER" (Board 40)
                val isAdded = addedDocId != null
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .background(ViewerBarBg)
                        .clickable(enabled = !addingToDocs && !isAdded) {
                            addingToDocs = true
                            scope.launch {
                                val res = runCatching { activeSession.addToSmscanner(context, container) }
                                addingToDocs = false
                                res.onSuccess { newDocId ->
                                    addedDocId = newDocId
                                    addedDocName = IncomingFileValidator.stripExtension(activeSession.displayName)
                                }
                            }
                        },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (isAdded) {
                        BasicText(
                            text = "✓",
                            style = TextStyle(
                                fontFamily = HoloFonts.Roboto,
                                fontSize = 18.sp,
                                color = Color(0xFF7A7A7A),
                            ),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        BasicText(
                            text = stringResource(R.string.viewer_added_to_smscanner),
                            style = TextStyle(
                                fontFamily = HoloFonts.Roboto,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = 0.6.sp,
                                color = Color(0xFF7A7A7A),
                            ),
                        )
                    } else {
                        BasicText(
                            text = "+",
                            style = TextStyle(
                                fontFamily = HoloFonts.Roboto,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Medium,
                                color = ViewerGreen,
                            ),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        BasicText(
                            text = if (addingToDocs) {
                                stringResource(R.string.viewer_adding_to_smscanner)
                            } else {
                                stringResource(R.string.viewer_add_to_smscanner)
                            },
                            style = TextStyle(
                                fontFamily = HoloFonts.Roboto,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp,
                                color = Color(0xFFF2F2F2),
                            ),
                        )
                    }
                }
            }
        }

        // Board 38: Password-protected PDF dialog
        val pendingPwd = passwordPrompt
        if (pendingPwd != null) {
            HoloDialog(
                title = stringResource(R.string.viewer_password_title),
                onDismissRequest = onBack,
                negativeText = stringResource(R.string.viewer_cancel),
                onNegative = onBack,
                positiveText = stringResource(R.string.viewer_open_action),
                onPositive = {
                    if (unlocking) return@HoloDialog
                    unlocking = true
                    passwordError = false
                    scope.launch {
                        when (val unlocked = ExternalFileSession.unlockStagedPdf(pendingPwd, passwordInput)) {
                            is ExternalFileSession.OpenResult.Ready -> {
                                passwordPrompt = null
                                session = unlocked.session
                            }
                            ExternalFileSession.OpenResult.WrongPassword -> {
                                passwordError = true
                            }
                            is ExternalFileSession.OpenResult.Failed -> {
                                passwordPrompt = null
                                failedName = unlocked.displayName
                            }
                            is ExternalFileSession.OpenResult.PasswordRequired -> {
                                passwordError = true
                            }
                        }
                        unlocking = false
                    }
                },
            ) {
                BasicText(
                    text = stringResource(R.string.viewer_password_body, pendingPwd.displayName),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.sp, color = Color(0xFFE6E6E6)),
                )
                Spacer(modifier = Modifier.height(14.dp))
                BasicText(
                    text = stringResource(R.string.viewer_password_label),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.sp, color = Color(0xFFA8A8A8)),
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BasicTextField(
                        value = passwordInput,
                        onValueChange = {
                            passwordInput = it
                            passwordError = false
                        },
                        singleLine = true,
                        visualTransformation = if (passwordVisible) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        cursorBrush = SolidColor(ViewerGreen),
                        textStyle = TextStyle(
                            fontFamily = HoloFonts.Roboto,
                            fontSize = 16.sp,
                            color = Color(0xFFF2F2F2),
                        ),
                        modifier = Modifier.weight(1f),
                    )
                    BasicText(
                        text = if (passwordVisible) "HIDE" else "SHOW",
                        style = TextStyle(
                            fontFamily = HoloFonts.Roboto,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFA8A8A8),
                        ),
                        modifier = Modifier
                            .clickable { passwordVisible = !passwordVisible }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                        .height(2.dp)
                        .background(if (passwordError) ViewerDanger else ViewerGreen),
                )
                if (passwordError) {
                    Spacer(modifier = Modifier.height(8.dp))
                    BasicText(
                        text = stringResource(R.string.viewer_password_wrong),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, color = ViewerDanger),
                    )
                }
            }
        }

        // Board 39: Couldn't be opened dialog
        val badName = failedName
        if (badName != null) {
            HoloDialog(
                title = stringResource(R.string.viewer_cant_open_title),
                onDismissRequest = onBack,
                negativeText = stringResource(R.string.viewer_ok),
                onNegative = onBack,
            ) {
                BasicText(
                    text = stringResource(R.string.viewer_cant_open_body, badName),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.sp, color = Color(0xFFE6E6E6)),
                )
                Spacer(modifier = Modifier.height(10.dp))
                BasicText(
                    text = stringResource(R.string.viewer_cant_open_repair_hint),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, color = Color(0xFFA8A8A8)),
                )
            }
        }

        // File details dialog (from ⋮ overflow menu)
        if (showDetailsDialog && activeSession != null) {
            HoloDialog(
                title = stringResource(R.string.viewer_details_title),
                onDismissRequest = { showDetailsDialog = false },
                negativeText = stringResource(R.string.viewer_ok),
                onNegative = { showDetailsDialog = false },
            ) {
                val style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.sp, color = Color(0xFFE6E6E6))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    BasicText(stringResource(R.string.viewer_details_name, activeSession.displayName), style = style)
                    BasicText(
                        stringResource(
                            R.string.viewer_details_size,
                            IncomingFileValidator.formatByteSize(activeSession.totalBytes),
                        ),
                        style = style,
                    )
                    BasicText(stringResource(R.string.viewer_details_pages, activeSession.pageCount), style = style)
                    BasicText(
                        stringResource(
                            R.string.viewer_details_creator,
                            activeSession.creator ?: stringResource(R.string.viewer_details_creator_unknown),
                        ),
                        style = style,
                    )
                    BasicText(
                        text = if (activeSession.hasEmbeddedText) {
                            stringResource(R.string.viewer_details_has_text_yes)
                        } else {
                            stringResource(R.string.viewer_details_has_text_no)
                        },
                        style = style,
                    )
                }
            }
        }

        // Go-to-page jump dialog
        if (showJumpDialog && activeSession != null) {
            HoloDialog(
                title = stringResource(R.string.viewer_jump_title),
                onDismissRequest = { showJumpDialog = false },
                negativeText = stringResource(R.string.viewer_cancel),
                onNegative = { showJumpDialog = false },
                positiveText = stringResource(R.string.viewer_jump_go),
                onPositive = {
                    val target = jumpInput.trim().toIntOrNull()
                    if (target != null && target in 1..activeSession.pageCount) {
                        scope.launch { pagerState.scrollToPage(target - 1) }
                    }
                    showJumpDialog = false
                },
            ) {
                BasicText(
                    text = stringResource(R.string.viewer_jump_hint, activeSession.pageCount),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, color = Color(0xFFA8A8A8)),
                )
                Spacer(modifier = Modifier.height(8.dp))
                BasicTextField(
                    value = jumpInput,
                    onValueChange = { s -> jumpInput = s.filter { it.isDigit() }.take(4) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            val target = jumpInput.trim().toIntOrNull()
                            if (target != null && target in 1..activeSession.pageCount) {
                                scope.launch { pagerState.scrollToPage(target - 1) }
                            }
                            showJumpDialog = false
                        },
                    ),
                    cursorBrush = SolidColor(ViewerGreen),
                    textStyle = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, color = Color(0xFFF2F2F2)),
                    modifier = Modifier.fillMaxWidth(),
                )
                Box(modifier = Modifier.fillMaxWidth().padding(top = 4.dp).height(2.dp).background(ViewerGreen))
            }
        }
    }
}

@Composable
private fun ViewerNormalTopBar(
    session: ExternalFileSession,
    menuExpanded: Boolean,
    onBack: () -> Unit,
    onFind: () -> Unit,
    onShare: () -> Unit,
    onToggleMenu: () -> Unit,
    onDismissMenu: () -> Unit,
    onOpenInOtherApp: () -> Unit,
    onShowDetails: () -> Unit,
) {
    val sizeStr = IncomingFileValidator.formatByteSize(session.totalBytes)
    val subtitle = when {
        session.pageCount == 1 && !session.sourceAppLabel.isNullOrBlank() ->
            stringResource(R.string.viewer_subtitle_single_with_app, sizeStr, session.sourceAppLabel)
        session.pageCount == 1 ->
            stringResource(R.string.viewer_subtitle_single_no_app, sizeStr)
        !session.sourceAppLabel.isNullOrBlank() ->
            stringResource(R.string.viewer_subtitle_with_app, session.pageCount, sizeStr, session.sourceAppLabel)
        else ->
            stringResource(R.string.viewer_subtitle_no_app, session.pageCount, sizeStr)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .background(ViewerBarBg)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            BasicText(
                text = "‹",
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 26.sp, color = Color(0xFFF2F2F2)),
            )
        }
        Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
            BasicText(
                text = session.displayName,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 17.sp, color = Color(0xFFF2F2F2)),
            )
            BasicText(
                text = subtitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.sp, color = Color(0xFF9E9E9E)),
            )
        }
        // Magnifier (Find)
        Box(
            modifier = Modifier.size(40.dp).clickable(onClick = onFind),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.size(20.dp)) {
                val stroke = Stroke(width = 2.dp.toPx())
                drawCircle(
                    color = Color(0xFFF2F2F2),
                    radius = size.minDimension * 0.34f,
                    center = Offset(size.width * 0.42f, size.height * 0.42f),
                    style = stroke,
                )
                drawLine(
                    color = Color(0xFFF2F2F2),
                    start = Offset(size.width * 0.66f, size.height * 0.66f),
                    end = Offset(size.width * 0.92f, size.height * 0.92f),
                    strokeWidth = 2.dp.toPx(),
                )
            }
        }
        // Share icon
        Box(
            modifier = Modifier.size(40.dp).clickable(onClick = onShare),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.size(20.dp)) {
                val c = Color(0xFFF2F2F2)
                val r = 2.4.dp.toPx()
                val p1 = Offset(size.width * 0.24f, size.height * 0.50f)
                val p2 = Offset(size.width * 0.76f, size.height * 0.20f)
                val p3 = Offset(size.width * 0.76f, size.height * 0.80f)
                drawLine(c, p1, p2, strokeWidth = 1.6.dp.toPx())
                drawLine(c, p1, p3, strokeWidth = 1.6.dp.toPx())
                drawCircle(c, r, p1)
                drawCircle(c, r, p2)
                drawCircle(c, r, p3)
            }
        }
        // Overflow ⋮
        Box {
            Box(
                modifier = Modifier.size(40.dp).clickable(onClick = onToggleMenu),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    text = "⋮",
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 22.sp, color = Color(0xFFF2F2F2)),
                )
            }
            if (menuExpanded) {
                Popup(
                    alignment = Alignment.TopEnd,
                    onDismissRequest = onDismissMenu,
                ) {
                    Column(
                        modifier = Modifier
                            .padding(top = 44.dp, end = 4.dp)
                            .width(200.dp)
                            .background(Color(0xFF222222))
                            .border(1.dp, Color(0xFF3A3A3A)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onShare)
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                        ) {
                            BasicText(
                                text = stringResource(R.string.viewer_share_cd),
                                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.sp, color = Color(0xFFF2F2F2)),
                            )
                        }
                        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF333333)))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onOpenInOtherApp)
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                        ) {
                            BasicText(
                                text = stringResource(R.string.viewer_menu_open_other),
                                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.sp, color = Color(0xFFF2F2F2)),
                            )
                        }
                        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF333333)))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onShowDetails)
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                        ) {
                            BasicText(
                                text = stringResource(R.string.viewer_menu_details),
                                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.sp, color = Color(0xFFF2F2F2)),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ViewerFindTopBar(
    query: String,
    matchCount: Int,
    activeIndex: Int,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .background(ViewerBarBg)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(40.dp).clickable(onClick = onClose),
            contentAlignment = Alignment.Center,
        ) {
            BasicText(
                text = "←",
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 22.sp, color = Color(0xFFF2F2F2)),
            )
        }
        Column(modifier = Modifier.weight(1f).padding(horizontal = 6.dp)) {
            Box {
                if (query.isEmpty()) {
                    BasicText(
                        text = stringResource(R.string.viewer_find_hint),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, color = Color(0xFF777777)),
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    cursorBrush = SolidColor(ViewerGreen),
                    textStyle = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, color = Color(0xFFF2F2F2)),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Box(modifier = Modifier.fillMaxWidth().padding(top = 4.dp).height(2.dp).background(ViewerGreen))
        }
        if (query.isNotBlank()) {
            BasicText(
                text = if (matchCount > 0) {
                    stringResource(R.string.viewer_find_count, activeIndex + 1, matchCount)
                } else {
                    "0"
                },
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, color = Color(0xFFA8A8A8)),
                modifier = Modifier.padding(horizontal = 6.dp),
            )
        }
        Box(
            modifier = Modifier.size(38.dp).clickable(enabled = matchCount > 0, onClick = onPrev),
            contentAlignment = Alignment.Center,
        ) {
            BasicText(
                text = "⌃",
                style = TextStyle(
                    fontFamily = HoloFonts.Roboto,
                    fontSize = 20.sp,
                    color = if (matchCount > 0) Color(0xFFF2F2F2) else Color(0xFF555555),
                ),
            )
        }
        Box(
            modifier = Modifier.size(38.dp).clickable(enabled = matchCount > 0, onClick = onNext),
            contentAlignment = Alignment.Center,
        ) {
            BasicText(
                text = "⌄",
                style = TextStyle(
                    fontFamily = HoloFonts.Roboto,
                    fontSize = 20.sp,
                    color = if (matchCount > 0) Color(0xFFF2F2F2) else Color(0xFF555555),
                ),
            )
        }
    }
}
