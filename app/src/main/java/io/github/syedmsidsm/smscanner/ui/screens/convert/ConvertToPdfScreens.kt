package io.github.syedmsidsm.smscanner.ui.screens.convert

import android.graphics.Bitmap
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import io.github.syedmsidsm.smscanner.R
import io.github.syedmsidsm.smscanner.data.settings.PageSize
import io.github.syedmsidsm.smscanner.di.AppContainer
import io.github.syedmsidsm.smscanner.domain.office.DocxToHtml
import io.github.syedmsidsm.smscanner.domain.office.HtmlPdfPrinter
import io.github.syedmsidsm.smscanner.domain.office.PicturesToPdfEngine
import io.github.syedmsidsm.smscanner.domain.office.PptxToHtml
import io.github.syedmsidsm.smscanner.domain.office.SafeOfficeZip
import io.github.syedmsidsm.smscanner.domain.office.UnsafeOfficeFileException
import io.github.syedmsidsm.smscanner.domain.office.XlsxToHtml
import io.github.syedmsidsm.smscanner.domain.scan.ImageOrientation
import io.github.syedmsidsm.smscanner.ui.holo.HoloCheckbox
import io.github.syedmsidsm.smscanner.ui.holo.HoloDialog
import io.github.syedmsidsm.smscanner.ui.holo.HoloFonts
import io.github.syedmsidsm.smscanner.ui.holo.HoloSectionHeader
import io.github.syedmsidsm.smscanner.ui.holo.HoloTheme
import io.github.syedmsidsm.smscanner.ui.holo.SMscannerLogo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private val ConvertGreen = Color(0xFF33D69B)

enum class OfficeFileKind { WORD, EXCEL, POWERPOINT }

