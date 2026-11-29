package io.github.syedmsidsm.smscanner.ui.screens.tools

import android.graphics.BitmapFactory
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.syedmsidsm.smscanner.R
import io.github.syedmsidsm.smscanner.data.db.DocumentEntity
import io.github.syedmsidsm.smscanner.data.files.FileStore
import io.github.syedmsidsm.smscanner.domain.tools.MergeEngine
import io.github.syedmsidsm.smscanner.domain.viewer.IncomingFileValidator
import io.github.syedmsidsm.smscanner.ui.holo.HoloCheckbox
import io.github.syedmsidsm.smscanner.ui.holo.HoloDialog
import io.github.syedmsidsm.smscanner.ui.holo.HoloFonts
import io.github.syedmsidsm.smscanner.ui.holo.HoloTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val ToolGreen = Color(0xFF33D69B)

/**
 * Reusable Board 5: "Choose source" dialog (SPEC Block 17 step 3.1).
 */
@Composable
fun ToolSourceDialog(
    title: String,
    onDismiss: () -> Unit,
    onPickSmscanner: () -> Unit,
    onPickPhonePdfs: () -> Unit,
) {
    val c = HoloTheme.colors
    HoloDialog(
        title = title,
        onDismissRequest = onDismiss,
        negativeText = stringResource(R.string.viewer_cancel),
        onNegative = onDismiss,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onPickSmscanner)
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .background(Color(0xFF141414))
                        .border(1.dp, ToolGreen),
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText(
                        text = "SM",
                        style = TextStyle(
                            fontFamily = HoloFonts.Roboto,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = ToolGreen,
                        ),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    BasicText(
                        text = stringResource(R.string.tools_source_smscanner),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, color = c.textStrong),
                    )
                    BasicText(
                        text = stringResource(R.string.tools_source_smscanner_sub),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.sp, color = c.secondaryText),
                    )
                }
            }
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onPickPhonePdfs)
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .border(1.dp, c.secondaryText),
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText(
                        text = "PDF",
                        style = TextStyle(
                            fontFamily = HoloFonts.Roboto,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = c.textStrong,
                        ),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    BasicText(
                        text = stringResource(R.string.tools_source_phone),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, color = c.textStrong),
                    )
                    BasicText(
                        text = stringResource(R.string.tools_source_phone_sub),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.sp, color = c.secondaryText),
                    )
                }
            }
        }
    }
}

/**
 * Reusable Board 6: Pick SMscanner documents in tap order with green order badges (SPEC Block 17 step 3.2).
 */
@Composable
fun ToolPickDocsScreen(
    docs: List<DocumentEntity>,
    coverThumbPaths: Map<String, String>,
    fileStore: FileStore,
    selectedOrderedIds: List<String>,
    minSelection: Int,
    singlePick: Boolean = false,
    onToggleDoc: (String) -> Unit,
    onCancel: () -> Unit,
    onNext: () -> Unit,
) {
    val c = HoloTheme.colors
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }
    val selectedDocs = remember(docs, selectedOrderedIds) {
        val byId = docs.associateBy { it.id }
        selectedOrderedIds.mapNotNull { byId[it] }
    }
    val totalPages = selectedDocs.sumOf { it.pageCount }
    val canProceed = selectedOrderedIds.size >= minSelection

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.page)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Split top bar: ✕ CANCEL | ✓ NEXT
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
                    .clickable(onClick = onCancel),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicText(
                    text = "✕  ${stringResource(R.string.viewer_cancel)}",
                    style = TextStyle(
                        fontFamily = HoloFonts.Roboto,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = c.textStrong,
                    ),
                )
            }
            if (!singlePick) {
                Box(modifier = Modifier.width(1.dp).height(28.dp).background(c.divider))
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .clickable(enabled = canProceed, onClick = onNext),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BasicText(
                        text = "✓  ${stringResource(R.string.tools_pick_next)}",
                        style = TextStyle(
                            fontFamily = HoloFonts.Roboto,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (canProceed) ToolGreen else c.secondaryText,
                        ),
                    )
                }
            }
        }
        Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(ToolGreen))

        // Summary bar
        BasicText(
            text = if (singlePick) {
                stringResource(R.string.tools_pick_summary_single)
            } else {
                stringResource(R.string.tools_pick_summary_multi, selectedOrderedIds.size, totalPages)
            },
            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, color = c.secondaryText),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        )
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))

        if (docs.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                BasicText(
                    text = stringResource(R.string.tools_pick_empty),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.sp, color = c.secondaryText),
                )
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(docs, key = { it.id }) { doc ->
                    val orderIdx = selectedOrderedIds.indexOf(doc.id)
                    val isSelected = orderIdx >= 0
                    val thumbPath = coverThumbPaths[doc.id]
                    val thumbBmp = remember(thumbPath) {
                        thumbPath?.let { path ->
                            runCatching { BitmapFactory.decodeFile(fileStore.resolve(path).absolutePath) }.getOrNull()
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (isSelected) Color(0xFF13261F) else Color.Transparent)
                            .clickable { onToggleDoc(doc.id) }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(modifier = Modifier.size(width = 44.dp, height = 56.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color(0xFFEAEAEA))
                                    .border(1.dp, c.divider),
                            ) {
                                if (thumbBmp != null) {
                                    Image(
                                        bitmap = thumbBmp.asImageBitmap(),
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                            if (isSelected && !singlePick) {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .background(ToolGreen)
                                        .align(Alignment.TopStart),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    BasicText(
                                        text = "${orderIdx + 1}",
                                        style = TextStyle(
                                            fontFamily = HoloFonts.Roboto,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF0A0A0A),
                                        ),
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            BasicText(
                                text = doc.name,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, color = c.textStrong),
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            val dateStr = dateFmt.format(Date(doc.updatedAt))
                            val pagesLabel = if (doc.pageCount == 1) "1 page" else "${doc.pageCount} pages"
                            BasicText(
                                text = "$dateStr · $pagesLabel",
                                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, color = c.secondaryText),
                            )
                        }

                        if (!singlePick) {
                            HoloCheckbox(
                                checked = isSelected,
                                onCheckedChange = { onToggleDoc(doc.id) },
                            )
                        }
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))
                }
            }
        }
    }
}

