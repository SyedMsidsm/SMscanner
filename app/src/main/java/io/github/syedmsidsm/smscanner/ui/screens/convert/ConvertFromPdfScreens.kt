package io.github.syedmsidsm.smscanner.ui.screens.convert

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import io.github.syedmsidsm.smscanner.R
import io.github.syedmsidsm.smscanner.di.AppContainer
import io.github.syedmsidsm.smscanner.domain.convertfrom.ConvertFromSource
import io.github.syedmsidsm.smscanner.domain.convertfrom.ExtractedPage
import io.github.syedmsidsm.smscanner.domain.convertfrom.PdfPageExtractor
import io.github.syedmsidsm.smscanner.domain.convertfrom.PdfToExcelConverter
import io.github.syedmsidsm.smscanner.domain.convertfrom.PdfToJpgConverter
import io.github.syedmsidsm.smscanner.domain.convertfrom.PdfToMarkdownConverter
import io.github.syedmsidsm.smscanner.domain.convertfrom.PdfToPdfaConverter
import io.github.syedmsidsm.smscanner.domain.convertfrom.PdfToPptxConverter
import io.github.syedmsidsm.smscanner.domain.convertfrom.PdfToWordConverter
import io.github.syedmsidsm.smscanner.ui.holo.HoloCheckbox
import io.github.syedmsidsm.smscanner.ui.holo.HoloDialog
import io.github.syedmsidsm.smscanner.ui.holo.HoloFonts
import io.github.syedmsidsm.smscanner.ui.holo.HoloSectionHeader
import io.github.syedmsidsm.smscanner.ui.holo.HoloTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

private val FromPdfGreen = Color(0xFF33D69B)

enum class ConvertFromKind {
    JPG,
    WORD,
    EXCEL,
    POWERPOINT,
    MARKDOWN,
    PDFA,
}

private data class ExportedFileOutcome(
    val savedDisplayName: String,
    val savedFolderLabel: String,
    val shareFile: File,
    val mimeType: String,
)

/**
 * Unified Holo router for all 6 Block 22 Convert-from-PDF screens (08 Tool screens Boards 18–23).
 */
@Composable
fun ConvertFromPdfScreen(
    kind: ConvertFromKind,
    source: ConvertFromSource,
    container: AppContainer,
    onBack: () -> Unit,
    onChangeSource: () -> Unit,
) {
    var showPreview by remember(source) { mutableStateOf(false) }

    if (showPreview) {
        SourcePagePreviewOverlay(
            source = source,
            container = container,
            onClose = { showPreview = false },
        )
        return
    }

    val openPreview = { showPreview = true }
    when (kind) {
        ConvertFromKind.JPG -> PdfToJpgScreen(source, container, onBack, onChangeSource, openPreview)
        ConvertFromKind.WORD -> PdfToWordScreen(source, container, onBack, onChangeSource, openPreview)
        ConvertFromKind.EXCEL -> PdfToExcelScreen(source, container, onBack, onChangeSource, openPreview)
        ConvertFromKind.POWERPOINT -> PdfToPptxScreen(source, container, onBack, onChangeSource, openPreview)
        ConvertFromKind.MARKDOWN -> PdfToMarkdownScreen(source, container, onBack, onChangeSource, openPreview)
        ConvertFromKind.PDFA -> PdfToPdfaScreen(source, container, onBack, onChangeSource, openPreview)
    }
}

@Composable
private fun SourcePagePreviewOverlay(
    source: ConvertFromSource,
    container: AppContainer,
    onClose: () -> Unit,
) {
    val c = HoloTheme.colors
    val count = source.pageCount.coerceAtLeast(1)
    val pagerState = rememberPagerState(pageCount = { count })
    val bitmaps = remember(source) { androidx.compose.runtime.mutableStateMapOf<Int, android.graphics.Bitmap?>() }

    BackHandler(onBack = onClose)

    LaunchedEffect(source, pagerState.currentPage) {
        val cur = pagerState.currentPage
        for (idx in (cur - 1).coerceAtLeast(0)..(cur + 1).coerceAtMost(count - 1)) {
            if (!bitmaps.containsKey(idx)) {
                bitmaps[idx] = PdfPageExtractor.renderPageBitmap(container, source, idx, maxSidePx = 1800)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .background(c.actionBar)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.size(44.dp).clickable(role = Role.Button, onClick = onClose),
                contentAlignment = Alignment.Center,
            ) {
                BasicText("‹", style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 26.sp, color = Color.White))
            }
            Column(modifier = Modifier.weight(1f).padding(start = 6.dp)) {
                BasicText(
                    text = source.displayName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Light, fontSize = 18.sp, color = Color.White),
                )
                BasicText(
                    text = stringResource(R.string.convfrom_preview_page, pagerState.currentPage + 1, count),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.sp, color = FromPdfGreen),
                )
            }
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) { pageIdx ->
            val bmp = bitmaps[pageIdx]
            Box(
                modifier = Modifier.fillMaxSize().padding(12.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().background(Color.White),
                    )
                } else {
                    BasicText(
                        text = stringResource(R.string.convfrom_md_loading),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.sp, color = Color(0xFFAAAAAA)),
                    )
                }
            }
        }
    }
}

