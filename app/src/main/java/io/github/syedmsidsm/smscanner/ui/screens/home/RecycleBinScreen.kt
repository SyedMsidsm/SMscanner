package io.github.syedmsidsm.smscanner.ui.screens.home

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.syedmsidsm.smscanner.R
import io.github.syedmsidsm.smscanner.data.files.FileStore
import io.github.syedmsidsm.smscanner.data.repo.DocumentRepository
import io.github.syedmsidsm.smscanner.domain.scan.ImageOrientation
import io.github.syedmsidsm.smscanner.ui.holo.HoloCheckbox
import io.github.syedmsidsm.smscanner.ui.holo.HoloDialog
import io.github.syedmsidsm.smscanner.ui.holo.HoloFonts
import io.github.syedmsidsm.smscanner.ui.holo.HoloTheme
import io.github.syedmsidsm.smscanner.work.TrashPurgeWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.ceil

private val BinAmber = Color(0xFFF0A020)
private val BinRed = Color(0xFFFF6B6B)

/**
 * Recycle bin screen (07 Everyday boards 7–8, SPEC Block 7 step 6).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RecycleBinScreen(
    documentRepository: DocumentRepository,
    fileStore: FileStore,
    onBack: () -> Unit,
    onOpenDocument: (docId: String) -> Unit,
) {
    val c = HoloTheme.colors
    val scope = rememberCoroutineScope()
    val trashed by documentRepository.observeTrashDocuments().collectAsState(initial = emptyList())

    var isSelectMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showEmptyConfirm by remember { mutableStateOf(false) }
    var showDeleteSelectedConfirm by remember { mutableStateOf(false) }

    val coverCache = remember { mutableStateMapOf<String, Bitmap>() }
    LaunchedEffect(trashed) {
        for (d in trashed) {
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

    BackHandler {
        if (isSelectMode) {
            isSelectMode = false
            selectedIds = emptySet()
        } else {
            onBack()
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
            // 56 dp Holo action bar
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
                        .clickable(role = Role.Button) {
                            if (isSelectMode) {
                                isSelectMode = false
                                selectedIds = emptySet()
                            } else {
                                onBack()
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText(
                        text = "←",
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 22.sp, color = c.textStrong),
                    )
                }
                BasicText(
                    text = if (isSelectMode) {
                        stringResource(R.string.doc_selected_count, selectedIds.size)
                    } else {
                        stringResource(R.string.bin_title)
                    },
                    modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
                    style = TextStyle(
                        fontFamily = HoloFonts.Roboto,
                        fontWeight = FontWeight.Light,
                        fontSize = 20.sp,
                        color = c.textStrong,
                    ),
                )
                if (!isSelectMode && trashed.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .height(44.dp)
                            .clickable(role = Role.Button) { showEmptyConfirm = true }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        BasicText(
                            text = stringResource(R.string.bin_empty_btn),
                            style = TextStyle(
                                fontFamily = HoloFonts.Roboto,
                                fontWeight = FontWeight.Medium,
                                fontSize = 13.sp,
                                letterSpacing = 0.6.sp,
                                color = BinRed,
                            ),
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isSelectMode) 2.dp else 1.dp)
                    .background(if (isSelectMode) c.accent else c.actionBarEdge),
            )

            if (trashed.isEmpty()) {
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    BasicText(
                        text = stringResource(R.string.bin_empty_state),
                        style = TextStyle(
                            fontFamily = HoloFonts.Roboto,
                            fontWeight = FontWeight.Light,
                            fontSize = 22.sp,
                            color = c.text,
                        ),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    BasicText(
                        text = stringResource(R.string.bin_empty_sub),
                        style = TextStyle(
                            fontFamily = HoloFonts.Roboto,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            textAlign = TextAlign.Center,
                            color = c.secondaryText,
                        ),
                    )
                }
            } else {
                val now = System.currentTimeMillis()
                LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    items(trashed, key = { it.id }) { doc ->
                        val isSelected = doc.id in selectedIds
                        val coverBmp = doc.coverPageId?.let { coverCache["${doc.id}_$it"] }
                        val deletedAt = doc.deletedAt ?: now
                        val remainingMs = (deletedAt + TrashPurgeWorker.RETENTION_MS - now).coerceAtLeast(0L)
                        val daysLeft = ceil(remainingMs / (24.0 * 60.0 * 60.0 * 1000.0)).toInt().coerceIn(1, 30)
                        val daysStr = if (daysLeft == 1) {
                            stringResource(R.string.bin_days_left_one)
                        } else {
                            stringResource(R.string.bin_days_left_many, daysLeft)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (isSelected) Color(0x2233D69B) else Color.Transparent)
                                .combinedClickable(
                                    onClick = {
                                        if (isSelectMode) {
                                            selectedIds = if (isSelected) selectedIds - doc.id else selectedIds + doc.id
                                        } else {
                                            onOpenDocument(doc.id)
                                        }
                                    },
                                    onLongClick = {
                                        isSelectMode = true
                                        selectedIds = selectedIds + doc.id
                                    },
                                )
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (isSelectMode) {
                                HoloCheckbox(
                                    checked = isSelected,
                                    onCheckedChange = { checked ->
                                        selectedIds = if (checked) selectedIds + doc.id else selectedIds - doc.id
                                    },
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                            }
                            Box(
                                modifier = Modifier
                                    .size(width = 44.dp, height = 58.dp)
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
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                BasicText(
                                    text = doc.name,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.5.sp, color = c.textStrong),
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                BasicText(
                                    text = daysStr,
                                    style = TextStyle(
                                        fontFamily = HoloFonts.Roboto,
                                        fontSize = 12.5.sp,
                                        color = if (daysLeft <= 3) BinAmber else c.secondaryText,
                                    ),
                                )
                            }
                            if (!isSelectMode) {
                                Box(
                                    modifier = Modifier
                                        .height(36.dp)
                                        .clickable(role = Role.Button) {
                                            scope.launch { documentRepository.restoreFromRecycleBin(setOf(doc.id)) }
                                        }
                                        .padding(horizontal = 10.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    BasicText(
                                        text = stringResource(R.string.bin_restore),
                                        style = TextStyle(
                                            fontFamily = HoloFonts.Roboto,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 12.5.sp,
                                            letterSpacing = 0.6.sp,
                                            color = c.accent,
                                        ),
                                    )
                                }
                            }
                        }
                        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF222222)))
                    }
                }
            }

            if (isSelectMode) {
                val hasSel = selectedIds.isNotEmpty()
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.actionBarEdge))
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
                            .clickable(enabled = hasSel, role = Role.Button) {
                                val ids = selectedIds
                                isSelectMode = false
                                selectedIds = emptySet()
                                scope.launch { documentRepository.restoreFromRecycleBin(ids) }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        BasicText(
                            text = stringResource(R.string.bin_restore),
                            style = TextStyle(
                                fontFamily = HoloFonts.Roboto,
                                fontWeight = FontWeight.Medium,
                                fontSize = 13.sp,
                                letterSpacing = 0.7.sp,
                                color = if (hasSel) c.accent else Color(0xFF666666),
                            ),
                        )
                    }
                    Box(modifier = Modifier.width(1.dp).height(26.dp).background(Color(0xFF3A3A3A)))
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable(enabled = hasSel, role = Role.Button) { showDeleteSelectedConfirm = true },
                        contentAlignment = Alignment.Center,
                    ) {
                        BasicText(
                            text = stringResource(R.string.bin_delete_forever),
                            style = TextStyle(
                                fontFamily = HoloFonts.Roboto,
                                fontWeight = FontWeight.Medium,
                                fontSize = 13.sp,
                                letterSpacing = 0.7.sp,
                                color = if (hasSel) BinRed else Color(0xFF666666),
                            ),
                        )
                    }
                }
            }
        }

        if (showEmptyConfirm) {
            HoloDialog(
                title = stringResource(R.string.bin_empty_dialog_title),
                onDismissRequest = { showEmptyConfirm = false },
                negativeText = stringResource(R.string.dialog_cancel),
                onNegative = { showEmptyConfirm = false },
                positiveText = stringResource(R.string.bin_delete_forever),
                onPositive = {
                    showEmptyConfirm = false
                    scope.launch { documentRepository.emptyRecycleBin() }
                },
            ) {
                BasicText(
                    text = stringResource(R.string.bin_empty_dialog_body, trashed.size),
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.sp, lineHeight = 22.sp, color = c.text),
                )
            }
        }

        if (showDeleteSelectedConfirm) {
            val count = selectedIds.size
            HoloDialog(
                title = stringResource(R.string.bin_delete_selected_title),
                onDismissRequest = { showDeleteSelectedConfirm = false },
                negativeText = stringResource(R.string.dialog_cancel),
                onNegative = { showDeleteSelectedConfirm = false },
                positiveText = stringResource(R.string.bin_delete_forever),
                onPositive = {
                    val ids = selectedIds
                    showDeleteSelectedConfirm = false
                    isSelectMode = false
                    selectedIds = emptySet()
                    scope.launch { documentRepository.deleteDocumentsForever(ids) }
                },
            ) {
                BasicText(
                    text = stringResource(R.string.bin_delete_selected_body, count),
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.sp, lineHeight = 22.sp, color = c.text),
                )
            }
        }
    }
}
