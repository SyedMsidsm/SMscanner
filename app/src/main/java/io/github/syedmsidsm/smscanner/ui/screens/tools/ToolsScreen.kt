package io.github.syedmsidsm.smscanner.ui.screens.tools

import android.content.ClipData
import android.content.Intent
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.syedmsidsm.smscanner.R
import io.github.syedmsidsm.smscanner.data.db.DocumentEntity
import io.github.syedmsidsm.smscanner.di.AppContainer
import io.github.syedmsidsm.smscanner.domain.tools.MergeEngine
import io.github.syedmsidsm.smscanner.domain.tools.OrganizeEngine
import io.github.syedmsidsm.smscanner.domain.tools.ToolCatalog
import io.github.syedmsidsm.smscanner.ui.holo.HoloCheckbox
import io.github.syedmsidsm.smscanner.ui.holo.HoloDialog
import io.github.syedmsidsm.smscanner.ui.holo.HoloFonts
import io.github.syedmsidsm.smscanner.ui.holo.HoloTheme
import io.github.syedmsidsm.smscanner.ui.screens.viewer.FileViewerActivity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

private val ToolsGreen = Color(0xFF33D69B)
private val ToolsDanger = Color(0xFFFF4444)

private enum class ActiveToolFlow {
    NONE,
    PICK_FOR_EDIT,
    MERGE_SOURCE_DIALOG,
    MERGE_PICK_DOCS,
    MERGE_ORDER_DOCS,
    MERGE_ORDER_PHONE,
    ORGANIZE_SOURCE_DIALOG,
    ORGANIZE_PICK_DOC,
    ORGANIZE_WORK,
}

/**
 * Tools tab (Board 1), Tool search (Board 2), and Merge tool flow (Boards 5–9) (SPEC Block 17).
 */
