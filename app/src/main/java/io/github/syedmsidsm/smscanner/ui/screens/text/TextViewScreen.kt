package io.github.syedmsidsm.smscanner.ui.screens.text

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.syedmsidsm.smscanner.R
import io.github.syedmsidsm.smscanner.data.db.PageEntity
import io.github.syedmsidsm.smscanner.data.files.FileStore
import io.github.syedmsidsm.smscanner.data.files.SafePaths
import io.github.syedmsidsm.smscanner.data.repo.DocumentRepository
import io.github.syedmsidsm.smscanner.data.settings.AppSettings
import io.github.syedmsidsm.smscanner.data.settings.OcrLanguage
import io.github.syedmsidsm.smscanner.domain.ocr.OcrWordStore
import io.github.syedmsidsm.smscanner.domain.ocr.PageOcrData
import io.github.syedmsidsm.smscanner.domain.ocr.ReadingOrderFormatter
import io.github.syedmsidsm.smscanner.domain.ocr.StoredOcrWord
import io.github.syedmsidsm.smscanner.domain.office.DocxExporter
import io.github.syedmsidsm.smscanner.domain.search.SearchNormalizer
import io.github.syedmsidsm.smscanner.domain.translate.TranslationEngine
import io.github.syedmsidsm.smscanner.ui.holo.HoloCheckbox
import io.github.syedmsidsm.smscanner.ui.holo.HoloDialog
import io.github.syedmsidsm.smscanner.ui.holo.HoloFonts
import io.github.syedmsidsm.smscanner.ui.holo.HoloTheme
import io.github.syedmsidsm.smscanner.work.ReadTextWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val TextAmber = Color(0xFFF0A020)

private data class FixWordTarget(
    val pageId: String,
    val wordIndex: Int,
    val word: StoredOcrWord,
)

