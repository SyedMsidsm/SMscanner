package io.github.syedmsidsm.smscanner.ui.screens.tools

import android.graphics.Bitmap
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import io.github.syedmsidsm.smscanner.R
import io.github.syedmsidsm.smscanner.domain.tools.OrganizeOps
import io.github.syedmsidsm.smscanner.domain.tools.ToolCatalog
import io.github.syedmsidsm.smscanner.domain.viewer.IncomingFileValidator
import io.github.syedmsidsm.smscanner.ui.holo.HoloCheckbox
import io.github.syedmsidsm.smscanner.ui.holo.HoloDialog
import io.github.syedmsidsm.smscanner.ui.holo.HoloFonts
import io.github.syedmsidsm.smscanner.ui.holo.HoloTheme

private val OrgGreen = Color(0xFF33D69B)
private val OrgDanger = Color(0xFFFF4444)

private enum class SplitMode { RANGES, EVERY_N, EVERY_PAGE }

enum class OrganizeGridMode { REMOVE, EXTRACT, ORGANIZE }

/**
 * Board 1 (08 Tool screens): Split PDF screen (SPEC Block 18.1).
 */
@Composable
fun SplitToolScreen(
    docName: String,
    pageCount: Int,
    sizeBytes: Long,
    showKeepOriginal: Boolean,
    onBack: () -> Unit,
    onChangeDoc: () -> Unit,
    onRunSplit: (parts: List<OrganizeOps.PageRangePart>, keepOriginal: Boolean) -> Unit,
) {
    val c = HoloTheme.colors
    val defaultRanges = remember(pageCount) {
        if (pageCount >= 2) {
            val mid = (pageCount / 2).coerceAtLeast(1)
            "1-$mid, ${mid + 1}-$pageCount"
        } else {
            "1"
        }
    }
    var mode by remember { mutableStateOf(SplitMode.RANGES) }
    var rangesText by remember(pageCount) { mutableStateOf(defaultRanges) }
    var everyNText by remember { mutableStateOf("2") }
    var keepOriginal by remember { mutableStateOf(true) }

    val plan = remember(mode, rangesText, everyNText, pageCount) {
        when (mode) {
            SplitMode.RANGES -> OrganizeOps.parseSplitRanges(rangesText, pageCount)
            SplitMode.EVERY_N -> OrganizeOps.buildEveryNPlan(everyNText.trim().toIntOrNull() ?: 0, pageCount)
            SplitMode.EVERY_PAGE -> OrganizeOps.buildEveryPagePlan(pageCount)
        }
    }
    val validParts = (plan as? OrganizeOps.SplitPlanResult.Valid)?.parts.orEmpty()
    val isInvalid = plan is OrganizeOps.SplitPlanResult.Invalid

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.page)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        OrgTopBar(title = stringResource(R.string.org_split_title), onBack = onBack)

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            OrgDocumentCard(
                docName = docName,
                pageCount = pageCount,
                sizeBytes = sizeBytes,
                onChangeDoc = onChangeDoc,
            )

            // SPLIT section
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                OrgSectionHeader(stringResource(R.string.org_split_section))
                Spacer(modifier = Modifier.height(6.dp))

                OrgRadioRow(
                    label = stringResource(R.string.org_split_by_ranges),
                    selected = mode == SplitMode.RANGES,
                    onClick = { mode = SplitMode.RANGES },
                )
                if (mode == SplitMode.RANGES) {
                    Column(modifier = Modifier.padding(top = 6.dp, bottom = 10.dp)) {
                        BasicText(
                            text = stringResource(R.string.org_split_ranges_label),
                            style = TextStyle(
                                fontFamily = HoloFonts.Roboto,
                                fontSize = 12.sp,
                                color = if (isInvalid) OrgDanger else OrgGreen,
                            ),
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        BasicTextField(
                            value = rangesText,
                            onValueChange = { rangesText = it },
                            singleLine = true,
                            cursorBrush = SolidColor(if (isInvalid) OrgDanger else OrgGreen),
                            textStyle = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 17.sp, color = c.textStrong),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                                .background(if (isInvalid) OrgDanger else OrgGreen),
                        )
                        if (isInvalid) {
                            Spacer(modifier = Modifier.height(6.dp))
                            BasicText(
                                text = stringResource(R.string.org_split_ranges_error, pageCount),
                                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, color = OrgDanger),
                            )
                        }
                    }
                }
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))

                OrgRadioRow(
                    label = stringResource(R.string.org_split_every_few),
                    selected = mode == SplitMode.EVERY_N,
                    onClick = { mode = SplitMode.EVERY_N },
                )
                if (mode == SplitMode.EVERY_N) {
                    Column(modifier = Modifier.padding(top = 6.dp, bottom = 10.dp)) {
                        BasicText(
                            text = stringResource(R.string.org_split_every_n_label),
                            style = TextStyle(
                                fontFamily = HoloFonts.Roboto,
                                fontSize = 12.sp,
                                color = if (isInvalid) OrgDanger else OrgGreen,
                            ),
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        BasicTextField(
                            value = everyNText,
                            onValueChange = { s -> everyNText = s.filter { it.isDigit() }.take(3) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            cursorBrush = SolidColor(if (isInvalid) OrgDanger else OrgGreen),
                            textStyle = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 17.sp, color = c.textStrong),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                                .background(if (isInvalid) OrgDanger else OrgGreen),
                        )
                        if (isInvalid) {
                            Spacer(modifier = Modifier.height(6.dp))
                            BasicText(
                                text = stringResource(R.string.org_split_ranges_error, pageCount),
                                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, color = OrgDanger),
                            )
                        }
                    }
                }
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))

                OrgRadioRow(
                    label = stringResource(R.string.org_split_every_page),
                    selected = mode == SplitMode.EVERY_PAGE,
                    onClick = { mode = SplitMode.EVERY_PAGE },
                )
            }

            // RESULT preview section
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BasicText(
                        text = stringResource(R.string.org_split_result_section),
                        style = TextStyle(
                            fontFamily = HoloFonts.Roboto,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            color = OrgGreen,
                        ),
                    )
                    BasicText(
                        text = if (validParts.size == 1) {
                            stringResource(R.string.org_split_result_count_one)
                        } else {
                            stringResource(R.string.org_split_result_count_many, validParts.size)
                        },
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, color = c.secondaryText),
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(OrgGreen))

                validParts.take(20).forEachIndexed { idx, part ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .background(OrgGreen),
                            contentAlignment = Alignment.Center,
                        ) {
                            BasicText(
                                text = "${idx + 1}",
                                style = TextStyle(
                                    fontFamily = HoloFonts.Roboto,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF0A0A0A),
                                ),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            BasicText(
                                text = "$docName (${idx + 1})",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.sp, color = c.textStrong),
                            )
                            val countStr = if (part.zeroBasedIndices.size == 1) "1 page" else "${part.zeroBasedIndices.size} pages"
                            BasicText(
                                text = "${part.label} · $countStr",
                                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.sp, color = c.secondaryText),
                            )
                        }
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))
                }
            }

            if (showKeepOriginal) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { keepOriginal = !keepOriginal }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BasicText(
                        text = stringResource(R.string.org_split_keep_original),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, color = c.textStrong),
                        modifier = Modifier.weight(1f),
                    )
                    HoloCheckbox(checked = keepOriginal, onCheckedChange = { keepOriginal = it })
                }
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))
            }
        }

        // Bottom button: ✓ SPLIT INTO N DOCUMENTS
        val canSplit = validParts.isNotEmpty()
        val btnText = if (validParts.size == 1) {
            stringResource(R.string.org_split_action_one)
        } else {
            stringResource(R.string.org_split_action_many, validParts.size)
        }
        OrgBottomActionBar(
            text = btnText,
            enabled = canSplit,
            onClick = { if (canSplit) onRunSplit(validParts, keepOriginal) },
        )
    }
}