@Composable
fun ToolsScreen(
    container: AppContainer,
    initialMergeDocIds: List<String> = emptyList(),
    onOpenDocsTab: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenCamera: () -> Unit,
    onOpenDocument: (String) -> Unit,
    onOpenPageEditor: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val c = HoloTheme.colors

    val allDocs by container.documentRepository.observeLiveDocuments().collectAsStateWithLifecycle(initialValue = emptyList())
    val coverThumbs = remember(allDocs) {
        allDocs.mapNotNull { doc ->
            doc.coverPageId?.let { pid -> doc.id to container.fileStore.thumbRelPath(doc.id, pid) }
        }.toMap()
    }

    var searchMode by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var flow by remember {
        mutableStateOf(
            if (initialMergeDocIds.size >= 2) ActiveToolFlow.MERGE_ORDER_DOCS else ActiveToolFlow.NONE,
        )
    }

    // Selected doc IDs in tap order
    var pickedDocIds by remember { mutableStateOf(initialMergeDocIds) }
    // Phone PDFs staged for merge
    val phoneStagingDir = remember { File(context.cacheDir, "merge_tmp/${UUID.randomUUID()}") }
    var stagedPhonePdfs by remember { mutableStateOf<List<MergeEngine.StagedPhonePdf>>(emptyList()) }
    var pendingLockedPdf by remember { mutableStateOf<MergeEngine.PhonePdfProbeResult.PasswordRequired?>(null) }
    var pendingLockPassword by remember { mutableStateOf("") }
    var pendingLockError by remember { mutableStateOf(false) }
    var pendingLockShow by remember { mutableStateOf(false) }
    var mergeErrorMsg by remember { mutableStateOf<String?>(null) }

    // Merge job + progress + result
    var activeJob by remember { mutableStateOf<Job?>(null) }
    var progressPair by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var mergeResult by remember { mutableStateOf<MergeEngine.MergeResult?>(null) }

    // Block 18 Organize tools state (Split, Remove, Extract, Organize, Rotate)
    var activeOrgTool by remember { mutableStateOf<ToolCatalog.ToolId?>(null) }
    var orgDocId by remember { mutableStateOf<String?>(null) }
    var orgPhonePdf by remember { mutableStateOf<MergeEngine.StagedPhonePdf?>(null) }
    var orgThumbs by remember { mutableStateOf<Map<Int, android.graphics.Bitmap?>>(emptyMap()) }

    val singlePhonePdfPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            when (val probe = MergeEngine.stageAndProbePhonePdf(context, uri, phoneStagingDir)) {
                is MergeEngine.PhonePdfProbeResult.Ready -> {
                    orgDocId = null
                    orgPhonePdf = probe.pdf
                    orgThumbs = emptyMap()
                    flow = ActiveToolFlow.ORGANIZE_WORK
                }
                is MergeEngine.PhonePdfProbeResult.PasswordRequired -> {
                    pendingLockedPdf = probe
                }
                is MergeEngine.PhonePdfProbeResult.Failed -> {
                    mergeErrorMsg = probe.reason
                }
                MergeEngine.PhonePdfProbeResult.WrongPassword -> Unit
            }
        }
    }

    // Load page thumbnails lazily when entering an Organize tool screen
    LaunchedEffect(flow, orgDocId, orgPhonePdf) {
        if (flow != ActiveToolFlow.ORGANIZE_WORK) return@LaunchedEffect
        val docId = orgDocId
        val pdf = orgPhonePdf
        if (docId != null) {
            val pages = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                container.database.pageDao().getPages(docId)
            }
            val map = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                pages.mapIndexed { idx, p ->
                    val f = container.fileStore.resolve(p.thumbPath)
                    idx to runCatching { BitmapFactory.decodeFile(f.absolutePath) }.getOrNull()
                }.toMap()
            }
            orgThumbs = map
        } else if (pdf != null) {
            val thumbs = OrganizeEngine.renderPhonePdfThumbs(pdf.unlockedFile, pdf.pageCount)
            orgThumbs = thumbs.mapIndexed { idx, bmp -> idx to bmp }.toMap()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            activeJob?.cancel()
            phoneStagingDir.deleteRecursively()
        }
    }

    // Phone PDF multi-picker (for "PDF files on this phone")
    val phonePdfPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            val loaded = ArrayList<MergeEngine.StagedPhonePdf>()
            var locked: MergeEngine.PhonePdfProbeResult.PasswordRequired? = null
            for (u in uris) {
                when (val probe = MergeEngine.stageAndProbePhonePdf(context, u, phoneStagingDir)) {
                    is MergeEngine.PhonePdfProbeResult.Ready -> loaded.add(probe.pdf)
                    is MergeEngine.PhonePdfProbeResult.PasswordRequired -> {
                        if (locked == null) locked = probe
                    }
                    is MergeEngine.PhonePdfProbeResult.Failed -> {
                        mergeErrorMsg = probe.reason
                    }
                    MergeEngine.PhonePdfProbeResult.WrongPassword -> Unit
                }
            }
            if (loaded.isNotEmpty() || locked != null) {
                stagedPhonePdfs = if (flow == ActiveToolFlow.MERGE_ORDER_PHONE) {
                    stagedPhonePdfs + loaded
                } else {
                    loaded
                }
                pendingLockedPdf = locked
                if (stagedPhonePdfs.isNotEmpty()) {
                    flow = ActiveToolFlow.MERGE_ORDER_PHONE
                }
            }
        }
    }

    BackHandler(enabled = searchMode || flow != ActiveToolFlow.NONE) {
        when {
            flow != ActiveToolFlow.NONE -> flow = ActiveToolFlow.NONE
            searchMode -> {
                searchMode = false
                searchQuery = ""
            }
        }
    }

    fun launchTool(toolId: ToolCatalog.ToolId) {
        searchMode = false
        searchQuery = ""
        when (toolId) {
            ToolCatalog.ToolId.SCAN_TO_PDF -> onOpenCamera()
            ToolCatalog.ToolId.EDIT_PDF -> {
                pickedDocIds = emptyList()
                flow = ActiveToolFlow.PICK_FOR_EDIT
            }
            ToolCatalog.ToolId.MERGE -> {
                pickedDocIds = emptyList()
                activeOrgTool = null
                flow = ActiveToolFlow.MERGE_SOURCE_DIALOG
            }
            ToolCatalog.ToolId.SPLIT,
            ToolCatalog.ToolId.REMOVE_PAGES,
            ToolCatalog.ToolId.EXTRACT_PAGES,
            ToolCatalog.ToolId.ORGANIZE_PAGES,
            ToolCatalog.ToolId.ROTATE,
            -> {
                activeOrgTool = toolId
                orgDocId = null
                orgPhonePdf = null
                orgThumbs = emptyMap()
                flow = ActiveToolFlow.ORGANIZE_SOURCE_DIALOG
            }
        }
    }

    // Full-screen sub-flows
    when (flow) {
        ActiveToolFlow.PICK_FOR_EDIT -> {
            ToolPickDocsScreen(
                docs = allDocs,
                coverThumbPaths = coverThumbs,
                fileStore = container.fileStore,
                selectedOrderedIds = emptyList(),
                minSelection = 1,
                singlePick = true,
                onToggleDoc = { docId ->
                    flow = ActiveToolFlow.NONE
                    onOpenPageEditor(docId)
                },
                onCancel = { flow = ActiveToolFlow.NONE },
                onNext = {},
            )
            return
        }
        ActiveToolFlow.ORGANIZE_PICK_DOC -> {
            ToolPickDocsScreen(
                docs = allDocs,
                coverThumbPaths = coverThumbs,
                fileStore = container.fileStore,
                selectedOrderedIds = emptyList(),
                minSelection = 1,
                singlePick = true,
                onToggleDoc = { docId ->
                    orgDocId = docId
                    orgPhonePdf = null
                    orgThumbs = emptyMap()
                    flow = ActiveToolFlow.ORGANIZE_WORK
                },
                onCancel = { flow = ActiveToolFlow.NONE },
                onNext = {},
            )
            return
        }
        ActiveToolFlow.ORGANIZE_WORK -> {
            val tool = activeOrgTool ?: ToolCatalog.ToolId.SPLIT
            val docEntity = orgDocId?.let { id -> allDocs.firstOrNull { it.id == id } }
            val pdfEntity = orgPhonePdf
            val targetName = docEntity?.name ?: pdfEntity?.let {
                io.github.syedmsidsm.smscanner.domain.viewer.IncomingFileValidator.stripExtension(it.displayName)
            } ?: "Document"
            val targetPages = docEntity?.pageCount ?: pdfEntity?.pageCount ?: 1
            val targetSize = if (docEntity != null) {
                container.fileStore.pdfFile(docEntity.id).takeIf { it.exists() }?.length() ?: 0L
            } else {
                pdfEntity?.sizeBytes ?: 0L
            }

            fun runPlanJob(suffix: String, plan: List<io.github.syedmsidsm.smscanner.domain.tools.OrganizeOps.OrganizePageItem>) {
                val outName = "$targetName ($suffix)"
                progressPair = 0 to plan.size.coerceAtLeast(1)
                activeJob = scope.launch {
                    try {
                        val res = if (docEntity != null) {
                            OrganizeEngine.applyPlanToSmscannerDoc(
                                context = context,
                                container = container,
                                sourceDocId = docEntity.id,
                                plan = plan,
                                outputName = outName,
                                onProgress = { d, t -> progressPair = d to t },
                            )
                        } else if (pdfEntity != null) {
                            OrganizeEngine.applyPlanToPhonePdf(
                                context = context,
                                pdf = pdfEntity,
                                plan = plan,
                                outputName = outName,
                                onProgress = { d, t -> progressPair = d to t },
                            )
                        } else {
                            return@launch
                        }
                        progressPair = null
                        mergeResult = res
                    } catch (_: CancellationException) {
                        progressPair = null
                    } catch (t: Throwable) {
                        progressPair = null
                        mergeErrorMsg = t.message ?: "Operation failed"
                    }
                }
            }

            when (tool) {
                ToolCatalog.ToolId.SPLIT -> SplitToolScreen(
                    docName = targetName,
                    pageCount = targetPages,
                    sizeBytes = targetSize,
                    showKeepOriginal = docEntity != null,
                    onBack = { flow = ActiveToolFlow.NONE },
                    onChangeDoc = { flow = ActiveToolFlow.ORGANIZE_SOURCE_DIALOG },
                    onRunSplit = { parts, keepOrig ->
                        val total = parts.sumOf { it.zeroBasedIndices.size }.coerceAtLeast(1)
                        progressPair = 0 to total
                        activeJob = scope.launch {
                            try {
                                val res = if (docEntity != null) {
                                    OrganizeEngine.splitSmscannerDoc(
                                        context = context,
                                        container = container,
                                        sourceDocId = docEntity.id,
                                        parts = parts,
                                        keepOriginal = keepOrig,
                                        onProgress = { d, t -> progressPair = d to t },
                                    )
                                } else if (pdfEntity != null) {
                                    OrganizeEngine.splitPhonePdf(
                                        context = context,
                                        pdf = pdfEntity,
                                        parts = parts,
                                        onProgress = { d, t -> progressPair = d to t },
                                    )
                                } else {
                                    return@launch
                                }
                                progressPair = null
                                mergeResult = res
                            } catch (_: CancellationException) {
                                progressPair = null
                            } catch (t: Throwable) {
                                progressPair = null
                                mergeErrorMsg = t.message ?: "Split failed"
                            }
                        }
                    },
                )
                ToolCatalog.ToolId.REMOVE_PAGES -> OrganizeGridToolScreen(
                    mode = OrganizeGridMode.REMOVE,
                    pageCount = targetPages,
                    thumbsBySourceIndex = orgThumbs,
                    onCancel = { flow = ActiveToolFlow.NONE },
                    onConfirmPlan = { plan -> runPlanJob("trimmed", plan) },
                )
                ToolCatalog.ToolId.EXTRACT_PAGES -> OrganizeGridToolScreen(
                    mode = OrganizeGridMode.EXTRACT,
                    pageCount = targetPages,
                    thumbsBySourceIndex = orgThumbs,
                    onCancel = { flow = ActiveToolFlow.NONE },
                    onConfirmPlan = { plan -> runPlanJob("extracted", plan) },
                )
                ToolCatalog.ToolId.ORGANIZE_PAGES -> OrganizeGridToolScreen(
                    mode = OrganizeGridMode.ORGANIZE,
                    pageCount = targetPages,
                    thumbsBySourceIndex = orgThumbs,
                    onCancel = { flow = ActiveToolFlow.NONE },
                    onConfirmPlan = { plan -> runPlanJob("organized", plan) },
                )
                ToolCatalog.ToolId.ROTATE -> RotateToolScreen(
                    docName = targetName,
                    pageCount = targetPages,
                    sizeBytes = targetSize,
                    thumbsBySourceIndex = orgThumbs,
                    onBack = { flow = ActiveToolFlow.NONE },
                    onChangeDoc = { flow = ActiveToolFlow.ORGANIZE_SOURCE_DIALOG },
                    onRunRotate = { plan -> runPlanJob("rotated", plan) },
                )
                else -> Unit
            }

            MergeDialogsOverlay(
                progressPair = progressPair,
                mergeResult = mergeResult,
                mergeErrorMsg = mergeErrorMsg,
                pendingLockedPdf = null,
                pendingLockPassword = "",
                pendingLockError = false,
                pendingLockShow = false,
                onCancelProgress = {
                    activeJob?.cancel()
                    activeJob = null
                    progressPair = null
                },
                onDismissResult = {
                    mergeResult = null
                    flow = ActiveToolFlow.NONE
                },
                onShareResult = { res ->
                    val uri = res.shareUri ?: return@MergeDialogsOverlay
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "application/pdf"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        clipData = ClipData.newRawUri(res.outputName, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    val chooser = Intent.createChooser(send, res.outputName).apply {
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(chooser)
                },
                onOpenResult = { res ->
                    mergeResult = null
                    flow = ActiveToolFlow.NONE
                    if (res.docId != null) {
                        onOpenDocument(res.docId)
                    } else if (res.shareUri != null) {
                        val intent = Intent(context, FileViewerActivity::class.java).apply {
                            action = Intent.ACTION_VIEW
                            setDataAndType(res.shareUri, "application/pdf")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(intent)
                    }
                },
                onAddPhoneResultToDocs = if (pdfEntity != null) { res ->
                    val uri = res.shareUri ?: return@MergeDialogsOverlay
                    mergeResult = null
                    flow = ActiveToolFlow.NONE
                    val intent = Intent(context, FileViewerActivity::class.java).apply {
                        action = Intent.ACTION_VIEW
                        setDataAndType(uri, "application/pdf")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(intent)
                } else null,
                onDismissError = { mergeErrorMsg = null },
                onPasswordChange = {},
                onPasswordToggleShow = {},
                onPasswordDismiss = {},
                onPasswordUnlock = {},
            )
            return
        }
        ActiveToolFlow.MERGE_PICK_DOCS -> {
            ToolPickDocsScreen(
                docs = allDocs,
                coverThumbPaths = coverThumbs,
                fileStore = container.fileStore,
                selectedOrderedIds = pickedDocIds,
                minSelection = 2,
                singlePick = false,
                onToggleDoc = { id ->
                    pickedDocIds = if (id in pickedDocIds) pickedDocIds - id else pickedDocIds + id
                },
                onCancel = { flow = ActiveToolFlow.NONE },
                onNext = { flow = ActiveToolFlow.MERGE_ORDER_DOCS },
            )
            return
        }
        ActiveToolFlow.MERGE_ORDER_DOCS -> {
            val byId = remember(allDocs) { allDocs.associateBy { it.id } }
            val orderedDocs = pickedDocIds.mapNotNull { byId[it] }
            MergeOrderScreen(
                items = orderedDocs.map { doc ->
                    MergeOrderRowItem(
                        id = doc.id,
                        title = doc.name,
                        pageCount = doc.pageCount,
                        thumbPath = coverThumbs[doc.id],
                    )
                },
                fileStore = container.fileStore,
                showKeepOriginals = true,
                addButtonLabel = stringResource(R.string.tools_merge_add_doc),
                onAddMore = { flow = ActiveToolFlow.MERGE_PICK_DOCS },
                onBack = { flow = ActiveToolFlow.NONE },
                onReorder = { from, to ->
                    pickedDocIds = ToolCatalog.reorderItems(pickedDocIds, from, to)
                },
                onRemove = { id -> pickedDocIds = pickedDocIds - id },
                onMerge = { outName, keepOriginals ->
                    val ids = pickedDocIds
                    if (ids.size < 2) return@MergeOrderScreen
                    val total = orderedDocs.sumOf { it.pageCount }.coerceAtLeast(1)
                    progressPair = 0 to total
                    activeJob = scope.launch {
                        try {
                            val res = MergeEngine.mergeSmscannerDocs(
                                context = context,
                                container = container,
                                orderedDocIds = ids,
                                outputName = outName,
                                keepOriginals = keepOriginals,
                                onProgress = { done, tot -> progressPair = done to tot },
                            )
                            progressPair = null
                            mergeResult = res
                        } catch (_: CancellationException) {
                            progressPair = null
                        } catch (t: Throwable) {
                            progressPair = null
                            mergeErrorMsg = t.message ?: "Merge failed"
                        }
                    }
                },
            )
            // Render overlays on top of MergeOrderScreen
            MergeDialogsOverlay(
                progressPair = progressPair,
                mergeResult = mergeResult,
                mergeErrorMsg = mergeErrorMsg,
                pendingLockedPdf = null,
                pendingLockPassword = "",
                pendingLockError = false,
                pendingLockShow = false,
                onCancelProgress = {
                    activeJob?.cancel()
                    activeJob = null
                    progressPair = null
                },
                onDismissResult = {
                    mergeResult = null
                    flow = ActiveToolFlow.NONE
                },
                onShareResult = { res ->
                    val uri = res.shareUri ?: return@MergeDialogsOverlay
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "application/pdf"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        clipData = ClipData.newRawUri(res.outputName, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    val chooser = Intent.createChooser(send, res.outputName).apply {
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(chooser)
                },
                onOpenResult = { res ->
                    mergeResult = null
                    flow = ActiveToolFlow.NONE
                    res.docId?.let(onOpenDocument)
                },
                onAddPhoneResultToDocs = null,
                onDismissError = { mergeErrorMsg = null },
                onPasswordChange = {},
                onPasswordToggleShow = {},
                onPasswordDismiss = {},
                onPasswordUnlock = {},
            )
            return
        }
        ActiveToolFlow.MERGE_ORDER_PHONE -> {
            MergeOrderScreen(
                items = stagedPhonePdfs.map { pdf ->
                    MergeOrderRowItem(
                        id = pdf.id,
                        title = pdf.displayName,
                        pageCount = pdf.pageCount,
                        thumbPath = null,
                    )
                },
                fileStore = container.fileStore,
                showKeepOriginals = false,
                addButtonLabel = stringResource(R.string.tools_merge_add_pdf),
                onAddMore = { phonePdfPicker.launch(arrayOf("application/pdf")) },
                onBack = { flow = ActiveToolFlow.NONE },
                onReorder = { from, to ->
                    stagedPhonePdfs = ToolCatalog.reorderItems(stagedPhonePdfs, from, to)
                },
                onRemove = { id -> stagedPhonePdfs = stagedPhonePdfs.filterNot { it.id == id } },
                onMerge = { outName, _ ->
                    val list = stagedPhonePdfs
                    if (list.size < 2) return@MergeOrderScreen
                    val total = list.sumOf { it.pageCount }.coerceAtLeast(1)
                    progressPair = 0 to total
                    activeJob = scope.launch {
                        try {
                            val res = MergeEngine.mergePhonePdfs(
                                context = context,
                                orderedPdfs = list,
                                outputName = outName,
                                onProgress = { done, tot -> progressPair = done to tot },
                            )
                            progressPair = null
                            mergeResult = res
                        } catch (_: CancellationException) {
                            progressPair = null
                        } catch (t: Throwable) {
                            progressPair = null
                            mergeErrorMsg = t.message ?: "Merge failed"
                        }
                    }
                },
            )
            MergeDialogsOverlay(
                progressPair = progressPair,
                mergeResult = mergeResult,
                mergeErrorMsg = mergeErrorMsg,
                pendingLockedPdf = pendingLockedPdf,
                pendingLockPassword = pendingLockPassword,
                pendingLockError = pendingLockError,
                pendingLockShow = pendingLockShow,
                onCancelProgress = {
                    activeJob?.cancel()
                    activeJob = null
                    progressPair = null
                },
                onDismissResult = {
                    mergeResult = null
                    flow = ActiveToolFlow.NONE
                },
                onShareResult = { res ->
                    val uri = res.shareUri ?: return@MergeDialogsOverlay
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "application/pdf"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        clipData = ClipData.newRawUri(res.outputName, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    val chooser = Intent.createChooser(send, res.outputName).apply {
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(chooser)
                },
                onOpenResult = { res ->
                    val uri = res.shareUri ?: return@MergeDialogsOverlay
                    mergeResult = null
                    flow = ActiveToolFlow.NONE
                    val intent = Intent(context, FileViewerActivity::class.java).apply {
                        action = Intent.ACTION_VIEW
                        setDataAndType(uri, "application/pdf")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(intent)
                },
                onAddPhoneResultToDocs = { res ->
                    val uri = res.shareUri ?: return@MergeDialogsOverlay
                    mergeResult = null
                    flow = ActiveToolFlow.NONE
                    val intent = Intent(context, FileViewerActivity::class.java).apply {
                        action = Intent.ACTION_VIEW
                        setDataAndType(uri, "application/pdf")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(intent)
                },
                onDismissError = { mergeErrorMsg = null },
                onPasswordChange = {
                    pendingLockPassword = it
                    pendingLockError = false
                },
                onPasswordToggleShow = { pendingLockShow = !pendingLockShow },
                onPasswordDismiss = {
                    pendingLockedPdf = null
                    pendingLockPassword = ""
                    pendingLockError = false
                },
                onPasswordUnlock = {
                    val locked = pendingLockedPdf ?: return@MergeDialogsOverlay
                    scope.launch {
                        when (val res = MergeEngine.unlockStagedPhonePdf(
                            locked.displayName,
                            locked.stagedFile,
                            locked.sizeBytes,
                            pendingLockPassword,
                        )) {
                            is MergeEngine.PhonePdfProbeResult.Ready -> {
                                stagedPhonePdfs = stagedPhonePdfs + res.pdf
                                pendingLockedPdf = null
                                pendingLockPassword = ""
                                pendingLockError = false
                            }
                            MergeEngine.PhonePdfProbeResult.WrongPassword -> {
                                pendingLockError = true
                            }
                            else -> {
                                pendingLockedPdf = null
                                mergeErrorMsg = "Could not unlock PDF"
                            }
                        }
                    }
                },
            )
            return
        }
        else -> Unit
    }

    // Main Tools Tab (Board 1) & Search (Board 2)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.page)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (searchMode) {
                ToolsSearchTopBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    onBack = {
                        searchMode = false
                        searchQuery = ""
                    },
                    onClear = { searchQuery = "" },
                )
            } else {
                // Holo top bar matching HomeScreen
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .background(c.actionBar)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier.size(40.dp).clickable(onClick = onOpenSettings),
                        contentAlignment = Alignment.Center,
                    ) {
                        BasicText(
                            text = "⚙",
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 20.sp, color = c.textStrong),
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    BasicText(
                        text = stringResource(R.string.tools_title),
                        style = TextStyle(
                            fontFamily = HoloFonts.Roboto,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Normal,
                            color = c.textStrong,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        modifier = Modifier.size(40.dp).clickable { searchMode = true },
                        contentAlignment = Alignment.Center,
                    ) {
                        Canvas(modifier = Modifier.size(20.dp)) {
                            val stroke = Stroke(width = 2.dp.toPx())
                            drawCircle(
                                color = c.textStrong,
                                radius = size.minDimension * 0.34f,
                                center = Offset(size.width * 0.42f, size.height * 0.42f),
                                style = stroke,
                            )
                            drawLine(
                                color = c.textStrong,
                                start = Offset(size.width * 0.66f, size.height * 0.66f),
                                end = Offset(size.width * 0.92f, size.height * 0.92f),
                                strokeWidth = 2.dp.toPx(),
                            )
                        }
                    }
                }
            }

            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.actionBarEdge))

            if (searchMode) {
                val results = remember(searchQuery) { ToolCatalog.search(searchQuery) }
                BasicText(
                    text = if (results.size == 1) {
                        stringResource(R.string.tools_search_count_one)
                    } else {
                        stringResource(R.string.tools_search_count_many, results.size)
                    },
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, color = c.secondaryText),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                )
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))

                if (results.isEmpty()) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        BasicText(
                            text = stringResource(R.string.tools_search_empty),
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.sp, color = c.secondaryText),
                        )
                    }
                } else {
                    LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        itemsIndexed(results, key = { _, t -> t.id.name }) { _, tool ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { launchTool(tool.id) }
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ToolGlyph(toolId = tool.id, modifier = Modifier.size(28.dp))
                                Spacer(modifier = Modifier.width(16.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    BasicText(
                                        text = highlightMatch(tool.name, searchQuery, ToolsGreen, c.textStrong),
                                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp),
                                    )
                                    BasicText(
                                        text = tool.sectionLabel,
                                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.sp, color = c.secondaryText),
                                    )
                                }
                            }
                            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))
                        }
                    }
                }
            } else {
                // Board 1: Built-only sections, 4 square tiles across
                val sections = remember { ToolCatalog.visibleSections() }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    for ((section, tools) in sections) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            BasicText(
                                text = sectionHeaderText(section),
                                style = TextStyle(
                                    fontFamily = HoloFonts.Roboto,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp,
                                    color = ToolsGreen,
                                ),
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(ToolsGreen))
                            Spacer(modifier = Modifier.height(10.dp))

                            val rows = tools.chunked(4)
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                for (rowTools in rows) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        for (tool in rowTools) {
                                            ToolSquareTile(
                                                tool = tool,
                                                modifier = Modifier.weight(1f),
                                                onClick = { launchTool(tool.id) },
                                            )
                                        }
                                        repeat(4 - rowTools.size) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(64.dp))
                }
            }

            // Bottom navigation bar (DOCS | TOOLS lit)
            if (!searchMode) {
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.actionBarEdge))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .background(c.actionBar),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .height(58.dp)
                            .clickable(onClick = onOpenDocsTab),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        BasicText(
                            text = stringResource(R.string.tab_docs),
                            style = TextStyle(
                                fontFamily = HoloFonts.Roboto,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = c.secondaryText,
                            ),
                        )
                    }
                    Spacer(modifier = Modifier.width(68.dp))
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(58.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        BasicText(
                            text = stringResource(R.string.tab_tools),
                            style = TextStyle(
                                fontFamily = HoloFonts.Roboto,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = ToolsGreen,
                            ),
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth(0.65f)
                                .height(3.dp)
                                .background(ToolsGreen),
                        )
                    }
                }
            }
        }

        // Center green Camera FAB matching HomeScreen
        if (!searchMode) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 18.dp)
                    .size(60.dp)
                    .clip(CircleShape)
                    .background(ToolsGreen)
                    .clickable(onClick = onOpenCamera),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.size(26.dp)) {
                    val w = size.width
                    val h = size.height
                    drawRoundRect(
                        color = Color.White,
                        topLeft = Offset(w * 0.08f, h * 0.24f),
                        size = Size(w * 0.84f, h * 0.62f),
                        cornerRadius = CornerRadius(3.dp.toPx()),
                    )
                    drawRoundRect(
                        color = Color.White,
                        topLeft = Offset(w * 0.30f, h * 0.12f),
                        size = Size(w * 0.40f, h * 0.16f),
                        cornerRadius = CornerRadius(2.dp.toPx()),
                    )
                    drawCircle(
                        color = ToolsGreen,
                        radius = w * 0.17f,
                        center = Offset(w * 0.50f, h * 0.55f),
                    )
                }
            }
        }

        // Board 5: Source dialog for Merge or Block 18 Organize tools
        if (flow == ActiveToolFlow.MERGE_SOURCE_DIALOG) {
            ToolSourceDialog(
                title = stringResource(R.string.tools_merge_title),
                onDismiss = { flow = ActiveToolFlow.NONE },
                onPickSmscanner = {
                    pickedDocIds = emptyList()
                    flow = ActiveToolFlow.MERGE_PICK_DOCS
                },
                onPickPhonePdfs = {
                    flow = ActiveToolFlow.NONE
                    phonePdfPicker.launch(arrayOf("application/pdf"))
                },
            )
        } else if (flow == ActiveToolFlow.ORGANIZE_SOURCE_DIALOG) {
            val orgTitle = when (activeOrgTool) {
                ToolCatalog.ToolId.SPLIT -> stringResource(R.string.org_split_title)
                ToolCatalog.ToolId.REMOVE_PAGES -> stringResource(R.string.org_remove_title)
                ToolCatalog.ToolId.EXTRACT_PAGES -> stringResource(R.string.org_extract_title)
                ToolCatalog.ToolId.ORGANIZE_PAGES -> stringResource(R.string.org_organize_title)
                ToolCatalog.ToolId.ROTATE -> stringResource(R.string.org_rotate_title)
                else -> stringResource(R.string.tools_title)
            }
            ToolSourceDialog(
                title = orgTitle,
                onDismiss = { flow = ActiveToolFlow.NONE },
                onPickSmscanner = { flow = ActiveToolFlow.ORGANIZE_PICK_DOC },
                onPickPhonePdfs = {
                    flow = ActiveToolFlow.NONE
                    singlePhonePdfPicker.launch(arrayOf("application/pdf"))
                },
            )
        }

        // Password prompt if all picked phone PDFs were locked
        if (pendingLockedPdf != null && flow == ActiveToolFlow.NONE) {
            MergeDialogsOverlay(
                progressPair = null,
                mergeResult = null,
                mergeErrorMsg = mergeErrorMsg,
                pendingLockedPdf = pendingLockedPdf,
                pendingLockPassword = pendingLockPassword,
                pendingLockError = pendingLockError,
                pendingLockShow = pendingLockShow,
                onCancelProgress = {},
                onDismissResult = {},
                onShareResult = {},
                onOpenResult = {},
                onAddPhoneResultToDocs = null,
                onDismissError = { mergeErrorMsg = null },
                onPasswordChange = {
                    pendingLockPassword = it
                    pendingLockError = false
                },
                onPasswordToggleShow = { pendingLockShow = !pendingLockShow },
                onPasswordDismiss = {
                    pendingLockedPdf = null
                    pendingLockPassword = ""
                    pendingLockError = false
                },
                onPasswordUnlock = {
                    val locked = pendingLockedPdf ?: return@MergeDialogsOverlay
                    scope.launch {
                        when (val res = MergeEngine.unlockStagedPhonePdf(
                            locked.displayName,
                            locked.stagedFile,
                            locked.sizeBytes,
                            pendingLockPassword,
                        )) {
                            is MergeEngine.PhonePdfProbeResult.Ready -> {
                                pendingLockedPdf = null
                                pendingLockPassword = ""
                                pendingLockError = false
                                if (activeOrgTool != null) {
                                    orgDocId = null
                                    orgPhonePdf = res.pdf
                                    orgThumbs = emptyMap()
                                    flow = ActiveToolFlow.ORGANIZE_WORK
                                } else {
                                    stagedPhonePdfs = stagedPhonePdfs + res.pdf
                                    flow = ActiveToolFlow.MERGE_ORDER_PHONE
                                }
                            }
                            MergeEngine.PhonePdfProbeResult.WrongPassword -> pendingLockError = true
                            else -> {
                                pendingLockedPdf = null
                                mergeErrorMsg = "Could not unlock PDF"
                            }
                        }
                    }
                },
            )
        }
    }
}