/**
 * Full Holo Text View matching docs/design/text-view/ boards 1–7 (SPEC Block 8 steps 5–8).
 * Shows PAGE headers, script/direction-aware text, amber dotted underlines on unsure words,
 * Fix Word popup, Find bar, READ IN language re-read, and COPY ALL · SHARE · SAVE AS (.txt / .docx).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TextViewScreen(
    docId: String,
    settings: AppSettings,
    documentRepository: DocumentRepository,
    fileStore: FileStore,
    canTranslate: Boolean = false,
    onTranslateDocument: (docId: String) -> Unit = {},
    onOpenOriginalDocument: (origDocId: String) -> Unit = {},
    onBack: () -> Unit,
    onOpenPageViewer: (docId: String, pageIndex: Int) -> Unit,
) {
    val c = HoloTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val doc by documentRepository.observeDocument(docId).collectAsState(initial = null)
    val pages by documentRepository.observePages(docId).collectAsState(initial = emptyList())
    val wordDataByPage = remember { mutableStateMapOf<String, PageOcrData>() }
    val listState = rememberLazyListState()

    // Load per-page word boxes whenever pages update
    LaunchedEffect(pages) {
        for (p in pages) {
            val path = p.ocrWordsPath ?: continue
            val data = withContext(Dispatchers.IO) { OcrWordStore.load(fileStore.resolve(path)) }
            if (data != null) wordDataByPage[p.id] = data
        }
    }

    // Trigger OCR automatically for NONE or stuck PENDING pages, or self-heal stale hallucinated OCR once
    var kickOffTriggered by remember(docId) { mutableStateOf(false) }
    var autoHealTriggered by remember(docId) { mutableStateOf(false) }
    LaunchedEffect(docId, pages) {
        if (pages.isEmpty()) return@LaunchedEffect
        val isTranslation = TranslationEngine.parseTranslationMeta(doc?.sourceName) != null
        if (!isTranslation && !kickOffTriggered && pages.any { it.ocrStatus == "NONE" || it.ocrStatus == "PENDING" }) {
            kickOffTriggered = true
            ReadTextWorker.enqueue(context, docId, keepExisting = true, ignoreSetting = true)
        } else if (
            !isTranslation &&
            !autoHealTriggered &&
            pages.none { it.ocrStatus == "PENDING" } &&
            pages.any {
                it.ocrStatus == "DONE" &&
                    io.github.syedmsidsm.smscanner.domain.ocr.OcrCoordinator.looksLikeHallucinatedOcr(it.ocrText.orEmpty())
            }
        ) {
            autoHealTriggered = true
            ReadTextWorker.enqueue(context, docId, forceReread = true, ignoreSetting = true)
        }
    }

    var isFindOpen by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var activeMatchIdx by remember { mutableIntStateOf(0) }
    var showReadInDialog by remember { mutableStateOf(false) }
    var showSaveAsDialog by remember { mutableStateOf(false) }
    var fixTarget by remember { mutableStateOf<FixWordTarget?>(null) }
    var editPageTarget by remember { mutableStateOf<PageEntity?>(null) }
    var lensPageTarget by remember { mutableStateOf<PageEntity?>(null) }
    var pendingLensPageId by remember { mutableStateOf<String?>(null) }
    var clipboardBeforeLens by remember { mutableStateOf<String?>(null) }
    var autoSaveFromLens by remember { mutableStateOf(true) }

    val copiedToast = stringResource(R.string.text_copied_toast)
    val savedToast = stringResource(R.string.text_saved_toast)
    val lensSavedToast = stringResource(R.string.text_lens_saved_toast)
    val shareTitle = stringResource(R.string.text_share)
    val lensChooserTitle = stringResource(R.string.text_lens_chooser)

    // When returning from Google Lens after tapping "Copy text", auto-save copied text into that page
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        val pid = pendingLensPageId ?: return@LifecycleEventEffect
        val before = clipboardBeforeLens
        val shouldAutoSave = autoSaveFromLens
        pendingLensPageId = null
        clipboardBeforeLens = null
        if (!shouldAutoSave) return@LifecycleEventEffect
        scope.launch {
            delay(200) // Android 10+ requires window focus before reading clipboard
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            val clipText = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim()
            if (!clipText.isNullOrBlank() && clipText != before) {
                documentRepository.updatePageOcrText(docId, pid, clipText)
                Toast.makeText(context, lensSavedToast, Toast.LENGTH_SHORT).show()
            }
        }
    }

    val allPageTexts = remember(pages) { pages.map { it.ocrText.orEmpty() } }
    val combinedText = remember(allPageTexts) { allPageTexts.filter { it.isNotBlank() }.joinToString("\n\n") }

    // Save as .txt (UTF-8)
    val saveTxtLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(combinedText.toByteArray(Charsets.UTF_8))
                    }
                    true
                }.getOrDefault(false)
            }
            if (ok) Toast.makeText(context, savedToast, Toast.LENGTH_SHORT).show()
        }
    }

    // Save as .docx (OOXML with page breaks & RTL paragraphs)
    val saveDocxLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.wordprocessingml.document"),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        DocxExporter.writeDocx(allPageTexts, out)
                    }
                    true
                }.getOrDefault(false)
            }
            if (ok) Toast.makeText(context, savedToast, Toast.LENGTH_SHORT).show()
        }
    }

    // Count unsure words & find matches
    val unsureCount = remember(pages, wordDataByPage.toMap(), settings.markUnsure) {
        if (!settings.markUnsure) 0 else pages.sumOf { p ->
            wordDataByPage[p.id]?.words?.count {
                !it.fixedByUser && it.confidence < ReadingOrderFormatter.UNSURE_CONFIDENCE_THRESHOLD
            } ?: 0
        }
    }

    val normFind = remember(findQuery) { SearchNormalizer.normalize(findQuery.trim()) }
    // Track (pageIndex, matchOrdinal) for every match so ‹ › scrolls straight to the active match
    val matchPageIndices = remember(pages, normFind) {
        if (normFind.isEmpty()) {
            emptyList()
        } else {
            buildList {
                pages.forEachIndexed { pageIdx, p ->
                    val normText = SearchNormalizer.normalize(p.ocrText.orEmpty())
                    var pos = 0
                    while (true) {
                        val idx = normText.indexOf(normFind, pos)
                        if (idx < 0) break
                        add(pageIdx)
                        pos = idx + normFind.length
                    }
                }
            }
        }
    }
    val totalMatches = matchPageIndices.size

    LaunchedEffect(activeMatchIdx, matchPageIndices) {
        if (matchPageIndices.isNotEmpty()) {
            val pageIdx = matchPageIndices[activeMatchIdx % matchPageIndices.size]
            listState.animateScrollToItem(pageIdx)
        }
    }

    BackHandler(enabled = isFindOpen) {
        isFindOpen = false
        findQuery = ""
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
                    modifier = Modifier.size(48.dp).clickable(role = Role.Button, onClick = onBack),
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText("←", style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 22.sp, color = c.textStrong))
                }
                val translationMeta = remember(doc?.sourceName) {
                    TranslationEngine.parseTranslationMeta(doc?.sourceName)
                }
                Column(modifier = Modifier.weight(1f).padding(horizontal = 6.dp)) {
                    BasicText(
                        text = if (translationMeta != null) {
                            stringResource(R.string.translate_result_title)
                        } else {
                            stringResource(R.string.text_view_title)
                        },
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Light, fontSize = 20.sp, color = c.textStrong),
                    )
                    if (translationMeta != null) {
                        BasicText(
                            text = "${translationMeta.origName} · ${translationMeta.targetLang.displayName}",
                            maxLines = 1,
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 11.5.sp, color = c.secondaryText),
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clickable(role = Role.Button) {
                            isFindOpen = !isFindOpen
                            if (!isFindOpen) findQuery = ""
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    FindIcon(tint = if (isFindOpen) c.accent else c.textStrong)
                }
                if (canTranslate && translationMeta == null) {
                    Box(
                        modifier = Modifier
                            .height(40.dp)
                            .clickable(role = Role.Button) { onTranslateDocument(docId) }
                            .padding(horizontal = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        BasicText(
                            text = stringResource(R.string.translate_action),
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Medium, fontSize = 12.sp, color = c.accent),
                        )
                    }
                }
                if (translationMeta == null) {
                    Box(
                        modifier = Modifier
                            .height(40.dp)
                            .clickable(role = Role.Button) { showReadInDialog = true }
                            .padding(horizontal = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        BasicText(
                            text = stringResource(R.string.text_read_in),
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Medium, fontSize = 12.sp, color = c.accent),
                        )
                    }
                }
            }
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.actionBarEdge))

            // Board 14: Translation banner with ORIGINAL button
            val bannerMeta = remember(doc?.sourceName) { TranslationEngine.parseTranslationMeta(doc?.sourceName) }
            if (bannerMeta != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (c.isDark) Color(0xFF12241D) else Color(0xFFE6F6EE))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BasicText(
                        text = "文A",
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = c.accent),
                        modifier = Modifier.padding(end = 10.dp),
                    )
                    BasicText(
                        text = if (bannerMeta.viaEnglish) {
                            stringResource(R.string.translate_banner_via_en, bannerMeta.sourceLang.displayName)
                        } else {
                            stringResource(R.string.translate_banner_direct, bannerMeta.sourceLang.displayName)
                        },
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.5.sp, lineHeight = 17.sp, color = c.textStrong),
                        modifier = Modifier.weight(1f),
                    )
                    BasicText(
                        text = stringResource(R.string.translate_original_btn),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = c.accent),
                        modifier = Modifier
                            .clickable(role = Role.Button) { onOpenOriginalDocument(bannerMeta.origDocId) }
                            .padding(start = 10.dp, top = 6.dp, bottom = 6.dp),
                    )
                }
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))
            }

            // Find bar (board 4)
            if (isFindOpen) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .background(c.panel)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        if (findQuery.isEmpty()) {
                            BasicText(
                                text = stringResource(R.string.text_find_hint),
                                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.sp, color = c.secondaryText),
                            )
                        }
                        BasicTextField(
                            value = findQuery,
                            onValueChange = { findQuery = it; activeMatchIdx = 0 },
                            singleLine = true,
                            cursorBrush = SolidColor(c.accent),
                            textStyle = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.sp, color = c.textStrong),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (normFind.isNotEmpty()) {
                        BasicText(
                            text = if (totalMatches == 0) "0/0" else "${(activeMatchIdx % totalMatches) + 1}/$totalMatches",
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, color = c.secondaryText),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        BasicText(
                            text = "‹",
                            modifier = Modifier
                                .clickable(enabled = totalMatches > 0) {
                                    activeMatchIdx = (activeMatchIdx - 1 + totalMatches) % totalMatches
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 20.sp, color = c.textStrong),
                        )
                        BasicText(
                            text = "›",
                            modifier = Modifier
                                .clickable(enabled = totalMatches > 0) {
                                    activeMatchIdx = (activeMatchIdx + 1) % totalMatches
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 20.sp, color = c.textStrong),
                        )
                    }
                }
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.accent.copy(alpha = 0.5f)))
            }

            // Still reading banner with CANCEL (board 2)
            val pendingCount = pages.count { it.ocrStatus == "PENDING" }
            if (pendingCount > 0 && pages.isNotEmpty()) {
                val done = (pages.size - pendingCount).coerceAtLeast(0)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(c.accent.copy(alpha = 0.12f))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BasicText(
                        text = stringResource(R.string.text_reading_status, (done + 1).coerceAtMost(pages.size), pages.size),
                        modifier = Modifier.weight(1f),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, color = c.textStrong),
                    )
                    BasicText(
                        text = stringResource(R.string.text_cancel_reading),
                        modifier = Modifier
                            .clickable(role = Role.Button) { ReadTextWorker.cancel(context, docId) }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = c.accent),
                    )
                }
            }

            // Unsure words count bar (board 1)
            if (unsureCount > 0) {
                val summary = if (unsureCount == 1) {
                    stringResource(R.string.text_unsure_summary_one)
                } else {
                    stringResource(R.string.text_unsure_summary_many, unsureCount)
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(c.unsureWord.copy(alpha = 0.14f))
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                ) {
                    BasicText(
                        text = summary,
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.5.sp, color = c.unsureWord),
                    )
                }
            }

            // Pages text body (preserves exact line breaks & paragraphs + amber underlines on unsure words)
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                itemsIndexed(pages, key = { _, p -> p.id }) { idx, page ->
                    val pageText = page.ocrText.orEmpty()
                    val wordData = wordDataByPage[page.id]
                    val isRtl = ReadingOrderFormatter.isRtlText(pageText)
                    val font = pickScriptFont(pageText)
                    val lineHeightSp = if (font == HoloFonts.NotoUrdu) 34.sp else 24.sp

                    // Map lowercased/normalized token -> (wordIndex, StoredOcrWord) for unsure-word underline & Fix popup
                    val unsureMap = remember(wordData, settings.markUnsure) {
                        if (!settings.markUnsure || wordData == null) {
                            emptyMap()
                        } else {
                            wordData.words.mapIndexedNotNull { wIdx, w ->
                                if (!w.fixedByUser && w.confidence < ReadingOrderFormatter.UNSURE_CONFIDENCE_THRESHOLD) {
                                    w.text.trim() to (wIdx to w)
                                } else {
                                    null
                                }
                            }.toMap()
                        }
                    }

                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Green PAGE header + VIEW PAGE + prominent EDIT pill button
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            BasicText(
                                text = stringResource(R.string.text_page_header, idx + 1),
                                modifier = Modifier.weight(1f),
                                style = TextStyle(
                                    fontFamily = HoloFonts.Roboto,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    letterSpacing = 0.8.sp,
                                    color = c.accent,
                                ),
                            )
                            if (bannerMeta == null) {
                                Box(
                                    modifier = Modifier
                                        .border(1.dp, Color(0xFF3E3E3E), RoundedCornerShape(3.dp))
                                        .clickable(role = Role.Button) { onOpenPageViewer(docId, idx) }
                                        .padding(horizontal = 8.dp, vertical = 5.dp),
                                ) {
                                    BasicText(
                                        text = stringResource(R.string.text_view_page_btn),
                                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Medium, fontSize = 11.sp, color = c.text),
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Box(
                                    modifier = Modifier
                                        .border(1.dp, Color(0xFF3E3E3E), RoundedCornerShape(3.dp))
                                        .clickable(role = Role.Button) { lensPageTarget = page }
                                        .padding(horizontal = 8.dp, vertical = 5.dp),
                                ) {
                                    BasicText(
                                        text = stringResource(R.string.text_lens_btn),
                                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Medium, fontSize = 11.sp, color = c.text),
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Box(
                                modifier = Modifier
                                    .background(c.accent.copy(alpha = 0.16f), RoundedCornerShape(3.dp))
                                    .border(1.dp, c.accent, RoundedCornerShape(3.dp))
                                    .clickable(role = Role.Button) { editPageTarget = page }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                            ) {
                                BasicText(
                                    text = stringResource(R.string.text_edit_page_btn),
                                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = c.accent),
                                )
                            }
                        }
                        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.accent.copy(alpha = 0.45f)))
                        Spacer(modifier = Modifier.height(10.dp))

                        if (pageText.isBlank()) {
                            BasicText(
                                text = if (page.ocrStatus == "PENDING") {
                                    stringResource(R.string.text_reading_status, idx + 1, pages.size)
                                } else {
                                    stringResource(R.string.text_empty_page)
                                },
                                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.sp, color = c.secondaryText),
                            )
                        } else {
                            val lines = remember(pageText) { pageText.replace("\r\n", "\n").split('\n') }
                            CompositionLocalProvider(
                                LocalLayoutDirection provides if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    for (line in lines) {
                                        if (line.isBlank()) {
                                            Spacer(modifier = Modifier.height(6.dp))
                                            continue
                                        }
                                        val tokens = line.split(' ').filter { it.isNotEmpty() }
                                        FlowRow(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                        ) {
                                            for (tok in tokens) {
                                                val unsureEntry = unsureMap[tok]
                                                val isMatch = normFind.isNotEmpty() &&
                                                    SearchNormalizer.normalize(tok).contains(normFind)
                                                BasicText(
                                                    text = tok,
                                                    modifier = Modifier
                                                        .then(
                                                            if (isMatch) {
                                                                Modifier.background(c.accent.copy(alpha = 0.42f), RoundedCornerShape(2.dp))
                                                            } else {
                                                                Modifier
                                                            },
                                                        )
                                                        .then(
                                                            if (unsureEntry != null) {
                                                                Modifier.drawBehind {
                                                                    drawLine(
                                                                        color = TextAmber,
                                                                        start = Offset(0f, size.height),
                                                                        end = Offset(size.width, size.height),
                                                                        strokeWidth = 2.dp.toPx(),
                                                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f)),
                                                                    )
                                                                }
                                                            } else {
                                                                Modifier
                                                            },
                                                        )
                                                        .clickable {
                                                            if (unsureEntry != null) {
                                                                fixTarget = FixWordTarget(page.id, unsureEntry.first, unsureEntry.second)
                                                            } else {
                                                                editPageTarget = page
                                                            }
                                                        }
                                                        .padding(horizontal = 1.dp, vertical = 1.dp),
                                                    style = TextStyle(
                                                        fontFamily = font,
                                                        fontSize = 16.sp,
                                                        lineHeight = lineHeightSp,
                                                        color = c.textStrong,
                                                        textDirection = if (isRtl) TextDirection.Rtl else TextDirection.Content,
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
            }

            // Bottom bar: COPY ALL · SHARE · SAVE AS (SPEC Block 8 step 5)
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.actionBarEdge))
            Row(
                modifier = Modifier.fillMaxWidth().height(54.dp).background(c.actionBar),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val hasText = combinedText.isNotBlank()
                TextBottomBtn(
                    text = stringResource(R.string.text_copy_all),
                    enabled = hasText,
                    modifier = Modifier.weight(1f),
                ) {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cm?.setPrimaryClip(ClipData.newPlainText(doc?.name ?: "SMscanner", combinedText))
                    Toast.makeText(context, copiedToast, Toast.LENGTH_SHORT).show()
                }
                Box(modifier = Modifier.width(1.dp).height(26.dp).background(Color(0xFF3A3A3A)))
                TextBottomBtn(
                    text = stringResource(R.string.text_share),
                    enabled = hasText,
                    modifier = Modifier.weight(1f),
                ) {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, doc?.name.orEmpty())
                        putExtra(Intent.EXTRA_TEXT, combinedText)
                    }
                    context.startActivity(Intent.createChooser(intent, shareTitle))
                }
                Box(modifier = Modifier.width(1.dp).height(26.dp).background(Color(0xFF3A3A3A)))
                TextBottomBtn(
                    text = stringResource(R.string.text_save_as),
                    enabled = hasText,
                    modifier = Modifier.weight(1f),
                ) {
                    showSaveAsDialog = true
                }
            }
        }

        // Fix word popup (board 3)
        val targetWord = fixTarget
        if (targetWord != null) {
            var draft by remember(targetWord) { mutableStateOf(targetWord.word.text) }
            HoloDialog(
                title = stringResource(R.string.text_fix_word_title),
                onDismissRequest = { fixTarget = null },
                negativeText = stringResource(R.string.text_fix_keep),
                onNegative = {
                    val t = targetWord
                    fixTarget = null
                    scope.launch { documentRepository.fixOcrWord(docId, t.pageId, t.wordIndex, t.word.text) }
                },
                positiveText = stringResource(R.string.review_save_btn),
                onPositive = {
                    val t = targetWord
                    fixTarget = null
                    scope.launch { documentRepository.fixOcrWord(docId, t.pageId, t.wordIndex, draft) }
                },
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 18.dp)) {
                    BasicTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        singleLine = true,
                        cursorBrush = SolidColor(c.accent),
                        textStyle = TextStyle(fontFamily = pickScriptFont(draft), fontSize = 17.sp, color = c.textStrong),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(c.accent))
                }
            }
        }

        // Full page text edit dialog
        val editPage = editPageTarget
        if (editPage != null) {
            var draft by remember(editPage.id) { mutableStateOf(editPage.ocrText.orEmpty()) }
            HoloDialog(
                title = stringResource(R.string.text_edit_dialog_title),
                onDismissRequest = { editPageTarget = null },
                negativeText = stringResource(R.string.dialog_cancel),
                onNegative = { editPageTarget = null },
                positiveText = stringResource(R.string.review_save_btn),
                onPositive = {
                    val pid = editPage.id
                    editPageTarget = null
                    scope.launch { documentRepository.updatePageOcrText(docId, pid, draft) }
                },
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
                    BasicTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        minLines = 5,
                        maxLines = 12,
                        cursorBrush = SolidColor(c.accent),
                        textStyle = TextStyle(fontFamily = pickScriptFont(draft), fontSize = 15.sp, color = c.textStrong),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, c.accent.copy(alpha = 0.6f))
                            .padding(10.dp),
                    )
                }
            }
        }

        // Open page image in Google Lens (opt-in online handwriting reader)
        val lensPage = lensPageTarget
        if (lensPage != null) {
            HoloDialog(
                title = stringResource(R.string.text_lens_dialog_title),
                onDismissRequest = { lensPageTarget = null },
                negativeText = stringResource(R.string.dialog_cancel),
                onNegative = { lensPageTarget = null },
                positiveText = stringResource(R.string.text_lens_open),
                onPositive = {
                    val target = lensPage
                    lensPageTarget = null
                    scope.launch {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        clipboardBeforeLens = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim()
                        pendingLensPageId = target.id
                        val sharedFile = withContext(Dispatchers.IO) {
                            val src = fileStore.resolve(target.renderedPath)
                            if (src.exists()) fileStore.copyToShareCache(src, "lens_${target.id}.jpg") else null
                        } ?: return@launch
                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", sharedFile)
                        val base = Intent(Intent.ACTION_SEND).apply {
                            type = "image/jpeg"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        val lensPkgs = listOf("com.google.ar.lens", "com.google.android.googlequicksearchbox")
                        val launched = lensPkgs.any { pkg ->
                            runCatching {
                                context.startActivity(Intent(base).setPackage(pkg))
                                true
                            }.getOrDefault(false)
                        }
                        if (!launched) {
                            runCatching { context.startActivity(Intent.createChooser(base, lensChooserTitle)) }
                        }
                    }
                },
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp)) {
                    BasicText(
                        text = stringResource(R.string.text_lens_dialog_body),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.5.sp, lineHeight = 20.sp, color = c.text),
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.Checkbox) { autoSaveFromLens = !autoSaveFromLens }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        HoloCheckbox(
                            checked = autoSaveFromLens,
                            onCheckedChange = { autoSaveFromLens = it },
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        BasicText(
                            text = stringResource(R.string.text_lens_auto_save),
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.5.sp, color = c.textStrong),
                        )
                    }
                }
            }
        }

        // READ IN language picker dialog
        if (showReadInDialog) {
            val langOptions = listOf(
                null to R.string.text_lang_auto,
                setOf(OcrLanguage.ENGLISH) to R.string.text_lang_en,
                setOf(OcrLanguage.ARABIC, OcrLanguage.ENGLISH) to R.string.text_lang_ar,
                setOf(OcrLanguage.URDU, OcrLanguage.ENGLISH) to R.string.text_lang_ur,
                setOf(OcrLanguage.KANNADA, OcrLanguage.ENGLISH) to R.string.text_lang_kn,
            )
            HoloDialog(
                title = stringResource(R.string.text_read_in_title),
                onDismissRequest = { showReadInDialog = false },
                negativeText = stringResource(R.string.dialog_cancel),
                onNegative = { showReadInDialog = false },
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    langOptions.forEachIndexed { idx, (langs, labelRes) ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showReadInDialog = false
                                    ReadTextWorker.enqueue(context, docId, forceReread = true, languages = langs)
                                }
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                        ) {
                            BasicText(
                                text = stringResource(labelRes),
                                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.5.sp, color = c.textStrong),
                            )
                        }
                        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF343434)))
                    }
                    // Opt-in online handwriting option right in READ IN…
                    val activePage = pages.getOrNull(listState.firstVisibleItemIndex) ?: pages.firstOrNull()
                    if (activePage != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showReadInDialog = false
                                    lensPageTarget = activePage
                                }
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                        ) {
                            BasicText(
                                text = stringResource(R.string.text_lang_lens),
                                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.5.sp, color = c.accent),
                            )
                        }
                    }
                }
            }
        }

        // Save As dialog (.txt or .docx, board 7)
        if (showSaveAsDialog) {
            val baseName = SafePaths.sanitizeFileName(doc?.name.orEmpty().ifBlank { "Document" })
            HoloDialog(
                title = stringResource(R.string.text_save_as_title),
                onDismissRequest = { showSaveAsDialog = false },
                negativeText = stringResource(R.string.dialog_cancel),
                onNegative = { showSaveAsDialog = false },
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showSaveAsDialog = false
                                saveTxtLauncher.launch("$baseName.txt")
                            }
                            .padding(horizontal = 18.dp, vertical = 15.dp),
                    ) {
                        BasicText(
                            text = stringResource(R.string.text_save_txt),
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.5.sp, color = c.textStrong),
                        )
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF343434)))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showSaveAsDialog = false
                                saveDocxLauncher.launch("$baseName.docx")
                            }
                            .padding(horizontal = 18.dp, vertical = 15.dp),
                    ) {
                        BasicText(
                            text = stringResource(R.string.text_save_docx),
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.5.sp, color = c.textStrong),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TextBottomBtn(
    text: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val c = HoloTheme.colors
    Box(
        modifier = modifier.fillMaxHeight().clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = text,
            style = TextStyle(
                fontFamily = HoloFonts.Roboto,
                fontWeight = FontWeight.Medium,
                fontSize = 12.5.sp,
                letterSpacing = 0.7.sp,
                color = if (enabled) c.textStrong else Color(0xFF666666),
            ),
        )
    }
}

private fun pickScriptFont(text: String): FontFamily {
    var hasArabic = false
    var hasUrdu = false
    var hasKannada = false
    for (ch in text) {
        val code = ch.code
        when {
            code in 0x0C80..0x0CFF -> hasKannada = true
            code == 0x0679 || code == 0x0688 || code == 0x0691 || code == 0x06BA || code == 0x06C1 || code == 0x06D2 -> {
                hasUrdu = true; hasArabic = true
            }
            code in 0x0600..0x06FF || code in 0x0750..0x077F -> hasArabic = true
        }
    }
    return when {
        hasUrdu -> HoloFonts.NotoUrdu
        hasArabic -> HoloFonts.NotoArabic
        hasKannada -> HoloFonts.NotoKannada
        else -> HoloFonts.Roboto
    }
}

@Composable
private fun FindIcon(tint: Color) {
    Canvas(modifier = Modifier.size(20.dp)) {
        val w = size.width; val h = size.height; val sw = 2.dp.toPx()
        drawCircle(tint, w * 0.28f, Offset(w * 0.42f, h * 0.42f), style = Stroke(sw))
        drawLine(tint, Offset(w * 0.63f, h * 0.63f), Offset(w * 0.86f, h * 0.86f), sw, StrokeCap.Round)
    }
}