/**
 * Shared 3-column page grid for Boards 2 (Remove pages), 3 (Extract pages), and 4 (Organize pages)
 * (SPEC Block 18.2, 18.3, 18.4).
 */
@Composable
fun OrganizeGridToolScreen(
    mode: OrganizeGridMode,
    pageCount: Int,
    thumbsBySourceIndex: Map<Int, Bitmap?>,
    onCancel: () -> Unit,
    onConfirmPlan: (plan: List<OrganizeOps.OrganizePageItem>) -> Unit,
) {
    val c = HoloTheme.colors
    val density = LocalDensity.current
    val cellStepPx = with(density) { 116.dp.toPx() }

    var items by remember(pageCount) { mutableStateOf(OrganizeOps.initialPlan(pageCount)) }
    var selectedUids by remember(pageCount) { mutableStateOf<Set<String>>(emptySet()) }
    var dirty by remember(pageCount) { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var errorNotice by remember { mutableStateOf<String?>(null) }

    // Drag-to-reorder state (Organize mode only)
    var draggingUid by remember { mutableStateOf<String?>(null) }
    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    val needOnePageMsg = stringResource(R.string.org_need_one_page)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.page)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Top bar
        if (mode == OrganizeGridMode.ORGANIZE) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .background(c.actionBar),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .clickable {
                            if (dirty) showDiscardDialog = true else onCancel()
                        },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BasicText(
                        text = "✕  ${stringResource(R.string.viewer_cancel)}",
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = c.textStrong),
                    )
                }
                Box(modifier = Modifier.width(1.dp).height(28.dp).background(c.divider))
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .clickable { onConfirmPlan(items) },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BasicText(
                        text = "✓  ${stringResource(R.string.editor_save_action)}",
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = OrgGreen),
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .background(c.actionBar)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier.size(40.dp).clickable(onClick = onCancel),
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText(
                        text = "✕",
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 20.sp, color = c.textStrong),
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                BasicText(
                    text = stringResource(R.string.org_selected_count, selectedUids.size),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 18.sp, fontWeight = FontWeight.Medium, color = c.textStrong),
                    modifier = Modifier.weight(1f),
                )
                // Select all / deselect all toggle
                Box(
                    modifier = Modifier
                        .clickable {
                            selectedUids = if (selectedUids.size == items.size) emptySet() else items.map { it.uid }.toSet()
                            errorNotice = null
                        }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    BasicText(
                        text = if (selectedUids.size == items.size) "NONE" else "ALL",
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = OrgGreen),
                    )
                }
            }
        }
        Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(OrgGreen))

        // Hint or inline error
        val hint = errorNotice ?: when (mode) {
            OrganizeGridMode.REMOVE -> stringResource(R.string.org_remove_hint)
            OrganizeGridMode.EXTRACT -> stringResource(R.string.org_extract_hint)
            OrganizeGridMode.ORGANIZE -> stringResource(R.string.org_organize_hint)
        }
        BasicText(
            text = hint,
            style = TextStyle(
                fontFamily = HoloFonts.Roboto,
                fontSize = 13.sp,
                color = if (errorNotice != null) OrgDanger else c.secondaryText,
            ),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        )
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))

        // 3-column page grid
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            userScrollEnabled = draggingUid == null,
            contentPadding = PaddingValues(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
            itemsIndexed(items, key = { _, it -> it.uid }) { idx, item ->
                val isSelected = item.uid in selectedUids
                val isDragging = draggingUid == item.uid
                val bmp = item.sourceIndex?.let { thumbsBySourceIndex[it] }

                val dragMod = if (mode == OrganizeGridMode.ORGANIZE) {
                    Modifier.pointerInput(item.uid) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = {
                                draggingUid = item.uid
                                dragOffsetX = 0f
                                dragOffsetY = 0f
                            },
                            onDragEnd = {
                                draggingUid = null
                                dragOffsetX = 0f
                                dragOffsetY = 0f
                            },
                            onDragCancel = {
                                draggingUid = null
                                dragOffsetX = 0f
                                dragOffsetY = 0f
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                dragOffsetX += dragAmount.x
                                dragOffsetY += dragAmount.y
                                val curIdx = items.indexOfFirst { it.uid == item.uid }
                                if (curIdx >= 0) {
                                    val dCol = (dragOffsetX / cellStepPx).toInt()
                                    val dRow = (dragOffsetY / (cellStepPx * 1.3f)).toInt()
                                    val target = (curIdx + dCol + dRow * 3).coerceIn(0, items.lastIndex)
                                    if (target != curIdx) {
                                        items = ToolCatalog.reorderItems(items, curIdx, target)
                                        dirty = true
                                        dragOffsetX = 0f
                                        dragOffsetY = 0f
                                    }
                                }
                            },
                        )
                    }
                } else {
                    Modifier
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .zIndex(if (isDragging) 10f else 0f)
                        .graphicsLayer {
                            translationX = if (isDragging) dragOffsetX else 0f
                            translationY = if (isDragging) dragOffsetY else 0f
                            scaleX = if (isDragging) 1.05f else 1f
                            scaleY = if (isDragging) 1.05f else 1f
                        }
                        .then(dragMod)
                        .clickable {
                            selectedUids = if (isSelected) selectedUids - item.uid else selectedUids + item.uid
                            errorNotice = null
                        },
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(0.72f)
                            .background(Color.White)
                            .border(
                                width = if (isSelected || isDragging) 2.5.dp else 1.dp,
                                color = when {
                                    isSelected -> OrgGreen
                                    isDragging -> Color.White
                                    else -> c.divider
                                },
                            ),
                    ) {
                        if (bmp != null && !item.isBlank) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer { rotationZ = item.extraRotationDeg.toFloat() },
                            )
                        } else if (item.isBlank) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                BasicText(
                                    text = stringResource(R.string.org_organize_blank),
                                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 9.sp, color = Color(0xFF888888)),
                                )
                            }
                        }
                        if (isSelected) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(5.dp)
                                    .size(22.dp)
                                    .background(OrgGreen),
                                contentAlignment = Alignment.Center,
                            ) {
                                BasicText(
                                    text = "✓",
                                    style = TextStyle(
                                        fontFamily = HoloFonts.Roboto,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF0A0A0A),
                                    ),
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(5.dp))
                    BasicText(
                        text = if (isDragging) {
                            stringResource(R.string.org_organize_moving, idx + 1)
                        } else {
                            String.format(java.util.Locale.US, "%02d", idx + 1)
                        },
                        style = TextStyle(
                            fontFamily = HoloFonts.Roboto,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected || isDragging) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) OrgGreen else c.secondaryText,
                        ),
                    )
                }
            }
        }

        // Bottom bar
        when (mode) {
            OrganizeGridMode.REMOVE -> {
                val sel = selectedUids.size
                val label = if (sel == 1) {
                    stringResource(R.string.org_remove_action_one)
                } else {
                    stringResource(R.string.org_remove_action_many, sel)
                }
                OrgBottomActionBar(
                    text = label,
                    enabled = sel > 0,
                    onClick = {
                        val remaining = OrganizeOps.deleteSelected(items, selectedUids)
                        if (remaining == null) {
                            errorNotice = needOnePageMsg
                        } else {
                            onConfirmPlan(remaining)
                        }
                    },
                )
            }
            OrganizeGridMode.EXTRACT -> {
                val sel = selectedUids.size
                val label = if (sel == 1) {
                    stringResource(R.string.org_extract_action_one)
                } else {
                    stringResource(R.string.org_extract_action_many, sel)
                }
                OrgBottomActionBar(
                    text = label,
                    enabled = sel > 0,
                    onClick = {
                        val chosen = items.filter { it.uid in selectedUids }
                        if (chosen.isNotEmpty()) onConfirmPlan(chosen)
                    },
                )
            }
            OrganizeGridMode.ORGANIZE -> {
                val hasSel = selectedUids.isNotEmpty()
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.actionBarEdge))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .background(c.actionBar),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OrgBarItem(
                        label = stringResource(R.string.editor_tool_rotate),
                        enabled = hasSel,
                        modifier = Modifier.weight(1f),
                    ) {
                        items = OrganizeOps.rotateSelected(items, selectedUids, 90)
                        dirty = true
                        errorNotice = null
                    }
                    OrgBarItem(
                        label = stringResource(R.string.org_organize_blank),
                        enabled = true,
                        modifier = Modifier.weight(1f),
                    ) {
                        items = OrganizeOps.insertBlankAfterSelected(items, selectedUids)
                        dirty = true
                        errorNotice = null
                    }
                    OrgBarItem(
                        label = stringResource(R.string.editor_pages_duplicate),
                        enabled = hasSel,
                        modifier = Modifier.weight(1f),
                    ) {
                        items = OrganizeOps.duplicateSelected(items, selectedUids)
                        dirty = true
                        errorNotice = null
                    }
                    OrgBarItem(
                        label = stringResource(R.string.editor_pages_delete),
                        enabled = hasSel,
                        modifier = Modifier.weight(1f),
                    ) {
                        val rem = OrganizeOps.deleteSelected(items, selectedUids)
                        if (rem == null) {
                            errorNotice = needOnePageMsg
                        } else {
                            items = rem
                            selectedUids = emptySet()
                            dirty = true
                            errorNotice = null
                        }
                    }
                }
            }
        }
    }

    if (showDiscardDialog) {
        HoloDialog(
            title = stringResource(R.string.editor_discard_title),
            onDismissRequest = { showDiscardDialog = false },
            negativeText = stringResource(R.string.viewer_cancel),
            onNegative = { showDiscardDialog = false },
            positiveText = stringResource(R.string.editor_discard_action),
            onPositive = {
                showDiscardDialog = false
                onCancel()
            },
        ) {
            BasicText(
                text = stringResource(R.string.editor_discard_body),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.sp, color = c.textStrong),
            )
        }
    }
}

