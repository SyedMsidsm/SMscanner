package io.github.syedmsidsm.smscanner.ui.screens.optimize

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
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
import io.github.syedmsidsm.smscanner.R
import io.github.syedmsidsm.smscanner.data.settings.OcrLanguage
import io.github.syedmsidsm.smscanner.di.AppContainer
import io.github.syedmsidsm.smscanner.domain.edittools.EditToolResult
import io.github.syedmsidsm.smscanner.domain.edittools.EditToolSource
import io.github.syedmsidsm.smscanner.domain.edittools.EditToolsRunner
import io.github.syedmsidsm.smscanner.domain.optimize.MakeSearchableEngine
import io.github.syedmsidsm.smscanner.domain.optimize.PdfCompressEngine
import io.github.syedmsidsm.smscanner.domain.optimize.PdfRepairEngine
import io.github.syedmsidsm.smscanner.domain.viewer.IncomingFileValidator
import io.github.syedmsidsm.smscanner.ui.holo.HoloCheckbox
import io.github.syedmsidsm.smscanner.ui.holo.HoloDialog
import io.github.syedmsidsm.smscanner.ui.holo.HoloFonts
import io.github.syedmsidsm.smscanner.ui.holo.HoloTheme
import io.github.syedmsidsm.smscanner.ui.screens.viewer.FileViewerActivity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private val OptGreen = Color(0xFF33D69B)
private val OptAmber = Color(0xFFF0B05C)

enum class Block24OptimizeKind {
    COMPRESS,
    REPAIR,
    MAKE_SEARCHABLE,
}

// ── 24.1 Compress PDF (08 Board 28) ─────────────────────────────────────────