/** Board 18: PDF to JPG (Block 22.1). */
@Composable
private fun PdfToJpgScreen(
    source: ConvertFromSource,
    container: AppContainer,
    onBack: () -> Unit,
    onChangeSource: () -> Unit,
    onViewSource: () -> Unit,
) {
    val context = LocalContext.current
    val c = HoloTheme.colors
    val scope = rememberCoroutineScope()

    var allPages by remember(source) { mutableStateOf(true) }
    var chosenPages by remember(source) { mutableStateOf((0 until source.pageCount).toSet()) }
    var quality by remember { mutableStateOf(PdfToJpgConverter.JpgQuality.HIGH) }
    var destination by remember { mutableStateOf(PdfToJpgConverter.JpgDestination.GALLERY) }
    var isWorking by remember { mutableStateOf(false) }
    var doneGalleryCount by remember { mutableStateOf<Int?>(null) }

    BackHandler(onBack = onBack)

    val activeIndices = if (allPages) {
        (0 until source.pageCount).toList()
    } else {
        chosenPages.sorted().filter { it in 0 until source.pageCount }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.page)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        FromPdfTopBar(title = stringResource(R.string.convfrom_jpg_title), onBack = onBack)

        Column(modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
            FromPdfDocumentHeader(source = source, enabled = !isWorking, onView = onViewSource, onChange = onChangeSource)

            HoloSectionHeader(title = stringResource(R.string.conv_sec_pages))
            Row(modifier = Modifier.fillMaxWidth()) {
                FromPdfTabChip(
                    label = stringResource(R.string.convfrom_all_n_pages, source.pageCount),
                    selected = allPages,
                    modifier = Modifier.weight(1f),
                    onClick = { allPages = true },
                )
                FromPdfTabChip(
                    label = stringResource(R.string.convfrom_chosen_pages),
                    selected = !allPages,
                    modifier = Modifier.weight(1f),
                    onClick = { allPages = false },
                )
            }
            if (!allPages) {
                PageChipSelectorGrid(
                    pageCount = source.pageCount,
                    selected = chosenPages,
                    onToggle = { idx ->
                        val next = chosenPages.toMutableSet()
                        if (idx in next) next.remove(idx) else next.add(idx)
                        chosenPages = next
                    },
                )
            }

            HoloSectionHeader(title = stringResource(R.string.convfrom_sec_quality))
            FromPdfRadioRow(
                title = stringResource(R.string.convfrom_quality_standard),
                subtitle = stringResource(R.string.convfrom_quality_standard_sub),
                selected = quality == PdfToJpgConverter.JpgQuality.STANDARD,
                onClick = { quality = PdfToJpgConverter.JpgQuality.STANDARD },
            )
            FromPdfRadioRow(
                title = stringResource(R.string.convfrom_quality_high),
                subtitle = stringResource(R.string.convfrom_quality_high_sub),
                selected = quality == PdfToJpgConverter.JpgQuality.HIGH,
                onClick = { quality = PdfToJpgConverter.JpgQuality.HIGH },
            )

            HoloSectionHeader(title = stringResource(R.string.convfrom_sec_save_to))
            FromPdfRadioRow(
                title = stringResource(R.string.convfrom_save_gallery),
                subtitle = stringResource(R.string.convfrom_save_gallery_sub),
                selected = destination == PdfToJpgConverter.JpgDestination.GALLERY,
                onClick = { destination = PdfToJpgConverter.JpgDestination.GALLERY },
            )
            FromPdfRadioRow(
                title = stringResource(R.string.convfrom_save_share),
                subtitle = stringResource(R.string.convfrom_save_share_sub),
                selected = destination == PdfToJpgConverter.JpgDestination.SHARE,
                onClick = { destination = PdfToJpgConverter.JpgDestination.SHARE },
            )
        }

        FromPdfBottomButton(
            label = if (isWorking) {
                stringResource(R.string.convfrom_working)
            } else {
                "✓  ${stringResource(R.string.convfrom_jpg_btn, activeIndices.size)}"
            },
            enabled = activeIndices.isNotEmpty() && !isWorking,
            onClick = {
                isWorking = true
                scope.launch {
                    try {
                        val res = PdfToJpgConverter.export(context, container, source, activeIndices, quality, destination)
                        isWorking = false
                        if (res.exportedCount == 0) {
                            Toast.makeText(context, R.string.convfrom_failed_toast, Toast.LENGTH_LONG).show()
                        } else if (destination == PdfToJpgConverter.JpgDestination.SHARE && res.shareFiles.isNotEmpty()) {
                            shareFiles(context, res.shareFiles, "image/jpeg")
                        } else {
                            doneGalleryCount = res.exportedCount
                        }
                    } catch (e: Exception) {
                        android.util.Log.e("ConvertFromPdf", "PDF to JPG failed: ${e.javaClass.simpleName}")
                        isWorking = false
                        Toast.makeText(context, R.string.convfrom_failed_toast, Toast.LENGTH_LONG).show()
                    }
                }
            },
        )
    }

    doneGalleryCount?.let { count ->
        HoloDialog(
            title = stringResource(R.string.convfrom_done_title),
            onDismissRequest = { doneGalleryCount = null; onBack() },
            negativeText = stringResource(R.string.action_done),
            onNegative = { doneGalleryCount = null; onBack() },
        ) {
            BasicText(
                text = stringResource(R.string.convfrom_jpg_saved_msg, count),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.sp, lineHeight = 21.sp, color = c.textStrong),
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
            )
        }
    }
}

