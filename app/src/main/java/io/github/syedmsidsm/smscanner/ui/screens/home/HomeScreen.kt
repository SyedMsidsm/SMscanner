package io.github.syedmsidsm.smscanner.ui.screens.home

import android.content.Context
import android.content.Intent
import android.database.ContentObserver
import android.graphics.Bitmap
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import io.github.syedmsidsm.smscanner.BuildConfig
import io.github.syedmsidsm.smscanner.R
import io.github.syedmsidsm.smscanner.data.db.DocumentEntity
import io.github.syedmsidsm.smscanner.data.db.TagWithCount
import io.github.syedmsidsm.smscanner.data.files.FileStore
import io.github.syedmsidsm.smscanner.data.repo.DocumentRepository
import io.github.syedmsidsm.smscanner.data.settings.AppSettings
import io.github.syedmsidsm.smscanner.data.settings.HomeViewMode
import io.github.syedmsidsm.smscanner.data.settings.SettingsRepository
import io.github.syedmsidsm.smscanner.data.settings.SortOrder
import io.github.syedmsidsm.smscanner.domain.scan.ImageOrientation
import io.github.syedmsidsm.smscanner.domain.screenshot.PhotoAccessLevel
import io.github.syedmsidsm.smscanner.domain.screenshot.ScreenshotCandidate
import io.github.syedmsidsm.smscanner.domain.screenshot.ScreenshotFinder
import io.github.syedmsidsm.smscanner.ui.holo.HoloCheckbox
import io.github.syedmsidsm.smscanner.ui.holo.HoloDialog
import io.github.syedmsidsm.smscanner.ui.holo.HoloFonts
import io.github.syedmsidsm.smscanner.ui.holo.HoloTheme
import io.github.syedmsidsm.smscanner.ui.holo.HoloUndoBar
import io.github.syedmsidsm.smscanner.ui.holo.SMscannerLogo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private sealed interface DocFilter {
    data object All : DocFilter
    data object Ungrouped : DocFilter
    data class ByTag(val tagId: Long, val tagName: String) : DocFilter
}