@Composable
fun CompressToolScreen(
    source: EditToolSource,
    container: AppContainer,
    onChangeSource: () -> Unit,
    onBack: () -> Unit,
    onOpenDocument: (String) -> Unit,
) {
    val c = HoloTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val failedMsg = stringResource(R.string.opt_failed)

    var preset by remember { mutableStateOf(PdfCompressEngine.Preset.BALANCED) }
    var resolvedPdf by remember { mutableStateOf<File?>(null) }
    var estimate by remember { mutableStateOf<PdfCompressEngine.SizeEstimate?>(null) }
    var thumbBmp by remember { mutableStateOf<Bitmap?>(null) }

    var activeJob by remember { mutableStateOf<Job?>(null) }
    var progressPair by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var donePair by remember { mutableStateOf<Pair<PdfCompressEngine.CompressResult, EditToolResult>?>(null) }

    LaunchedEffect(source) {
        val (pdf, est, bmp) = withContext(Dispatchers.IO) {
            val f = runCatching { EditToolsRunner.resolveSourcePdf(context, container, source) }.getOrNull()
            val e = if (f != null) PdfCompressEngine.estimatePdf(context, f) else null
            val b = if (f != null) EditToolsRunner.renderPdfPagePreview(f, 0, maxWidthPx = 220) else null
            Triple(f, e, b)
        }
        resolvedPdf = pdf
        estimate = est
        thumbBmp?.recycle()
        thumbBmp = bmp
    }
    DisposableEffect(Unit) {
        onDispose {
            activeJob?.cancel()
            thumbBmp?.recycle()
        }
    }

    val working = progressPair != null
    BackHandler(enabled = true) {
        if (working) {
            activeJob?.cancel()
            progressPair = null
        } else {
            onBack()
        }
    }

    val origBytes = estimate?.originalBytes ?: resolvedPdf?.length() ?: 0L
    val estFor: (PdfCompressEngine.Preset) -> Long = { p ->
        estimate?.estimatedByPreset?.get(p) ?: origBytes
    }
    val chosenEstBytes = estFor(preset)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.page)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        OptTopBar(title = stringResource(R.string.opt_compress_title), onBack = { if (!working) onBack() })

        Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            OptSectionHeader(stringResource(R.string.opt_sec_document))
            OptChosenDocRow(
                title = source.displayName,
                subtitle = if (source.pageCount == 1) {
                    stringResource(R.string.opt_compress_doc_sub_one, PdfCompressEngine.formatBytes(origBytes))
                } else {
                    stringResource(R.string.opt_compress_doc_sub, source.pageCount, PdfCompressEngine.formatBytes(origBytes))
                },
                thumb = thumbBmp,
                onChange = { if (!working) onChangeSource() },
            )
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))

            OptSectionHeader(stringResource(R.string.opt_sec_size))
            OptRadioRow(
                title = stringResource(R.string.opt_compress_smallest),
                subtitle = stringResource(R.string.opt_compress_smallest_sub, PdfCompressEngine.formatBytes(estFor(PdfCompressEngine.Preset.SMALLEST))),
                selected = preset == PdfCompressEngine.Preset.SMALLEST,
                onClick = { preset = PdfCompressEngine.Preset.SMALLEST },
            )
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))
            OptRadioRow(
                title = stringResource(R.string.opt_compress_balanced),
                subtitle = stringResource(R.string.opt_compress_balanced_sub, PdfCompressEngine.formatBytes(estFor(PdfCompressEngine.Preset.BALANCED))),
                selected = preset == PdfCompressEngine.Preset.BALANCED,
                onClick = { preset = PdfCompressEngine.Preset.BALANCED },
            )
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))
            OptRadioRow(
                title = stringResource(R.string.opt_compress_under_5),
                subtitle = stringResource(R.string.opt_compress_under_5_sub, PdfCompressEngine.formatBytes(estFor(PdfCompressEngine.Preset.UNDER_5_MB))),
                selected = preset == PdfCompressEngine.Preset.UNDER_5_MB,
                onClick = { preset = PdfCompressEngine.Preset.UNDER_5_MB },
            )
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))
            OptRadioRow(
                title = stringResource(R.string.opt_compress_under_2),
                subtitle = stringResource(R.string.opt_compress_under_2_sub, PdfCompressEngine.formatBytes(estFor(PdfCompressEngine.Preset.UNDER_2_MB))),
                selected = preset == PdfCompressEngine.Preset.UNDER_2_MB,
                onClick = { preset = PdfCompressEngine.Preset.UNDER_2_MB },
            )
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))

            BasicText(
                text = stringResource(R.string.opt_compress_note),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, lineHeight = 19.sp, color = c.secondaryText),
            )
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))
        }

        OptBottomButton(
            label = stringResource(
                R.string.opt_compress_btn,
                PdfCompressEngine.formatBytes(origBytes),
                PdfCompressEngine.formatBytes(chosenEstBytes),
            ),
            enabled = !working && resolvedPdf != null,
            onClick = {
                val inPdf = resolvedPdf ?: return@OptBottomButton
                progressPair = 0 to source.pageCount.coerceAtLeast(1)
                activeJob = scope.launch {
                    val tmpOut = EditToolsRunner.tempWorkPdf(context, "compressed")
                    try {
                        val compRes = PdfCompressEngine.compressPdf(
                            context = context,
                            inputPdf = inPdf,
                            outputPdf = tmpOut,
                            preset = preset,
                            onProgress = { d, t -> progressPair = d to t },
                        )
                        val saved = EditToolsRunner.finalizeEditedPdf(
                            context = context,
                            container = container,
                            tempPdf = tmpOut,
                            sourceName = source.displayName,
                            suffix = "compressed",
                        )
                        progressPair = null
                        donePair = compRes to saved
                    } catch (_: CancellationException) {
                        progressPair = null
                    } catch (t: Throwable) {
                        progressPair = null
                        Toast.makeText(context, t.message ?: failedMsg, Toast.LENGTH_LONG).show()
                    } finally {
                        tmpOut.delete()
                    }
                }
            },
        )
    }

    progressPair?.let { (done, total) ->
        OptProgressDialog(
            title = stringResource(R.string.opt_compress_working_title),
            done = done,
            total = total,
            onCancel = {
                activeJob?.cancel()
                progressPair = null
            },
        )
    }

    donePair?.let { (compRes, saved) ->
        HoloDialog(
            title = stringResource(R.string.opt_compress_done_title),
            onDismissRequest = {
                donePair = null
                onBack()
            },
            negativeText = stringResource(R.string.opt_share),
            onNegative = { shareOptPdf(context, saved) },
            positiveText = stringResource(R.string.opt_open),
            onPositive = {
                donePair = null
                onBack()
                if (saved.docId != null) onOpenDocument(saved.docId) else openOptPdf(context, saved)
            },
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp)) {
                BasicText(
                    text = stringResource(
                        R.string.opt_compress_done_body,
                        PdfCompressEngine.formatBytes(compRes.originalBytes),
                        PdfCompressEngine.formatBytes(compRes.compressedBytes),
                    ),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Medium, fontSize = 17.sp, color = c.textStrong),
                )
                if (!compRes.reachedTarget && compRes.targetBytes != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    BasicText(
                        text = stringResource(R.string.opt_compress_target_missed, PdfCompressEngine.formatBytes(compRes.compressedBytes)),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.5.sp, lineHeight = 19.sp, color = OptAmber),
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                BasicText(
                    text = stringResource(R.string.opt_compress_saved_in, saved.outputName, saved.savedDisplayPath),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, lineHeight = 18.sp, color = c.secondaryText),
                )
            }
        }
    }
}