/** Board 19: PDF to Word (Block 22.3). */
@Composable
private fun PdfToWordScreen(
    source: ConvertFromSource,
    container: AppContainer,
    onBack: () -> Unit,
    onChangeSource: () -> Unit,
    onViewSource: () -> Unit,
) {
    val context = LocalContext.current
    val c = HoloTheme.colors
    val scope = rememberCoroutineScope()

    var layout by remember { mutableStateOf(PdfToWordConverter.WordLayout.EDITABLE_TEXT) }
    var isWorking by remember { mutableStateOf(false) }
    var outcome by remember { mutableStateOf<ExportedFileOutcome?>(null) }

    BackHandler(onBack = onBack)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.page)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        FromPdfTopBar(title = stringResource(R.string.convfrom_word_title), onBack = onBack)

        Column(modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
            FromPdfDocumentHeader(source = source, enabled = !isWorking, onView = onViewSource, onChange = onChangeSource)

            HoloSectionHeader(title = stringResource(R.string.convfrom_sec_layout))
            FromPdfRadioRow(
                title = stringResource(R.string.convfrom_word_editable),
                subtitle = stringResource(R.string.convfrom_word_editable_sub),
                selected = layout == PdfToWordConverter.WordLayout.EDITABLE_TEXT,
                onClick = { layout = PdfToWordConverter.WordLayout.EDITABLE_TEXT },
            )
            FromPdfRadioRow(
                title = stringResource(R.string.convfrom_word_over_image),
                subtitle = stringResource(R.string.convfrom_word_over_image_sub),
                selected = layout == PdfToWordConverter.WordLayout.TEXT_OVER_IMAGE,
                onClick = { layout = PdfToWordConverter.WordLayout.TEXT_OVER_IMAGE },
            )

            BasicText(
                text = stringResource(R.string.convfrom_word_note),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, lineHeight = 19.sp, color = c.secondaryText),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            )
        }

        FromPdfBottomButton(
            label = if (isWorking) stringResource(R.string.convfrom_working) else "✓  ${stringResource(R.string.convfrom_word_btn)}",
            enabled = !isWorking,
            onClick = {
                isWorking = true
                scope.launch {
                    val tmp = File(context.cacheDir, "pdf2word_${System.nanoTime()}.docx")
                    try {
                        val pages = PdfPageExtractor.extractPages(context, container, source)
                        FileOutputStream(tmp).use { out ->
                            PdfToWordConverter.convertToDocx(container, source, pages, layout, out)
                        }
                        val base = source.displayName.substringBeforeLast('.').ifBlank { "Document" }
                        val mime = "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                        val (savedName, _) = withContext(Dispatchers.IO) {
                            PdfPageExtractor.saveToDocumentsFolder(context, tmp, base, "docx", mime)
                        }
                        val shareCopy = withContext(Dispatchers.IO) {
                            PdfPageExtractor.copyToShareCache(container, tmp, savedName)
                        }
                        PdfPageExtractor.registerExportedFileInDocs(
                            container = container,
                            source = source,
                            exportedFile = tmp,
                            displayName = savedName,
                            mimeType = mime,
                            pageCount = source.pageCount,
                        )
                        isWorking = false
                        outcome = ExportedFileOutcome(savedName, "Docs & Documents › SMscanner", shareCopy, mime)
                    } catch (e: Exception) {
                        android.util.Log.e("ConvertFromPdf", "PDF to Word failed: ${e.javaClass.simpleName}")
                        isWorking = false
                        Toast.makeText(context, R.string.convfrom_failed_toast, Toast.LENGTH_LONG).show()
                    } finally {
                        tmp.delete()
                    }
                }
            },
        )
    }

    outcome?.let { res ->
        ExportDoneDialog(
            outcome = res,
            onDismiss = { outcome = null; onBack() },
        )
    }
}