/**
 * Full Block 7 Holo Home screen: List & Grid, Filter with tags, Sort, Select mode,
 * ⋮ menu, FTS Search by name, Recycle bin link, and Empty state with Camera + Gallery import.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    settings: AppSettings,
    settingsRepository: SettingsRepository,
    documentRepository: DocumentRepository,
    fileStore: FileStore,
    onOpenDebugLookBook: () -> Unit,
    onOpenCamera: () -> Unit,
    onImportGalleryUris: (List<Uri>) -> Unit,
    onOpenDocument: (docId: String) -> Unit,
    onOpenManageTags: () -> Unit,
    onOpenRecycleBin: () -> Unit,
    onOpenSettings: () -> Unit = {},
    onFixAutoBackup: () -> Unit = {},
    onRetryDriveCopy: () -> Unit = {},
    onToggleDocumentLock: (DocumentEntity) -> Unit = {},
    onOpenLockedDocument: (DocumentEntity) -> Unit = {},
    onOpenTools: () -> Unit = {},
    onMergeSelected: (List<String>) -> Unit = {},
) {
    val c = HoloTheme.colors
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    // Block 13: Screenshot card state, permission launcher, and MediaStore observer
    var screenshotTick by remember { mutableIntStateOf(0) }
    var screenshotCandidate by remember { mutableStateOf<ScreenshotCandidate?>(null) }
    var screenshotThumb by remember { mutableStateOf<Bitmap?>(null) }

    val screenshotPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        val granted = ScreenshotFinder.photoAccessLevel(context) != PhotoAccessLevel.NONE
        scope.launch {
            settingsRepository.markScreenshotAskShown()
            settingsRepository.setOfferScreenshots(granted)
        }
        if (granted) screenshotTick++
    }

    DisposableEffect(lifecycleOwner, settings.offerScreenshots) {
        if (!settings.offerScreenshots) {
            onDispose { }
        } else {
            val lifecycleObserver = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) screenshotTick++
            }
            lifecycleOwner.lifecycle.addObserver(lifecycleObserver)
            val contentObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                    screenshotTick++
                }
            }
            runCatching {
                context.contentResolver.registerContentObserver(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    true,
                    contentObserver,
                )
            }
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
                runCatching { context.contentResolver.unregisterContentObserver(contentObserver) }
            }
        }
    }

    LaunchedEffect(settings.offerScreenshots, settings.dismissedScreenshotIds, screenshotTick) {
        if (!settings.offerScreenshots) {
            screenshotCandidate = null
            screenshotThumb = null
            return@LaunchedEffect
        }
        val found = withContext(Dispatchers.IO) {
            ScreenshotFinder.findNewestScreenshot(context, settings.dismissedScreenshotIds)
        }
        val changed = found?.id != screenshotCandidate?.id
        screenshotCandidate = found
        if (found == null) {
            screenshotThumb = null
        } else if (changed || screenshotThumb == null) {
            screenshotThumb = withContext(Dispatchers.IO) {
                ScreenshotFinder.loadThumbnail(context, found.uri)
            }
        }
    }

    val allDocs by documentRepository.observeLiveDocuments().collectAsState(initial = emptyList())
    val trashDocs by documentRepository.observeTrashDocuments().collectAsState(initial = emptyList())
    val tagsWithCounts by documentRepository.observeTagsWithCounts().collectAsState(initial = emptyList())
    val docTagMap by documentRepository.observeDocumentTagIdsMap().collectAsState(initial = emptyMap())

    val tagNameById = remember(tagsWithCounts) { tagsWithCounts.associate { it.id to it.name } }
    val ungroupedCount = remember(allDocs, docTagMap) {
        allDocs.count { docTagMap[it.id].isNullOrEmpty() }
    }

    var activeFilter by remember { mutableStateOf<DocFilter>(DocFilter.All) }
    var isSearchMode by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<DocumentRepository.SearchHit>>(emptyList()) }

    var isSelectMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    var showFilterMenu by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var rowMenuDoc by remember { mutableStateOf<DocumentEntity?>(null) }
    var renameDoc by remember { mutableStateOf<DocumentEntity?>(null) }
    var tagDialogDocIds by remember { mutableStateOf<Set<String>?>(null) }
    var pendingTrashedIds by remember { mutableStateOf<Set<String>?>(null) }

    // Cancel prior search query automatically whenever searchQuery changes (SPEC Block 7 step 5 & Block 8 step 4)
    LaunchedEffect(isSearchMode, searchQuery, allDocs) {
        if (!isSearchMode) return@LaunchedEffect
        val q = searchQuery.trim()
        searchResults = if (q.isEmpty()) {
            allDocs.map { DocumentRepository.SearchHit(it) }
        } else {
            documentRepository.searchDocuments(q)
        }
    }

    val snippetByDocId = remember(isSearchMode, searchResults) {
        if (!isSearchMode) emptyMap() else searchResults.associate { it.document.id to it.matchedSnippet }
    }

    // Auto-expire 5 s Undo bar for Move to recycle bin
    LaunchedEffect(pendingTrashedIds) {
        val ids = pendingTrashedIds ?: return@LaunchedEffect
        delay(5000)
        if (pendingTrashedIds == ids) pendingTrashedIds = null
    }

    // Keep ByTag filter name synced if renamed or reset to All if deleted
    LaunchedEffect(tagsWithCounts) {
        val f = activeFilter
        if (f is DocFilter.ByTag) {
            val found = tagsWithCounts.firstOrNull { it.id == f.tagId }
            activeFilter = if (found != null) DocFilter.ByTag(found.id, found.name) else DocFilter.All
        }
    }

    val visibleDocs = remember(isSearchMode, searchResults, allDocs, activeFilter, docTagMap, settings.sortOrder) {
        val base = if (isSearchMode) {
            searchResults.map { it.document }
        } else {
            when (val f = activeFilter) {
                DocFilter.All -> allDocs
                DocFilter.Ungrouped -> allDocs.filter { docTagMap[it.id].isNullOrEmpty() }
                is DocFilter.ByTag -> allDocs.filter { docTagMap[it.id]?.contains(f.tagId) == true }
            }
        }
        when (settings.sortOrder) {
            SortOrder.LAST_CHANGED -> base.sortedByDescending { it.updatedAt }
            SortOrder.DATE_CREATED -> base.sortedByDescending { it.createdAt }
            SortOrder.NAME -> base.sortedBy { it.name.lowercase(Locale.ROOT) }
        }
    }

    val coverCache = remember { mutableStateMapOf<String, Bitmap>() }
    LaunchedEffect(visibleDocs) {
        val keepKeys = visibleDocs.mapNotNull { d -> d.coverPageId?.let { "${d.id}_$it" } }.toSet()
        coverCache.keys.filterNot { it in keepKeys }.forEach { coverCache.remove(it) }
        for (d in visibleDocs) {
            val coverId = d.coverPageId ?: continue
            val key = "${d.id}_$coverId"
            if (coverCache.containsKey(key)) continue
            val bmp = withContext(Dispatchers.IO) {
                val rf = fileStore.resolve(fileStore.renderedRelPath(d.id, coverId))
                val src = if (rf.exists()) rf else fileStore.resolve(fileStore.thumbRelPath(d.id, coverId))
                if (src.exists()) ImageOrientation.decodeThumbnail(src, maxSidePx = 640) else null
            }
            if (bmp != null) coverCache[key] = bmp
        }
    }

    val galleryPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(),
    ) { uris ->
        if (uris.isNotEmpty()) onImportGalleryUris(uris)
    }

    BackHandler(enabled = showFilterMenu || showSortMenu || rowMenuDoc != null || isSelectMode || isSearchMode) {
        when {
            showFilterMenu -> showFilterMenu = false
            showSortMenu -> showSortMenu = false
            rowMenuDoc != null -> rowMenuDoc = null
            isSelectMode -> {
                isSelectMode = false
                selectedIds = emptySet()
            }
            isSearchMode -> {
                isSearchMode = false
                searchQuery = ""
            }
        }
    }

    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.US) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.page)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 56 dp Holo Action Bar (Normal / Search / Select)
            when {
                isSelectMode -> {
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
                                    isSelectMode = false
                                    selectedIds = emptySet()
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            BasicText("←", style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 22.sp, color = c.textStrong))
                        }
                        BasicText(
                            text = stringResource(R.string.doc_selected_count, selectedIds.size),
                            modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Light, fontSize = 20.sp, color = c.textStrong),
                        )
                        val allSel = selectedIds.size == visibleDocs.size && visibleDocs.isNotEmpty()
                        Box(
                            modifier = Modifier
                                .height(44.dp)
                                .clickable(role = Role.Button) {
                                    selectedIds = if (allSel) emptySet() else visibleDocs.map { it.id }.toSet()
                                }
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            BasicText(
                                text = stringResource(if (allSel) R.string.doc_deselect_all else R.string.doc_select_all),
                                style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Medium, fontSize = 13.sp, color = c.accent),
                            )
                        }
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(c.accent))
                }
                isSearchMode -> {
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
                                    isSearchMode = false
                                    searchQuery = ""
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            BasicText("←", style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 22.sp, color = c.textStrong))
                        }
                        Box(modifier = Modifier.weight(1f).padding(horizontal = 6.dp)) {
                            if (searchQuery.isEmpty()) {
                                BasicText(
                                    text = stringResource(R.string.home_search_hint),
                                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 17.sp, color = c.secondaryText),
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                cursorBrush = SolidColor(c.accent),
                                textStyle = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 17.sp, color = c.textStrong),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (searchQuery.isNotEmpty()) {
                            val clearCd = stringResource(R.string.home_cd_clear_search)
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .semantics { contentDescription = clearCd }
                                    .clickable(role = Role.Button) { searchQuery = "" },
                                contentAlignment = Alignment.Center,
                            ) {
                                BasicText("✕", style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 18.sp, color = c.text))
                            }
                        }
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(c.accent))
                }
                else -> {
                    val settingsCd = stringResource(R.string.settings_title)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .background(c.actionBar)
                            .combinedClickable(
                                onClick = {},
                                onLongClick = { if (BuildConfig.DEBUG) onOpenDebugLookBook() },
                            )
                            .padding(start = 4.dp, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .semantics { contentDescription = settingsCd }
                                .clickable(role = Role.Button, onClick = onOpenSettings),
                            contentAlignment = Alignment.Center,
                        ) {
                            SettingsGearIcon(tint = c.textStrong)
                        }
                        Spacer(modifier = Modifier.width(2.dp))
                        SMscannerLogo(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(7.dp)),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        BasicText(
                            text = stringResource(R.string.app_title),
                            modifier = Modifier.weight(1f),
                            style = TextStyle(
                                fontFamily = HoloFonts.Roboto,
                                fontWeight = FontWeight.Light,
                                fontSize = 22.sp,
                                letterSpacing = 0.22.sp,
                                color = c.textStrong,
                            ),
                        )
                        if (allDocs.isNotEmpty()) {
                            val searchCd = stringResource(R.string.home_cd_search)
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .semantics { contentDescription = searchCd }
                                    .clickable(role = Role.Button) { isSearchMode = true },
                                contentAlignment = Alignment.Center,
                            ) {
                                SearchMagnifierIcon(tint = c.textStrong)
                            }
                        }
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.actionBarEdge))
                }
            }

            // Automatic backup failed red banner (07 Board 24, SPEC Block 10 step 7)
            if (settings.autoBackupFailed && !isSelectMode && !isSearchMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(c.error.copy(alpha = 0.16f))
                        .clickable(role = Role.Button, onClick = onFixAutoBackup)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BasicText(
                        text = stringResource(R.string.backup_failed_banner),
                        modifier = Modifier.weight(1f),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.5.sp, color = c.textStrong),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    BasicText(
                        text = stringResource(R.string.backup_failed_fix),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = c.error),
                    )
                }
            }

            // Copy to Google Drive failed red banner (SPEC Block 26 step 3 & 17.13)
            if (settings.driveCopyFailed && !isSelectMode && !isSearchMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(c.error.copy(alpha = 0.16f))
                        .clickable(role = Role.Button, onClick = onRetryDriveCopy)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BasicText(
                        text = stringResource(R.string.drive_failed_banner),
                        modifier = Modifier.weight(1f),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.5.sp, color = c.textStrong),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    BasicText(
                        text = stringResource(R.string.drive_failed_retry),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = c.error),
                    )
                }
            }

            // Filter · Sort · List/Grid · Select bar (when not searching and either live docs or trash exist)
            if (!isSearchMode && !isSelectMode && (allDocs.isNotEmpty() || trashDocs.isNotEmpty())) {
                val filterLabel = when (val f = activeFilter) {
                    DocFilter.All -> stringResource(R.string.home_all_docs, allDocs.size)
                    DocFilter.Ungrouped -> stringResource(R.string.home_ungrouped, ungroupedCount)
                    is DocFilter.ByTag -> {
                        val cnt = tagsWithCounts.firstOrNull { it.id == f.tagId }?.docCount ?: 0
                        stringResource(R.string.home_tag_filter_header, f.tagName.uppercase(Locale.ROOT), cnt)
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .background(c.page)
                        .padding(start = 14.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier
                            .clickable(role = Role.Button) { showFilterMenu = true }
                            .padding(vertical = 8.dp, horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BasicText(
                            text = "$filterLabel ▾",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = TextStyle(
                                fontFamily = HoloFonts.Roboto,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                letterSpacing = 0.7.sp,
                                color = c.accent,
                            ),
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    val sortCd = stringResource(R.string.home_cd_sort)
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .semantics { contentDescription = sortCd }
                            .clickable(role = Role.Button) { showSortMenu = true },
                        contentAlignment = Alignment.Center,
                    ) {
                        SortLinesIcon(tint = c.text)
                    }
                    val viewCd = stringResource(R.string.home_cd_view_toggle)
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .semantics { contentDescription = viewCd }
                            .clickable(role = Role.Button) {
                                val next = if (settings.homeView == HomeViewMode.LIST) HomeViewMode.GRID else HomeViewMode.LIST
                                scope.launch { settingsRepository.setHomeView(next) }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (settings.homeView == HomeViewMode.LIST) {
                            GridModeIcon(tint = c.text)
                        } else {
                            ListModeIcon(tint = c.text)
                        }
                    }
                    val selCd = stringResource(R.string.home_cd_select)
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .semantics { contentDescription = selCd }
                            .clickable(enabled = visibleDocs.isNotEmpty(), role = Role.Button) {
                                isSelectMode = true
                                selectedIds = emptySet()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        HomeSelectIcon(tint = c.text)
                    }
                }
                Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(c.accent.copy(alpha = 0.45f)))
            }

            // One-time "Show new screenshots here?" card (07 Board 14, SPEC Block 13 step 1)
            if (!settings.screenshotAskShown && !settings.offerScreenshots && !isSelectMode && !isSearchMode) {
                ScreenshotAskCard(
                    onNoThanks = {
                        scope.launch { settingsRepository.markScreenshotAskShown() }
                    },
                    onAllow = {
                        val level = ScreenshotFinder.photoAccessLevel(context)
                        if (level != PhotoAccessLevel.NONE) {
                            scope.launch {
                                settingsRepository.markScreenshotAskShown()
                                settingsRepository.setOfferScreenshots(true)
                            }
                        } else {
                            screenshotPermLauncher.launch(ScreenshotFinder.requiredPhotoPermissions())
                        }
                    },
                )
            }

            // Main body: Empty state, Search/Filter empty message, List, or Grid
            when {
                allDocs.isEmpty() && !isSearchMode -> {
                    EmptyHomeContent(
                        modifier = Modifier.weight(1f),
                        onImportGallery = {
                            galleryPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                    )
                }
                visibleDocs.isEmpty() -> {
                    Box(
                        modifier = Modifier.weight(1f).fillMaxWidth().padding(32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        BasicText(
                            text = stringResource(if (isSearchMode) R.string.home_search_empty else R.string.home_filter_empty),
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.sp, color = c.secondaryText),
                        )
                    }
                }
                settings.homeView == HomeViewMode.LIST -> {
                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(bottom = 112.dp),
                    ) {
                        items(visibleDocs, key = { it.id }) { doc ->
                            val isSel = doc.id in selectedIds
                            val coverBmp = doc.coverPageId?.let { coverCache["${doc.id}_$it"] }
                            val tagNames = docTagMap[doc.id].orEmpty().mapNotNull { tagNameById[it] }.sorted()
                            val pagesLabel = if (doc.pageCount == 1) {
                                stringResource(R.string.home_doc_pages_one)
                            } else {
                                stringResource(R.string.home_doc_pages_many, doc.pageCount)
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (isSel) Color(0x2233D69B) else Color.Transparent)
                                    .combinedClickable(
                                        onClick = {
                                            if (isSelectMode) {
                                                selectedIds = if (isSel) selectedIds - doc.id else selectedIds + doc.id
                                            } else if (doc.locked != 0) {
                                                onOpenLockedDocument(doc)
                                            } else {
                                                onOpenDocument(doc.id)
                                            }
                                        },
                                        onLongClick = {
                                            isSelectMode = true
                                            selectedIds = selectedIds + doc.id
                                        },
                                    )
                                    .padding(start = 14.dp, end = 4.dp, top = 11.dp, bottom = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (isSelectMode) {
                                    HoloCheckbox(
                                        checked = isSel,
                                        onCheckedChange = { checked ->
                                            selectedIds = if (checked) selectedIds + doc.id else selectedIds - doc.id
                                        },
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                }
                                Box(
                                    modifier = Modifier
                                        .size(width = 48.dp, height = 64.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(c.card)
                                        .border(1.dp, c.cardBorder, RoundedCornerShape(2.dp)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (coverBmp != null) {
                                        Image(
                                            bitmap = coverBmp.asImageBitmap(),
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    } else {
                                        DocTypePlaceholderIcon(doc = doc, size = 28.dp)
                                    }
                                    DocTypeBadge(
                                        doc = doc,
                                        compact = true,
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(2.dp),
                                    )
                                    if (doc.locked != 0) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(3.dp)
                                                .size(16.dp)
                                                .clip(CircleShape)
                                                .background(Color.Black),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            LockedPadlockIcon(tint = Color.White, size = 10.dp)
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.width(13.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    BasicText(
                                        text = doc.name,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = scriptAwareTextStyle(doc.name, 16f, c.textStrong),
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    BasicText(
                                        text = "${dateFmt.format(Date(doc.updatedAt))}  ·  $pagesLabel",
                                        maxLines = 1,
                                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.5.sp, color = c.secondaryText),
                                    )
                                    val snippet = snippetByDocId[doc.id]
                                    if (isSearchMode && !snippet.isNullOrBlank()) {
                                        Spacer(modifier = Modifier.height(3.dp))
                                        BasicText(
                                            text = snippet,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            style = scriptAwareTextStyle(snippet, 12.5f, c.accent),
                                        )
                                    }
                                    if (tagNames.isNotEmpty()) {
                                        Spacer(modifier = Modifier.height(5.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                            for (t in tagNames.take(3)) {
                                                Box(
                                                    modifier = Modifier
                                                        .background(Color(0xFF2A2A2A), RoundedCornerShape(2.dp))
                                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                                ) {
                                                    BasicText(
                                                        text = t,
                                                        maxLines = 1,
                                                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 11.sp, color = Color(0xFFD0D0D0)),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                if (!isSelectMode) {
                                    val moreCd = stringResource(R.string.home_cd_more)
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .semantics { contentDescription = moreCd }
                                            .clickable(role = Role.Button) { rowMenuDoc = doc },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        BasicText(
                                            text = "⋮",
                                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = c.text),
                                        )
                                    }
                                }
                            }
                            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF222222)))
                        }
                    }
                }
                else -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 112.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(visibleDocs, key = { it.id }) { doc ->
                            val isSel = doc.id in selectedIds
                            val coverBmp = doc.coverPageId?.let { coverCache["${doc.id}_$it"] }
                            val firstTag = docTagMap[doc.id].orEmpty().mapNotNull { tagNameById[it] }.minOrNull()
                            Column(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(Color(0xFF1A1A1A))
                                    .border(
                                        width = if (isSel) 2.dp else 1.dp,
                                        color = if (isSel) c.accent else Color(0xFF2C2C2C),
                                        shape = RoundedCornerShape(3.dp),
                                    )
                                    .combinedClickable(
                                        onClick = {
                                            if (isSelectMode) {
                                                selectedIds = if (isSel) selectedIds - doc.id else selectedIds + doc.id
                                            } else if (doc.locked != 0) {
                                                onOpenLockedDocument(doc)
                                            } else {
                                                onOpenDocument(doc.id)
                                            }
                                        },
                                        onLongClick = {
                                            isSelectMode = true
                                            selectedIds = selectedIds + doc.id
                                        },
                                    ),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(0.85f)
                                        .background(c.card),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (coverBmp != null) {
                                        Image(
                                            bitmap = coverBmp.asImageBitmap(),
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    } else {
                                        DocTypePlaceholderIcon(doc = doc, size = 44.dp)
                                    }
                                    DocTypeBadge(
                                        doc = doc,
                                        compact = false,
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(6.dp),
                                    )
                                    if (doc.locked != 0 && !isSelectMode) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(6.dp)
                                                .size(24.dp)
                                                .clip(CircleShape)
                                                .background(Color.Black),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            LockedPadlockIcon(tint = Color.White, size = 14.dp)
                                        }
                                    }
                                    if (isSelectMode) {
                                        Box(modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)) {
                                            HoloCheckbox(
                                                checked = isSel,
                                                onCheckedChange = { checked ->
                                                    selectedIds = if (checked) selectedIds + doc.id else selectedIds - doc.id
                                                },
                                            )
                                        }
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 2.dp, top = 7.dp, bottom = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        BasicText(
                                            text = doc.name,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            style = scriptAwareTextStyle(doc.name, 13.5f, c.textStrong),
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        BasicText(
                                            text = "${doc.pageCount}p" + (if (firstTag != null) " · $firstTag" else ""),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 11.5.sp, color = c.secondaryText),
                                        )
                                    }
                                    if (!isSelectMode) {
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clickable(role = Role.Button) { rowMenuDoc = doc },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            BasicText("⋮", style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = c.text))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Select mode bottom bar: TAGS · MERGE · SHARE · DELETE (SPEC Block 17 step 5)
            if (isSelectMode) {
                val hasSel = selectedIds.isNotEmpty()
                val canMerge = selectedIds.size >= 2
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.actionBarEdge))
                Row(
                    modifier = Modifier.fillMaxWidth().height(54.dp).background(c.actionBar),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SelectBarBtn(
                        text = stringResource(R.string.home_select_tags),
                        enabled = hasSel,
                        color = c.textStrong,
                        modifier = Modifier.weight(1f),
                    ) {
                        tagDialogDocIds = selectedIds
                    }
                    Box(modifier = Modifier.width(1.dp).height(26.dp).background(Color(0xFF3A3A3A)))
                    SelectBarBtn(
                        text = stringResource(R.string.tools_home_merge),
                        enabled = canMerge,
                        color = if (canMerge) Color(0xFF33D69B) else c.textStrong,
                        modifier = Modifier.weight(1f),
                    ) {
                        val ordered = allDocs.map { it.id }.filter { it in selectedIds }
                        isSelectMode = false
                        selectedIds = emptySet()
                        onMergeSelected(ordered)
                    }
                    Box(modifier = Modifier.width(1.dp).height(26.dp).background(Color(0xFF3A3A3A)))
                    SelectBarBtn(
                        text = stringResource(R.string.home_select_share),
                        enabled = hasSel,
                        color = c.textStrong,
                        modifier = Modifier.weight(1f),
                    ) {
                        val ids = selectedIds
                        isSelectMode = false
                        selectedIds = emptySet()
                        scope.launch {
                            val pdfs = ids.mapNotNull { id ->
                                val d = allDocs.firstOrNull { it.id == id } ?: return@mapNotNull null
                                val pdf = documentRepository.ensurePdfUpToDate(id) ?: return@mapNotNull null
                                withContext(Dispatchers.IO) {
                                    fileStore.copyToShareCache(pdf, "${d.name}.pdf")
                                }
                            }
                            if (pdfs.size == 1) {
                                shareHomePdfSingle(context, pdfs.first())
                            } else if (pdfs.size > 1) {
                                shareHomePdfMultiple(context, pdfs)
                            }
                        }
                    }
                    Box(modifier = Modifier.width(1.dp).height(26.dp).background(Color(0xFF3A3A3A)))
                    SelectBarBtn(
                        text = stringResource(R.string.home_select_delete),
                        enabled = hasSel,
                        color = Color(0xFFFF6B6B),
                        modifier = Modifier.weight(1f),
                    ) {
                        val ids = selectedIds
                        isSelectMode = false
                        selectedIds = emptySet()
                        scope.launch {
                            ids.forEach { documentRepository.moveToRecycleBin(it) }
                            pendingTrashedIds = ids
                        }
                    }
                }
            } else if (!isSearchMode) {
                // Bottom navigation bar: DOCS (lit) | [Camera FAB] | TOOLS (SPEC Block 17 step 1)
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.actionBarEdge))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .background(c.actionBar),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(58.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        BasicText(
                            text = stringResource(R.string.tab_docs),
                            style = TextStyle(
                                fontFamily = HoloFonts.Roboto,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF33D69B),
                            ),
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth(0.65f)
                                .height(3.dp)
                                .background(Color(0xFF33D69B)),
                        )
                    }
                    Spacer(modifier = Modifier.width(68.dp))
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(58.dp)
                            .clickable(role = Role.Tab, onClick = onOpenTools),
                        contentAlignment = Alignment.Center,
                    ) {
                        BasicText(
                            text = stringResource(R.string.tab_tools),
                            style = TextStyle(
                                fontFamily = HoloFonts.Roboto,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = c.secondaryText,
                            ),
                        )
                    }
                }
            }
        }

        // Floating "New screenshot" card (Home board 6, SPEC Block 13 step 3)
        val candidate = screenshotCandidate
        if (candidate != null && settings.offerScreenshots && !isSelectMode && !isSearchMode) {
            FloatingScreenshotCard(
                thumbnail = screenshotThumb,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 12.dp, bottom = 104.dp),
                onScan = {
                    screenshotCandidate = null
                    screenshotThumb = null
                    scope.launch { settingsRepository.dismissScreenshotId(candidate.id) }
                    onImportGalleryUris(listOf(candidate.uri))
                },
                onDismiss = {
                    screenshotCandidate = null
                    screenshotThumb = null
                    scope.launch { settingsRepository.dismissScreenshotId(candidate.id) }
                },
            )
        }

        // Camera button (hidden while in select mode)
        if (!isSelectMode) {
            val camCd = stringResource(R.string.camera_cd_open_camera)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 26.dp)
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
                    drawCircle(Color.White, 5.5.dp.toPx(), Offset(size.width / 2f, size.height * 0.56f), style = stroke)
                    drawRect(Color.White, Offset(size.width * 0.34f, 3.dp.toPx()), Size(size.width * 0.32f, 4.dp.toPx()))
                }
            }
        }

        // 5 s Undo bar after moving documents to recycle bin
        val trashed = pendingTrashedIds
        if (trashed != null) {
            val msg = if (trashed.size == 1) {
                stringResource(R.string.home_moved_to_bin_one)
            } else {
                stringResource(R.string.home_moved_to_bin_many, trashed.size)
            }
            HoloUndoBar(
                message = msg,
                onUndo = {
                    val restore = trashed
                    pendingTrashedIds = null
                    scope.launch { documentRepository.restoreFromRecycleBin(restore) }
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 98.dp),
            )
        }

        // Filter popup menu (07 Everyday board 1)
        if (showFilterMenu) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x66000000))
                    .clickable { showFilterMenu = false },
            ) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(top = 100.dp, start = 12.dp)
                        .width(240.dp)
                        .background(Color(0xFF222222))
                        .border(1.dp, Color(0xFF3E3E3E)),
                ) {
                    FilterPopupRow(
                        label = "${stringResource(R.string.home_filter_all)} (${allDocs.size})",
                        selected = activeFilter == DocFilter.All,
                    ) {
                        activeFilter = DocFilter.All
                        showFilterMenu = false
                    }
                    PopupSep()
                    FilterPopupRow(
                        label = "${stringResource(R.string.home_filter_ungrouped)} ($ungroupedCount)",
                        selected = activeFilter == DocFilter.Ungrouped,
                    ) {
                        activeFilter = DocFilter.Ungrouped
                        showFilterMenu = false
                    }
                    for (tag in tagsWithCounts) {
                        PopupSep()
                        FilterPopupRow(
                            label = "${tag.name} (${tag.docCount})",
                            selected = (activeFilter as? DocFilter.ByTag)?.tagId == tag.id,
                        ) {
                            activeFilter = DocFilter.ByTag(tag.id, tag.name)
                            showFilterMenu = false
                        }
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(Color(0xFF3A3A3A)))
                    FilterPopupRow(label = stringResource(R.string.home_filter_manage_tags), selected = false) {
                        showFilterMenu = false
                        onOpenManageTags()
                    }
                    PopupSep()
                    FilterPopupRow(
                        label = "${stringResource(R.string.home_filter_recycle_bin)} (${trashDocs.size})",
                        selected = false,
                    ) {
                        showFilterMenu = false
                        onOpenRecycleBin()
                    }
                }
            }
        }

        // Sort popup menu (07 Everyday board 2)
        if (showSortMenu) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x66000000))
                    .clickable { showSortMenu = false },
            ) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 100.dp, end = 12.dp)
                        .width(210.dp)
                        .background(Color(0xFF222222))
                        .border(1.dp, Color(0xFF3E3E3E)),
                ) {
                    val sortOptions = listOf(
                        SortOrder.LAST_CHANGED to R.string.home_sort_last_changed,
                        SortOrder.DATE_CREATED to R.string.home_sort_date_created,
                        SortOrder.NAME to R.string.home_sort_name,
                    )
                    sortOptions.forEachIndexed { idx, (order, labelRes) ->
                        FilterPopupRow(
                            label = stringResource(labelRes),
                            selected = settings.sortOrder == order,
                        ) {
                            showSortMenu = false
                            scope.launch { settingsRepository.setSortOrder(order) }
                        }
                        if (idx < sortOptions.lastIndex) PopupSep()
                    }
                }
            }
        }

        // Document row ⋮ popup menu (07 Everyday board 3)
        val menuDoc = rowMenuDoc
        if (menuDoc != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x66000000))
                    .clickable { rowMenuDoc = null },
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier
                        .width(230.dp)
                        .background(Color(0xFF222222))
                        .border(1.dp, Color(0xFF3E3E3E)),
                ) {
                    FilterPopupRow(stringResource(R.string.home_menu_rename), false) {
                        rowMenuDoc = null
                        renameDoc = menuDoc
                    }
                    PopupSep()
                    FilterPopupRow(stringResource(R.string.home_menu_tags), false) {
                        rowMenuDoc = null
                        tagDialogDocIds = setOf(menuDoc.id)
                    }
                    PopupSep()
                    FilterPopupRow(stringResource(R.string.home_menu_share), false) {
                        rowMenuDoc = null
                        if (menuDoc.locked != 0) {
                            onOpenLockedDocument(menuDoc)
                        } else {
                            scope.launch {
                                val pdf = documentRepository.ensurePdfUpToDate(menuDoc.id) ?: return@launch
                                val shareFile = withContext(Dispatchers.IO) {
                                    fileStore.copyToShareCache(pdf, "${menuDoc.name}.pdf")
                                }
                                shareHomePdfSingle(context, shareFile)
                            }
                        }
                    }
                    PopupSep()
                    FilterPopupRow(
                        label = stringResource(if (menuDoc.locked != 0) R.string.doc_menu_unlock else R.string.doc_menu_lock),
                        selected = false,
                    ) {
                        rowMenuDoc = null
                        onToggleDocumentLock(menuDoc)
                    }
                    PopupSep()
                    FilterPopupRow(
                        label = stringResource(R.string.home_menu_recycle_bin),
                        selected = false,
                        textColor = Color(0xFFFF6B6B),
                    ) {
                        rowMenuDoc = null
                        scope.launch {
                            documentRepository.moveToRecycleBin(menuDoc.id)
                            pendingTrashedIds = setOf(menuDoc.id)
                        }
                    }
                }
            }
        }

        // Rename dialog (07 Everyday board 4: full text selected, 120 chars max)
        val rDoc = renameDoc
        if (rDoc != null) {
            var draft by remember(rDoc.id) {
                mutableStateOf(TextFieldValue(rDoc.name, selection = TextRange(0, rDoc.name.length)))
            }
            HoloDialog(
                title = stringResource(R.string.review_rename_title),
                onDismissRequest = { renameDoc = null },
                negativeText = stringResource(R.string.dialog_cancel),
                onNegative = { renameDoc = null },
                positiveText = stringResource(R.string.review_save_btn),
                onPositive = {
                    val clean = draft.text.trim()
                    if (clean.isNotEmpty()) {
                        scope.launch { documentRepository.renameDocument(rDoc.id, clean) }
                        renameDoc = null
                    }
                },
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 18.dp)) {
                    BasicTextField(
                        value = draft,
                        onValueChange = { if (it.text.length <= 120) draft = it },
                        singleLine = true,
                        cursorBrush = SolidColor(c.accent),
                        textStyle = scriptAwareTextStyle(draft.text, 16f, c.textStrong),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(c.accent))
                }
            }
        }

        // Tags picker dialog (07 Everyday board 5: tick any + "New tag…")
        val targetTagDocs = tagDialogDocIds
        if (targetTagDocs != null) {
            TagsPickerDialog(
                tags = tagsWithCounts,
                initialSelectedTagIds = if (targetTagDocs.size == 1) {
                    docTagMap[targetTagDocs.first()].orEmpty()
                } else {
                    emptySet()
                },
                onCreateTag = { name -> documentRepository.createTag(name) },
                onDismiss = { tagDialogDocIds = null },
                onConfirm = { chosenTagIds ->
                    val ids = targetTagDocs
                    tagDialogDocIds = null
                    isSelectMode = false
                    selectedIds = emptySet()
                    scope.launch { documentRepository.setDocumentTags(ids, chosenTagIds) }
                },
            )
        }
    }
}

@Composable
private fun TagsPickerDialog(
    tags: List<TagWithCount>,
    initialSelectedTagIds: Set<Long>,
    onCreateTag: suspend (String) -> Long?,
    onDismiss: () -> Unit,
    onConfirm: (Set<Long>) -> Unit,
) {
    val c = HoloTheme.colors
    val scope = rememberCoroutineScope()
    var checkedIds by remember(initialSelectedTagIds) { mutableStateOf(initialSelectedTagIds) }
    var newTagDraft by remember { mutableStateOf("") }

    HoloDialog(
        title = stringResource(R.string.tags_dialog_title),
        onDismissRequest = onDismiss,
        negativeText = stringResource(R.string.dialog_cancel),
        onNegative = onDismiss,
        positiveText = stringResource(R.string.review_save_btn),
        onPositive = { onConfirm(checkedIds) },
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)) {
            for (tag in tags) {
                val isChecked = tag.id in checkedIds
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            checkedIds = if (isChecked) checkedIds - tag.id else checkedIds + tag.id
                        }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HoloCheckbox(
                        checked = isChecked,
                        onCheckedChange = { next ->
                            checkedIds = if (next) checkedIds + tag.id else checkedIds - tag.id
                        },
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    BasicText(
                        text = tag.name,
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.sp, color = c.textStrong),
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.weight(1f)) {
                    if (newTagDraft.isEmpty()) {
                        BasicText(
                            text = stringResource(R.string.tags_new_hint),
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.5.sp, color = c.secondaryText),
                        )
                    }
                    BasicTextField(
                        value = newTagDraft,
                        onValueChange = { if (it.length <= 60) newTagDraft = it },
                        singleLine = true,
                        cursorBrush = SolidColor(c.accent),
                        textStyle = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.5.sp, color = c.textStrong),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clickable(enabled = newTagDraft.isNotBlank()) {
                            val clean = newTagDraft.trim()
                            newTagDraft = ""
                            scope.launch {
                                val id = onCreateTag(clean)
                                if (id != null) checkedIds = checkedIds + id
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    BasicText(
                        text = stringResource(R.string.tags_add_btn),
                        style = TextStyle(
                            fontFamily = HoloFonts.Roboto,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp,
                            color = if (newTagDraft.isNotBlank()) c.accent else Color(0xFF666666),
                        ),
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.accent))
        }
    }
}

@Composable
private fun EmptyHomeContent(
    modifier: Modifier = Modifier,
    onImportGallery: () -> Unit,
) {
    val c = HoloTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Canvas(modifier = Modifier.size(168.dp)) {
            val s = size.width / 168f
            drawCircle(Color(0xFF16261F), 80f * s, Offset(84f * s, 84f * s))
            val page = Path().apply {
                moveTo(54f * s, 34f * s); lineTo(98f * s, 34f * s); lineTo(118f * s, 54f * s)
                lineTo(118f * s, 134f * s); lineTo(54f * s, 134f * s); close()
            }
            drawPath(page, Color.White)
            drawPath(page, Color(0xFFC8C8C8), style = Stroke(1.5f * s))
            drawRoundRect(Color(0xFF13A06F), Offset(40f * s, 101f * s), Size(92f * s, 3f * s), CornerRadius(1.5f * s, 1.5f * s))
        }
        Spacer(modifier = Modifier.height(20.dp))
        BasicText(
            text = stringResource(R.string.home_empty_title),
            style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Light, fontSize = 24.sp, color = c.text),
        )
        Spacer(modifier = Modifier.height(10.dp))
        BasicText(
            text = stringResource(R.string.home_empty_body),
            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.sp, lineHeight = 22.sp, textAlign = TextAlign.Center, color = c.secondaryText),
        )
        Spacer(modifier = Modifier.height(22.dp))
        Box(
            modifier = Modifier
                .border(1.dp, c.accent, RoundedCornerShape(3.dp))
                .clickable(role = Role.Button, onClick = onImportGallery)
                .padding(horizontal = 18.dp, vertical = 10.dp),
        ) {
            BasicText(
                text = stringResource(R.string.home_import_gallery),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Medium, fontSize = 13.sp, letterSpacing = 0.7.sp, color = c.accent),
            )
        }
        Spacer(modifier = Modifier.height(64.dp))
    }
}

@Composable
private fun FilterPopupRow(
    label: String,
    selected: Boolean,
    textColor: Color = Color.White,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            text = label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
            style = TextStyle(
                fontFamily = HoloFonts.Roboto,
                fontSize = 14.5.sp,
                color = if (selected) Color(0xFF33D69B) else textColor,
            ),
        )
        if (selected) {
            BasicText(
                text = "✓",
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color(0xFF33D69B)),
            )
        }
    }
}

@Composable
private fun PopupSep() {
    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF343434)))
}

@Composable
private fun SelectBarBtn(
    text: String,
    enabled: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = text,
            style = TextStyle(
                fontFamily = HoloFonts.Roboto,
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp,
                letterSpacing = 0.7.sp,
                color = if (enabled) color else Color(0xFF666666),
            ),
        )
    }
}

/** Picks the right bundled Noto/Roboto font and RTL/LTR direction for Arabic, Urdu, Kannada, or Latin names. */
private fun scriptAwareTextStyle(text: String, sizeSp: Float, color: Color): TextStyle {
    var hasArabic = false
    var hasUrduSpecific = false
    var hasKannada = false
    for (ch in text) {
        val code = ch.code
        when {
            code in 0x0C80..0x0CFF -> hasKannada = true
            code == 0x0679 || code == 0x0688 || code == 0x0691 || code == 0x06BA || code == 0x06C1 || code == 0x06D2 -> {
                hasUrduSpecific = true
                hasArabic = true
            }
            code in 0x0600..0x06FF || code in 0x0750..0x077F -> hasArabic = true
        }
    }
    val font: FontFamily = when {
        hasUrduSpecific -> HoloFonts.NotoUrdu
        hasArabic -> HoloFonts.NotoArabic
        hasKannada -> HoloFonts.NotoKannada
        else -> HoloFonts.Roboto
    }
    val dir = if (hasArabic) TextDirection.Rtl else TextDirection.Content
    return TextStyle(
        fontFamily = font,
        fontWeight = FontWeight.Normal,
        fontSize = sizeSp.sp,
        color = color,
        textDirection = dir,
    )
}