// ── 24.2 Repair PDF (08 Boards 29–30) ───────────────────────────────────────

@Composable
fun RepairPdfScreen(
    damagedFile: File,
    displayName: String,
    sizeBytes: Long,
    failedNormalOpen: Boolean,
    container: AppContainer,
    onChangeFile: () -> Unit,
    onBack: () -> Unit,
    onOpenDocument: (String) -> Unit,
) {
    val c = HoloTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var activeJob by remember { mutableStateOf<Job?>(null) }
    var progressPair by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var donePair by remember { mutableStateOf<Pair<PdfRepairEngine.RepairResult, EditToolResult>?>(null) }
    var repairFailed by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose { activeJob?.cancel() }
    }

    val working = progressPair != null
    BackHandler(enabled = true) {
        if (working) {
            activeJob?.cancel()
            progressPair = null
        } else {
            onBack()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.page)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        OptTopBar(title = stringResource(R.string.opt_repair_title), onBack = { if (!working) onBack() })

        Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            OptSectionHeader(stringResource(R.string.opt_sec_file))

            // Board 29 warning file row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                WarnTriangleIcon(tint = OptAmber, modifier = Modifier.size(26.dp))
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    BasicText(
                        text = displayName,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, color = c.textStrong),
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    val sizeText = PdfCompressEngine.formatBytes(sizeBytes)
                    BasicText(
                        text = if (failedNormalOpen) {
                            stringResource(R.string.opt_repair_file_sub_broken, sizeText)
                        } else {
                            stringResource(R.string.opt_repair_file_sub_ok, sizeText)
                        },
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, color = c.secondaryText),
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                BasicText(
                    text = stringResource(R.string.opt_change),
                    modifier = Modifier
                        .clickable(enabled = !working, role = Role.Button) { onChangeFile() }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = OptGreen),
                )
            }
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))

            BasicText(
                text = stringResource(R.string.opt_repair_body),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.5.sp, lineHeight = 21.sp, color = c.text),
            )
        }

        OptBottomButton(
            label = stringResource(R.string.opt_repair_btn),
            enabled = !working && damagedFile.exists(),
            showWrench = true,
            onClick = {
                progressPair = 0 to 1
                activeJob = scope.launch {
                    val tmpOut = EditToolsRunner.tempWorkPdf(context, "repaired")
                    try {
                        val rep = PdfRepairEngine.repairPdf(
                            context = context,
                            damagedPdf = damagedFile,
                            outputPdf = tmpOut,
                            onProgress = { d, t -> progressPair = d to t },
                        )
                        if (!rep.succeeded) {
                            progressPair = null
                            repairFailed = true
                        } else {
                            val saved = EditToolsRunner.finalizeEditedPdf(
                                context = context,
                                container = container,
                                tempPdf = tmpOut,
                                sourceName = displayName,
                                suffix = "repaired",
                            )
                            progressPair = null
                            donePair = rep to saved
                        }
                    } catch (_: CancellationException) {
                        progressPair = null
                    } catch (_: Throwable) {
                        progressPair = null
                        repairFailed = true
                    } finally {
                        tmpOut.delete()
                    }
                }
            },
        )
    }

    progressPair?.let { (done, total) ->
        OptProgressDialog(
            title = stringResource(R.string.opt_repair_working_title),
            done = done,
            total = total,
            onCancel = {
                activeJob?.cancel()
                progressPair = null
            },
        )
    }

    // Board 30: Repaired dialog
    donePair?.let { (rep, saved) ->
        val cleanDocLabel = IncomingFileValidator.stripExtension(saved.outputName)
        val headline = when {
            rep.unrecoverablePages.isEmpty() && rep.recoveredPages == 1 ->
                stringResource(R.string.opt_repair_recovered_all_one)
            rep.unrecoverablePages.isEmpty() ->
                stringResource(R.string.opt_repair_recovered_all, rep.recoveredPages)
            else ->
                stringResource(R.string.opt_repair_recovered_partial, rep.recoveredPages, rep.totalPages)
        }
        val missingSentence = PdfRepairEngine.formatUnrecoverablePages(rep.unrecoverablePages)
        val detail = if (missingSentence.isNotEmpty()) {
            stringResource(R.string.opt_repair_done_detail, missingSentence, cleanDocLabel, saved.savedDisplayPath)
        } else {
            stringResource(R.string.opt_repair_done_detail_clean, cleanDocLabel, saved.savedDisplayPath)
        }
        HoloDialog(
            title = stringResource(R.string.opt_repair_done_title),
            onDismissRequest = {
                donePair = null
                onBack()
            },
            negativeText = stringResource(R.string.opt_share),
            onNegative = { shareOptPdf(context, saved) },
            positiveText = stringResource(R.string.opt_open),
            onPositive = {
                donePair = null
                onBack()
                if (saved.docId != null) onOpenDocument(saved.docId) else openOptPdf(context, saved)
            },
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp)) {
                BasicText(
                    text = headline,
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Medium, fontSize = 15.5.sp, color = c.textStrong),
                )
                Spacer(modifier = Modifier.height(10.dp))
                BasicText(
                    text = detail,
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.5.sp, lineHeight = 19.sp, color = c.secondaryText),
                )
            }
        }
    }

    if (repairFailed) {
        HoloDialog(
            title = stringResource(R.string.opt_repair_title),
            onDismissRequest = { repairFailed = false },
            negativeText = stringResource(R.string.dialog_ok),
            onNegative = { repairFailed = false },
        ) {
            BasicText(
                text = stringResource(R.string.opt_repair_failed_body),
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.5.sp, lineHeight = 20.sp, color = c.textStrong),
            )
        }
    }
}