/** Board 20: PDF to Excel (Block 22.4). */
@Composable
private fun PdfToExcelScreen(
    source: ConvertFromSource,
    container: AppContainer,
    onBack: () -> Unit,
    onChangeSource: () -> Unit,
    onViewSource: () -> Unit,
) {
    val context = LocalContext.current
    val c = HoloTheme.colors
    val scope = rememberCoroutineScope()

    var selectedPages by remember(source) { mutableStateOf((0 until source.pageCount).toSet()) }
    var showPagesDialog by remember { mutableStateOf(false) }
    var isScanningTables by remember(source) { mutableStateOf(true) }
    var tables by remember(source) { mutableStateOf<List<PdfToExcelConverter.DetectedTable>>(emptyList()) }
    var isWorking by remember { mutableStateOf(false) }
    var outcome by remember { mutableStateOf<ExportedFileOutcome?>(null) }

    BackHandler(onBack = onBack)

    LaunchedEffect(source, selectedPages) {
        isScanningTables = true
        val pages = PdfPageExtractor.extractPages(context, container, source, selectedPages)
        tables = withContext(Dispatchers.Default) { PdfToExcelConverter.detectTables(pages) }
        isScanningTables = false
    }

    val totalRows = tables.sumOf { it.rowCount }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.page)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        FromPdfTopBar(title = stringResource(R.string.convfrom_excel_title), onBack = onBack)

        Column(modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
            FromPdfDocumentHeader(source = source, enabled = !isWorking, onView = onViewSource, onChange = onChangeSource)

            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicText(
                    text = stringResource(R.string.convfrom_excel_tables_found),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp, color = FromPdfGreen),
                    modifier = Modifier.weight(1f),
                )
                if (!isScanningTables && tables.isNotEmpty()) {
                    BasicText(
                        text = stringResource(R.string.convfrom_excel_table_stats, tables.size, totalRows),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.sp, color = c.secondaryText),
                    )
                }
            }
            Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(2.dp).background(FromPdfGreen))

            Spacer(modifier = Modifier.height(10.dp))

            when {
                isScanningTables -> {
                    BasicText(
                        text = stringResource(R.string.convfrom_excel_scanning),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.sp, color = c.secondaryText),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp),
                    )
                }
                tables.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .border(1.dp, c.divider, RoundedCornerShape(3.dp))
                            .padding(16.dp),
                    ) {
                        BasicText(
                            text = stringResource(R.string.convfrom_excel_no_tables),
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.5.sp, color = c.secondaryText),
                        )
                    }
                }
                else -> {
                    val previewTable = tables.first()
                    ExcelTablePreviewCard(table = previewTable)
                }
            }

            BasicText(
                text = stringResource(R.string.convfrom_excel_note),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, lineHeight = 19.sp, color = c.secondaryText),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))

            FromPdfChoiceRow(
                title = stringResource(R.string.convfrom_pages_row),
                summary = if (selectedPages.size == source.pageCount) {
                    stringResource(R.string.convfrom_all_pages_label)
                } else {
                    stringResource(R.string.convfrom_n_of_m_pages, selectedPages.size, source.pageCount)
                },
                onClick = { showPagesDialog = true },
            )
        }

        FromPdfBottomButton(
            label = if (isWorking) stringResource(R.string.convfrom_working) else "✓  ${stringResource(R.string.convfrom_excel_btn)}",
            enabled = !isScanningTables && tables.isNotEmpty() && !isWorking,
            onClick = {
                isWorking = true
                scope.launch {
                    val tmp = File(context.cacheDir, "pdf2xlsx_${System.nanoTime()}.xlsx")
                    try {
                        withContext(Dispatchers.IO) {
                            FileOutputStream(tmp).use { out ->
                                PdfToExcelConverter.writeXlsx(tables, out)
                            }
                        }
                        val base = source.displayName.substringBeforeLast('.').ifBlank { "Tables" }
                        val mime = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                        val (savedName, _) = withContext(Dispatchers.IO) {
                            PdfPageExtractor.saveToDocumentsFolder(context, tmp, base, "xlsx", mime)
                        }
                        val shareCopy = withContext(Dispatchers.IO) {
                            PdfPageExtractor.copyToShareCache(container, tmp, savedName)
                        }
                        PdfPageExtractor.registerExportedFileInDocs(
                            container = container,
                            source = source,
                            exportedFile = tmp,
                            displayName = savedName,
                            mimeType = mime,
                            pageCount = source.pageCount,
                        )
                        isWorking = false
                        outcome = ExportedFileOutcome(savedName, "Docs & Documents › SMscanner", shareCopy, mime)
                    } catch (e: Exception) {
                        android.util.Log.e("ConvertFromPdf", "PDF to Excel failed: ${e.javaClass.simpleName}")
                        isWorking = false
                        Toast.makeText(context, R.string.convfrom_failed_toast, Toast.LENGTH_LONG).show()
                    } finally {
                        tmp.delete()
                    }
                }
            },
        )
    }

    if (showPagesDialog) {
        PageSelectDialog(
            pageCount = source.pageCount,
            selected = selectedPages,
            onUpdate = { selectedPages = it },
            onDismiss = { showPagesDialog = false },
        )
    }
    outcome?.let { res ->
        ExportDoneDialog(outcome = res, onDismiss = { outcome = null; onBack() })
    }
}