/**
 * Board 15 (08 Tool screens): Pictures to PDF (SPEC Block 21.1).
 * Ordered 3-column grid (tap two to swap, long-press to remove, + ADD),
 * Page size (A4 / Letter / Same as picture), Margins (None / Small / Big), Read the text.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PicturesToPdfScreen(
    initialUris: List<Uri>,
    defaultReadText: Boolean,
    container: AppContainer,
    onBack: () -> Unit,
    onCreatedDoc: (String) -> Unit,
) {
    val context = LocalContext.current
    val c = HoloTheme.colors
    val scope = rememberCoroutineScope()

    var uris by remember(initialUris) { mutableStateOf(initialUris) }
    val thumbs = remember { mutableStateMapOf<Uri, Bitmap>() }
    var swapFirstIdx by remember { mutableIntStateOf(-1) }
    var pageSize by remember { mutableStateOf(PageSize.A4) }
    var margin by remember { mutableStateOf(PicturesToPdfEngine.PictureMargin.SMALL) }
    var readText by remember(defaultReadText) { mutableStateOf(defaultReadText) }
    var showPageSizeDialog by remember { mutableStateOf(false) }
    var showMarginDialog by remember { mutableStateOf(false) }
    var isBuilding by remember { mutableStateOf(false) }

    BackHandler(onBack = onBack)

    val addPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(),
    ) { added ->
        if (added.isNotEmpty()) uris = uris + added
    }

    LaunchedEffect(uris) {
        for (u in uris) {
            if (thumbs.containsKey(u)) continue
            val bmp = withContext(Dispatchers.IO) {
                val tmp = File(context.cacheDir, "p2p_thumb_${System.nanoTime()}.jpg")
                try {
                    if (ImageOrientation.copyUriToUprightJpeg(context.contentResolver, u, tmp)) {
                        ImageOrientation.decodeThumbnail(tmp, 320)
                    } else {
                        null
                    }
                } finally {
                    tmp.delete()
                }
            }
            if (bmp != null) thumbs[u] = bmp
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.page)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        ConvertTopBar(
            title = stringResource(R.string.conv_pic_title),
            subtitle = stringResource(R.string.conv_pic_count, uris.size),
            onBack = onBack,
            trailingActionLabel = stringResource(R.string.scan_collage_add_photo),
            onTrailingAction = {
                addPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            BasicText(
                text = if (swapFirstIdx >= 0) {
                    stringResource(R.string.scan_collage_swap_hint)
                } else {
                    stringResource(R.string.conv_pic_hint)
                },
                style = TextStyle(
                    fontFamily = HoloFonts.Roboto,
                    fontSize = 12.5.sp,
                    color = if (swapFirstIdx >= 0) ConvertGreen else c.secondaryText,
                ),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            )
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))

            // 3-column numbered thumbnail grid
            val rows = uris.chunked(3)
            Column(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                rows.forEachIndexed { rowIdx, rowUris ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        for (col in 0 until 3) {
                            val idx = rowIdx * 3 + col
                            val uri = rowUris.getOrNull(col)
                            if (uri != null) {
                                val isSwapSrc = swapFirstIdx == idx
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(0.85f)
                                        .background(if (c.isDark) Color(0xFF1A1A1A) else Color(0xFFEEEEEE))
                                        .border(if (isSwapSrc) 2.5.dp else 1.dp, if (isSwapSrc) ConvertGreen else c.divider)
                                        .combinedClickable(
                                            onClick = {
                                                if (swapFirstIdx < 0) {
                                                    swapFirstIdx = idx
                                                } else if (swapFirstIdx == idx) {
                                                    swapFirstIdx = -1
                                                } else {
                                                    val copy = uris.toMutableList()
                                                    val tmp = copy[swapFirstIdx]
                                                    copy[swapFirstIdx] = copy[idx]
                                                    copy[idx] = tmp
                                                    uris = copy
                                                    swapFirstIdx = -1
                                                }
                                            },
                                            onLongClick = {
                                                if (uris.size > 1) {
                                                    uris = uris.toMutableList().also { it.removeAt(idx) }
                                                    swapFirstIdx = -1
                                                }
                                            },
                                        ),
                                ) {
                                    val bmp = thumbs[uri]
                                    if (bmp != null) {
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .background(ConvertGreen)
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                    ) {
                                        BasicText(
                                            text = "${idx + 1}",
                                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0A0A0A)),
                                        )
                                    }
                                }
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            HoloSectionHeader(title = stringResource(R.string.conv_sec_pages))

            ConvertChoiceRow(
                title = stringResource(R.string.scan_collage_page_size),
                summary = when (pageSize) {
                    PageSize.AUTO -> stringResource(R.string.conv_pic_size_same)
                    PageSize.LETTER -> "Letter · fitted inside"
                    else -> "A4 · fitted inside"
                },
                onClick = { showPageSizeDialog = true },
            )
            ConvertChoiceRow(
                title = stringResource(R.string.conv_pic_margins),
                summary = when (margin) {
                    PicturesToPdfEngine.PictureMargin.NONE -> stringResource(R.string.scan_collage_none)
                    PicturesToPdfEngine.PictureMargin.SMALL -> stringResource(R.string.conv_margin_small)
                    PicturesToPdfEngine.PictureMargin.BIG -> stringResource(R.string.conv_margin_big)
                },
                onClick = { showMarginDialog = true },
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Checkbox) { readText = !readText }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    BasicText(stringResource(R.string.conv_pic_read_text), style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, color = c.textStrong))
                    Spacer(modifier = Modifier.height(2.dp))
                    BasicText(stringResource(R.string.conv_pic_read_text_sub), style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.5.sp, color = c.secondaryText))
                }
                HoloCheckbox(checked = readText, onCheckedChange = { readText = it })
            }
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))
        }

        ConvertBottomButton(
            label = if (isBuilding) {
                stringResource(R.string.conv_working)
            } else {
                "✓  ${stringResource(R.string.conv_pic_make_btn, uris.size)}"
            },
            enabled = uris.isNotEmpty() && !isBuilding,
            onClick = {
                isBuilding = true
                scope.launch {
                    val docId = PicturesToPdfEngine.buildFromUris(context, container, uris, pageSize, margin, readText)
                    isBuilding = false
                    if (docId != null) {
                        onCreatedDoc(docId)
                    } else {
                        Toast.makeText(context, R.string.conv_failed_toast, Toast.LENGTH_SHORT).show()
                    }
                }
            },
        )
    }

    if (showPageSizeDialog) {
        HoloDialog(
            title = stringResource(R.string.scan_collage_page_size),
            onDismissRequest = { showPageSizeDialog = false },
            negativeText = stringResource(R.string.viewer_cancel),
            onNegative = { showPageSizeDialog = false },
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp)) {
                val opts = listOf(
                    PageSize.A4 to "A4",
                    PageSize.LETTER to "Letter",
                    PageSize.AUTO to stringResource(R.string.conv_pic_size_same),
                )
                for ((ps, label) in opts) {
                    BasicText(
                        text = label,
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.5.sp, color = if (ps == pageSize) ConvertGreen else c.textStrong),
                        modifier = Modifier.fillMaxWidth().clickable { pageSize = ps; showPageSizeDialog = false }.padding(vertical = 10.dp),
                    )
                }
            }
        }
    }

    if (showMarginDialog) {
        HoloDialog(
            title = stringResource(R.string.conv_pic_margins),
            onDismissRequest = { showMarginDialog = false },
            negativeText = stringResource(R.string.viewer_cancel),
            onNegative = { showMarginDialog = false },
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp)) {
                val opts = listOf(
                    PicturesToPdfEngine.PictureMargin.NONE to stringResource(R.string.scan_collage_none),
                    PicturesToPdfEngine.PictureMargin.SMALL to stringResource(R.string.conv_margin_small),
                    PicturesToPdfEngine.PictureMargin.BIG to stringResource(R.string.conv_margin_big),
                )
                for ((m, label) in opts) {
                    BasicText(
                        text = label,
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.5.sp, color = if (m == margin) ConvertGreen else c.textStrong),
                        modifier = Modifier.fillMaxWidth().clickable { margin = m; showMarginDialog = false }.padding(vertical = 10.dp),
                    )
                }
            }
        }
    }
}

/**
 * Board 16 (08 Tool screens): Shared screen for Word (.docx), Excel (.xlsx), and PowerPoint (.pptx) to PDF
 * (SPEC Block 21.2, 21.3, 21.4).
 */
