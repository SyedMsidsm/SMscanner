package io.github.syedmsidsm.smscanner.ui.screens.document

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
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
import io.github.syedmsidsm.smscanner.R
import io.github.syedmsidsm.smscanner.data.files.FileStore
import io.github.syedmsidsm.smscanner.data.repo.DocumentRepository
import io.github.syedmsidsm.smscanner.domain.scan.ImageOrientation
import io.github.syedmsidsm.smscanner.ui.holo.HoloFonts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Full-screen zoomable, swipeable page viewer (07 Everyday board 9, SPEC Block 6 step 3).
 */
@Composable
fun PageViewerScreen(
    docId: String,
    initialPageIndex: Int,
    documentRepository: DocumentRepository,
    fileStore: FileStore,
    onBack: () -> Unit,
) {
    val pages by documentRepository.observePages(docId).collectAsState(initial = emptyList())
    val safeInitial = initialPageIndex.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
    val pagerState = rememberPagerState(initialPage = safeInitial, pageCount = { pages.size.coerceAtLeast(1) })
    val bitmapCache = remember { mutableStateMapOf<String, Bitmap>() }
    var activeZoom by remember { mutableFloatStateOf(1f) }

    LaunchedEffect(pages.size) {
        if (pages.isNotEmpty() && initialPageIndex in pages.indices && pagerState.currentPage == 0 && initialPageIndex > 0) {
            pagerState.scrollToPage(initialPageIndex)
        }
    }

    LaunchedEffect(pages, pagerState.currentPage) {
        activeZoom = 1f
        val cur = pagerState.currentPage
        val keepIndices = listOf(cur, cur - 1, cur + 1).filter { it in pages.indices }
        val keepIds = keepIndices.map { pages[it].id }.toSet()
        bitmapCache.keys.filterNot { it in keepIds }.forEach { bitmapCache.remove(it) }
        for (idx in keepIndices) {
            val p = pages[idx]
            if (bitmapCache.containsKey(p.id)) continue
            val bmp = withContext(Dispatchers.IO) {
                ImageOrientation.decodeThumbnail(fileStore.resolve(p.renderedPath), maxSidePx = 1800)
            }
            if (bmp != null) bitmapCache[p.id] = bmp
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        if (pages.isNotEmpty()) {
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = activeZoom <= 1.02f,
                modifier = Modifier.fillMaxSize(),
                beyondViewportPageCount = 1,
            ) { pageIdx ->
                val page = pages.getOrNull(pageIdx)
                val bmp = page?.let { bitmapCache[it.id] }
                var scale by remember(page?.id) { mutableFloatStateOf(1f) }
                var offset by remember(page?.id) { mutableStateOf(Offset.Zero) }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(page?.id) {
                            detectTapGestures(
                                onDoubleTap = {
                                    if (scale > 1.1f) {
                                        scale = 1f
                                        offset = Offset.Zero
                                    } else {
                                        scale = 2.5f
                                    }
                                    activeZoom = scale
                                },
                            )
                        }
                        .pointerInput(page?.id) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                do {
                                    val event = awaitPointerEvent()
                                    val zoomChange = event.calculateZoom()
                                    val panChange = event.calculatePan()
                                    if (zoomChange != 1f || scale > 1.02f) {
                                        val nextScale = (scale * zoomChange).coerceIn(1f, 4f)
                                        scale = nextScale
                                        activeZoom = nextScale
                                        if (nextScale <= 1.02f) {
                                            offset = Offset.Zero
                                        } else {
                                            val maxX = size.width * (nextScale - 1f) * 0.5f
                                            val maxY = size.height * (nextScale - 1f) * 0.5f
                                            offset = Offset(
                                                x = (offset.x + panChange.x).coerceIn(-maxX, maxX),
                                                y = (offset.y + panChange.y).coerceIn(-maxY, maxY),
                                            )
                                            event.changes.forEach { it.consume() }
                                        }
                                    }
                                } while (event.changes.any { it.pressed })
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer(
                                    scaleX = scale,
                                    scaleY = scale,
                                    translationX = offset.x,
                                    translationY = offset.y,
                                ),
                        )
                    }
                }
            }
        }

        // Translucent top bar: Back + "1 / 3"
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .background(Color(0x991C1C1C))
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
                BasicText(
                    text = "←",
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 22.sp, color = Color.White),
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            BasicText(
                text = "${(pagerState.currentPage + 1).coerceAtMost(pages.size.coerceAtLeast(1))} / ${pages.size.coerceAtLeast(1)}",
                style = TextStyle(
                    fontFamily = HoloFonts.Roboto,
                    fontWeight = FontWeight.Light,
                    fontSize = 19.sp,
                    color = Color.White,
                ),
            )
        }
    }
}