@Composable
private fun ExcelTablePreviewCard(table: PdfToExcelConverter.DetectedTable) {
    val maxPreviewRows = 7
    val maxPreviewCols = 6
    val shownRows = table.rows.take(maxPreviewRows)
    val colCount = table.columnCount.coerceIn(1, maxPreviewCols)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .horizontalScroll(rememberScrollState()),
    ) {
        Column(
            modifier = Modifier
                .background(Color.White, RoundedCornerShape(3.dp))
                .border(1.dp, Color(0xFFB5C4D4), RoundedCornerShape(3.dp)),
        ) {
            shownRows.forEachIndexed { rIdx, row ->
                val isHeader = rIdx == 0
                Row(
                    modifier = Modifier
                        .background(if (isHeader) Color(0xFFE4ECF5) else Color.White)
                        .border(0.5.dp, Color(0xFFD0D7DE)),
                ) {
                    for (cIdx in 0 until colCount) {
                        val cellText = row.getOrNull(cIdx).orEmpty()
                        Box(
                            modifier = Modifier
                                .widthIn(min = 72.dp, max = 160.dp)
                                .border(0.5.dp, Color(0xFFD0D7DE))
                                .padding(horizontal = 8.dp, vertical = 7.dp),
                        ) {
                            BasicText(
                                text = cellText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = TextStyle(
                                    fontFamily = HoloFonts.Roboto,
                                    fontSize = 12.5.sp,
                                    fontWeight = if (isHeader) FontWeight.Bold else FontWeight.Normal,
                                    color = Color(0xFF111111),
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Board 21: PDF to PowerPoint (Block 22.5). */
@Composable
private fun PdfToPptxScreen(
    source: ConvertFromSource,
    container: AppContainer,
    onBack: () -> Unit,
    onChangeSource: () -> Unit,
    onViewSource: () -> Unit,
) {
    val context = LocalContext.current
    val c = HoloTheme.colors
    val scope = rememberCoroutineScope()

    var addTextBoxes by remember { mutableStateOf(true) }
    var aspect by remember { mutableStateOf(PdfToPptxConverter.SlideAspect.WIDESCREEN_16_9) }
    var showAspectDialog by remember { mutableStateOf(false) }
    var isWorking by remember { mutableStateOf(false) }
    var outcome by remember { mutableStateOf<ExportedFileOutcome?>(null) }

    BackHandler(onBack = onBack)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.page)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        FromPdfTopBar(title = stringResource(R.string.convfrom_ppt_title), onBack = onBack)

        Column(modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
            FromPdfDocumentHeader(source = source, enabled = !isWorking, onView = onViewSource, onChange = onChangeSource)

            HoloSectionHeader(title = stringResource(R.string.convfrom_sec_slides))
            FromPdfRadioRow(
                title = stringResource(R.string.convfrom_ppt_one_per_page),
                subtitle = stringResource(R.string.convfrom_ppt_one_per_page_sub),
                selected = true,
                onClick = {},
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Checkbox) { addTextBoxes = !addTextBoxes }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    BasicText(stringResource(R.string.convfrom_ppt_add_text), style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, color = c.textStrong))
                    Spacer(modifier = Modifier.height(2.dp))
                    BasicText(stringResource(R.string.convfrom_ppt_add_text_sub), style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.5.sp, color = c.secondaryText))
                }
                HoloCheckbox(checked = addTextBoxes, onCheckedChange = { addTextBoxes = it })
            }
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))

            FromPdfChoiceRow(
                title = stringResource(R.string.convfrom_ppt_slide_size),
                summary = if (aspect == PdfToPptxConverter.SlideAspect.WIDESCREEN_16_9) {
                    stringResource(R.string.convfrom_ppt_16_9)
                } else {
                    stringResource(R.string.convfrom_ppt_4_3)
                },
                onClick = { showAspectDialog = true },
            )
        }

        FromPdfBottomButton(
            label = if (isWorking) stringResource(R.string.convfrom_working) else "✓  ${stringResource(R.string.convfrom_ppt_btn)}",
            enabled = !isWorking,
            onClick = {
                isWorking = true
                scope.launch {
                    val tmp = File(context.cacheDir, "pdf2pptx_${System.nanoTime()}.pptx")
                    try {
                        val pages = PdfPageExtractor.extractPages(context, container, source, runOcrIfMissing = addTextBoxes)
                        FileOutputStream(tmp).use { out ->
                            PdfToPptxConverter.convertToPptx(container, source, pages, aspect, addTextBoxes, out)
                        }
                        val base = source.displayName.substringBeforeLast('.').ifBlank { "Slides" }
                        val mime = "application/vnd.openxmlformats-officedocument.presentationml.presentation"
                        val (savedName, _) = withContext(Dispatchers.IO) {
                            PdfPageExtractor.saveToDocumentsFolder(context, tmp, base, "pptx", mime)
                        }
                        val shareCopy = withContext(Dispatchers.IO) {
                            PdfPageExtractor.copyToShareCache(container, tmp, savedName)
                        }
                        PdfPageExtractor.registerExportedFileInDocs(
                            container = container,
                            source = source,
                            exportedFile = tmp,
                            displayName = savedName,
                            mimeType = mime,
                            pageCount = source.pageCount,
                        )
                        isWorking = false
                        outcome = ExportedFileOutcome(savedName, "Docs & Documents › SMscanner", shareCopy, mime)
                    } catch (e: Exception) {
                        android.util.Log.e("ConvertFromPdf", "PDF to PowerPoint failed: ${e.javaClass.simpleName}")
                        isWorking = false
                        Toast.makeText(context, R.string.convfrom_failed_toast, Toast.LENGTH_LONG).show()
                    } finally {
                        tmp.delete()
                    }
                }
            },
        )
    }

    if (showAspectDialog) {
        HoloDialog(
            title = stringResource(R.string.convfrom_ppt_slide_size),
            onDismissRequest = { showAspectDialog = false },
            negativeText = stringResource(R.string.viewer_cancel),
            onNegative = { showAspectDialog = false },
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp)) {
                val opts = listOf(
                    PdfToPptxConverter.SlideAspect.WIDESCREEN_16_9 to stringResource(R.string.convfrom_ppt_16_9),
                    PdfToPptxConverter.SlideAspect.STANDARD_4_3 to stringResource(R.string.convfrom_ppt_4_3),
                )
                for ((a, label) in opts) {
                    BasicText(
                        text = label,
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.5.sp, color = if (a == aspect) FromPdfGreen else c.textStrong),
                        modifier = Modifier.fillMaxWidth().clickable { aspect = a; showAspectDialog = false }.padding(vertical = 10.dp),
                    )
                }
            }
        }
    }

    outcome?.let { res ->
        ExportDoneDialog(outcome = res, onDismiss = { outcome = null; onBack() })
    }
}