// ── 24.3 Make searchable (08 Board 31) ──────────────────────────────────────

@Composable
fun MakeSearchableScreen(
    source: EditToolSource,
    defaultLanguages: Set<OcrLanguage>,
    container: AppContainer,
    onChangeSource: () -> Unit,
    onBack: () -> Unit,
    onOpenDocument: (String) -> Unit,
) {
    val c = HoloTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val failedMsg = stringResource(R.string.opt_failed)

    var selectedLangs by remember {
        mutableStateOf(defaultLanguages.ifEmpty { setOf(OcrLanguage.ENGLISH) })
    }
    var userEditedLangs by remember(source) { mutableStateOf(false) }
    var resolvedPdf by remember { mutableStateOf<File?>(null) }
    var thumbBmp by remember { mutableStateOf<Bitmap?>(null) }

    var activeJob by remember { mutableStateOf<Job?>(null) }
    var progressPair by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var donePair by remember { mutableStateOf<Pair<MakeSearchableEngine.SearchableResult, EditToolResult>?>(null) }

    fun toggleLang(lang: OcrLanguage, checked: Boolean) {
        userEditedLangs = true
        val next = selectedLangs.toMutableSet()
        if (checked) {
            next += lang
        } else if (next.size > 1) {
            next -= lang
        }
        selectedLangs = next
    }

    LaunchedEffect(source) {
        val (pdf, bmp, detectedLangs) = withContext(Dispatchers.IO) {
            val f = runCatching { EditToolsRunner.resolveSourcePdf(context, container, source) }.getOrNull()
            val b = if (f != null) EditToolsRunner.renderPdfPagePreview(f, 0, maxWidthPx = 220) else null
            val detected = if (f != null) {
                val probeBmp = EditToolsRunner.renderPdfPagePreview(f, 0, maxWidthPx = 1200)
                if (probeBmp != null) {
                    try {
                        container.ocrCoordinator.detectDocumentLanguages(probeBmp, defaultLanguages)
                    } finally {
                        probeBmp.recycle()
                    }
                } else {
                    null
                }
            } else {
                null
            }
            Triple(f, b, detected)
        }
        resolvedPdf = pdf
        thumbBmp?.recycle()
        thumbBmp = bmp
        if (!userEditedLangs && !detectedLangs.isNullOrEmpty()) {
            selectedLangs = detectedLangs
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            activeJob?.cancel()
            thumbBmp?.recycle()
        }
    }

    val working = progressPair != null
    BackHandler(enabled = true) {
        if (working) {
            activeJob?.cancel()
            progressPair = null
        } else {
            onBack()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.page)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        OptTopBar(title = stringResource(R.string.opt_searchable_title), onBack = { if (!working) onBack() })

        Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            OptSectionHeader(stringResource(R.string.opt_sec_document))
            val sub = when (source) {
                is EditToolSource.SmscannerDoc -> if (source.pageCount == 1) "1 page · in SMscanner" else "${source.pageCount} pages · in SMscanner"
                is EditToolSource.PhonePdf -> if (source.pageCount == 1) "1 page · from phone" else "${source.pageCount} pages · from phone"
            }
            OptChosenDocRow(
                title = source.displayName,
                subtitle = sub,
                thumb = thumbBmp,
                onChange = { if (!working) onChangeSource() },
            )
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))

            OptSectionHeader(stringResource(R.string.opt_sec_languages))
            OptLanguageRow("English", null, HoloFonts.Roboto, OcrLanguage.ENGLISH in selectedLangs) {
                toggleLang(OcrLanguage.ENGLISH, it)
            }
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))
            OptLanguageRow("Arabic", "العربية", HoloFonts.NotoArabic, OcrLanguage.ARABIC in selectedLangs) {
                toggleLang(OcrLanguage.ARABIC, it)
            }
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))
            OptLanguageRow("Urdu", "اردو", HoloFonts.NotoUrdu, OcrLanguage.URDU in selectedLangs) {
                toggleLang(OcrLanguage.URDU, it)
            }
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))
            OptLanguageRow("Kannada", "ಕನ್ನಡ", HoloFonts.NotoKannada, OcrLanguage.KANNADA in selectedLangs) {
                toggleLang(OcrLanguage.KANNADA, it)
            }
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))

            BasicText(
                text = stringResource(R.string.opt_searchable_note),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, lineHeight = 19.sp, color = c.secondaryText),
            )
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))
        }

        OptBottomButton(
            label = if (source.pageCount == 1) {
                stringResource(R.string.opt_searchable_btn_one)
            } else {
                stringResource(R.string.opt_searchable_btn_many, source.pageCount)
            },
            enabled = !working && resolvedPdf != null && selectedLangs.isNotEmpty(),
            onClick = {
                val inPdf = resolvedPdf ?: return@OptBottomButton
                progressPair = 1 to source.pageCount.coerceAtLeast(1)
                activeJob = scope.launch {
                    val tmpOut = EditToolsRunner.tempWorkPdf(context, "searchable")
                    try {
                        val res = MakeSearchableEngine.makeSearchable(
                            context = context,
                            container = container,
                            inputPdf = inPdf,
                            outputPdf = tmpOut,
                            languages = selectedLangs,
                            onProgress = { cur, tot -> progressPair = cur to tot },
                        )
                        val saved = EditToolsRunner.finalizeEditedPdf(
                            context = context,
                            container = container,
                            tempPdf = tmpOut,
                            sourceName = source.displayName,
                            suffix = "searchable",
                        )
                        progressPair = null
                        donePair = res to saved
                    } catch (_: CancellationException) {
                        progressPair = null
                    } catch (t: Throwable) {
                        progressPair = null
                        Toast.makeText(context, t.message ?: failedMsg, Toast.LENGTH_LONG).show()
                    } finally {
                        tmpOut.delete()
                    }
                }
            },
        )
    }

    progressPair?.let { (done, total) ->
        OptProgressDialog(
            title = stringResource(R.string.opt_searchable_working_title),
            done = done,
            total = total,
            onCancel = {
                activeJob?.cancel()
                progressPair = null
            },
        )
    }

    donePair?.let { (res, saved) ->
        val headline = when {
            res.pagesMadeSearchable == 0 && res.pagesAlreadyHadText > 0 ->
                stringResource(R.string.opt_searchable_done_all_skipped)
            res.pagesMadeSearchable == 1 ->
                stringResource(R.string.opt_searchable_done_added_one)
            else ->
                stringResource(R.string.opt_searchable_done_added_many, res.pagesMadeSearchable)
        }
        val skippedNote = when {
            res.pagesMadeSearchable == 0 -> null
            res.pagesAlreadyHadText == 1 -> stringResource(R.string.opt_searchable_skipped_one)
            res.pagesAlreadyHadText > 1 -> stringResource(R.string.opt_searchable_skipped_many, res.pagesAlreadyHadText)
            else -> null
        }
        HoloDialog(
            title = stringResource(R.string.opt_searchable_done_title),
            onDismissRequest = {
                donePair = null
                onBack()
            },
            negativeText = stringResource(R.string.opt_share),
            onNegative = { shareOptPdf(context, saved) },
            positiveText = stringResource(R.string.opt_open),
            onPositive = {
                donePair = null
                onBack()
                if (saved.docId != null) onOpenDocument(saved.docId) else openOptPdf(context, saved)
            },
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp)) {
                BasicText(
                    text = headline,
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Medium, fontSize = 15.5.sp, color = c.textStrong),
                )
                if (skippedNote != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    BasicText(
                        text = skippedNote,
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.5.sp, color = OptGreen),
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                BasicText(
                    text = stringResource(R.string.opt_compress_saved_in, saved.outputName, saved.savedDisplayPath),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, lineHeight = 18.sp, color = c.secondaryText),
                )
            }
        }
    }
}