private data class MergeOrderRowItem(
    val id: String,
    val title: String,
    val pageCount: Int,
    val thumbPath: String?,
)

/**
 * Board 7: Merge PDFs order + options screen with drag handles, name field, "Keep the originals",
 * and bottom button "MERGE · N PAGES".
 */
@Composable
private fun MergeOrderScreen(
    items: List<MergeOrderRowItem>,
    fileStore: io.github.syedmsidsm.smscanner.data.files.FileStore,
    showKeepOriginals: Boolean,
    addButtonLabel: String,
    onAddMore: () -> Unit,
    onBack: () -> Unit,
    onReorder: (Int, Int) -> Unit,
    onRemove: (String) -> Unit,
    onMerge: (outputName: String, keepOriginals: Boolean) -> Unit,
) {
    val c = HoloTheme.colors
    val density = LocalDensity.current
    val rowHeightPx = with(density) { 74.dp.toPx() }
    var docName by remember { mutableStateOf(ToolCatalog.formatMergedDocName()) }
    var keepOriginals by remember { mutableStateOf(true) }
    var draggingIdx by remember { mutableIntStateOf(-1) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    val totalPages = items.sumOf { it.pageCount }
    val canMerge = items.size >= 2

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.page)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Top bar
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
                text = stringResource(R.string.tools_merge_title),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 20.sp, color = c.textStrong),
            )
        }
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.actionBarEdge))

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            // ORDER section
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                BasicText(
                    text = stringResource(R.string.tools_merge_order),
                    style = TextStyle(
                        fontFamily = HoloFonts.Roboto,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        color = ToolsGreen,
                    ),
                )
                Spacer(modifier = Modifier.height(6.dp))
                Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(ToolsGreen))
                Spacer(modifier = Modifier.height(8.dp))
                BasicText(
                    text = if (canMerge) {
                        stringResource(R.string.tools_merge_order_hint)
                    } else {
                        stringResource(R.string.tools_merge_need_two)
                    },
                    style = TextStyle(
                        fontFamily = HoloFonts.Roboto,
                        fontSize = 13.sp,
                        color = if (canMerge) c.secondaryText else ToolsDanger,
                    ),
                )
            }
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))

            items.forEachIndexed { idx, item ->
                val isDragging = draggingIdx == idx
                val thumbBmp = remember(item.thumbPath) {
                    item.thumbPath?.let { path ->
                        runCatching { BitmapFactory.decodeFile(fileStore.resolve(path).absolutePath) }.getOrNull()
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(74.dp)
                        .zIndex(if (isDragging) 10f else 0f)
                        .graphicsLayer {
                            translationY = if (isDragging) dragOffsetY else 0f
                            scaleX = if (isDragging) 1.02f else 1f
                            scaleY = if (isDragging) 1.02f else 1f
                        }
                        .background(if (isDragging) Color(0xFF1F2B26) else c.page)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // 6-dot drag handle
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .pointerInput(items.size) {
                                detectDragGestures(
                                    onDragStart = {
                                        draggingIdx = idx
                                        dragOffsetY = 0f
                                    },
                                    onDragEnd = {
                                        draggingIdx = -1
                                        dragOffsetY = 0f
                                    },
                                    onDragCancel = {
                                        draggingIdx = -1
                                        dragOffsetY = 0f
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        if (draggingIdx in items.indices) {
                                            dragOffsetY += dragAmount.y
                                            if (dragOffsetY > rowHeightPx * 0.65f && draggingIdx < items.lastIndex) {
                                                val from = draggingIdx
                                                val to = from + 1
                                                onReorder(from, to)
                                                draggingIdx = to
                                                dragOffsetY -= rowHeightPx
                                            } else if (dragOffsetY < -rowHeightPx * 0.65f && draggingIdx > 0) {
                                                val from = draggingIdx
                                                val to = from - 1
                                                onReorder(from, to)
                                                draggingIdx = to
                                                dragOffsetY += rowHeightPx
                                            }
                                        }
                                    },
                                )
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        BasicText(
                            text = "⋮⋮",
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 18.sp, color = c.secondaryText),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(width = 38.dp, height = 50.dp)
                            .background(Color(0xFFEAEAEA))
                            .border(1.dp, c.divider),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (thumbBmp != null) {
                            Image(
                                bitmap = thumbBmp.asImageBitmap(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            BasicText(
                                text = "PDF",
                                style = TextStyle(
                                    fontFamily = HoloFonts.Roboto,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF1A1A1A),
                                ),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        BasicText(
                            text = item.title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.sp, color = c.textStrong),
                        )
                        val pagesStr = if (item.pageCount == 1) "1 page" else "${item.pageCount} pages"
                        BasicText(
                            text = pagesStr,
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.sp, color = c.secondaryText),
                        )
                    }
                    Box(
                        modifier = Modifier.size(38.dp).clickable { onRemove(item.id) },
                        contentAlignment = Alignment.Center,
                    ) {
                        BasicText(
                            text = "✕",
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, color = c.secondaryText),
                        )
                    }
                }
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))
            }

            // "+ Add document" / "+ Add PDF" row right inside Merge PDFs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onAddMore)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                BasicText(
                    text = "+",
                    style = TextStyle(
                        fontFamily = HoloFonts.Roboto,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = ToolsGreen,
                    ),
                )
                BasicText(
                    text = addButtonLabel,
                    style = TextStyle(
                        fontFamily = HoloFonts.Roboto,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = ToolsGreen,
                    ),
                )
            }
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))

            // NEW DOCUMENT section
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                BasicText(
                    text = stringResource(R.string.tools_merge_new_doc),
                    style = TextStyle(
                        fontFamily = HoloFonts.Roboto,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        color = ToolsGreen,
                    ),
                )
                Spacer(modifier = Modifier.height(6.dp))
                Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(ToolsGreen))
                Spacer(modifier = Modifier.height(12.dp))
                BasicText(
                    text = stringResource(R.string.tools_merge_name_label),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.sp, color = c.secondaryText),
                )
                Spacer(modifier = Modifier.height(4.dp))
                BasicTextField(
                    value = docName,
                    onValueChange = { docName = it },
                    singleLine = true,
                    cursorBrush = SolidColor(ToolsGreen),
                    textStyle = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 17.sp, color = c.textStrong),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(6.dp))
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))
            }

            if (showKeepOriginals) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { keepOriginals = !keepOriginals }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        BasicText(
                            text = stringResource(R.string.tools_merge_keep_originals),
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, color = c.textStrong),
                        )
                        BasicText(
                            text = stringResource(R.string.tools_merge_keep_originals_sub),
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, color = c.secondaryText),
                        )
                    }
                    HoloCheckbox(
                        checked = keepOriginals,
                        onCheckedChange = { keepOriginals = it },
                    )
                }
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))
            }
        }

        // Bottom bar: ✓ MERGE · N PAGES
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.actionBarEdge))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .background(c.actionBar)
                .clickable(enabled = canMerge) { onMerge(docName, keepOriginals) },
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText(
                text = "✓",
                style = TextStyle(
                    fontFamily = HoloFonts.Roboto,
                    fontSize = 18.sp,
                    color = if (canMerge) ToolsGreen else c.secondaryText,
                ),
            )
            Spacer(modifier = Modifier.width(10.dp))
            BasicText(
                text = stringResource(R.string.tools_merge_action, totalPages),
                style = TextStyle(
                    fontFamily = HoloFonts.Roboto,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                    color = if (canMerge) c.textStrong else c.secondaryText,
                ),
            )
        }
    }
}