@Composable
fun OfficeToPdfScreen(
    kind: OfficeFileKind,
    initialUri: Uri,
    initialFileName: String,
    initialSizeBytes: Long,
    container: AppContainer,
    onBack: () -> Unit,
    onChangeFile: () -> Unit,
    onCreatedDoc: (String) -> Unit,
) {
    val context = LocalContext.current
    val c = HoloTheme.colors
    val scope = rememberCoroutineScope()

    var pageSize by remember { mutableStateOf(PageSize.A4) }
    var orientation by remember { mutableStateOf(XlsxToHtml.SheetOrientation.AUTO) }
    var fitToWidth by remember { mutableStateOf(true) }
    var allSheets by remember(initialUri) { mutableStateOf<List<String>>(emptyList()) }
    var selectedSheets by remember(initialUri) { mutableStateOf<Set<String>>(emptySet()) }
    var slideCount by remember(initialUri) { mutableIntStateOf(0) }
    var showPageSizeDialog by remember { mutableStateOf(false) }
    var showOrientDialog by remember { mutableStateOf(false) }
    var showSheetsDialog by remember { mutableStateOf(false) }
    var isConverting by remember { mutableStateOf(false) }

    BackHandler(onBack = onBack)

    // Probe sheet names (Excel) or slide count (PowerPoint) safely under S2/S3
    LaunchedEffect(initialUri, kind) {
        withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openInputStream(initialUri)?.use { stream ->
                    when (kind) {
                        OfficeFileKind.EXCEL -> {
                            val names = XlsxToHtml.listSheetNames(stream)
                            allSheets = names
                            selectedSheets = names.toSet()
                        }
                        OfficeFileKind.POWERPOINT -> {
                            slideCount = PptxToHtml.countSlides(stream)
                        }
                        OfficeFileKind.WORD -> Unit
                    }
                }
            }
        }
    }

    val title = when (kind) {
        OfficeFileKind.WORD -> stringResource(R.string.conv_word_title)
        OfficeFileKind.EXCEL -> stringResource(R.string.conv_excel_title)
        OfficeFileKind.POWERPOINT -> stringResource(R.string.conv_ppt_title)
    }
    val sizeKb = (initialSizeBytes / 1024L).coerceAtLeast(1L)
    val fileSub = when {
        kind == OfficeFileKind.EXCEL && allSheets.isNotEmpty() -> "${allSheets.size} sheets · $sizeKb KB"
        kind == OfficeFileKind.POWERPOINT && slideCount > 0 -> "$slideCount slides · $sizeKb KB"
        else -> "$sizeKb KB"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.page)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        ConvertTopBar(title = title, subtitle = null, onBack = onBack)

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            HoloSectionHeader(title = stringResource(R.string.conv_sec_file))
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    BasicText(
                        text = initialFileName,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, color = c.textStrong),
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    BasicText(
                        text = fileSub,
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.5.sp, color = c.secondaryText),
                    )
                }
                BasicText(
                    text = stringResource(R.string.convfrom_view_btn),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = ConvertGreen),
                    modifier = Modifier
                        .clickable(enabled = !isConverting) {
                            val viewIntent = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
                                setDataAndType(initialUri, context.contentResolver.getType(initialUri) ?: "*/*")
                                addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            runCatching { context.startActivity(viewIntent) }
                        }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                )
                BasicText(
                    text = stringResource(R.string.conv_change_file),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = ConvertGreen),
                    modifier = Modifier.clickable(enabled = !isConverting, onClick = onChangeFile).padding(6.dp),
                )
            }
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))

            HoloSectionHeader(title = stringResource(R.string.conv_sec_pages))

            if (kind != OfficeFileKind.POWERPOINT) {
                ConvertChoiceRow(
                    title = stringResource(R.string.scan_collage_page_size),
                    summary = pageSize.name,
                    onClick = { showPageSizeDialog = true },
                )
            }

            if (kind == OfficeFileKind.EXCEL) {
                ConvertChoiceRow(
                    title = stringResource(R.string.conv_excel_orientation),
                    summary = when (orientation) {
                        XlsxToHtml.SheetOrientation.AUTO -> stringResource(R.string.conv_excel_orient_auto)
                        XlsxToHtml.SheetOrientation.PORTRAIT -> stringResource(R.string.scan_collage_portrait)
                        XlsxToHtml.SheetOrientation.LANDSCAPE -> stringResource(R.string.scan_collage_landscape)
                    },
                    onClick = { showOrientDialog = true },
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Checkbox) { fitToWidth = !fitToWidth }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        BasicText(stringResource(R.string.conv_excel_fit_width), style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, color = c.textStrong))
                        Spacer(modifier = Modifier.height(2.dp))
                        BasicText(stringResource(R.string.conv_excel_fit_width_sub), style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.5.sp, color = c.secondaryText))
                    }
                    HoloCheckbox(checked = fitToWidth, onCheckedChange = { fitToWidth = it })
                }
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))

                if (allSheets.size > 1) {
                    ConvertChoiceRow(
                        title = stringResource(R.string.conv_excel_sheets),
                        summary = if (selectedSheets.size == allSheets.size) {
                            stringResource(R.string.conv_excel_all_sheets, allSheets.size)
                        } else {
                            "${selectedSheets.size} of ${allSheets.size} sheets"
                        },
                        onClick = { showSheetsDialog = true },
                    )
                }
            }

            val honestNote = when (kind) {
                OfficeFileKind.WORD -> stringResource(R.string.conv_word_note)
                OfficeFileKind.EXCEL -> stringResource(R.string.conv_excel_note)
                OfficeFileKind.POWERPOINT -> stringResource(R.string.conv_ppt_note)
            }
            BasicText(
                text = honestNote,
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, lineHeight = 19.sp, color = c.secondaryText),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            )
        }

        ConvertBottomButton(
            label = if (isConverting) stringResource(R.string.conv_working) else "✓  ${stringResource(R.string.conv_convert_btn)}",
            enabled = !isConverting,
            onClick = {
                isConverting = true
                scope.launch {
                    val tmpPdf = File(context.cacheDir, "office_conv_${System.nanoTime()}.pdf")
                    try {
                        val (html, landscape) = withContext(Dispatchers.IO) {
                            val stream = context.contentResolver.openInputStream(initialUri)
                                ?: error("Cannot open selected file")
                            stream.use { input ->
                                val cssSize = when (pageSize) {
                                    PageSize.LETTER -> "Letter"
                                    PageSize.LEGAL -> "Legal"
                                    else -> "A4"
                                }
                                when (kind) {
                                    OfficeFileKind.WORD -> DocxToHtml.convert(input, cssSize) to false
                                    OfficeFileKind.EXCEL -> {
                                        val r = XlsxToHtml.convert(input, selectedSheets, orientation, fitToWidth, cssSize)
                                        r.html to r.isLandscape
                                    }
                                    OfficeFileKind.POWERPOINT -> {
                                        val r = PptxToHtml.convert(input)
                                        r.html to true
                                    }
                                }
                            }
                        }
                        val ok = HtmlPdfPrinter.renderHtmlToPdfFile(context, html, tmpPdf, pageSize, landscape)
                        val baseName = initialFileName.substringBeforeLast('.').ifBlank { title }
                        val docId = if (ok) {
                            HtmlPdfPrinter.importGeneratedPdfAsDocument(context, container, tmpPdf, baseName, pageSize)
                        } else {
                            null
                        }
                        isConverting = false
                        if (docId != null) {
                            onCreatedDoc(docId)
                        } else {
                            Toast.makeText(context, R.string.conv_failed_toast, Toast.LENGTH_LONG).show()
                        }
                    } catch (e: UnsafeOfficeFileException) {
                        android.util.Log.e("ConvertToPdf", "Unsafe office file: ${e.javaClass.simpleName}")
                        isConverting = false
                        Toast.makeText(context, e.message ?: "File refused for safety", Toast.LENGTH_LONG).show()
                    } catch (e: Exception) {
                        android.util.Log.e("ConvertToPdf", "Office conversion failed: ${e.javaClass.simpleName}")
                        isConverting = false
                        Toast.makeText(context, R.string.conv_failed_toast, Toast.LENGTH_LONG).show()
                    } finally {
                        tmpPdf.delete()
                    }
                }
            },
        )
    }

    if (showPageSizeDialog) {
        HoloDialog(
            title = stringResource(R.string.scan_collage_page_size),
            onDismissRequest = { showPageSizeDialog = false },
            negativeText = stringResource(R.string.viewer_cancel),
            onNegative = { showPageSizeDialog = false },
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp)) {
                for (ps in listOf(PageSize.A4, PageSize.LETTER, PageSize.LEGAL)) {
                    BasicText(
                        text = ps.name,
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.5.sp, color = if (ps == pageSize) ConvertGreen else c.textStrong),
                        modifier = Modifier.fillMaxWidth().clickable { pageSize = ps; showPageSizeDialog = false }.padding(vertical = 10.dp),
                    )
                }
            }
        }
    }

    if (showOrientDialog) {
        HoloDialog(
            title = stringResource(R.string.conv_excel_orientation),
            onDismissRequest = { showOrientDialog = false },
            negativeText = stringResource(R.string.viewer_cancel),
            onNegative = { showOrientDialog = false },
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp)) {
                val opts = listOf(
                    XlsxToHtml.SheetOrientation.AUTO to stringResource(R.string.conv_excel_orient_auto),
                    XlsxToHtml.SheetOrientation.PORTRAIT to stringResource(R.string.scan_collage_portrait),
                    XlsxToHtml.SheetOrientation.LANDSCAPE to stringResource(R.string.scan_collage_landscape),
                )
                for ((o, label) in opts) {
                    BasicText(
                        text = label,
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.5.sp, color = if (o == orientation) ConvertGreen else c.textStrong),
                        modifier = Modifier.fillMaxWidth().clickable { orientation = o; showOrientDialog = false }.padding(vertical = 10.dp),
                    )
                }
            }
        }
    }

    if (showSheetsDialog) {
        HoloDialog(
            title = stringResource(R.string.conv_excel_sheets),
            onDismissRequest = { showSheetsDialog = false },
            negativeText = stringResource(R.string.viewer_cancel),
            onNegative = { showSheetsDialog = false },
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                for (name in allSheets) {
                    val checked = name in selectedSheets
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val next = selectedSheets.toMutableSet()
                                if (checked && next.size > 1) next.remove(name) else next.add(name)
                                selectedSheets = next
                            }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        HoloCheckbox(checked = checked, onCheckedChange = {
                            val next = selectedSheets.toMutableSet()
                            if (checked && next.size > 1) next.remove(name) else next.add(name)
                            selectedSheets = next
                        })
                        Spacer(modifier = Modifier.width(10.dp))
                        BasicText(name, style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.sp, color = c.textStrong))
                    }
                }
            }
        }
    }
}

