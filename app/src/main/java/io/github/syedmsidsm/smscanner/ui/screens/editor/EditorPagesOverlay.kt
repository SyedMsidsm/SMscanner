package io.github.syedmsidsm.smscanner.ui.screens.editor

import android.graphics.Bitmap
import android.os.SystemClock
import android.widget.Toast
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import io.github.syedmsidsm.smscanner.R
import io.github.syedmsidsm.smscanner.data.db.PageEntity
import io.github.syedmsidsm.smscanner.data.files.FileStore
import io.github.syedmsidsm.smscanner.data.repo.DocumentRepository
import io.github.syedmsidsm.smscanner.domain.editor.PageListOps
import io.github.syedmsidsm.smscanner.domain.imaging.RenderPipeline
import io.github.syedmsidsm.smscanner.domain.scan.ImageOrientation
import io.github.syedmsidsm.smscanner.ui.holo.HoloDialog
import io.github.syedmsidsm.smscanner.ui.holo.HoloFonts
import io.github.syedmsidsm.smscanner.ui.holo.HoloTheme
import io.github.syedmsidsm.smscanner.ui.holo.SMscannerLogo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private val PagesGreen = Color(0xFF33D69B)
private val PagesBg = Color(0xFF0C0C0C)
private val PagesBarBg = Color(0xFF1C1C1C)
private val PagesBorder = Color(0xFF2A2A2A)

/**
 * Block 15.2 Pages view (Page editor board 4):
 * 3-column grid, multi-select, smooth finger-anchored drag-to-reorder, "+ Add pages" tile,
 * and bottom bar ROTATE · DUPLICATE · EXTRACT · DELETE, all undoable.
 */