@Composable
private fun MergeDialogsOverlay(
    progressPair: Pair<Int, Int>?,
    mergeResult: MergeEngine.MergeResult?,
    mergeErrorMsg: String?,
    pendingLockedPdf: MergeEngine.PhonePdfProbeResult.PasswordRequired?,
    pendingLockPassword: String,
    pendingLockError: Boolean,
    pendingLockShow: Boolean,
    onCancelProgress: () -> Unit,
    onDismissResult: () -> Unit,
    onShareResult: (MergeEngine.MergeResult) -> Unit,
    onOpenResult: (MergeEngine.MergeResult) -> Unit,
    onAddPhoneResultToDocs: ((MergeEngine.MergeResult) -> Unit)?,
    onDismissError: () -> Unit,
    onPasswordChange: (String) -> Unit,
    onPasswordToggleShow: () -> Unit,
    onPasswordDismiss: () -> Unit,
    onPasswordUnlock: () -> Unit,
) {
    if (progressPair != null) {
        ToolProgressDialog(
            title = stringResource(R.string.tools_merging_title),
            donePages = progressPair.first,
            totalPages = progressPair.second,
            onCancel = onCancelProgress,
        )
    }
    if (mergeResult != null) {
        ToolDoneDialog(
            title = stringResource(R.string.tools_merged_title),
            result = mergeResult,
            onDismiss = onDismissResult,
            onShare = { onShareResult(mergeResult) },
            onOpen = { onOpenResult(mergeResult) },
            onAddPhoneResultToDocs = onAddPhoneResultToDocs?.let { cb -> { cb(mergeResult) } },
        )
    }
    if (mergeErrorMsg != null) {
        HoloDialog(
            title = stringResource(R.string.viewer_cant_open_title),
            onDismissRequest = onDismissError,
            negativeText = stringResource(R.string.viewer_ok),
            onNegative = onDismissError,
        ) {
            BasicText(
                text = mergeErrorMsg,
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.sp, color = HoloTheme.colors.textStrong),
            )
        }
    }
    if (pendingLockedPdf != null) {
        HoloDialog(
            title = stringResource(R.string.viewer_password_title),
            onDismissRequest = onPasswordDismiss,
            negativeText = stringResource(R.string.viewer_cancel),
            onNegative = onPasswordDismiss,
            positiveText = stringResource(R.string.viewer_open_action),
            onPositive = onPasswordUnlock,
        ) {
            BasicText(
                text = stringResource(R.string.viewer_password_body, pendingLockedPdf.displayName),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.sp, color = HoloTheme.colors.textStrong),
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                BasicTextField(
                    value = pendingLockPassword,
                    onValueChange = onPasswordChange,
                    singleLine = true,
                    visualTransformation = if (pendingLockShow) VisualTransformation.None else PasswordVisualTransformation(),
                    cursorBrush = SolidColor(ToolsGreen),
                    textStyle = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, color = HoloTheme.colors.textStrong),
                    modifier = Modifier.weight(1f),
                )
                BasicText(
                    text = if (pendingLockShow) "HIDE" else "SHOW",
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = HoloTheme.colors.secondaryText),
                    modifier = Modifier.clickable(onClick = onPasswordToggleShow).padding(6.dp),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
                    .height(2.dp)
                    .background(if (pendingLockError) ToolsDanger else ToolsGreen),
            )
            if (pendingLockError) {
                Spacer(modifier = Modifier.height(8.dp))
                BasicText(
                    text = stringResource(R.string.viewer_password_wrong),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, color = ToolsDanger),
                )
            }
        }
    }
}