private fun shareHomePdfSingle(context: Context, file: File) {
    val uri = FileProvider.getUriForFile(context, "${BuildConfig.APPLICATION_ID}.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, context.getString(R.string.doc_share_title)))
}

private fun shareHomePdfMultiple(context: Context, files: List<File>) {
    val uris = ArrayList<Uri>(files.size)
    files.forEach { uris.add(FileProvider.getUriForFile(context, "${BuildConfig.APPLICATION_ID}.fileprovider", it)) }
    val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
        type = "application/pdf"
        putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, context.getString(R.string.doc_share_title)))
}

@Composable
private fun SearchMagnifierIcon(tint: Color) {
    Canvas(modifier = Modifier.size(21.dp)) {
        val w = size.width; val h = size.height; val sw = 2.dp.toPx()
        drawCircle(tint, w * 0.28f, Offset(w * 0.42f, h * 0.42f), style = Stroke(sw))
        drawLine(tint, Offset(w * 0.63f, h * 0.63f), Offset(w * 0.86f, h * 0.86f), sw, StrokeCap.Round)
    }
}

@Composable
private fun SortLinesIcon(tint: Color) {
    Canvas(modifier = Modifier.size(20.dp)) {
        val w = size.width; val h = size.height; val sw = 1.9.dp.toPx()
        drawLine(tint, Offset(w * 0.14f, h * 0.26f), Offset(w * 0.86f, h * 0.26f), sw, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.14f, h * 0.50f), Offset(w * 0.66f, h * 0.50f), sw, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.14f, h * 0.74f), Offset(w * 0.44f, h * 0.74f), sw, StrokeCap.Round)
    }
}