/** Board 22: PDF to Markdown (Block 22.2). */
@Composable
private fun PdfToMarkdownScreen(
    source: ConvertFromSource,
    container: AppContainer,
    onBack: () -> Unit,
    onChangeSource: () -> Unit,
    onViewSource: () -> Unit,
) {
    val context = LocalContext.current
    val c = HoloTheme.colors
    val scope = rememberCoroutineScope()

    var selectedPages by remember(source) { mutableStateOf((0 until source.pageCount).toSet()) }
    var showPagesDialog by remember { mutableStateOf(false) }
    var isLoadingPreview by remember(source) { mutableStateOf(true) }
    var extractedPages by remember(source) { mutableStateOf<List<ExtractedPage>>(emptyList()) }
    var markdownPreview by remember(source) { mutableStateOf("") }
    var isWorking by remember { mutableStateOf(false) }
    var outcome by remember { mutableStateOf<ExportedFileOutcome?>(null) }

    BackHandler(onBack = onBack)

    LaunchedEffect(source, selectedPages) {
        isLoadingPreview = true
        val pages = PdfPageExtractor.extractPages(context, container, source, selectedPages)
        extractedPages = pages
        markdownPreview = withContext(Dispatchers.Default) { PdfToMarkdownConverter.convert(pages) }
        isLoadingPreview = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.page)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        FromPdfTopBar(title = stringResource(R.string.convfrom_md_title), onBack = onBack)

        Column(modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
            FromPdfDocumentHeader(source = source, enabled = !isWorking, onView = onViewSource, onChange = onChangeSource)

            HoloSectionHeader(title = stringResource(R.string.convfrom_sec_preview))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .heightIn(min = 180.dp, max = 320.dp)
                    .background(if (c.isDark) Color(0xFF141414) else Color(0xFFF6F6F6), RoundedCornerShape(3.dp))
                    .border(1.dp, c.divider, RoundedCornerShape(3.dp))
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp),
            ) {
                BasicText(
                    text = when {
                        isLoadingPreview -> stringResource(R.string.convfrom_md_loading)
                        markdownPreview.isBlank() -> stringResource(R.string.convfrom_md_empty)
                        else -> markdownPreview.take(4000)
                    },
                    style = TextStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.5.sp,
                        lineHeight = 19.sp,
                        color = c.textStrong,
                    ),
                )
            }

            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))
            FromPdfChoiceRow(
                title = stringResource(R.string.convfrom_pages_row),
                summary = if (selectedPages.size == source.pageCount) {
                    stringResource(R.string.convfrom_all_n_pages_lower, source.pageCount)
                } else {
                    stringResource(R.string.convfrom_n_of_m_pages, selectedPages.size, source.pageCount)
                },
                onClick = { showPagesDialog = true },
            )
        }

        FromPdfBottomButton(
            label = if (isWorking) stringResource(R.string.convfrom_working) else "✓  ${stringResource(R.string.convfrom_md_btn)}",
            enabled = !isLoadingPreview && !isWorking,
            onClick = {
                isWorking = true
                scope.launch {
                    val tmp = File(context.cacheDir, "pdf2md_${System.nanoTime()}.md")
                    try {
                        withContext(Dispatchers.IO) {
                            FileOutputStream(tmp).use { out ->
                                PdfToMarkdownConverter.writeMarkdown(extractedPages, out)
                            }
                        }
                        val base = source.displayName.substringBeforeLast('.').ifBlank { "Document" }
                        val mime = "text/markdown"
                        val (savedName, _) = withContext(Dispatchers.IO) {
                            PdfPageExtractor.saveToDocumentsFolder(context, tmp, base, "md", mime)
                        }
                        val shareCopy = withContext(Dispatchers.IO) {
                            PdfPageExtractor.copyToShareCache(container, tmp, savedName)
                        }
                        val mdContent = withContext(Dispatchers.IO) { tmp.readText(Charsets.UTF_8) }
                        PdfPageExtractor.registerExportedFileInDocs(
                            container = container,
                            source = source,
                            exportedFile = tmp,
                            displayName = savedName,
                            mimeType = mime,
                            pageCount = extractedPages.size.coerceAtLeast(1),
                            markdownText = mdContent,
                        )
                        isWorking = false
                        outcome = ExportedFileOutcome(savedName, "Docs & Documents › SMscanner", shareCopy, mime)
                    } catch (e: Exception) {
                        android.util.Log.e("ConvertFromPdf", "PDF to Markdown failed: ${e.javaClass.simpleName}")
                        isWorking = false
                        Toast.makeText(context, R.string.convfrom_failed_toast, Toast.LENGTH_LONG).show()
                    } finally {
                        tmp.delete()
                    }
                }
            },
        )
    }

    if (showPagesDialog) {
        PageSelectDialog(
            pageCount = source.pageCount,
            selected = selectedPages,
            onUpdate = { selectedPages = it },
            onDismiss = { showPagesDialog = false },
        )
    }
    outcome?.let { res ->
        ExportDoneDialog(outcome = res, onDismiss = { outcome = null; onBack() })
    }
}

/** Board 23: PDF to PDF/A-2b (Block 22.6). */
@Composable
private fun PdfToPdfaScreen(
    source: ConvertFromSource,
    container: AppContainer,
    onBack: () -> Unit,
    onChangeSource: () -> Unit,
    onViewSource: () -> Unit,
) {
    val context = LocalContext.current
    val c = HoloTheme.colors
    val scope = rememberCoroutineScope()

    var isWorking by remember { mutableStateOf(false) }
    var outcome by remember { mutableStateOf<ExportedFileOutcome?>(null) }

    BackHandler(onBack = onBack)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.page)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        FromPdfTopBar(title = stringResource(R.string.convfrom_pdfa_title), onBack = onBack)

        Column(modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
            FromPdfDocumentHeader(source = source, enabled = !isWorking, onView = onViewSource, onChange = onChangeSource)

            BasicText(
                text = stringResource(R.string.convfrom_pdfa_intro),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.5.sp, lineHeight = 19.5.sp, color = c.secondaryText),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            )

            HoloSectionHeader(title = stringResource(R.string.convfrom_pdfa_sec_checks))
            PdfaCheckRow(
                title = stringResource(R.string.convfrom_pdfa_check_fonts),
                subtitle = stringResource(R.string.convfrom_pdfa_check_fonts_sub),
                showCheck = true,
            )
            PdfaCheckRow(
                title = stringResource(R.string.convfrom_pdfa_check_color),
                subtitle = stringResource(R.string.convfrom_pdfa_check_color_sub),
                showCheck = true,
            )
            PdfaCheckRow(
                title = stringResource(R.string.convfrom_pdfa_check_pass),
                subtitle = stringResource(R.string.convfrom_pdfa_check_pass_sub),
                showCheck = true,
            )
            PdfaCheckRow(
                title = stringResource(R.string.convfrom_pdfa_check_level),
                subtitle = stringResource(R.string.convfrom_pdfa_check_level_sub),
                showCheck = false,
            )
        }

        FromPdfBottomButton(
            label = if (isWorking) stringResource(R.string.convfrom_working) else "✓  ${stringResource(R.string.convfrom_pdfa_btn)}",
            enabled = !isWorking,
            onClick = {
                isWorking = true
                scope.launch {
                    val tmp = File(context.cacheDir, "pdf2pdfa_${System.nanoTime()}.pdf")
                    try {
                        val pages = PdfPageExtractor.extractPages(context, container, source, runOcrIfMissing = false)
                        val ok = PdfToPdfaConverter.convertToPdfa(context, container, source, pages, tmp)
                        if (!ok) {
                            isWorking = false
                            Toast.makeText(context, R.string.convfrom_failed_toast, Toast.LENGTH_LONG).show()
                            return@launch
                        }
                        val base = "${source.displayName.substringBeforeLast('.').ifBlank { "Document" }}_PDFA"
                        val mime = "application/pdf"
                        val (savedName, _) = withContext(Dispatchers.IO) {
                            PdfPageExtractor.saveToDocumentsFolder(context, tmp, base, "pdf", mime)
                        }
                        val shareCopy = withContext(Dispatchers.IO) {
                            PdfPageExtractor.copyToShareCache(container, tmp, savedName)
                        }
                        io.github.syedmsidsm.smscanner.domain.office.HtmlPdfPrinter.importGeneratedPdfAsDocument(
                            context = context,
                            container = container,
                            pdfFile = tmp,
                            docName = base,
                            pageSize = io.github.syedmsidsm.smscanner.data.settings.PageSize.A4,
                            runOcr = false,
                        )
                        isWorking = false
                        outcome = ExportedFileOutcome(savedName, "Docs & Documents › SMscanner", shareCopy, mime)
                    } catch (e: Exception) {
                        android.util.Log.e("ConvertFromPdf", "PDF to PDF/A failed: ${e.javaClass.simpleName}")
                        isWorking = false
                        Toast.makeText(context, R.string.convfrom_failed_toast, Toast.LENGTH_LONG).show()
                    } finally {
                        tmp.delete()
                    }
                }
            },
        )
    }

    outcome?.let { res ->
        ExportDoneDialog(outcome = res, onDismiss = { outcome = null; onBack() })
    }
}

