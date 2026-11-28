package io.github.syedmsidsm.smscanner.ui.screens.camera

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import io.github.syedmsidsm.smscanner.R
import io.github.syedmsidsm.smscanner.data.files.ScanSession
import io.github.syedmsidsm.smscanner.data.files.ScanSessionStore
import io.github.syedmsidsm.smscanner.domain.scan.ImageOrientation
import io.github.syedmsidsm.smscanner.ui.holo.HoloFonts
import io.github.syedmsidsm.smscanner.ui.holo.HoloTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Debug-only list of photos captured in the active scan session (SPEC Block 2 step 9).
 * Replaced by the Review/Crop flow in Block 3–4.
 */
@Composable
fun SessionPhotosScreen(
    scanSessionStore: ScanSessionStore,
    onBack: () -> Unit,
    onSessionDiscarded: () -> Unit,
    onEditCrop: (sessionId: String, pageId: String) -> Unit = { _, _ -> },
) {
    val c = HoloTheme.colors
    val scope = rememberCoroutineScope()
    var session by remember { mutableStateOf<ScanSession?>(null) }
    var thumbs by remember { mutableStateOf<Map<String, Bitmap>>(emptyMap()) }

    LaunchedEffect(Unit) {
        val loaded = withContext(Dispatchers.IO) { scanSessionStore.findUnfinishedSession() }
        session = loaded
        if (loaded != null) {
            val map = withContext(Dispatchers.IO) {
                loaded.pages.mapNotNull { page ->
                    val displayName = page.renderedFileName ?: page.croppedFileName ?: page.fileName
                    val file = scanSessionStore.pageFile(loaded.sessionId, displayName)
                    ImageOrientation.decodeThumbnail(file, 480)?.let { page.id to it }
                }.toMap()
            }
            thumbs = map
        }
    }

    val pages = session?.pages.orEmpty()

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
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BasicText(
                    text = "←",
                    modifier = Modifier
                        .clickable(role = Role.Button, onClick = onBack)
                        .padding(8.dp),
                    style = TextStyle(
                        fontFamily = HoloFonts.Roboto,
                        fontSize = 22.sp,
                        color = c.textStrong,
                    ),
                )
                Spacer(modifier = Modifier.width(6.dp))
                BasicText(
                    text = stringResource(R.string.session_photos_title, pages.size),
                    style = TextStyle(
                        fontFamily = HoloFonts.Roboto,
                        fontWeight = FontWeight.Normal,
                        fontSize = 20.sp,
                        color = c.textStrong,
                    ),
                )
            }
            if (session != null) {
                BasicText(
                    text = stringResource(R.string.session_photos_clear),
                    modifier = Modifier
                        .clickable(role = Role.Button) {
                            val id = session?.sessionId ?: return@clickable
                            scope.launch {
                                withContext(Dispatchers.IO) { scanSessionStore.discardSession(id) }
                                onSessionDiscarded()
                            }
                        }
                        .padding(8.dp),
                    style = TextStyle(
                        fontFamily = HoloFonts.Roboto,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = c.error,
                    ),
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(c.actionBarEdge),
        )

        if (pages.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    text = stringResource(R.string.session_photos_empty),
                    style = TextStyle(
                        fontFamily = HoloFonts.Roboto,
                        fontSize = 15.sp,
                        color = c.secondaryText,
                    ),
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                itemsIndexed(pages, key = { _, p -> p.id }) { idx, page ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(c.card)
                            .border(1.dp, c.cardBorder)
                            .clickable(role = Role.Button) {
                                session?.sessionId?.let { sid -> onEditCrop(sid, page.id) }
                            }
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val bmp = thumbs[page.id]
                        Box(
                            modifier = Modifier
                                .size(width = 84.dp, height = 112.dp)
                                .background(Color.Black),
                        ) {
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                // Only draw detected outline over uncropped originals
                                val corners = page.corners
                                if (page.croppedFileName == null && corners != null && corners.size == 8) {
                                    val outlineColor = if (page.unsure) Color(0xFFF0A020) else Color(0xFF33D69B)
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        val path = Path().apply {
                                            moveTo(corners[0] * size.width, corners[1] * size.height)
                                            lineTo(corners[2] * size.width, corners[3] * size.height)
                                            lineTo(corners[4] * size.width, corners[5] * size.height)
                                            lineTo(corners[6] * size.width, corners[7] * size.height)
                                            close()
                                        }
                                        drawPath(path, color = outlineColor.copy(alpha = 0.18f))
                                        drawPath(path, color = outlineColor, style = Stroke(width = 2.dp.toPx()))
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            BasicText(
                                text = "#${idx + 1}",
                                style = TextStyle(
                                    fontFamily = HoloFonts.Roboto,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    color = c.accent,
                                ),
                            )
                            val dimText = bmp?.let { "${it.width}×${it.height}" } ?: page.fileName
                            BasicText(
                                text = dimText,
                                style = TextStyle(
                                    fontFamily = HoloFonts.Roboto,
                                    fontSize = 13.sp,
                                    color = c.secondaryText,
                                ),
                            )
                            val edgeStatus = if (page.corners == null) {
                                "No edges found (unsure)"
                            } else {
                                val pct = (page.edgeConfidence * 100f).roundToInt()
                                if (page.unsure) "Edges $pct% (unsure)" else "Edges $pct% (sure)"
                            }
                            BasicText(
                                text = edgeStatus,
                                style = TextStyle(
                                    fontFamily = HoloFonts.Roboto,
                                    fontSize = 12.sp,
                                    color = if (page.unsure) Color(0xFFF0A020) else c.accent,
                                ),
                            )
                            if (page.blurry) {
                                BasicText(
                                    text = stringResource(R.string.camera_hint_blurry),
                                    style = TextStyle(
                                        fontFamily = HoloFonts.Roboto,
                                        fontSize = 12.sp,
                                        color = Color(0xFFF0A020),
                                    ),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