@Composable
private fun GridModeIcon(tint: Color) {
    Canvas(modifier = Modifier.size(19.dp)) {
        val w = size.width; val h = size.height; val sw = 1.6.dp.toPx()
        val s = w * 0.34f
        drawRect(tint, Offset(w * 0.12f, h * 0.12f), Size(s, s), style = Stroke(sw))
        drawRect(tint, Offset(w * 0.54f, h * 0.12f), Size(s, s), style = Stroke(sw))
        drawRect(tint, Offset(w * 0.12f, h * 0.54f), Size(s, s), style = Stroke(sw))
        drawRect(tint, Offset(w * 0.54f, h * 0.54f), Size(s, s), style = Stroke(sw))
    }
}

@Composable
private fun ListModeIcon(tint: Color) {
    Canvas(modifier = Modifier.size(19.dp)) {
        val w = size.width; val h = size.height; val sw = 1.8.dp.toPx()
        drawLine(tint, Offset(w * 0.14f, h * 0.26f), Offset(w * 0.86f, h * 0.26f), sw, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.14f, h * 0.50f), Offset(w * 0.86f, h * 0.50f), sw, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.14f, h * 0.74f), Offset(w * 0.86f, h * 0.74f), sw, StrokeCap.Round)
    }
}

@Composable
private fun HomeSelectIcon(tint: Color) {
    Canvas(modifier = Modifier.size(20.dp)) {
        val w = size.width; val h = size.height; val sw = 1.7.dp.toPx()
        drawRect(tint, Offset(w * 0.14f, h * 0.14f), Size(w * 0.72f, h * 0.72f), style = Stroke(sw))
        val p = Path().apply {
            moveTo(w * 0.30f, h * 0.52f); lineTo(w * 0.45f, h * 0.67f); lineTo(w * 0.72f, h * 0.36f)
        }
        drawPath(p, tint, style = Stroke(sw, cap = StrokeCap.Round))
    }
}