@Composable
private fun ExportDoneDialog(
    outcome: ExportedFileOutcome,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val c = HoloTheme.colors
    val scope = rememberCoroutineScope()

    val saveAsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(outcome.mimeType),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            outcome.shareFile.inputStream().use { it.copyTo(out) }
                        }
                        true
                    }.getOrDefault(false)
                }
                Toast.makeText(
                    context,
                    if (ok) R.string.convfrom_saved_copy_toast else R.string.convfrom_failed_toast,
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    HoloDialog(
        title = stringResource(R.string.convfrom_done_title),
        onDismissRequest = onDismiss,
        negativeText = stringResource(R.string.action_share),
        onNegative = { shareFiles(context, listOf(outcome.shareFile), outcome.mimeType) },
        positiveText = stringResource(R.string.action_done),
        onPositive = onDismiss,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp)) {
            BasicText(
                text = outcome.savedDisplayName,
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.5.sp, fontWeight = FontWeight.Medium, color = c.textStrong),
            )
            Spacer(modifier = Modifier.height(4.dp))
            BasicText(
                text = stringResource(R.string.convfrom_saved_in, outcome.savedFolderLabel),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, color = c.secondaryText),
            )
            Spacer(modifier = Modifier.height(12.dp))
            BasicText(
                text = stringResource(R.string.convfrom_open_file),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = FromPdfGreen),
                modifier = Modifier
                    .clickable { openFileExternally(context, outcome.shareFile, outcome.mimeType) }
                    .padding(vertical = 6.dp),
            )
            BasicText(
                text = stringResource(R.string.convfrom_save_another_copy),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = FromPdfGreen),
                modifier = Modifier
                    .clickable { saveAsLauncher.launch(outcome.savedDisplayName) }
                    .padding(vertical = 6.dp),
            )
        }
    }
}

private fun openFileExternally(context: android.content.Context, file: File, mimeType: String) {
    val authority = "${context.packageName}.fileprovider"
    val uri = FileProvider.getUriForFile(context, authority, file)
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, mimeType)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching { context.startActivity(intent) }.onFailure {
        shareFiles(context, listOf(file), mimeType)
    }
}

private fun shareFiles(context: android.content.Context, files: List<File>, mimeType: String) {
    if (files.isEmpty()) return
    val authority = "${context.packageName}.fileprovider"
    val uris = ArrayList(files.map { FileProvider.getUriForFile(context, authority, it) })
    val intent = if (uris.size == 1) {
        Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uris.first())
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = mimeType
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
    context.startActivity(Intent.createChooser(intent, null))
}

@Composable
private fun FromPdfTopBar(title: String, onBack: () -> Unit) {
    val c = HoloTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .background(c.actionBar)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(44.dp).clickable(role = Role.Button, onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            BasicText("‹", style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 26.sp, color = Color.White))
        }
        BasicText(
            text = title,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Light, fontSize = 20.sp, color = Color.White),
            modifier = Modifier.weight(1f).padding(start = 6.dp),
        )
    }
}