/**
 * Board 5 (08 Tool screens): Rotate pages screen (SPEC Block 18.5).
 */
@Composable
fun RotateToolScreen(
    docName: String,
    pageCount: Int,
    sizeBytes: Long,
    thumbsBySourceIndex: Map<Int, Bitmap?>,
    onBack: () -> Unit,
    onChangeDoc: () -> Unit,
    onRunRotate: (plan: List<OrganizeOps.OrganizePageItem>) -> Unit,
) {
    val c = HoloTheme.colors
    var allPagesMode by remember { mutableStateOf(true) }
    var chosenIndices by remember(pageCount) { mutableStateOf<Set<Int>>(emptySet()) }
    var turnDegrees by remember { mutableIntStateOf(90) } // 270 = Left 90°, 90 = Right 90°, 180 = 180°

    val targetCount = if (allPagesMode) pageCount else chosenIndices.size
    val canRotate = targetCount > 0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.page)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        OrgTopBar(title = stringResource(R.string.org_rotate_title), onBack = onBack)

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            OrgDocumentCard(
                docName = docName,
                pageCount = pageCount,
                sizeBytes = sizeBytes,
                onChangeDoc = onChangeDoc,
            )

            // PAGES section
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                OrgSectionHeader(stringResource(R.string.org_rotate_pages_section))
            }
            Row(modifier = Modifier.fillMaxWidth().height(44.dp)) {
                OrgTabButton(
                    label = stringResource(R.string.org_rotate_all_pages),
                    selected = allPagesMode,
                    modifier = Modifier.weight(1f),
                    onClick = { allPagesMode = true },
                )
                OrgTabButton(
                    label = stringResource(R.string.org_rotate_chosen_pages),
                    selected = !allPagesMode,
                    modifier = Modifier.weight(1f),
                    onClick = { allPagesMode = false },
                )
            }
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))

            // Page preview grid (interactive when CHOSEN PAGES)
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                itemsIndexed((0 until pageCount).toList(), key = { _, i -> i }) { _, idx ->
                    val isTargeted = allPagesMode || idx in chosenIndices
                    val bmp = thumbsBySourceIndex[idx]
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.clickable(enabled = !allPagesMode) {
                            chosenIndices = if (idx in chosenIndices) chosenIndices - idx else chosenIndices + idx
                        },
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(0.72f)
                                .clipToBounds()
                                .background(Color.White)
                                .border(
                                    width = if (isTargeted && !allPagesMode) 2.5.dp else 1.dp,
                                    color = if (isTargeted && !allPagesMode) OrgGreen else c.divider,
                                ),
                        ) {
                            if (bmp != null) {
                                val rotScale = if (isTargeted && (turnDegrees == 90 || turnDegrees == 270)) 0.72f else 1f
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer {
                                            rotationZ = if (isTargeted) turnDegrees.toFloat() else 0f
                                            scaleX = rotScale
                                            scaleY = rotScale
                                        },
                                )
                            }
                            if (!allPagesMode && isTargeted) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .size(20.dp)
                                        .background(OrgGreen),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    BasicText(
                                        text = "✓",
                                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0A0A0A)),
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(4.dp)
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xCC111111)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    BasicText(
                                        text = "↻",
                                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, color = Color.White),
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        BasicText(
                            text = String.format(java.util.Locale.US, "%02d", idx + 1),
                            style = TextStyle(
                                fontFamily = HoloFonts.Roboto,
                                fontSize = 12.sp,
                                color = if (isTargeted && !allPagesMode) OrgGreen else c.secondaryText,
                            ),
                        )
                    }
                }
            }

            // TURN section
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                OrgSectionHeader(stringResource(R.string.org_rotate_turn_section))
            }
            Row(modifier = Modifier.fillMaxWidth().height(46.dp)) {
                OrgTabButton(
                    label = stringResource(R.string.org_rotate_left_90),
                    selected = turnDegrees == 270,
                    modifier = Modifier.weight(1f),
                    onClick = { turnDegrees = 270 },
                )
                OrgTabButton(
                    label = stringResource(R.string.org_rotate_right_90),
                    selected = turnDegrees == 90,
                    modifier = Modifier.weight(1f),
                    onClick = { turnDegrees = 90 },
                )
                OrgTabButton(
                    label = stringResource(R.string.org_rotate_180),
                    selected = turnDegrees == 180,
                    modifier = Modifier.weight(1f),
                    onClick = { turnDegrees = 180 },
                )
            }
        }

        val btnLabel = if (targetCount == 1) {
            stringResource(R.string.org_rotate_action_one)
        } else {
            stringResource(R.string.org_rotate_action_many, targetCount)
        }
        OrgBottomActionBar(
            text = btnLabel,
            enabled = canRotate,
            onClick = {
                val plan = (0 until pageCount).map { idx ->
                    val deg = if (allPagesMode || idx in chosenIndices) turnDegrees else 0
                    OrganizeOps.OrganizePageItem(uid = "rot_$idx", sourceIndex = idx, extraRotationDeg = deg)
                }
                onRunRotate(plan)
            },
        )
    }
}