@Composable
private fun SettingsGearIcon(tint: Color) {
    Canvas(modifier = Modifier.size(21.dp)) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val outerR = size.minDimension * 0.43f
        val innerR = size.minDimension * 0.28f
        val holeR = size.minDimension * 0.14f
        val toothW = 2.4.dp.toPx()
        for (i in 0 until 8) {
            val angle = Math.toRadians(i * 45.0)
            val cos = kotlin.math.cos(angle).toFloat()
            val sin = kotlin.math.sin(angle).toFloat()
            drawLine(
                color = tint,
                start = Offset(cx + innerR * 0.85f * cos, cy + innerR * 0.85f * sin),
                end = Offset(cx + outerR * cos, cy + outerR * sin),
                strokeWidth = toothW,
                cap = StrokeCap.Round,
            )
        }
        drawCircle(tint, innerR, Offset(cx, cy), style = Stroke(2.2.dp.toPx()))
        drawCircle(tint, holeR * 0.55f, Offset(cx, cy), style = Stroke(1.6.dp.toPx()))
    }
}

@Composable
private fun LockedPadlockIcon(tint: Color, size: androidx.compose.ui.unit.Dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width; val h = this.size.height; val sw = (w * 0.11f).coerceAtLeast(1.3.dp.toPx())
        drawArc(tint, 180f, 180f, false, Offset(w * 0.28f, h * 0.10f), Size(w * 0.44f, h * 0.44f), style = Stroke(sw, cap = StrokeCap.Round))
        drawRoundRect(tint, Offset(w * 0.18f, h * 0.42f), Size(w * 0.64f, h * 0.48f), androidx.compose.ui.geometry.CornerRadius(w * 0.10f))
    }
}