/**
 * Reusable Board 8: Progress dialog with CANCEL (SPEC Block 17 step 3.4).
 */
@Composable
fun ToolProgressDialog(
    title: String,
    donePages: Int,
    totalPages: Int,
    onCancel: () -> Unit,
) {
    val c = HoloTheme.colors
    val safeTotal = totalPages.coerceAtLeast(1)
    val clampedDone = donePages.coerceIn(0, safeTotal)
    val frac = clampedDone.toFloat() / safeTotal.toFloat()
    val pct = (frac * 100f).toInt().coerceIn(0, 100)

    HoloDialog(
        title = title,
        onDismissRequest = onCancel,
        negativeText = stringResource(R.string.viewer_cancel),
        onNegative = onCancel,
    ) {
        BasicText(
            text = stringResource(R.string.tools_progress_page, clampedDone.coerceAtLeast(1), safeTotal),
            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.sp, color = c.textStrong),
        )
        Spacer(modifier = Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .background(Color(0xFF3A3A3A)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(frac.coerceAtLeast(0.02f))
                    .height(4.dp)
                    .background(ToolGreen),
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            BasicText(
                text = "$pct%",
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, color = c.secondaryText),
            )
            BasicText(
                text = "$clampedDone/$safeTotal",
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, color = c.secondaryText),
            )
        }
    }
}

/**
 * Reusable Board 9: Done dialog with SHARE | OPEN (and optional ADD TO SMSCANNER for phone PDFs).
 */
@Composable
fun ToolDoneDialog(
    title: String,
    result: MergeEngine.MergeResult,
    onDismiss: () -> Unit,
    onShare: () -> Unit,
    onOpen: () -> Unit,
    onAddPhoneResultToDocs: (() -> Unit)? = null,
) {
    val c = HoloTheme.colors
    val sizeStr = IncomingFileValidator.formatByteSize(result.sizeBytes)
    HoloDialog(
        title = title,
        onDismissRequest = onDismiss,
        negativeText = stringResource(R.string.tools_done_share),
        onNegative = onShare,
        positiveText = stringResource(R.string.tools_done_open),
        onPositive = onOpen,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(width = 40.dp, height = 50.dp)
                    .background(Color(0xFFEAEAEA))
                    .border(1.dp, c.divider),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    text = "PDF",
                    style = TextStyle(
                        fontFamily = HoloFonts.Roboto,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1A1A1A),
                    ),
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                BasicText(
                    text = result.outputName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(
                        fontFamily = HoloFonts.Roboto,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        color = c.textStrong,
                    ),
                )
                Spacer(modifier = Modifier.height(3.dp))
                BasicText(
                    text = if (result.savedInDocs) {
                        stringResource(R.string.tools_done_sub_docs, result.pageCount, sizeStr)
                    } else {
                        stringResource(R.string.tools_done_sub_phone, result.pageCount, sizeStr)
                    },
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, color = c.secondaryText),
                )
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        BasicText(
            text = when {
                !result.savedInDocs -> stringResource(R.string.tools_done_saved_phone)
                result.originalsKept -> stringResource(R.string.tools_done_originals_kept, result.originalsCount)
                else -> stringResource(R.string.tools_done_originals_trashed, result.originalsCount)
            },
            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, color = c.secondaryText),
        )
        if (!result.savedInDocs && onAddPhoneResultToDocs != null) {
            Spacer(modifier = Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ToolGreen)
                    .clickable(onClick = onAddPhoneResultToDocs)
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    text = "+  ${stringResource(R.string.tools_done_add_docs)}",
                    style = TextStyle(
                        fontFamily = HoloFonts.Roboto,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = ToolGreen,
                    ),
                )
            }
        }
    }
}