@Composable
private fun OrgTopBar(title: String, onBack: () -> Unit) {
    val c = HoloTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .background(c.actionBar)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(40.dp).clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            BasicText(
                text = "‹",
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 26.sp, color = c.textStrong),
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        BasicText(
            text = title,
            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 20.sp, color = c.textStrong),
        )
    }
    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.actionBarEdge))
}

@Composable
private fun OrgDocumentCard(
    docName: String,
    pageCount: Int,
    sizeBytes: Long,
    onChangeDoc: () -> Unit,
) {
    val c = HoloTheme.colors
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
        OrgSectionHeader(stringResource(R.string.org_doc_section))
        Spacer(modifier = Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(width = 36.dp, height = 46.dp)
                    .background(Color(0xFFEAEAEA))
                    .border(1.dp, c.divider),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    text = "PDF",
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1A1A1A)),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                BasicText(
                    text = docName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.sp, color = c.textStrong),
                )
                val pagesStr = if (pageCount == 1) "1 page" else "$pageCount pages"
                val sub = if (sizeBytes > 0L) "$pagesStr · ${IncomingFileValidator.formatByteSize(sizeBytes)}" else pagesStr
                BasicText(
                    text = sub,
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.sp, color = c.secondaryText),
                )
            }
            BasicText(
                text = stringResource(R.string.org_change),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = OrgGreen),
                modifier = Modifier.clickable(onClick = onChangeDoc).padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
    }
    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))
}