/** One-time ask card at top of Home (07 Board 14, SPEC Block 13 step 1). */
@Composable
private fun ScreenshotAskCard(
    onNoThanks: () -> Unit,
    onAllow: () -> Unit,
) {
    val c = HoloTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .background(c.card)
            .border(1.dp, c.cardBorder),
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(148.dp)
                    .background(c.accent),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Canvas(modifier = Modifier.size(24.dp)) {
                        val s = Stroke(width = 1.8.dp.toPx())
                        drawRect(c.accent, Offset(3.dp.toPx(), 4.dp.toPx()), Size(18.dp.toPx(), 16.dp.toPx()), style = s)
                        val p = Path().apply {
                            moveTo(3.dp.toPx(), 16.dp.toPx())
                            lineTo(9.dp.toPx(), 11.dp.toPx())
                            lineTo(13.dp.toPx(), 15.dp.toPx())
                            lineTo(16.dp.toPx(), 12.5.dp.toPx())
                            lineTo(21.dp.toPx(), 16.5.dp.toPx())
                        }
                        drawPath(p, c.accent, style = s)
                        drawCircle(c.accent, 1.6.dp.toPx(), Offset(15.5.dp.toPx(), 8.5.dp.toPx()))
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    BasicText(
                        text = stringResource(R.string.screenshot_ask_title),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 17.sp, color = c.textStrong),
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                BasicText(
                    text = stringResource(R.string.screenshot_ask_body),
                    modifier = Modifier.padding(start = 34.dp),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.5.sp, lineHeight = 19.sp, color = c.secondaryText),
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .height(36.dp)
                            .clickable(role = Role.Button, onClick = onNoThanks)
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        BasicText(
                            text = stringResource(R.string.screenshot_ask_no_thanks),
                            style = TextStyle(
                                fontFamily = HoloFonts.Roboto,
                                fontWeight = FontWeight.Medium,
                                fontSize = 13.5.sp,
                                letterSpacing = 0.8.sp,
                                color = c.text,
                            ),
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .height(36.dp)
                            .clickable(role = Role.Button, onClick = onAllow)
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        BasicText(
                            text = stringResource(R.string.screenshot_ask_allow),
                            style = TextStyle(
                                fontFamily = HoloFonts.Roboto,
                                fontWeight = FontWeight.Medium,
                                fontSize = 13.5.sp,
                                letterSpacing = 0.8.sp,
                                color = c.accent,
                            ),
                        )
                    }
                }
            }
        }
    }
}