@Composable
private fun ToolsSearchTopBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onBack: () -> Unit,
    onClear: () -> Unit,
) {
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
                text = "←",
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 22.sp, color = c.textStrong),
            )
        }
        Column(modifier = Modifier.weight(1f).padding(horizontal = 6.dp)) {
            Box {
                if (query.isEmpty()) {
                    BasicText(
                        text = stringResource(R.string.tools_search_hint),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, color = c.secondaryText),
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    cursorBrush = SolidColor(ToolsGreen),
                    textStyle = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, color = c.textStrong),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Box(modifier = Modifier.fillMaxWidth().padding(top = 4.dp).height(2.dp).background(ToolsGreen))
        }
        if (query.isNotEmpty()) {
            Box(
                modifier = Modifier.size(40.dp).clickable(onClick = onClear),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    text = "✕",
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 18.sp, color = c.textStrong),
                )
            }
        }
    }
}

@Composable
private fun ToolSquareTile(
    tool: ToolCatalog.ToolSpec,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val c = HoloTheme.colors
    Column(
        modifier = modifier
            .aspectRatio(0.95f)
            .background(if (c.isDark) Color(0xFF151515) else Color(0xFFF6F6F6))
            .border(1.dp, c.divider)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        ToolGlyph(toolId = tool.id, modifier = Modifier.size(26.dp))
        Spacer(modifier = Modifier.height(8.dp))
        BasicText(
            text = tool.name,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(
                fontFamily = HoloFonts.Roboto,
                fontSize = 12.sp,
                color = c.textStrong,
                textAlign = TextAlign.Center,
            ),
        )
    }
}