@Composable
fun EditorPagesOverlay(
    docId: String,
    docName: String,
    drafts: List<DocumentRepository.PageEditorDraft>,
    dbPagesById: Map<String, PageEntity>,
    fileStore: FileStore,
    documentRepository: DocumentRepository,
    canUndo: Boolean,
    onUndo: () -> Unit,
    onCommitDrafts: (List<DocumentRepository.PageEditorDraft>) -> Unit,
    onAddPages: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var localOrder by remember(drafts) { mutableStateOf(drafts) }
    var draggingId by remember { mutableStateOf<String?>(null) }
    var dragAnchorX by remember { mutableFloatStateOf(0f) }
    var dragAnchorY by remember { mutableFloatStateOf(0f) }
    var dragItemW by remember { mutableFloatStateOf(0f) }
    var dragItemH by remember { mutableFloatStateOf(0f) }
    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    var showExtractDialog by remember { mutableStateOf(false) }
    var extractNameInput by remember { mutableStateOf("") }
    var isExtracting by remember { mutableStateOf(false) }

    val gridState = rememberLazyGridState()
    val thumbCache = remember { mutableStateMapOf<String, Pair<String, Bitmap>>() }

    LaunchedEffect(localOrder, dbPagesById) {
        for (d in localOrder) {
            val dbP = dbPagesById[d.pageId] ?: dbPagesById[d.sourcePageId]
            val srcFile = when {
                d.croppedPreviewPath != null && File(d.croppedPreviewPath).exists() -> File(d.croppedPreviewPath)
                d.retakeFilePath != null && File(d.retakeFilePath).exists() -> File(d.retakeFilePath)
                dbP != null -> fileStore.resolve(dbP.thumbPath).takeIf { it.exists() } ?: fileStore.resolve(dbP.sourcePath)
                else -> null
            } ?: continue
            if (!srcFile.exists()) continue
            val key = "${srcFile.absolutePath}|${srcFile.lastModified()}|${d.rotation}|${d.filter}"
            if (thumbCache[d.pageId]?.first == key) continue
            val bmp = withContext(Dispatchers.Default) {
                val decoded = ImageOrientation.decodeThumbnail(srcFile, maxSidePx = 320) ?: return@withContext null
                if (d.rotation % 360 == 0) decoded else {
                    val rot = RenderPipeline.rotateBitmap(decoded, d.rotation)
                    if (rot !== decoded) decoded.recycle()
                    rot
                }
            }
            if (bmp != null) thumbCache[d.pageId] = key to bmp
        }
    }

    val keepOneMsg = stringResource(R.string.editor_pages_keep_one)
    val defaultExtractName = stringResource(R.string.editor_extract_default_name, docName.ifBlank { "Document" })
    val resources = androidx.compose.ui.platform.LocalResources.current
    val hasSel = selectedIds.isNotEmpty()
    val canDelete = hasSel && selectedIds.size < localOrder.size

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PagesBg),
    ) {
        // ── Top bar (Board 4) ─────────────────────────────────────────────────
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .background(PagesBarBg)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .height(48.dp)
                    .clickable(role = Role.Button, onClick = onBack)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicText("‹", style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 24.sp, color = Color.White))
                Spacer(modifier = Modifier.width(4.dp))
                SMscannerLogo(modifier = Modifier.size(30.dp).clip(RoundedCornerShape(6.dp)))
            }
            Spacer(modifier = Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
                BasicText(
                    text = stringResource(R.string.editor_pages_title),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Light, fontSize = 19.sp, color = Color.White),
                )
                val subtitle = if (hasSel) {
                    stringResource(R.string.editor_pages_selected, selectedIds.size, localOrder.size)
                } else {
                    stringResource(R.string.editor_pages_total, localOrder.size)
                }
                BasicText(
                    text = subtitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.sp, color = Color(0xFFA8A8A8)),
                )
            }
            val undoCd = stringResource(R.string.editor_undo)
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .semantics { contentDescription = undoCd }
                    .clickable(enabled = canUndo, role = Role.Button) {
                        selectedIds = emptySet()
                        onUndo()
                    },
                contentAlignment = Alignment.Center,
            ) {
                PagesUndoIcon(tint = if (canUndo) Color.White else Color(0xFF555555))
            }
        }
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(PagesBorder))

        // ── Hint line (Board 4) ───────────────────────────────────────────────
        BasicText(
            text = stringResource(R.string.editor_pages_hint),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 11.dp),
            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, lineHeight = 18.sp, color = Color(0xFFA8A8A8)),
        )
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF222222)))

        // ── 3-column grid with finger-anchored smooth drag-to-reorder ─────────
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            state = gridState,
            userScrollEnabled = draggingId == null,
            contentPadding = PaddingValues(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(Unit) {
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
                                item.index in localOrder.indices &&
                                    px >= item.offset.x && px <= item.offset.x + item.size.width &&
                                    py >= item.offset.y && py <= item.offset.y + item.size.height
                            }
                            if (hit != null) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                draggingId = localOrder[hit.index].pageId
                                dragAnchorX = hit.offset.x.toFloat()
                                dragAnchorY = hit.offset.y.toFloat()
                                dragItemW = hit.size.width.toFloat()
                                dragItemH = hit.size.height.toFloat()
                                dragOffsetX = 0f
                                dragOffsetY = 0f
                            }
                        },
                        onDrag = { change, dragAmount ->
                            val activeId = draggingId ?: return@detectDragGesturesAfterLongPress
                            change.consume()
                            dragOffsetX += dragAmount.x
                            dragOffsetY += dragAmount.y
                            val now = SystemClock.uptimeMillis()
                            if (now - lastSwapAtMs < 100L) return@detectDragGesturesAfterLongPress
                            val curIdx = localOrder.indexOfFirst { it.pageId == activeId }
                            if (curIdx == -1) return@detectDragGesturesAfterLongPress
                            val cx = dragAnchorX + dragOffsetX + dragItemW * 0.5f
                            val cy = dragAnchorY + dragOffsetY + dragItemH * 0.5f
                            val target = gridState.layoutInfo.visibleItemsInfo.firstOrNull { item ->
                                if (item.index !in localOrder.indices || item.index == curIdx) return@firstOrNull false
                                val mx = item.size.width * 0.14f
                                val my = item.size.height * 0.14f
                                cx >= item.offset.x + mx && cx <= item.offset.x + item.size.width - mx &&
                                    cy >= item.offset.y + my && cy <= item.offset.y + item.size.height - my
                            }
                            if (target != null) {
                                movedDuringDrag = true
                                lastSwapAtMs = now
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                localOrder = PageListOps.reorder(localOrder, curIdx, target.index)
                            }
                        },
                        onDragEnd = {
                            draggingId = null
                            dragOffsetX = 0f
                            dragOffsetY = 0f
                            if (movedDuringDrag) {
                                onCommitDrafts(localOrder)
                            }
                        },
                        onDragCancel = {
                            draggingId = null
                            dragOffsetX = 0f
                            dragOffsetY = 0f
                            if (movedDuringDrag) {
                                onCommitDrafts(localOrder)
                            } else {
                                localOrder = drafts
                            }
                        },
                    )
                },
        ) {
            itemsIndexed(localOrder, key = { _, d -> d.pageId }) { idx, draft ->
                val isDragging = draggingId == draft.pageId
                val isSelected = draft.pageId in selectedIds
                val bmp = thumbCache[draft.pageId]?.second
                val dragScale by animateFloatAsState(
                    targetValue = if (isDragging) 1.07f else 1f,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "pagesDragScale",
                )

                Column(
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
                                val slot = gridState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == draft.pageId }
                                val sx = slot?.offset?.x?.toFloat() ?: dragAnchorX
                                val sy = slot?.offset?.y?.toFloat() ?: dragAnchorY
                                translationX = (dragAnchorX + dragOffsetX) - sx
                                translationY = (dragAnchorY + dragOffsetY) - sy
                                shadowElevation = 18f
                                alpha = 0.95f
                            }
                            scaleX = dragScale
                            scaleY = dragScale
                        }
                        .clickable(role = Role.Checkbox) {
                            selectedIds = if (isSelected) selectedIds - draft.pageId else selectedIds + draft.pageId
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(0.72f),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.White)
                                .border(
                                    width = if (isSelected || isDragging) 3.dp else 1.dp,
                                    color = if (isSelected || isDragging) PagesGreen else Color(0xFF3A3A3A),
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
                        }
                        if (isSelected) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = 4.dp, y = (-4).dp)
                                    .size(22.dp)
                                    .background(PagesGreen),
                                contentAlignment = Alignment.Center,
                            ) {
                                BasicText(
                                    text = "✓",
                                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFF06281C)),
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    BasicText(
                        text = "${idx + 1}",
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, color = Color(0xFFE6E6E6)),
                    )
                }
            }

            // Dashed "+ Add pages" tile (Board 4)
            item(key = "add_pages_tile") {
                Column(
                    modifier = Modifier.clickable(role = Role.Button, onClick = onAddPages),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(0.72f),
                        contentAlignment = Alignment.Center,
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawRect(
                                color = Color(0xFF6A6A6A),
                                style = Stroke(
                                    width = 1.5.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f)),
                                ),
                            )
                        }
                        BasicText("+", style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Light, fontSize = 32.sp, color = PagesGreen))
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    BasicText(
                        text = stringResource(R.string.editor_pages_add),
                        maxLines = 1,
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.5.sp, color = Color(0xFFE6E6E6)),
                    )
                }
            }
        }

        // ── Bottom bar: ROTATE · DUPLICATE · EXTRACT · DELETE (Board 4) ───────
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(PagesBorder))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(70.dp)
                .background(PagesBarBg),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PagesBottomBtn(
                label = stringResource(R.string.editor_tool_rotate),
                enabled = hasSel,
                modifier = Modifier.weight(1f),
                icon = { PagesRotateIcon(it) },
            ) {
                val updated = PageListOps.rotateSelected(localOrder, selectedIds)
                localOrder = updated
                onCommitDrafts(updated)
            }
            PagesBottomBtn(
                label = stringResource(R.string.editor_pages_duplicate),
                enabled = hasSel,
                modifier = Modifier.weight(1f),
                icon = { PagesDuplicateIcon(it) },
            ) {
                val updated = PageListOps.duplicateSelected(localOrder, selectedIds)
                localOrder = updated
                selectedIds = emptySet()
                onCommitDrafts(updated)
            }
            PagesBottomBtn(
                label = stringResource(R.string.editor_pages_extract),
                enabled = hasSel && !isExtracting,
                modifier = Modifier.weight(1f),
                icon = { PagesExtractIcon(it) },
            ) {
                extractNameInput = defaultExtractName
                showExtractDialog = true
            }
            PagesBottomBtn(
                label = stringResource(R.string.editor_pages_delete),
                enabled = hasSel,
                modifier = Modifier.weight(1f),
                icon = { PagesDeleteIcon(it) },
            ) {
                if (!canDelete) {
                    Toast.makeText(context, keepOneMsg, Toast.LENGTH_SHORT).show()
                } else {
                    val updated = PageListOps.deleteSelected(localOrder, selectedIds)
                    localOrder = updated
                    selectedIds = emptySet()
                    onCommitDrafts(updated)
                }
            }
        }
    }

    if (showExtractDialog) {
        val c = HoloTheme.colors
        HoloDialog(
            title = stringResource(R.string.editor_extract_title),
            onDismissRequest = { if (!isExtracting) showExtractDialog = false },
            negativeText = stringResource(R.string.dialog_cancel),
            onNegative = { if (!isExtracting) showExtractDialog = false },
            positiveText = stringResource(R.string.editor_pages_extract),
            onPositive = {
                if (isExtracting) return@HoloDialog
                val chosen = localOrder.filter { it.pageId in selectedIds }
                val targetName = extractNameInput.trim().ifBlank { defaultExtractName }
                isExtracting = true
                showExtractDialog = false
                scope.launch {
                    val newId = documentRepository.extractPagesToNewDocument(docId, chosen, targetName)
                    isExtracting = false
                    if (newId != null) {
                        selectedIds = emptySet()
                        Toast.makeText(
                            context,
                            resources.getString(R.string.editor_extract_done, chosen.size, targetName),
                            Toast.LENGTH_LONG,
                        ).show()
                    }
                }
            },
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp)
                    .border(1.dp, c.accent)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                BasicTextField(
                    value = extractNameInput,
                    onValueChange = { extractNameInput = it },
                    singleLine = true,
                    cursorBrush = SolidColor(c.accent),
                    textStyle = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.sp, color = c.textStrong),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun PagesBottomBtn(
    label: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    icon: @Composable (Color) -> Unit,
    onClick: () -> Unit,
) {
    val tint = if (enabled) Color.White else Color(0xFF5A5A5A)
    Column(
        modifier = modifier
            .fillMaxHeight()
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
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
}

@Composable
private fun PagesUndoIcon(tint: Color) {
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
private fun PagesRotateIcon(tint: Color) {
    Canvas(modifier = Modifier.size(23.dp)) {
        val w = size.width; val h = size.height; val sw = 1.9.dp.toPx()
        drawArc(tint, 0f, 310f, false, Offset(w * 0.18f, h * 0.18f), Size(w * 0.64f, h * 0.64f), style = Stroke(sw, cap = StrokeCap.Round))
        val p = Path().apply {
            moveTo(w * 0.80f, h * 0.14f); lineTo(w * 0.80f, h * 0.34f); lineTo(w * 0.60f, h * 0.34f)
        }
        drawPath(p, tint, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun PagesDuplicateIcon(tint: Color) {
    Canvas(modifier = Modifier.size(23.dp)) {
        val w = size.width; val h = size.height; val sw = 1.8.dp.toPx()
        drawRect(tint, Offset(w * 0.34f, h * 0.34f), Size(w * 0.50f, h * 0.54f), style = Stroke(sw))
        val p = Path().apply {
            moveTo(w * 0.66f, h * 0.34f); lineTo(w * 0.66f, h * 0.14f)
            lineTo(w * 0.18f, h * 0.14f); lineTo(w * 0.18f, h * 0.70f); lineTo(w * 0.34f, h * 0.70f)
        }
        drawPath(p, tint, style = Stroke(sw))
    }
}

@Composable
private fun PagesExtractIcon(tint: Color) {
    Canvas(modifier = Modifier.size(23.dp)) {
        val w = size.width; val h = size.height; val sw = 1.8.dp.toPx()
        val p = Path().apply {
            moveTo(w * 0.54f, h * 0.14f); lineTo(w * 0.20f, h * 0.14f); lineTo(w * 0.20f, h * 0.86f)
            lineTo(w * 0.70f, h * 0.86f); lineTo(w * 0.70f, h * 0.70f)
            moveTo(w * 0.42f, h * 0.56f); lineTo(w * 0.88f, h * 0.56f)
            moveTo(w * 0.74f, h * 0.43f); lineTo(w * 0.88f, h * 0.56f); lineTo(w * 0.74f, h * 0.69f)
        }
        drawPath(p, tint, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun PagesDeleteIcon(tint: Color) {
    Canvas(modifier = Modifier.size(23.dp)) {
        val w = size.width; val h = size.height; val sw = 1.8.dp.toPx()
        val p = Path().apply {
            moveTo(w * 0.18f, h * 0.28f); lineTo(w * 0.82f, h * 0.28f)
            moveTo(w * 0.38f, h * 0.28f); lineTo(w * 0.38f, h * 0.17f); lineTo(w * 0.62f, h * 0.17f); lineTo(w * 0.62f, h * 0.28f)
            moveTo(w * 0.26f, h * 0.28f); lineTo(w * 0.30f, h * 0.86f); lineTo(w * 0.70f, h * 0.86f); lineTo(w * 0.74f, h * 0.28f)
            moveTo(w * 0.42f, h * 0.44f); lineTo(w * 0.42f, h * 0.70f)
            moveTo(w * 0.58f, h * 0.44f); lineTo(w * 0.58f, h * 0.70f)
        }
        drawPath(p, tint, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