@Composable
private fun FromPdfDocumentHeader(
    source: ConvertFromSource,
    enabled: Boolean,
    onView: () -> Unit,
    onChange: () -> Unit,
) {
    val c = HoloTheme.colors
    val sizeStr = if (source.sizeBytes > 0L) {
        val mb = source.sizeBytes / (1024.0 * 1024.0)
        if (mb >= 0.1) String.format(java.util.Locale.US, "%.1f MB", mb) else "${(source.sizeBytes / 1024L).coerceAtLeast(1)} KB"
    } else {
        null
    }
    val subParts = buildList {
        add(if (source.pageCount == 1) "1 page" else "${source.pageCount} pages")
        if (source.isScanned) add("scanned")
        if (sizeStr != null) add(sizeStr)
    }

    HoloSectionHeader(title = stringResource(R.string.convfrom_sec_document))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onView)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Mini document card icon matching Boards 18–23
        Box(
            modifier = Modifier
                .size(width = 36.dp, height = 46.dp)
                .background(Color(0xFFEEEEEE), RoundedCornerShape(2.dp))
                .border(1.dp, c.divider, RoundedCornerShape(2.dp))
                .padding(5.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Box(modifier = Modifier.fillMaxWidth(0.65f).height(4.dp).background(FromPdfGreen))
                Box(modifier = Modifier.fillMaxWidth().height(2.5.dp).background(Color(0xFFAAAAAA)))
                Box(modifier = Modifier.fillMaxWidth(0.85f).height(2.5.dp).background(Color(0xFFAAAAAA)))
                Box(modifier = Modifier.fillMaxWidth(0.70f).height(2.5.dp).background(Color(0xFFAAAAAA)))
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            BasicText(
                text = source.displayName,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, color = c.textStrong),
            )
            Spacer(modifier = Modifier.height(2.dp))
            BasicText(
                text = subParts.joinToString(" · "),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.5.sp, color = c.secondaryText),
            )
        }
        BasicText(
            text = stringResource(R.string.convfrom_view_btn),
            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = FromPdfGreen),
            modifier = Modifier.clickable(enabled = enabled, onClick = onView).padding(horizontal = 8.dp, vertical = 6.dp),
        )
        BasicText(
            text = stringResource(R.string.conv_change_file),
            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = FromPdfGreen),
            modifier = Modifier.clickable(enabled = enabled, onClick = onChange).padding(horizontal = 6.dp, vertical = 6.dp),
        )
    }
    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))
}

@Composable
private fun FromPdfTabChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val c = HoloTheme.colors
    Column(
        modifier = modifier.clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BasicText(
            text = label,
            style = TextStyle(
                fontFamily = HoloFonts.Roboto,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = if (selected) FromPdfGreen else c.secondaryText,
            ),
            modifier = Modifier.padding(vertical = 13.dp),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (selected) 2.5.dp else 1.dp)
                .background(if (selected) FromPdfGreen else c.divider),
        )
    }
}

@Composable
private fun PageChipSelectorGrid(
    pageCount: Int,
    selected: Set<Int>,
    onToggle: (Int) -> Unit,
) {
    val c = HoloTheme.colors
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val rows = (0 until pageCount).chunked(6)
        for (row in rows) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (idx in row) {
                    val isSel = idx in selected
                    Box(
                        modifier = Modifier
                            .size(width = 46.dp, height = 36.dp)
                            .background(if (isSel) FromPdfGreen else c.actionBar, RoundedCornerShape(3.dp))
                            .border(1.dp, if (isSel) FromPdfGreen else c.divider, RoundedCornerShape(3.dp))
                            .clickable { onToggle(idx) },
                        contentAlignment = Alignment.Center,
                    ) {
                        BasicText(
                            text = "${idx + 1}",
                            style = TextStyle(
                                fontFamily = HoloFonts.Roboto,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSel) Color(0xFF0A0A0A) else c.textStrong,
                            ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FromPdfRadioRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val c = HoloTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            BasicText(title, style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, color = c.textStrong))
            Spacer(modifier = Modifier.height(2.dp))
            BasicText(subtitle, style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.5.sp, color = c.secondaryText))
        }
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .border(2.dp, if (selected) FromPdfGreen else c.secondaryText, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Box(modifier = Modifier.size(11.dp).clip(CircleShape).background(FromPdfGreen))
            }
        }
    }
    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))
}

@Composable
private fun FromPdfChoiceRow(title: String, summary: String, onClick: () -> Unit) {
    val c = HoloTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            BasicText(title, style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, color = c.textStrong))
            Spacer(modifier = Modifier.height(2.dp))
            BasicText(summary, style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.5.sp, color = c.secondaryText))
        }
        BasicText("›", style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 20.sp, color = c.secondaryText))
    }
    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))
}

@Composable
private fun PdfaCheckRow(title: String, subtitle: String, showCheck: Boolean) {
    val c = HoloTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showCheck) {
            BasicText(
                text = "✓",
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = FromPdfGreen),
                modifier = Modifier.width(32.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            BasicText(title, style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, color = c.textStrong))
            Spacer(modifier = Modifier.height(2.dp))
            BasicText(subtitle, style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.5.sp, color = c.secondaryText))
        }
    }
    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))
}

@Composable
private fun FromPdfBottomButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    val c = HoloTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .background(if (enabled) c.actionBar else c.page)
            .border(1.dp, c.divider)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = label,
            style = TextStyle(
                fontFamily = HoloFonts.Roboto,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                color = if (enabled) Color.White else c.secondaryText,
            ),
        )
    }
}

@Composable
private fun PageSelectDialog(
    pageCount: Int,
    selected: Set<Int>,
    onUpdate: (Set<Int>) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = HoloTheme.colors
    HoloDialog(
        title = stringResource(R.string.convfrom_pages_row),
        onDismissRequest = onDismiss,
        negativeText = stringResource(R.string.convfrom_select_all),
        onNegative = { onUpdate((0 until pageCount).toSet()) },
        positiveText = stringResource(R.string.action_done),
        onPositive = onDismiss,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            PageChipSelectorGrid(
                pageCount = pageCount,
                selected = selected,
                onToggle = { idx ->
                    val next = selected.toMutableSet()
                    if (idx in next && next.size > 1) next.remove(idx) else next.add(idx)
                    onUpdate(next)
                },
            )
            BasicText(
                text = stringResource(R.string.convfrom_n_of_m_pages, selected.size, pageCount),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.5.sp, color = c.secondaryText),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
    }
}