@Composable
private fun OrgSectionHeader(title: String) {
    BasicText(
        text = title,
        style = TextStyle(
            fontFamily = HoloFonts.Roboto,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            color = OrgGreen,
        ),
    )
    Spacer(modifier = Modifier.height(6.dp))
    Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(OrgGreen))
}

@Composable
private fun OrgRadioRow(label: String, selected: Boolean, onClick: () -> Unit) {
    val c = HoloTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            text = label,
            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, color = c.textStrong),
            modifier = Modifier.weight(1f),
        )
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .border(2.dp, if (selected) OrgGreen else c.secondaryText, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(OrgGreen))
            }
        }
    }
}

@Composable
private fun OrgTabButton(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val c = HoloTheme.colors
    Box(
        modifier = modifier
            .height(44.dp)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = label,
            style = TextStyle(
                fontFamily = HoloFonts.Roboto,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = if (selected) OrgGreen else c.secondaryText,
            ),
        )
        if (selected) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(OrgGreen),
            )
        }
    }
}

@Composable
private fun OrgBarItem(
    label: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val c = HoloTheme.colors
    Box(
        modifier = modifier
            .height(58.dp)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = label,
            maxLines = 1,
            style = TextStyle(
                fontFamily = HoloFonts.Roboto,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (enabled) c.textStrong else c.secondaryText.copy(alpha = 0.45f),
            ),
        )
    }
}

@Composable
private fun OrgBottomActionBar(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val c = HoloTheme.colors
    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.actionBarEdge))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .background(c.actionBar)
            .clickable(enabled = enabled, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            text = "✓",
            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 18.sp, color = if (enabled) OrgGreen else c.secondaryText),
        )
        Spacer(modifier = Modifier.width(10.dp))
        BasicText(
            text = text,
            style = TextStyle(
                fontFamily = HoloFonts.Roboto,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
                color = if (enabled) c.textStrong else c.secondaryText,
            ),
        )
    }
}