// ── Shared Holo UI blocks for Block 24 ──────────────────────────────────────

@Composable
private fun OptTopBar(title: String, onBack: () -> Unit) {
    val c = HoloTheme.colors
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .background(c.actionBar)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.size(48.dp).clickable(role = Role.Button, onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                BasicText("←", style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 22.sp, color = c.textStrong))
            }
            BasicText(
                text = title,
                modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Light, fontSize = 20.sp, color = c.textStrong),
            )
        }
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.actionBarEdge))
    }
}

@Composable
private fun OptSectionHeader(title: String) {
    Column(modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp)) {
        BasicText(
            text = title,
            style = TextStyle(
                fontFamily = HoloFonts.Roboto,
                fontWeight = FontWeight.Bold,
                fontSize = 12.5.sp,
                letterSpacing = 0.8.sp,
                color = OptGreen,
            ),
        )
        Spacer(modifier = Modifier.height(6.dp))
        Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(OptGreen))
    }
}

@Composable
private fun OptChosenDocRow(
    title: String,
    subtitle: String,
    thumb: Bitmap?,
    onChange: () -> Unit,
) {
    val c = HoloTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(width = 38.dp, height = 50.dp)
                .background(Color.White, RoundedCornerShape(2.dp))
                .border(1.dp, c.divider, RoundedCornerShape(2.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (thumb != null) {
                Image(
                    bitmap = thumb.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            BasicText(
                text = title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, color = c.textStrong),
            )
            Spacer(modifier = Modifier.height(3.dp))
            BasicText(
                text = subtitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, color = c.secondaryText),
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        BasicText(
            text = stringResource(R.string.opt_change),
            modifier = Modifier
                .clickable(role = Role.Button, onClick = onChange)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = OptGreen),
        )
    }
}

@Composable
private fun OptRadioRow(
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
            BasicText(
                text = title,
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, color = c.textStrong),
            )
            Spacer(modifier = Modifier.height(2.dp))
            BasicText(
                text = subtitle,
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, color = c.secondaryText),
            )
        }
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .border(2.dp, if (selected) OptGreen else c.secondaryText, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Box(modifier = Modifier.size(11.dp).clip(CircleShape).background(OptGreen))
            }
        }
    }
}

