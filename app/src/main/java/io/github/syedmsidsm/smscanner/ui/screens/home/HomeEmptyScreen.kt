package io.github.syedmsidsm.smscanner.ui.screens.home

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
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
import io.github.syedmsidsm.smscanner.BuildConfig
import io.github.syedmsidsm.smscanner.R
import io.github.syedmsidsm.smscanner.data.db.DocumentEntity
import io.github.syedmsidsm.smscanner.data.files.FileStore
import io.github.syedmsidsm.smscanner.domain.scan.ImageOrientation
import io.github.syedmsidsm.smscanner.ui.holo.HoloFonts
import io.github.syedmsidsm.smscanner.ui.holo.HoloTheme
import io.github.syedmsidsm.smscanner.ui.holo.SMscannerLogo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Home screen (empty state + saved document list; full filter/sort/search/tags arrive in Block 7).
 * Camera button is live in both debug and release builds from Block 6 onward (SPEC Block 6 step 8).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeEmptyScreen(
    documents: List<DocumentEntity> = emptyList(),
    fileStore: FileStore? = null,
    onOpenDebugLookBook: () -> Unit,
    onOpenCamera: () -> Unit = {},
    onOpenDocument: (docId: String) -> Unit = {},
) {
    val c = HoloTheme.colors
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.page)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
        // 56 dp Holo Action Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .background(c.actionBar)
                .combinedClickable(
                    onClick = {},
                    onLongClick = { if (BuildConfig.DEBUG) onOpenDebugLookBook() },
                )
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SMscannerLogo(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(7.dp)),
            )
            BasicText(
                text = stringResource(R.string.app_title),
                style = TextStyle(
                    fontFamily = HoloFonts.Roboto,
                    fontWeight = FontWeight.Light,
                    fontSize = 22.sp,
                    letterSpacing = 0.22.sp,
                    color = c.textStrong,
                ),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(c.actionBarEdge),
        )

        if (documents.isNotEmpty() && fileStore != null) {
            val coverCache = remember { mutableStateMapOf<String, Bitmap>() }
            val dateFmt = remember { SimpleDateFormat("dd MMM yyyy · HH:mm", Locale.US) }
            LaunchedEffect(documents) {
                for (d in documents) {
                    val coverId = d.coverPageId ?: continue
                    val key = "${d.id}_$coverId"
                    if (coverCache.containsKey(key)) continue
                    val bmp = withContext(Dispatchers.IO) {
                        val tf = fileStore.resolve(fileStore.thumbRelPath(d.id, coverId))
                        if (tf.exists()) ImageOrientation.decodeThumbnail(tf, maxSidePx = 180) else null
                    }
                    if (bmp != null) coverCache[key] = bmp
                }
            }
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 112.dp),
            ) {
                items(documents, key = { it.id }) { doc ->
                    val coverBmp = doc.coverPageId?.let { coverCache["${doc.id}_$it"] }
                    val pagesLabel = if (doc.pageCount == 1) {
                        stringResource(R.string.home_doc_pages_one)
                    } else {
                        stringResource(R.string.home_doc_pages_many, doc.pageCount)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.Button) { onOpenDocument(doc.id) }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 48.dp, height = 64.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(Color(0xFF222222))
                                .border(1.dp, Color(0xFF333333), RoundedCornerShape(2.dp)),
                        ) {
                            if (coverBmp != null) {
                                Image(
                                    bitmap = coverBmp.asImageBitmap(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            BasicText(
                                text = doc.name,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = TextStyle(
                                    fontFamily = HoloFonts.Roboto,
                                    fontWeight = FontWeight.Normal,
                                    fontSize = 16.sp,
                                    color = c.textStrong,
                                ),
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            BasicText(
                                text = "${dateFmt.format(Date(doc.updatedAt))}  ·  $pagesLabel",
                                maxLines = 1,
                                style = TextStyle(
                                    fontFamily = HoloFonts.Roboto,
                                    fontSize = 12.5.sp,
                                    color = c.secondaryText,
                                ),
                            )
                        }
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF222222)))
                }
            }
        } else {
        // Centered empty state matching 06-home/boards/Empty.html
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Canvas(modifier = Modifier.size(168.dp)) {
                val s = size.width / 168f
                drawCircle(
                    color = Color(0xFF16261F),
                    radius = 80f * s,
                    center = Offset(84f * s, 84f * s),
                )
                val page = Path().apply {
                    moveTo(54f * s, 34f * s)
                    lineTo(98f * s, 34f * s)
                    lineTo(118f * s, 54f * s)
                    lineTo(118f * s, 134f * s)
                    lineTo(54f * s, 134f * s)
                    close()
                }
                drawPath(page, color = Color.White)
                drawPath(page, color = Color(0xFFC8C8C8), style = Stroke(width = 1.5f * s))
                val fold = Path().apply {
                    moveTo(98f * s, 34f * s)
                    lineTo(98f * s, 54f * s)
                    lineTo(118f * s, 54f * s)
                }
                drawPath(fold, color = Color(0xFFEAEAEA))
                drawPath(fold, color = Color(0xFFC8C8C8), style = Stroke(width = 1.5f * s))
                drawRect(
                    color = Color(0xFF0F7A55),
                    topLeft = Offset(64f * s, 64f * s),
                    size = Size(34f * s, 5f * s),
                )
                val lines = listOf(76f to 44f, 85f to 40f, 94f to 44f, 112f to 30f, 121f to 38f)
                for ((y, w) in lines) {
                    drawRect(
                        color = Color(0xFFC4C4C4),
                        topLeft = Offset(64f * s, y * s),
                        size = Size(w * s, 3f * s),
                    )
                }
                drawRoundRect(
                    color = Color(0xFF13A06F),
                    topLeft = Offset(40f * s, 101f * s),
                    size = Size(92f * s, 3f * s),
                    cornerRadius = CornerRadius(1.5f * s, 1.5f * s),
                )
            }
            Spacer(modifier = Modifier.height(20.dp))
            BasicText(
                text = stringResource(R.string.home_empty_title),
                style = TextStyle(
                    fontFamily = HoloFonts.Roboto,
                    fontWeight = FontWeight.Light,
                    fontSize = 24.sp,
                    color = c.text,
                ),
            )
            Spacer(modifier = Modifier.height(10.dp))
            BasicText(
                text = stringResource(R.string.home_empty_body),
                style = TextStyle(
                    fontFamily = HoloFonts.Roboto,
                    fontWeight = FontWeight.Normal,
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                    textAlign = TextAlign.Center,
                    color = c.secondaryText,
                ),
            )
            if (BuildConfig.DEBUG) {
                Spacer(modifier = Modifier.height(24.dp))
                BasicText(
                    text = stringResource(R.string.home_debug_lookbook_hint),
                    style = TextStyle(
                        fontFamily = HoloFonts.Roboto,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        color = c.accent,
                    ),
                )
            }
        }
        }
        }

        // Camera button is live in both debug and release builds from Block 6 onward (SPEC Block 6 step 8)
        val camCd = stringResource(R.string.camera_cd_open_camera)
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 28.dp)
                .size(64.dp)
                .clip(CircleShape)
                .background(c.cameraButton)
                .semantics { contentDescription = camCd }
                .clickable(role = Role.Button, onClick = onOpenCamera),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.size(30.dp)) {
                val stroke = Stroke(width = 2.2.dp.toPx())
                drawRoundRect(
                    color = Color.White,
                    topLeft = Offset(2.dp.toPx(), 7.dp.toPx()),
                    size = Size(size.width - 4.dp.toPx(), size.height - 11.dp.toPx()),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                    style = stroke,
                )
                drawCircle(
                    color = Color.White,
                    radius = 5.5.dp.toPx(),
                    center = Offset(size.width / 2f, size.height * 0.56f),
                    style = stroke,
                )
                drawRect(
                    color = Color.White,
                    topLeft = Offset(size.width * 0.34f, 3.dp.toPx()),
                    size = Size(size.width * 0.32f, 4.dp.toPx()),
                )
            }
        }
    }
}