/** Floating bottom-right screenshot card (Home board 6, SPEC Block 13 step 3). */
@Composable
private fun FloatingScreenshotCard(
    thumbnail: Bitmap?,
    modifier: Modifier = Modifier,
    onScan: () -> Unit,
    onDismiss: () -> Unit,
) {
    val c = HoloTheme.colors
    val scanCd = stringResource(R.string.screenshot_card_cd_scan)
    val dismissCd = stringResource(R.string.screenshot_card_cd_dismiss)

    Box(
        modifier = modifier
            .size(width = 164.dp, height = 208.dp)
            .background(c.card)
            .border(1.dp, c.cardBorder),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .semantics { contentDescription = scanCd }
                .clickable(role = Role.Button, onClick = onScan),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .background(Color(0xFF263238)),
                contentAlignment = Alignment.Center,
            ) {
                if (thumbnail != null) {
                    Image(
                        bitmap = thumbnail.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                BasicText(
                    text = stringResource(R.string.screenshot_card_title),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Medium, fontSize = 15.sp, color = c.textStrong),
                )
                Spacer(modifier = Modifier.height(3.dp))
                BasicText(
                    text = stringResource(R.string.screenshot_card_sub),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, color = c.secondaryText),
                )
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(44.dp)
                .semantics { contentDescription = dismissCd }
                .clickable(role = Role.Button, onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Color(0x99000000)),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.size(12.dp)) {
                    val stroke = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                    drawLine(Color.White, Offset(0f, 0f), Offset(size.width, size.height), strokeWidth = stroke.width, cap = stroke.cap)
                    drawLine(Color.White, Offset(size.width, 0f), Offset(0f, size.height), strokeWidth = stroke.width, cap = stroke.cap)
                }
            }
        }
    }
}