@Composable
private fun OptLanguageRow(
    englishName: String,
    nativeSample: String?,
    nativeFont: FontFamily,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val c = HoloTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Checkbox) { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            BasicText(
                text = englishName,
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, color = c.textStrong),
            )
            if (!nativeSample.isNullOrBlank()) {
                Spacer(modifier = Modifier.width(10.dp))
                BasicText(
                    text = nativeSample,
                    style = TextStyle(fontFamily = nativeFont, fontSize = 15.5.sp, color = c.secondaryText),
                )
            }
        }
        HoloCheckbox(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun OptBottomButton(
    label: String,
    enabled: Boolean,
    showWrench: Boolean = false,
    onClick: () -> Unit,
) {
    val c = HoloTheme.colors
    Column {
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.actionBarEdge))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .background(c.actionBar)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (showWrench) {
                WrenchIcon(tint = if (enabled) OptGreen else Color(0xFF666666), modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                BasicText(
                    text = label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(
                        fontFamily = HoloFonts.Roboto,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp,
                        letterSpacing = 0.7.sp,
                        color = if (enabled) c.textStrong else Color(0xFF666666),
                    ),
                )
            } else {
                BasicText(
                    text = "✓   $label",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(
                        fontFamily = HoloFonts.Roboto,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.5.sp,
                        letterSpacing = 0.6.sp,
                        color = if (enabled) OptGreen else Color(0xFF666666),
                    ),
                )
            }
        }
    }
}