/**
 * Board 17 (08 Tool screens): Web page to PDF (SPEC Block 21.5, S4: http/https only, file access off).
 */
@Composable
fun WebToPdfScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onCreatedDoc: (String) -> Unit,
) {
    val context = LocalContext.current
    val c = HoloTheme.colors
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }

    var addressInput by remember { mutableStateOf("") }
    var loadedUrl by remember { mutableStateOf<String?>(null) }
    var isEditingUrl by remember { mutableStateOf(true) }
    var pageTitle by remember { mutableStateOf("") }
    var pageSize by remember { mutableStateOf(PageSize.A4) }
    var includeImages by remember { mutableStateOf(true) }
    var showPageSizeDialog by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var isLoadingPage by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    BackHandler {
        if (isEditingUrl && loadedUrl != null) {
            keyboard?.hide()
            isEditingUrl = false
        } else {
            onBack()
        }
    }

    // Request keyboard focus cleanly ONLY when in pure-Compose editing mode (zero WebView mounted!)
    LaunchedEffect(isEditingUrl) {
        if (isEditingUrl) {
            delay(120L)
            runCatching { focusRequester.requestFocus() }
            keyboard?.show()
        }
    }

    fun readClipboardUrl(): String? {
        val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
        val clip = cm?.primaryClip ?: return null
        for (i in 0 until clip.itemCount) {
            val item = clip.getItemAt(i) ?: continue
            val candidates = listOfNotNull(
                item.text?.toString(),
                item.uri?.toString(),
                runCatching { item.coerceToText(context)?.toString() }.getOrNull(),
            )
            for (raw in candidates) {
                val t = raw.trim()
                if (t.isNotEmpty()) return t
            }
        }
        return null
    }

    fun resolveInputToSafeUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        // Extract first http/https link if copied alongside extra text
        val match = Regex("https?://\\S+", RegexOption.IGNORE_CASE).find(trimmed)
        val candidate = match?.value?.trimEnd('.', ',', ')', ']', '"', '\'') ?: trimmed
        SafeOfficeZip.normalizeHttpUrl(candidate)?.let { return it }
        // Reject any explicit non-http/https scheme (file:, content:, javascript:, etc. — SPEC S4)
        if (candidate.contains(':')) return null
        // Plain word or search query without dots (e.g. "wikipedia" or "sustainable living") -> DuckDuckGo https search
        val encoded = java.net.URLEncoder.encode(candidate, "UTF-8")
        return "https://duckduckgo.com/?q=$encoded"
    }

    fun submitAddress(raw: String) {
        val valid = resolveInputToSafeUrl(raw)
        if (valid == null) {
            Toast.makeText(context, R.string.conv_web_invalid_url, Toast.LENGTH_SHORT).show()
            return
        }
        keyboard?.hide()
        addressInput = valid
        loadedUrl = valid
        isLoadingPage = true
        isEditingUrl = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.page)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        ConvertTopBar(title = stringResource(R.string.conv_web_title), subtitle = null, onBack = onBack)

        if (isEditingUrl || loadedUrl == null) {
            // PURE COMPOSE URL ENTRY VIEW (NO WebView in hierarchy -> 100% reliable typing, long-press Paste & Samsung Clipboard!)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                BasicText(
                    text = stringResource(R.string.conv_web_address_label),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = ConvertGreen),
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .background(if (c.isDark) Color(0xFF1C1C1C) else Color(0xFFF5F5F5), RoundedCornerShape(4.dp))
                        .border(2.dp, ConvertGreen, RoundedCornerShape(4.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (addressInput.isEmpty()) {
                            BasicText(
                                text = stringResource(R.string.conv_web_placeholder),
                                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, color = c.secondaryText),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            value = addressInput,
                            onValueChange = { addressInput = it },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Uri,
                                imeAction = ImeAction.Go,
                            ),
                            keyboardActions = KeyboardActions(
                                onGo = { submitAddress(addressInput) },
                            ),
                            cursorBrush = SolidColor(ConvertGreen),
                            textStyle = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.5.sp, color = c.textStrong),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester),
                        )
                    }
                    if (addressInput.isNotEmpty()) {
                        BasicText(
                            text = "✕",
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, color = c.secondaryText),
                            modifier = Modifier
                                .clickable { addressInput = "" }
                                .padding(start = 8.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .background(if (c.isDark) Color(0xFF222222) else Color(0xFFE8E8E8), RoundedCornerShape(4.dp))
                            .border(1.dp, ConvertGreen, RoundedCornerShape(4.dp))
                            .clickable {
                                val clip = readClipboardUrl()
                                if (!clip.isNullOrEmpty()) {
                                    submitAddress(clip)
                                } else {
                                    Toast.makeText(context, R.string.conv_web_clipboard_empty, Toast.LENGTH_SHORT).show()
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        BasicText(
                            text = stringResource(R.string.conv_web_paste_full),
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = ConvertGreen),
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .background(
                                if (addressInput.isNotBlank()) ConvertGreen else (if (c.isDark) Color(0xFF2A2A2A) else Color(0xFFD6D6D6)),
                                RoundedCornerShape(4.dp),
                            )
                            .clickable(enabled = addressInput.isNotBlank()) {
                                submitAddress(addressInput)
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        BasicText(
                            text = stringResource(R.string.conv_web_load_btn),
                            style = TextStyle(
                                fontFamily = HoloFonts.Roboto,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (addressInput.isNotBlank()) Color(0xFF0A0A0A) else c.secondaryText,
                            ),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
                BasicText(
                    text = stringResource(R.string.conv_web_empty_hint),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.5.sp, lineHeight = 20.sp, color = c.secondaryText),
                )
            }
        } else {
            // LIVE WEB PREVIEW VIEW (Board 17 Holo address bar + interactive preview + Save as PDF)
            val currentUrl = loadedUrl.orEmpty()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        webViewRef = null
                        isEditingUrl = true
                    }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                BasicText(
                    text = stringResource(R.string.conv_web_address_label),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = ConvertGreen),
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BasicText(
                        text = currentUrl,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.5.sp, color = c.textStrong),
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    BasicText(
                        text = stringResource(R.string.conv_web_edit_btn),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = ConvertGreen),
                        modifier = Modifier
                            .clickable {
                                webViewRef = null
                                isEditingUrl = true
                            }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                    )
                    BasicText(
                        text = "↻",
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = ConvertGreen),
                        modifier = Modifier
                            .clickable {
                                isLoadingPage = true
                                webViewRef?.reload()
                            }
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(ConvertGreen))
                if (isLoadingPage) {
                    Spacer(modifier = Modifier.height(4.dp))
                    BasicText(
                        text = stringResource(R.string.conv_web_loading),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 11.5.sp, color = ConvertGreen),
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(if (c.isDark) Color(0xFF141414) else Color(0xFFEAEAEA))
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.White)
                        .border(1.dp, c.divider),
                ) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            WebView(ctx).apply {
                                HtmlPdfPrinter.applyS4Settings(this, allowJavaScript = true, loadImages = includeImages)
                                webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                        val nextUrl = request?.url?.toString().orEmpty()
                                        val safe = SafeOfficeZip.normalizeHttpUrl(nextUrl)
                                        if (safe == null) return true // Block non-http/https (SPEC S4)
                                        loadedUrl = safe
                                        addressInput = safe
                                        return false
                                    }

                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        isLoadingPage = false
                                        pageTitle = view?.title.orEmpty()
                                        if (!url.isNullOrBlank() && SafeOfficeZip.normalizeHttpUrl(url) != null) {
                                            loadedUrl = url
                                            addressInput = url
                                        }
                                    }
                                }
                                webViewRef = this
                                loadUrl(currentUrl)
                            }
                        },
                        update = { wv ->
                            wv.settings.loadsImagesAutomatically = includeImages
                            wv.settings.blockNetworkImage = !includeImages
                        },
                    )
                }
            }
        }

        ConvertChoiceRow(
            title = stringResource(R.string.scan_collage_page_size),
            summary = pageSize.name,
            onClick = { showPageSizeDialog = true },
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Checkbox) {
                    includeImages = !includeImages
                    webViewRef?.let { wv ->
                        HtmlPdfPrinter.applyS4Settings(wv, allowJavaScript = true, loadImages = includeImages)
                        loadedUrl?.let { wv.reload() }
                    }
                }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText(
                text = stringResource(R.string.conv_web_bg_images),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.5.sp, color = c.textStrong),
                modifier = Modifier.weight(1f),
            )
            HoloCheckbox(
                checked = includeImages,
                onCheckedChange = {
                    includeImages = it
                    webViewRef?.let { wv ->
                        HtmlPdfPrinter.applyS4Settings(wv, allowJavaScript = true, loadImages = includeImages)
                        loadedUrl?.let { wv.reload() }
                    }
                },
            )
        }
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))
        BasicText(
            text = stringResource(R.string.conv_web_note),
            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.sp, color = c.secondaryText),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        )

        ConvertBottomButton(
            label = if (isSaving) stringResource(R.string.conv_working) else "✓  ${stringResource(R.string.conv_web_save_btn)}",
            enabled = loadedUrl != null && !isEditingUrl && !isSaving,
            onClick = {
                val wv = webViewRef ?: return@ConvertBottomButton
                isSaving = true
                scope.launch {
                    val tmpPdf = File(context.cacheDir, "web_conv_${System.nanoTime()}.pdf")
                    try {
                        val ok = HtmlPdfPrinter.renderLiveWebViewToPdfFile(
                            webView = wv,
                            outFile = tmpPdf,
                            pageSize = pageSize,
                            landscape = false,
                            includeBackgrounds = includeImages,
                        )
                        val docName = pageTitle.ifBlank {
                            loadedUrl?.removePrefix("https://")?.removePrefix("http://")?.substringBefore('/') ?: "Web page"
                        }.take(48)
                        val docId = if (ok) {
                            HtmlPdfPrinter.importGeneratedPdfAsDocument(context, container, tmpPdf, docName, pageSize)
                        } else {
                            null
                        }
                        isSaving = false
                        if (docId != null) {
                            onCreatedDoc(docId)
                        } else {
                            Toast.makeText(context, R.string.conv_failed_toast, Toast.LENGTH_LONG).show()
                        }
                    } catch (e: Exception) {
                        android.util.Log.e("ConvertToPdf", "Web to PDF failed: ${e.javaClass.simpleName}")
                        isSaving = false
                        Toast.makeText(context, R.string.conv_failed_toast, Toast.LENGTH_LONG).show()
                    } finally {
                        tmpPdf.delete()
                    }
                }
            },
        )
    }

    if (showPageSizeDialog) {
        HoloDialog(
            title = stringResource(R.string.scan_collage_page_size),
            onDismissRequest = { showPageSizeDialog = false },
            negativeText = stringResource(R.string.viewer_cancel),
            onNegative = { showPageSizeDialog = false },
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp)) {
                for (ps in listOf(PageSize.A4, PageSize.LETTER, PageSize.LEGAL)) {
                    BasicText(
                        text = ps.name,
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.5.sp, color = if (ps == pageSize) ConvertGreen else c.textStrong),
                        modifier = Modifier.fillMaxWidth().clickable { pageSize = ps; showPageSizeDialog = false }.padding(vertical = 10.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ConvertTopBar(
    title: String,
    subtitle: String?,
    onBack: () -> Unit,
    trailingActionLabel: String? = null,
    onTrailingAction: (() -> Unit)? = null,
) {
    val c = HoloTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .background(c.actionBar)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .clickable(role = Role.Button, onClick = onBack)
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText("‹", style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 26.sp, color = c.textStrong))
            Spacer(modifier = Modifier.width(6.dp))
            SMscannerLogo(modifier = Modifier.size(30.dp).clip(RoundedCornerShape(6.dp)))
        }
        Column(modifier = Modifier.weight(1f).padding(start = 6.dp)) {
            BasicText(
                text = title,
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Light, fontSize = 20.sp, color = c.textStrong),
            )
            if (!subtitle.isNullOrBlank()) {
                BasicText(
                    text = subtitle,
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.sp, color = c.secondaryText),
                )
            }
        }
        if (trailingActionLabel != null && onTrailingAction != null) {
            BasicText(
                text = trailingActionLabel,
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = ConvertGreen),
                modifier = Modifier.clickable(onClick = onTrailingAction).padding(horizontal = 10.dp, vertical = 8.dp),
            )
        }
    }
    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.actionBarEdge))
}

@Composable
private fun ConvertChoiceRow(title: String, summary: String, onClick: () -> Unit) {
    val c = HoloTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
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
private fun ConvertBottomButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    val c = HoloTheme.colors
    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.actionBarEdge))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .background(c.actionBar)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            text = label,
            style = TextStyle(
                fontFamily = HoloFonts.Roboto,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = if (enabled) ConvertGreen else c.secondaryText,
            ),
        )
    }
}