internal data class DocTypeBadgeSpec(
    val label: String,
    val bgColor: Color,
)

internal fun resolveDocTypeBadge(doc: DocumentEntity): DocTypeBadgeSpec {
    if (doc.kind == "EXPORT_FILE") {
        val ext = doc.sourceName.orEmpty()
            .split('|')
            .getOrNull(1)
            ?.takeIf { it.isNotBlank() }
            ?: doc.name.substringAfterLast('.', "")
        return when (ext.lowercase(Locale.ROOT)) {
            "docx", "doc" -> DocTypeBadgeSpec("DOC", Color(0xFF2B6CB0))
            "xlsx", "xls" -> DocTypeBadgeSpec("XLS", Color(0xFF217346))
            "pptx", "ppt" -> DocTypeBadgeSpec("PPT", Color(0xFFD24726))
            "md" -> DocTypeBadgeSpec("MD", Color(0xFF00838F))
            "jpg", "jpeg", "png", "webp" -> DocTypeBadgeSpec("JPG", Color(0xFFD97706))
            "txt" -> DocTypeBadgeSpec("TXT", Color(0xFF00897B))
            "pdf" -> DocTypeBadgeSpec("PDF", Color(0xFFC62828))
            else -> DocTypeBadgeSpec(ext.uppercase(Locale.ROOT).take(4).ifBlank { "FILE" }, Color(0xFF546E7A))
        }
    }
    if (doc.kind == "TEXT") {
        return DocTypeBadgeSpec("TXT", Color(0xFF00897B))
    }
    if (doc.kind == "IMPORT_PDF" && doc.name.contains("PDFA", ignoreCase = true)) {
        return DocTypeBadgeSpec("PDF/A", Color(0xFF8E24AA))
    }
    return DocTypeBadgeSpec("PDF", Color(0xFFC62828))
}

@Composable
private fun DocTypeBadge(
    doc: DocumentEntity,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    val spec = remember(doc.kind, doc.name, doc.sourceName) { resolveDocTypeBadge(doc) }
    Row(
        modifier = modifier
            .background(spec.bgColor, RoundedCornerShape(2.dp))
            .border(0.75.dp, Color(0x66000000), RoundedCornerShape(2.dp))
            .padding(
                horizontal = if (compact) 3.dp else 5.dp,
                vertical = if (compact) 1.5.dp else 2.5.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 3.dp),
    ) {
        // Tiny folded-page glyph beside the format label
        Canvas(modifier = Modifier.size(width = if (compact) 7.dp else 9.dp, height = if (compact) 8.5.dp else 11.dp)) {
            val w = size.width
            val h = size.height
            val fold = w * 0.36f
            val path = Path().apply {
                moveTo(0f, 0f)
                lineTo(w - fold, 0f)
                lineTo(w, fold)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(path, color = Color.White, style = Stroke(width = (if (compact) 1.dp else 1.2.dp).toPx()))
        }
        BasicText(
            text = spec.label,
            maxLines = 1,
            style = TextStyle(
                fontFamily = HoloFonts.Roboto,
                fontWeight = FontWeight.Bold,
                fontSize = if (compact) 7.5.sp else 9.5.sp,
                letterSpacing = 0.2.sp,
                color = Color.White,
            ),
        )
    }
}

@Composable
private fun DocTypePlaceholderIcon(
    doc: DocumentEntity,
    size: androidx.compose.ui.unit.Dp,
) {
    val spec = remember(doc.kind, doc.name, doc.sourceName) { resolveDocTypeBadge(doc) }
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width * 0.72f
        val h = this.size.height * 0.88f
        val left = (this.size.width - w) / 2f
        val top = (this.size.height - h) / 2f
        val fold = w * 0.28f
        val path = Path().apply {
            moveTo(left, top)
            lineTo(left + w - fold, top)
            lineTo(left + w, top + fold)
            lineTo(left + w, top + h)
            lineTo(left, top + h)
            close()
        }
        drawPath(path, color = spec.bgColor.copy(alpha = 0.22f))
        drawPath(path, color = spec.bgColor, style = Stroke(width = 1.6.dp.toPx()))
    }
}