@Composable
private fun ToolGlyph(toolId: ToolCatalog.ToolId, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = 2.dp.toPx()
        when (toolId) {
            ToolCatalog.ToolId.SCAN_TO_PDF -> {
                // Viewfinder corners + scan line
                val len = w * 0.28f
                drawLine(ToolsGreen, Offset(0f, 0f), Offset(len, 0f), sw)
                drawLine(ToolsGreen, Offset(0f, 0f), Offset(0f, len), sw)
                drawLine(ToolsGreen, Offset(w, 0f), Offset(w - len, 0f), sw)
                drawLine(ToolsGreen, Offset(w, 0f), Offset(w, len), sw)
                drawLine(ToolsGreen, Offset(0f, h), Offset(len, h), sw)
                drawLine(ToolsGreen, Offset(0f, h), Offset(0f, h - len), sw)
                drawLine(ToolsGreen, Offset(w, h), Offset(w - len, h), sw)
                drawLine(ToolsGreen, Offset(w, h), Offset(w, h - len), sw)
                drawLine(ToolsGreen, Offset(w * 0.15f, h * 0.5f), Offset(w * 0.85f, h * 0.5f), sw)
            }
            ToolCatalog.ToolId.MERGE -> {
                // Converging Y-merge arrow matching AllTools.png
                val p = androidx.compose.ui.graphics.Path().apply {
                    moveTo(w * 0.22f, h * 0.14f)
                    lineTo(w * 0.22f, h * 0.36f)
                    lineTo(w * 0.50f, h * 0.56f)
                    lineTo(w * 0.50f, h * 0.86f)
                }
                val p2 = androidx.compose.ui.graphics.Path().apply {
                    moveTo(w * 0.78f, h * 0.14f)
                    lineTo(w * 0.78f, h * 0.36f)
                    lineTo(w * 0.50f, h * 0.56f)
                }
                drawPath(p, ToolsGreen, style = Stroke(width = sw, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
                drawPath(p2, ToolsGreen, style = Stroke(width = sw, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
                drawLine(ToolsGreen, Offset(w * 0.34f, h * 0.70f), Offset(w * 0.50f, h * 0.86f), sw, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                drawLine(ToolsGreen, Offset(w * 0.66f, h * 0.70f), Offset(w * 0.50f, h * 0.86f), sw, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            }
            ToolCatalog.ToolId.SPLIT -> {
                // Inverted-Y split arrow (matching AllTools.png)
                val p1 = androidx.compose.ui.graphics.Path().apply {
                    moveTo(w * 0.50f, h * 0.14f)
                    lineTo(w * 0.50f, h * 0.44f)
                    lineTo(w * 0.22f, h * 0.64f)
                    lineTo(w * 0.22f, h * 0.86f)
                }
                val p2 = androidx.compose.ui.graphics.Path().apply {
                    moveTo(w * 0.50f, h * 0.44f)
                    lineTo(w * 0.78f, h * 0.64f)
                    lineTo(w * 0.78f, h * 0.86f)
                }
                val cap = androidx.compose.ui.graphics.StrokeCap.Round
                val join = androidx.compose.ui.graphics.StrokeJoin.Round
                drawPath(p1, ToolsGreen, style = Stroke(sw, cap = cap, join = join))
                drawPath(p2, ToolsGreen, style = Stroke(sw, cap = cap, join = join))
                drawLine(ToolsGreen, Offset(w * 0.12f, h * 0.76f), Offset(w * 0.22f, h * 0.86f), sw, cap = cap)
                drawLine(ToolsGreen, Offset(w * 0.32f, h * 0.76f), Offset(w * 0.22f, h * 0.86f), sw, cap = cap)
                drawLine(ToolsGreen, Offset(w * 0.68f, h * 0.76f), Offset(w * 0.78f, h * 0.86f), sw, cap = cap)
                drawLine(ToolsGreen, Offset(w * 0.88f, h * 0.76f), Offset(w * 0.78f, h * 0.86f), sw, cap = cap)
            }
            ToolCatalog.ToolId.REMOVE_PAGES -> {
                // Page outline with minus sign (matching AllTools.png)
                val p = androidx.compose.ui.graphics.Path().apply {
                    moveTo(w * 0.20f, h * 0.12f)
                    lineTo(w * 0.58f, h * 0.12f)
                    lineTo(w * 0.80f, h * 0.34f)
                    lineTo(w * 0.80f, h * 0.88f)
                    lineTo(w * 0.20f, h * 0.88f)
                    close()
                }
                drawPath(p, ToolsGreen, style = Stroke(sw, join = androidx.compose.ui.graphics.StrokeJoin.Round))
                drawLine(ToolsGreen, Offset(w * 0.34f, h * 0.58f), Offset(w * 0.66f, h * 0.58f), sw, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            }
            ToolCatalog.ToolId.EXTRACT_PAGES -> {
                // Page outline with right-pointing arrow (matching AllTools.png)
                val p = androidx.compose.ui.graphics.Path().apply {
                    moveTo(w * 0.70f, h * 0.34f)
                    lineTo(w * 0.70f, h * 0.28f)
                    lineTo(w * 0.52f, h * 0.12f)
                    lineTo(w * 0.16f, h * 0.12f)
                    lineTo(w * 0.16f, h * 0.88f)
                    lineTo(w * 0.70f, h * 0.88f)
                    lineTo(w * 0.70f, h * 0.72f)
                }
                val cap = androidx.compose.ui.graphics.StrokeCap.Round
                drawPath(p, ToolsGreen, style = Stroke(sw, cap = cap, join = androidx.compose.ui.graphics.StrokeJoin.Round))
                drawLine(ToolsGreen, Offset(w * 0.42f, h * 0.54f), Offset(w * 0.88f, h * 0.54f), sw, cap = cap)
                drawLine(ToolsGreen, Offset(w * 0.74f, h * 0.40f), Offset(w * 0.88f, h * 0.54f), sw, cap = cap)
                drawLine(ToolsGreen, Offset(w * 0.74f, h * 0.68f), Offset(w * 0.88f, h * 0.54f), sw, cap = cap)
            }
            ToolCatalog.ToolId.ORGANIZE_PAGES -> {
                // Two small page boxes with swap arrows (matching AllTools.png)
                drawRect(ToolsGreen, Offset(w * 0.12f, h * 0.14f), Size(w * 0.32f, h * 0.38f), style = Stroke(sw))
                drawRect(ToolsGreen, Offset(w * 0.56f, h * 0.48f), Size(w * 0.32f, h * 0.38f), style = Stroke(sw))
                val cap = androidx.compose.ui.graphics.StrokeCap.Round
                drawLine(ToolsGreen, Offset(w * 0.56f, h * 0.26f), Offset(w * 0.82f, h * 0.26f), sw, cap = cap)
                drawLine(ToolsGreen, Offset(w * 0.72f, h * 0.16f), Offset(w * 0.82f, h * 0.26f), sw, cap = cap)
                drawLine(ToolsGreen, Offset(w * 0.44f, h * 0.74f), Offset(w * 0.18f, h * 0.74f), sw, cap = cap)
                drawLine(ToolsGreen, Offset(w * 0.28f, h * 0.84f), Offset(w * 0.18f, h * 0.74f), sw, cap = cap)
            }
            ToolCatalog.ToolId.ROTATE -> {
                // Circular clockwise arrow (matching AllTools.png)
                drawArc(
                    color = ToolsGreen,
                    startAngle = -50f,
                    sweepAngle = 290f,
                    useCenter = false,
                    topLeft = Offset(w * 0.16f, h * 0.16f),
                    size = Size(w * 0.68f, h * 0.68f),
                    style = Stroke(sw, cap = androidx.compose.ui.graphics.StrokeCap.Round),
                )
                val cap = androidx.compose.ui.graphics.StrokeCap.Round
                drawLine(ToolsGreen, Offset(w * 0.72f, h * 0.14f), Offset(w * 0.82f, h * 0.30f), sw, cap = cap)
                drawLine(ToolsGreen, Offset(w * 0.64f, h * 0.30f), Offset(w * 0.82f, h * 0.30f), sw, cap = cap)
            }
            ToolCatalog.ToolId.EDIT_PDF -> {
                // Document page with folded top-right corner + angled pencil at bottom-right (matching AllTools.png)
                val pagePath = androidx.compose.ui.graphics.Path().apply {
                    moveTo(w * 0.54f, h * 0.86f)
                    lineTo(w * 0.16f, h * 0.86f)
                    lineTo(w * 0.16f, h * 0.12f)
                    lineTo(w * 0.56f, h * 0.12f)
                    lineTo(w * 0.76f, h * 0.32f)
                    lineTo(w * 0.76f, h * 0.44f)
                }
                drawPath(pagePath, ToolsGreen, style = Stroke(width = sw, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
                // Folded corner
                val foldPath = androidx.compose.ui.graphics.Path().apply {
                    moveTo(w * 0.56f, h * 0.12f)
                    lineTo(w * 0.56f, h * 0.32f)
                    lineTo(w * 0.76f, h * 0.32f)
                }
                drawPath(foldPath, ToolsGreen, style = Stroke(width = sw * 0.9f, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
                // Outlined angled pencil at bottom-right
                val pencilPath = androidx.compose.ui.graphics.Path().apply {
                    moveTo(w * 0.54f, h * 0.88f)
                    lineTo(w * 0.58f, h * 0.72f)
                    lineTo(w * 0.82f, h * 0.48f)
                    lineTo(w * 0.92f, h * 0.58f)
                    lineTo(w * 0.68f, h * 0.82f)
                    close()
                }
                drawPath(pencilPath, ToolsGreen, style = Stroke(width = sw * 0.95f, join = androidx.compose.ui.graphics.StrokeJoin.Round))
            }
        }
    }
}

@Composable
private fun sectionHeaderText(section: ToolCatalog.ToolSection): String = when (section) {
    ToolCatalog.ToolSection.SCAN -> stringResource(R.string.tools_sec_scan)
    ToolCatalog.ToolSection.ORGANIZE -> stringResource(R.string.tools_sec_organize)
    ToolCatalog.ToolSection.EDIT -> stringResource(R.string.tools_sec_edit)
    else -> section.name
}

private fun highlightMatch(
    text: String,
    query: String,
    highlight: Color,
    normal: Color,
) = buildAnnotatedString {
    val q = query.trim()
    val idx = if (q.isNotEmpty()) text.indexOf(q, ignoreCase = true) else -1
    if (idx < 0) {
        withStyle(SpanStyle(color = normal)) { append(text) }
    } else {
        withStyle(SpanStyle(color = normal)) { append(text.substring(0, idx)) }
        withStyle(SpanStyle(color = highlight, fontWeight = FontWeight.Bold)) {
            append(text.substring(idx, idx + q.length))
        }
        withStyle(SpanStyle(color = normal)) { append(text.substring(idx + q.length)) }
    }
}