@Composable
private fun OptProgressDialog(
    title: String,
    done: Int,
    total: Int,
    onCancel: () -> Unit,
) {
    val c = HoloTheme.colors
    val safeTot = total.coerceAtLeast(1)
    val frac = (done.toFloat() / safeTot.toFloat()).coerceIn(0f, 1f)
    HoloDialog(
        title = title,
        onDismissRequest = {},
        negativeText = stringResource(R.string.opt_cancel),
        onNegative = onCancel,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp)) {
            BasicText(
                text = stringResource(R.string.opt_working_page, done.coerceIn(1, safeTot), safeTot),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.5.sp, color = c.textStrong),
            )
            Spacer(modifier = Modifier.height(10.dp))
            Box(modifier = Modifier.fillMaxWidth().height(5.dp).background(Color(0xFF333333))) {
                Box(modifier = Modifier.fillMaxWidth(frac).height(5.dp).background(OptGreen))
            }
        }
    }
}

@Composable
private fun WarnTriangleIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w / 2f, h * 0.1f)
            lineTo(w * 0.92f, h * 0.88f)
            lineTo(w * 0.08f, h * 0.88f)
            close()
        }
        drawPath(path, color = tint, style = Stroke(width = 2.dp.toPx(), join = StrokeJoin.Round))
        drawLine(tint, Offset(w / 2f, h * 0.38f), Offset(w / 2f, h * 0.62f), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
        drawCircle(tint, radius = 1.4.dp.toPx(), center = Offset(w / 2f, h * 0.74f))
    }
}

@Composable
private fun WrenchIcon(tint: Color, modifier: Modifier = Modifier) {
    val path = remember {
        androidx.compose.ui.graphics.vector.PathParser()
            .parsePathString("M15 4.2 A5 5 0 0 0 10.4 10.6 L4 17 L7 20 L13.4 13.6 A5 5 0 0 0 19.8 9 L17 11.8 L14.4 11.6 L14.2 9 Z")
            .toPath()
    }
    Canvas(modifier = modifier) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        drawContext.canvas.save()
        drawContext.canvas.scale(sx, sy)
        drawPath(path, color = tint, style = Stroke(width = 1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawContext.canvas.restore()
    }
}

private fun openOptPdf(context: Context, res: EditToolResult) {
    val intent = Intent(context, FileViewerActivity::class.java).apply {
        action = Intent.ACTION_VIEW
        setDataAndType(res.shareUri, "application/pdf")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching { context.startActivity(intent) }
}

private fun shareOptPdf(context: Context, res: EditToolResult) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        putExtra(Intent.EXTRA_STREAM, res.shareUri)
        clipData = ClipData.newRawUri(res.outputName, res.shareUri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    val chooser = Intent.createChooser(send, res.outputName).apply {
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching { context.startActivity(chooser) }
}
