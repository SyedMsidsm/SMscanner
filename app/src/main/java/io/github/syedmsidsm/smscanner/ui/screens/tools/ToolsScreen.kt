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
import androidx.compose.ui.graphics.drawscope.withTransform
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
    PICK_FOR_TRANSLATE,
    PICTURES_TO_PDF,
    OFFICE_TO_PDF,
    WEB_TO_PDF,
    CONVERT_FROM_SOURCE_DIALOG,
    CONVERT_FROM_PICK_DOC,
    CONVERT_FROM_WORK,
    MERGE_SOURCE_DIALOG,
    MERGE_PICK_DOCS,
    MERGE_ORDER_DOCS,
    MERGE_ORDER_PHONE,
    ORGANIZE_SOURCE_DIALOG,
    ORGANIZE_PICK_DOC,
    ORGANIZE_WORK,
    EDIT_TOOL_SOURCE_DIALOG,
    EDIT_TOOL_PICK_DOCS,
    EDIT_TOOL_WORK,
    OPTIMIZE_SOURCE_DIALOG,
    OPTIMIZE_PICK_DOC,
    OPTIMIZE_WORK,
    SECURITY_SOURCE_DIALOG,
    SECURITY_PICK_DOC,
    SECURITY_WORK,
    WORKFLOWS,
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
    onOpenCameraWithMode: (io.github.syedmsidsm.smscanner.ui.screens.camera.CameraScanMode) -> Unit = { onOpenCamera() },
    onOpenCollageGallery: (List<android.net.Uri>) -> Unit = {},
    onTranslateDocument: (String) -> Unit = {},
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

    // Block 22 Convert-from-PDF state (JPG, Word, Excel, PowerPoint, Markdown, PDF/A)
    var activeConvertFromKind by remember { mutableStateOf<io.github.syedmsidsm.smscanner.ui.screens.convert.ConvertFromKind?>(null) }
    var convertFromSource by remember { mutableStateOf<io.github.syedmsidsm.smscanner.domain.convertfrom.ConvertFromSource?>(null) }

    // Block 23 Edit tools state (Page numbers, Watermark, Crop pages, Forms)
    var activeEditTool by remember { mutableStateOf<io.github.syedmsidsm.smscanner.ui.screens.edittools.Block23EditToolKind?>(null) }
    var editToolSources by remember { mutableStateOf<List<io.github.syedmsidsm.smscanner.domain.edittools.EditToolSource>>(emptyList()) }
    var editToolAppendMode by remember { mutableStateOf(false) }

    // Block 24 Optimize tools state (Compress, Repair, Make searchable)
    var activeOptKind by remember { mutableStateOf<io.github.syedmsidsm.smscanner.ui.screens.optimize.Block24OptimizeKind?>(null) }
    var optSource by remember { mutableStateOf<io.github.syedmsidsm.smscanner.domain.edittools.EditToolSource?>(null) }
    var repairStagedFile by remember { mutableStateOf<File?>(null) }
    var repairDisplayName by remember { mutableStateOf("") }
    var repairSizeBytes by remember { mutableStateOf(0L) }
    var repairFailedOpen by remember { mutableStateOf(true) }

    // Block 25 Security tools state (Sign, Protect, Unlock, Redact, Compare)
    var activeSecKind by remember { mutableStateOf<io.github.syedmsidsm.smscanner.ui.screens.security.Block25SecurityKind?>(null) }
    var secSource by remember { mutableStateOf<io.github.syedmsidsm.smscanner.domain.edittools.EditToolSource?>(null) }
    var secCompareSecondSource by remember { mutableStateOf<io.github.syedmsidsm.smscanner.domain.edittools.EditToolSource?>(null) }
    var secPickingSecondForCompare by remember { mutableStateOf(false) }
    var unlockStagedFile by remember { mutableStateOf<File?>(null) }
    var unlockDisplayName by remember { mutableStateOf("") }

    // Raw PDF picker for Unlock PDF: accepts password-protected PDFs without rejecting them on pick
    val unlockRawPdfPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val staged = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                var name = "Document.pdf"
                runCatching {
                    context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                        if (c.moveToFirst()) {
                            val idx = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                            if (idx >= 0) name = c.getString(idx) ?: name
                        }
                    }
                }
                phoneStagingDir.mkdirs()
                val dst = File(phoneStagingDir, "unlock_${UUID.randomUUID()}.pdf")
                val copied = runCatching {
                    context.contentResolver.openInputStream(uri)?.use { ins ->
                        dst.outputStream().use { out -> ins.copyTo(out) }
                    }
                    dst.exists() && dst.length() > 0L
                }.getOrDefault(false)
                if (!copied) null else dst to name
            }
            if (staged != null) {
                unlockStagedFile = staged.first
                unlockDisplayName = staged.second
                activeSecKind = io.github.syedmsidsm.smscanner.ui.screens.security.Block25SecurityKind.UNLOCK
                flow = ActiveToolFlow.SECURITY_WORK
            } else {
                mergeErrorMsg = "Could not read that PDF."
            }
        }
    }

    // Raw PDF picker for Repair PDF: copies even broken/corrupted PDFs without failing pre-validation
    val repairRawPdfPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val staged = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                var name = "Document.pdf"
                runCatching {
                    context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                        if (c.moveToFirst()) {
                            val idx = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                            if (idx >= 0) name = c.getString(idx) ?: name
                        }
                    }
                }
                phoneStagingDir.mkdirs()
                val dst = File(phoneStagingDir, "repair_${UUID.randomUUID()}.pdf")
                val copied = runCatching {
                    context.contentResolver.openInputStream(uri)?.use { ins ->
                        dst.outputStream().use { out -> ins.copyTo(out) }
                    }
                    dst.exists() && dst.length() > 0L
                }.getOrDefault(false)
                if (!copied) return@withContext null
                val failedNormal = runCatching {
                    android.os.ParcelFileDescriptor.open(dst, android.os.ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                        android.graphics.pdf.PdfRenderer(pfd).use { it.pageCount <= 0 }
                    }
                }.getOrDefault(true)
                Triple(dst, name, failedNormal)
            }
            if (staged != null) {
                repairStagedFile = staged.first
                repairDisplayName = staged.second
                repairSizeBytes = staged.first.length()
                repairFailedOpen = staged.third
                activeOptKind = io.github.syedmsidsm.smscanner.ui.screens.optimize.Block24OptimizeKind.REPAIR
                flow = ActiveToolFlow.OPTIMIZE_WORK
            } else {
                mergeErrorMsg = "Could not read that file."
            }
        }
    }

    val editToolMultiPdfPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            val loaded = ArrayList<io.github.syedmsidsm.smscanner.domain.edittools.EditToolSource>()
            var locked: MergeEngine.PhonePdfProbeResult.PasswordRequired? = null
            for (u in uris) {
                when (val probe = MergeEngine.stageAndProbePhonePdf(context, u, phoneStagingDir)) {
                    is MergeEngine.PhonePdfProbeResult.Ready -> {
                        loaded.add(
                            io.github.syedmsidsm.smscanner.domain.edittools.EditToolSource.PhonePdf(
                                pdfFile = probe.pdf.unlockedFile,
                                displayName = probe.pdf.displayName,
                                pageCount = probe.pdf.pageCount,
                            ),
                        )
                    }
                    is MergeEngine.PhonePdfProbeResult.PasswordRequired -> {
                        if (locked == null) locked = probe
                    }
                    is MergeEngine.PhonePdfProbeResult.Failed -> {
                        mergeErrorMsg = probe.reason
                    }
                    MergeEngine.PhonePdfProbeResult.WrongPassword -> Unit
                }
            }
            if (loaded.isNotEmpty()) {
                editToolSources = if (editToolAppendMode) editToolSources + loaded else loaded
                editToolAppendMode = false
                flow = ActiveToolFlow.EDIT_TOOL_WORK
            }
            if (locked != null) {
                pendingLockedPdf = locked
            }
        }
    }

    val singlePhonePdfPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            when (val probe = MergeEngine.stageAndProbePhonePdf(context, uri, phoneStagingDir)) {
                is MergeEngine.PhonePdfProbeResult.Ready -> {
                    val cfKind = activeConvertFromKind
                    val editKind = activeEditTool
                    val optKind = activeOptKind
                    val secKind = activeSecKind
                    if (secKind != null) {
                        val src = io.github.syedmsidsm.smscanner.domain.edittools.EditToolSource.PhonePdf(
                            pdfFile = probe.pdf.unlockedFile,
                            displayName = probe.pdf.displayName,
                            pageCount = probe.pdf.pageCount,
                        )
                        if (secKind == io.github.syedmsidsm.smscanner.ui.screens.security.Block25SecurityKind.COMPARE) {
                            if (!secPickingSecondForCompare) {
                                secSource = src
                                secPickingSecondForCompare = true
                                flow = ActiveToolFlow.SECURITY_SOURCE_DIALOG
                            } else {
                                secCompareSecondSource = src
                                secPickingSecondForCompare = false
                                flow = ActiveToolFlow.SECURITY_WORK
                            }
                        } else {
                            secSource = src
                            flow = ActiveToolFlow.SECURITY_WORK
                        }
                    } else if (optKind != null) {
                        optSource = io.github.syedmsidsm.smscanner.domain.edittools.EditToolSource.PhonePdf(
                            pdfFile = probe.pdf.unlockedFile,
                            displayName = probe.pdf.displayName,
                            pageCount = probe.pdf.pageCount,
                        )
                        flow = ActiveToolFlow.OPTIMIZE_WORK
                    } else if (editKind != null) {
                        val src = io.github.syedmsidsm.smscanner.domain.edittools.EditToolSource.PhonePdf(
                            pdfFile = probe.pdf.unlockedFile,
                            displayName = probe.pdf.displayName,
                            pageCount = probe.pdf.pageCount,
                        )
                        editToolSources = if (editToolAppendMode) editToolSources + src else listOf(src)
                        editToolAppendMode = false
                        flow = ActiveToolFlow.EDIT_TOOL_WORK
                    } else if (cfKind != null) {
                        convertFromSource = io.github.syedmsidsm.smscanner.domain.convertfrom.ConvertFromSource.PhonePdf(
                            pdfFile = probe.pdf.unlockedFile,
                            displayName = probe.pdf.displayName,
                            pageCount = probe.pdf.pageCount,
                            sizeBytes = probe.pdf.sizeBytes,
                        )
                        flow = ActiveToolFlow.CONVERT_FROM_WORK
                    } else {
                        orgDocId = null
                        orgPhonePdf = probe.pdf
                        orgThumbs = emptyMap()
                        flow = ActiveToolFlow.ORGANIZE_WORK
                    }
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

    val collageGalleryPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(6),
    ) { uris ->
        if (uris.size >= 2) {
            onOpenCollageGallery(uris)
        } else if (uris.size == 1) {
            onOpenCollageGallery(uris)
        }
    }

    // Block 21 Convert-to-PDF state & pickers
    val appSettings by container.settingsRepository.settings.collectAsStateWithLifecycle(
        initialValue = io.github.syedmsidsm.smscanner.data.settings.AppSettings(),
    )
    var pic2PdfUris by remember { mutableStateOf<List<android.net.Uri>>(emptyList()) }
    var officeKind by remember { mutableStateOf(io.github.syedmsidsm.smscanner.ui.screens.convert.OfficeFileKind.WORD) }
    var officeUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var officeName by remember { mutableStateOf("") }
    var officeSize by remember { mutableStateOf(0L) }

    val picturesToPdfPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(),
    ) { uris ->
        if (uris.isNotEmpty()) {
            pic2PdfUris = uris
            flow = ActiveToolFlow.PICTURES_TO_PDF
        }
    }

    val officeFilePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            var displayName = "Document"
            var sizeBytes = 0L
            runCatching {
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(android.provider.OpenableColumns.SIZE)
                        if (nameIdx >= 0) displayName = cursor.getString(nameIdx) ?: displayName
                        if (sizeIdx >= 0) sizeBytes = cursor.getLong(sizeIdx)
                    }
                }
            }
            officeUri = uri
            officeName = displayName
            officeSize = sizeBytes
            flow = ActiveToolFlow.OFFICE_TO_PDF
        }
    }

    fun launchOfficePicker(kind: io.github.syedmsidsm.smscanner.ui.screens.convert.OfficeFileKind) {
        officeKind = kind
        val mimes = when (kind) {
            io.github.syedmsidsm.smscanner.ui.screens.convert.OfficeFileKind.WORD -> arrayOf(
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "application/msword",
                "application/zip",
                "application/octet-stream",
            )
            io.github.syedmsidsm.smscanner.ui.screens.convert.OfficeFileKind.EXCEL -> arrayOf(
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                "application/vnd.ms-excel",
                "application/zip",
                "application/octet-stream",
            )
            io.github.syedmsidsm.smscanner.ui.screens.convert.OfficeFileKind.POWERPOINT -> arrayOf(
                "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                "application/vnd.ms-powerpoint",
                "application/zip",
                "application/octet-stream",
            )
        }
        officeFilePicker.launch(mimes)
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
            ToolCatalog.ToolId.SCAN_TO_PDF -> onOpenCameraWithMode(io.github.syedmsidsm.smscanner.ui.screens.camera.CameraScanMode.DOCS)
            ToolCatalog.ToolId.ID_CARD -> onOpenCameraWithMode(io.github.syedmsidsm.smscanner.ui.screens.camera.CameraScanMode.ID_CARD)
            ToolCatalog.ToolId.BOOK -> onOpenCameraWithMode(io.github.syedmsidsm.smscanner.ui.screens.camera.CameraScanMode.BOOK)
            ToolCatalog.ToolId.QR_CODE -> onOpenCameraWithMode(io.github.syedmsidsm.smscanner.ui.screens.camera.CameraScanMode.QR_CODE)
            ToolCatalog.ToolId.TO_TEXT -> onOpenCameraWithMode(io.github.syedmsidsm.smscanner.ui.screens.camera.CameraScanMode.TO_TEXT)
            ToolCatalog.ToolId.COLLAGE -> collageGalleryPicker.launch(
                androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
            )
            ToolCatalog.ToolId.PICTURES_TO_PDF -> picturesToPdfPicker.launch(
                androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
            )
            ToolCatalog.ToolId.WORD_TO_PDF -> launchOfficePicker(io.github.syedmsidsm.smscanner.ui.screens.convert.OfficeFileKind.WORD)
            ToolCatalog.ToolId.EXCEL_TO_PDF -> launchOfficePicker(io.github.syedmsidsm.smscanner.ui.screens.convert.OfficeFileKind.EXCEL)
            ToolCatalog.ToolId.POWERPOINT_TO_PDF -> launchOfficePicker(io.github.syedmsidsm.smscanner.ui.screens.convert.OfficeFileKind.POWERPOINT)
            ToolCatalog.ToolId.WEB_TO_PDF -> {
                flow = ActiveToolFlow.WEB_TO_PDF
            }
            ToolCatalog.ToolId.PDF_TO_JPG -> {
                activeOrgTool = null
                activeConvertFromKind = io.github.syedmsidsm.smscanner.ui.screens.convert.ConvertFromKind.JPG
                flow = ActiveToolFlow.CONVERT_FROM_SOURCE_DIALOG
            }
            ToolCatalog.ToolId.PDF_TO_WORD -> {
                activeOrgTool = null
                activeConvertFromKind = io.github.syedmsidsm.smscanner.ui.screens.convert.ConvertFromKind.WORD
                flow = ActiveToolFlow.CONVERT_FROM_SOURCE_DIALOG
            }
            ToolCatalog.ToolId.PDF_TO_EXCEL -> {
                activeOrgTool = null
                activeConvertFromKind = io.github.syedmsidsm.smscanner.ui.screens.convert.ConvertFromKind.EXCEL
                flow = ActiveToolFlow.CONVERT_FROM_SOURCE_DIALOG
            }
            ToolCatalog.ToolId.PDF_TO_POWERPOINT -> {
                activeOrgTool = null
                activeConvertFromKind = io.github.syedmsidsm.smscanner.ui.screens.convert.ConvertFromKind.POWERPOINT
                flow = ActiveToolFlow.CONVERT_FROM_SOURCE_DIALOG
            }
            ToolCatalog.ToolId.PDF_TO_MARKDOWN -> {
                activeOrgTool = null
                activeConvertFromKind = io.github.syedmsidsm.smscanner.ui.screens.convert.ConvertFromKind.MARKDOWN
                flow = ActiveToolFlow.CONVERT_FROM_SOURCE_DIALOG
            }
            ToolCatalog.ToolId.PDF_TO_PDFA -> {
                activeOrgTool = null
                activeConvertFromKind = io.github.syedmsidsm.smscanner.ui.screens.convert.ConvertFromKind.PDFA
                flow = ActiveToolFlow.CONVERT_FROM_SOURCE_DIALOG
            }
            ToolCatalog.ToolId.EDIT_PDF -> {
                pickedDocIds = emptyList()
                flow = ActiveToolFlow.PICK_FOR_EDIT
            }
            ToolCatalog.ToolId.PAGE_NUMBERS -> {
                activeOrgTool = null
                activeConvertFromKind = null
                activeEditTool = io.github.syedmsidsm.smscanner.ui.screens.edittools.Block23EditToolKind.PAGE_NUMBERS
                editToolSources = emptyList()
                editToolAppendMode = false
                flow = ActiveToolFlow.EDIT_TOOL_SOURCE_DIALOG
            }
            ToolCatalog.ToolId.WATERMARK -> {
                activeOrgTool = null
                activeConvertFromKind = null
                activeEditTool = io.github.syedmsidsm.smscanner.ui.screens.edittools.Block23EditToolKind.WATERMARK
                editToolSources = emptyList()
                editToolAppendMode = false
                flow = ActiveToolFlow.EDIT_TOOL_SOURCE_DIALOG
            }
            ToolCatalog.ToolId.CROP_PAGES -> {
                activeOrgTool = null
                activeConvertFromKind = null
                activeEditTool = io.github.syedmsidsm.smscanner.ui.screens.edittools.Block23EditToolKind.CROP_PAGES
                editToolSources = emptyList()
                editToolAppendMode = false
                flow = ActiveToolFlow.EDIT_TOOL_SOURCE_DIALOG
            }
            ToolCatalog.ToolId.FORMS -> {
                activeOrgTool = null
                activeConvertFromKind = null
                activeOptKind = null
                activeEditTool = io.github.syedmsidsm.smscanner.ui.screens.edittools.Block23EditToolKind.FORMS
                editToolSources = emptyList()
                editToolAppendMode = false
                flow = ActiveToolFlow.EDIT_TOOL_SOURCE_DIALOG
            }
            ToolCatalog.ToolId.COMPRESS -> {
                activeOrgTool = null
                activeConvertFromKind = null
                activeEditTool = null
                activeOptKind = io.github.syedmsidsm.smscanner.ui.screens.optimize.Block24OptimizeKind.COMPRESS
                optSource = null
                flow = ActiveToolFlow.OPTIMIZE_SOURCE_DIALOG
            }
            ToolCatalog.ToolId.REPAIR -> {
                activeOrgTool = null
                activeConvertFromKind = null
                activeEditTool = null
                activeOptKind = io.github.syedmsidsm.smscanner.ui.screens.optimize.Block24OptimizeKind.REPAIR
                repairRawPdfPicker.launch(arrayOf("application/pdf", "application/octet-stream", "*/*"))
            }
            ToolCatalog.ToolId.MAKE_SEARCHABLE -> {
                activeOrgTool = null
                activeConvertFromKind = null
                activeEditTool = null
                activeSecKind = null
                activeOptKind = io.github.syedmsidsm.smscanner.ui.screens.optimize.Block24OptimizeKind.MAKE_SEARCHABLE
                optSource = null
                flow = ActiveToolFlow.OPTIMIZE_SOURCE_DIALOG
            }
            ToolCatalog.ToolId.SIGN -> {
                activeOrgTool = null
                activeConvertFromKind = null
                activeEditTool = null
                activeOptKind = null
                activeSecKind = io.github.syedmsidsm.smscanner.ui.screens.security.Block25SecurityKind.SIGN
                secSource = null
                secPickingSecondForCompare = false
                flow = ActiveToolFlow.SECURITY_SOURCE_DIALOG
            }
            ToolCatalog.ToolId.PROTECT -> {
                activeOrgTool = null
                activeConvertFromKind = null
                activeEditTool = null
                activeOptKind = null
                activeSecKind = io.github.syedmsidsm.smscanner.ui.screens.security.Block25SecurityKind.PROTECT
                secSource = null
                secPickingSecondForCompare = false
                flow = ActiveToolFlow.SECURITY_SOURCE_DIALOG
            }
            ToolCatalog.ToolId.UNLOCK -> {
                activeOrgTool = null
                activeConvertFromKind = null
                activeEditTool = null
                activeOptKind = null
                activeSecKind = io.github.syedmsidsm.smscanner.ui.screens.security.Block25SecurityKind.UNLOCK
                val hasProtectedDocs = allDocs.any { it.sourceName.orEmpty().endsWith("|protected") }
                if (hasProtectedDocs) {
                    flow = ActiveToolFlow.SECURITY_SOURCE_DIALOG
                } else {
                    unlockRawPdfPicker.launch(arrayOf("application/pdf"))
                }
            }
            ToolCatalog.ToolId.REDACT -> {
                activeOrgTool = null
                activeConvertFromKind = null
                activeEditTool = null
                activeOptKind = null
                activeSecKind = io.github.syedmsidsm.smscanner.ui.screens.security.Block25SecurityKind.REDACT
                secSource = null
                secPickingSecondForCompare = false
                flow = ActiveToolFlow.SECURITY_SOURCE_DIALOG
            }
            ToolCatalog.ToolId.COMPARE -> {
                activeOrgTool = null
                activeConvertFromKind = null
                activeEditTool = null
                activeOptKind = null
                activeSecKind = io.github.syedmsidsm.smscanner.ui.screens.security.Block25SecurityKind.COMPARE
                secSource = null
                secCompareSecondSource = null
                secPickingSecondForCompare = false
                flow = ActiveToolFlow.SECURITY_SOURCE_DIALOG
            }
            ToolCatalog.ToolId.WORKFLOWS -> {
                flow = ActiveToolFlow.WORKFLOWS
            }
            ToolCatalog.ToolId.TRANSLATE -> {
                pickedDocIds = emptyList()
                flow = ActiveToolFlow.PICK_FOR_TRANSLATE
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
        ActiveToolFlow.PICTURES_TO_PDF -> {
            io.github.syedmsidsm.smscanner.ui.screens.convert.PicturesToPdfScreen(
                initialUris = pic2PdfUris,
                defaultReadText = appSettings.readText,
                container = container,
                onBack = { flow = ActiveToolFlow.NONE },
                onCreatedDoc = { docId ->
                    flow = ActiveToolFlow.NONE
                    onOpenDocument(docId)
                },
            )
            return
        }
        ActiveToolFlow.OFFICE_TO_PDF -> {
            val chosenUri = officeUri
            if (chosenUri != null) {
                io.github.syedmsidsm.smscanner.ui.screens.convert.OfficeToPdfScreen(
                    kind = officeKind,
                    initialUri = chosenUri,
                    initialFileName = officeName,
                    initialSizeBytes = officeSize,
                    container = container,
                    onBack = { flow = ActiveToolFlow.NONE },
                    onChangeFile = { launchOfficePicker(officeKind) },
                    onCreatedDoc = { docId ->
                        flow = ActiveToolFlow.NONE
                        onOpenDocument(docId)
                    },
                )
                return
            }
        }
        ActiveToolFlow.WEB_TO_PDF -> {
            io.github.syedmsidsm.smscanner.ui.screens.convert.WebToPdfScreen(
                container = container,
                onBack = { flow = ActiveToolFlow.NONE },
                onCreatedDoc = { docId ->
                    flow = ActiveToolFlow.NONE
                    onOpenDocument(docId)
                },
            )
            return
        }
        ActiveToolFlow.CONVERT_FROM_PICK_DOC -> {
            ToolPickDocsScreen(
                docs = allDocs,
                coverThumbPaths = coverThumbs,
                fileStore = container.fileStore,
                selectedOrderedIds = emptyList(),
                minSelection = 1,
                singlePick = true,
                onToggleDoc = { docId ->
                    val doc = allDocs.firstOrNull { it.id == docId }
                    if (doc != null) {
                        val pdfFile = container.fileStore.pdfFile(docId)
                        val sizeBytes = if (pdfFile.exists()) pdfFile.length() else 0L
                        convertFromSource = io.github.syedmsidsm.smscanner.domain.convertfrom.ConvertFromSource.SmscannerDoc(
                            docId = doc.id,
                            displayName = doc.name,
                            pageCount = doc.pageCount.coerceAtLeast(1),
                            sizeBytes = sizeBytes,
                        )
                        flow = ActiveToolFlow.CONVERT_FROM_WORK
                    }
                },
                onCancel = { flow = ActiveToolFlow.CONVERT_FROM_SOURCE_DIALOG },
                onNext = {},
            )
            return
        }
        ActiveToolFlow.CONVERT_FROM_WORK -> {
            val cfKind = activeConvertFromKind
            val cfSrc = convertFromSource
            if (cfKind != null && cfSrc != null) {
                io.github.syedmsidsm.smscanner.ui.screens.convert.ConvertFromPdfScreen(
                    kind = cfKind,
                    source = cfSrc,
                    container = container,
                    onBack = {
                        activeConvertFromKind = null
                        convertFromSource = null
                        flow = ActiveToolFlow.NONE
                    },
                    onChangeSource = {
                        flow = ActiveToolFlow.CONVERT_FROM_SOURCE_DIALOG
                    },
                )
                return
            }
        }
        ActiveToolFlow.EDIT_TOOL_PICK_DOCS -> {
            val editKind = activeEditTool
            val isMulti = editKind == io.github.syedmsidsm.smscanner.ui.screens.edittools.Block23EditToolKind.WATERMARK
            val pdfEligibleDocs = remember(allDocs) { allDocs.filter { it.kind != "EXPORT_FILE" } }
            ToolPickDocsScreen(
                docs = pdfEligibleDocs,
                coverThumbPaths = coverThumbs,
                fileStore = container.fileStore,
                selectedOrderedIds = if (isMulti) pickedDocIds else emptyList(),
                minSelection = 1,
                singlePick = !isMulti,
                onToggleDoc = { docId ->
                    if (isMulti) {
                        pickedDocIds = if (docId in pickedDocIds) pickedDocIds - docId else pickedDocIds + docId
                    } else {
                        val doc = pdfEligibleDocs.firstOrNull { it.id == docId }
                        if (doc != null) {
                            editToolSources = listOf(
                                io.github.syedmsidsm.smscanner.domain.edittools.EditToolSource.SmscannerDoc(
                                    docId = doc.id,
                                    displayName = doc.name,
                                    pageCount = doc.pageCount.coerceAtLeast(1),
                                ),
                            )
                            flow = ActiveToolFlow.EDIT_TOOL_WORK
                        }
                    }
                },
                onCancel = {
                    if (editToolAppendMode && editToolSources.isNotEmpty()) {
                        editToolAppendMode = false
                        flow = ActiveToolFlow.EDIT_TOOL_WORK
                    } else {
                        flow = ActiveToolFlow.EDIT_TOOL_SOURCE_DIALOG
                    }
                },
                onNext = {
                    val chosen = pickedDocIds.mapNotNull { id ->
                        pdfEligibleDocs.firstOrNull { it.id == id }?.let { doc ->
                            io.github.syedmsidsm.smscanner.domain.edittools.EditToolSource.SmscannerDoc(
                                docId = doc.id,
                                displayName = doc.name,
                                pageCount = doc.pageCount.coerceAtLeast(1),
                            )
                        }
                    }
                    if (chosen.isNotEmpty()) {
                        editToolSources = if (editToolAppendMode) {
                            val existingIds = editToolSources
                                .filterIsInstance<io.github.syedmsidsm.smscanner.domain.edittools.EditToolSource.SmscannerDoc>()
                                .map { it.docId }.toSet()
                            editToolSources + chosen.filter { it.docId !in existingIds }
                        } else {
                            chosen
                        }
                        editToolAppendMode = false
                        flow = ActiveToolFlow.EDIT_TOOL_WORK
                    }
                },
            )
            return
        }
        ActiveToolFlow.EDIT_TOOL_WORK -> {
            val editKind = activeEditTool
            val firstSrc = editToolSources.firstOrNull()
            if (editKind != null && firstSrc != null) {
                val closeEditTool = {
                    activeEditTool = null
                    editToolSources = emptyList()
                    editToolAppendMode = false
                    flow = ActiveToolFlow.NONE
                }
                when (editKind) {
                    io.github.syedmsidsm.smscanner.ui.screens.edittools.Block23EditToolKind.PAGE_NUMBERS -> {
                        io.github.syedmsidsm.smscanner.ui.screens.edittools.PageNumbersToolScreen(
                            source = firstSrc,
                            container = container,
                            onBack = closeEditTool,
                            onOpenDocument = onOpenDocument,
                        )
                    }
                    io.github.syedmsidsm.smscanner.ui.screens.edittools.Block23EditToolKind.WATERMARK -> {
                        io.github.syedmsidsm.smscanner.ui.screens.edittools.WatermarkToolScreen(
                            sources = editToolSources,
                            allDocs = allDocs,
                            coverThumbs = coverThumbs,
                            phoneStagingDir = phoneStagingDir,
                            container = container,
                            onBack = closeEditTool,
                            onOpenDocument = onOpenDocument,
                        )
                    }
                    io.github.syedmsidsm.smscanner.ui.screens.edittools.Block23EditToolKind.CROP_PAGES -> {
                        io.github.syedmsidsm.smscanner.ui.screens.edittools.CropPagesToolScreen(
                            source = firstSrc,
                            container = container,
                            onBack = closeEditTool,
                            onOpenDocument = onOpenDocument,
                        )
                    }
                    io.github.syedmsidsm.smscanner.ui.screens.edittools.Block23EditToolKind.FORMS -> {
                        io.github.syedmsidsm.smscanner.ui.screens.edittools.FormsToolScreen(
                            source = firstSrc,
                            container = container,
                            onOpenPageEditor = onOpenPageEditor,
                            onBack = closeEditTool,
                            onOpenDocument = onOpenDocument,
                        )
                    }
                }
                return
            }
        }
        ActiveToolFlow.OPTIMIZE_PICK_DOC -> {
            val pdfEligibleDocs = remember(allDocs) { allDocs.filter { it.kind != "EXPORT_FILE" } }
            ToolPickDocsScreen(
                docs = pdfEligibleDocs,
                coverThumbPaths = coverThumbs,
                fileStore = container.fileStore,
                selectedOrderedIds = emptyList(),
                minSelection = 1,
                singlePick = true,
                onToggleDoc = { docId ->
                    val doc = pdfEligibleDocs.firstOrNull { it.id == docId }
                    if (doc != null) {
                        optSource = io.github.syedmsidsm.smscanner.domain.edittools.EditToolSource.SmscannerDoc(
                            docId = doc.id,
                            displayName = doc.name,
                            pageCount = doc.pageCount.coerceAtLeast(1),
                        )
                        flow = ActiveToolFlow.OPTIMIZE_WORK
                    }
                },
                onCancel = { flow = ActiveToolFlow.OPTIMIZE_SOURCE_DIALOG },
                onNext = {},
            )
            return
        }
        ActiveToolFlow.OPTIMIZE_WORK -> {
            val optKind = activeOptKind
            val closeOpt = {
                activeOptKind = null
                optSource = null
                repairStagedFile = null
                flow = ActiveToolFlow.NONE
            }
            when (optKind) {
                io.github.syedmsidsm.smscanner.ui.screens.optimize.Block24OptimizeKind.COMPRESS -> {
                    val src = optSource
                    if (src != null) {
                        io.github.syedmsidsm.smscanner.ui.screens.optimize.CompressToolScreen(
                            source = src,
                            container = container,
                            onChangeSource = { flow = ActiveToolFlow.OPTIMIZE_SOURCE_DIALOG },
                            onBack = closeOpt,
                            onOpenDocument = onOpenDocument,
                        )
                        return
                    }
                }
                io.github.syedmsidsm.smscanner.ui.screens.optimize.Block24OptimizeKind.REPAIR -> {
                    val rf = repairStagedFile
                    if (rf != null) {
                        io.github.syedmsidsm.smscanner.ui.screens.optimize.RepairPdfScreen(
                            damagedFile = rf,
                            displayName = repairDisplayName,
                            sizeBytes = repairSizeBytes,
                            failedNormalOpen = repairFailedOpen,
                            container = container,
                            onChangeFile = {
                                repairRawPdfPicker.launch(arrayOf("application/pdf", "application/octet-stream", "*/*"))
                            },
                            onBack = closeOpt,
                            onOpenDocument = onOpenDocument,
                        )
                        return
                    }
                }
                io.github.syedmsidsm.smscanner.ui.screens.optimize.Block24OptimizeKind.MAKE_SEARCHABLE -> {
                    val src = optSource
                    if (src != null) {
                        io.github.syedmsidsm.smscanner.ui.screens.optimize.MakeSearchableScreen(
                            source = src,
                            defaultLanguages = appSettings.ocrLanguages,
                            container = container,
                            onChangeSource = { flow = ActiveToolFlow.OPTIMIZE_SOURCE_DIALOG },
                            onBack = closeOpt,
                            onOpenDocument = onOpenDocument,
                        )
                        return
                    }
                }
                null -> Unit
            }
        }
        ActiveToolFlow.SECURITY_PICK_DOC -> {
            val isUnlockPick = activeSecKind == io.github.syedmsidsm.smscanner.ui.screens.security.Block25SecurityKind.UNLOCK
            val pdfEligibleDocs = remember(allDocs, isUnlockPick) {
                if (isUnlockPick) {
                    allDocs.filter { it.sourceName.orEmpty().endsWith("|protected") }
                } else {
                    allDocs.filter { it.kind != "EXPORT_FILE" }
                }
            }
            ToolPickDocsScreen(
                docs = pdfEligibleDocs,
                coverThumbPaths = coverThumbs,
                fileStore = container.fileStore,
                selectedOrderedIds = emptyList(),
                minSelection = 1,
                singlePick = true,
                onToggleDoc = { docId ->
                    val doc = pdfEligibleDocs.firstOrNull { it.id == docId }
                    if (doc != null) {
                        if (isUnlockPick) {
                            val pdfFile = container.fileStore.pdfFile(doc.id).takeIf { it.exists() }
                                ?: io.github.syedmsidsm.smscanner.data.files.SafePaths.child(container.fileStore.docDir(doc.id), "export.pdf")
                            if (pdfFile.exists()) {
                                unlockStagedFile = pdfFile
                                unlockDisplayName = "${doc.name}.pdf"
                                flow = ActiveToolFlow.SECURITY_WORK
                            }
                            return@ToolPickDocsScreen
                        }
                        val picked = io.github.syedmsidsm.smscanner.domain.edittools.EditToolSource.SmscannerDoc(
                            docId = doc.id,
                            displayName = doc.name,
                            pageCount = doc.pageCount.coerceAtLeast(1),
                        )
                        if (activeSecKind == io.github.syedmsidsm.smscanner.ui.screens.security.Block25SecurityKind.COMPARE) {
                            if (!secPickingSecondForCompare) {
                                secSource = picked
                                secPickingSecondForCompare = true
                                flow = ActiveToolFlow.SECURITY_SOURCE_DIALOG
                            } else {
                                secCompareSecondSource = picked
                                secPickingSecondForCompare = false
                                flow = ActiveToolFlow.SECURITY_WORK
                            }
                        } else {
                            secSource = picked
                            flow = ActiveToolFlow.SECURITY_WORK
                        }
                    }
                },
                onCancel = { flow = ActiveToolFlow.SECURITY_SOURCE_DIALOG },
                onNext = {},
            )
            return
        }
        ActiveToolFlow.WORKFLOWS -> {
            WorkflowsFlowScreen(
                container = container,
                allDocs = allDocs,
                coverThumbs = coverThumbs,
                onBack = { flow = ActiveToolFlow.NONE },
                onOpenDocument = { docId ->
                    flow = ActiveToolFlow.NONE
                    onOpenDocument(docId)
                },
            )
            return
        }
        ActiveToolFlow.SECURITY_WORK -> {
            val secKind = activeSecKind
            val closeSec = {
                activeSecKind = null
                secSource = null
                secCompareSecondSource = null
                secPickingSecondForCompare = false
                unlockStagedFile = null
                flow = ActiveToolFlow.NONE
            }
            when (secKind) {
                io.github.syedmsidsm.smscanner.ui.screens.security.Block25SecurityKind.SIGN -> {
                    val src = secSource
                    if (src != null) {
                        io.github.syedmsidsm.smscanner.ui.screens.security.SignPdfToolScreen(
                            source = src,
                            container = container,
                            onBack = closeSec,
                            onOpenDocument = onOpenDocument,
                        )
                        return
                    }
                }
                io.github.syedmsidsm.smscanner.ui.screens.security.Block25SecurityKind.PROTECT -> {
                    val src = secSource
                    if (src != null) {
                        io.github.syedmsidsm.smscanner.ui.screens.security.ProtectPdfScreen(
                            source = src,
                            container = container,
                            onChangeSource = { flow = ActiveToolFlow.SECURITY_SOURCE_DIALOG },
                            onBack = closeSec,
                        )
                        return
                    }
                }
                io.github.syedmsidsm.smscanner.ui.screens.security.Block25SecurityKind.UNLOCK -> {
                    val f = unlockStagedFile
                    if (f != null) {
                        io.github.syedmsidsm.smscanner.ui.screens.security.UnlockPdfScreen(
                            stagedFile = f,
                            displayName = unlockDisplayName,
                            container = container,
                            onChangeFile = { unlockRawPdfPicker.launch(arrayOf("application/pdf")) },
                            onBack = closeSec,
                            onOpenDocument = onOpenDocument,
                        )
                        return
                    }
                }
                io.github.syedmsidsm.smscanner.ui.screens.security.Block25SecurityKind.REDACT -> {
                    val src = secSource
                    if (src != null) {
                        io.github.syedmsidsm.smscanner.ui.screens.security.RedactPdfScreen(
                            source = src,
                            container = container,
                            onBack = closeSec,
                            onOpenDocument = onOpenDocument,
                        )
                        return
                    }
                }
                io.github.syedmsidsm.smscanner.ui.screens.security.Block25SecurityKind.COMPARE -> {
                    val first = secSource
                    val second = secCompareSecondSource
                    if (first != null && second != null) {
                        io.github.syedmsidsm.smscanner.ui.screens.security.CompareDocsScreen(
                            leftSource = first,
                            rightSource = second,
                            container = container,
                            onBack = closeSec,
                        )
                        return
                    }
                }
                null -> Unit
            }
        }
        ActiveToolFlow.PICK_FOR_TRANSLATE -> {
            ToolPickDocsScreen(
                docs = allDocs,
                coverThumbPaths = coverThumbs,
                fileStore = container.fileStore,
                selectedOrderedIds = emptyList(),
                minSelection = 1,
                singlePick = true,
                onToggleDoc = { docId ->
                    flow = ActiveToolFlow.NONE
                    onTranslateDocument(docId)
                },
                onCancel = { flow = ActiveToolFlow.NONE },
                onNext = {},
            )
            return
        }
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
                    progressPair = 0 to res.pageCount.coerceAtLeast(1)
                    scope.launch {
                        val importedId = runCatching {
                            val opened = io.github.syedmsidsm.smscanner.domain.viewer.ExternalFileSession
                                .openUris(context, listOf(uri), null)
                            if (opened is io.github.syedmsidsm.smscanner.domain.viewer.ExternalFileSession.OpenResult.Ready) {
                                opened.session.use { s -> s.addToSmscanner(context, container) }
                            } else {
                                null
                            }
                        }.getOrNull()
                        progressPair = null
                        flow = ActiveToolFlow.NONE
                        if (importedId != null) {
                            onOpenDocument(importedId)
                        } else {
                            mergeErrorMsg = "Could not import into Docs"
                        }
                    }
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

            val includeTranslate = container.translator.isAvailable
            val includeWebToPdf = container.updateChecker.isSupported
            if (searchMode) {
                val results = remember(searchQuery, includeTranslate, includeWebToPdf) {
                    ToolCatalog.search(searchQuery, includeTranslate = includeTranslate, includeWebToPdf = includeWebToPdf)
                }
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
                val sections = remember(includeTranslate, includeWebToPdf) {
                    ToolCatalog.visibleSections(includeTranslate = includeTranslate, includeWebToPdf = includeWebToPdf)
                }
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

        // Center green Camera FAB matching HomeScreen identically
        if (!searchMode) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 26.dp)
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(c.cameraButton)
                    .clickable(onClick = onOpenCamera),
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
                    activeConvertFromKind = null
                    activeEditTool = null
                    activeOptKind = null
                    activeSecKind = null
                    flow = ActiveToolFlow.NONE
                    singlePhonePdfPicker.launch(arrayOf("application/pdf"))
                },
            )
        }

        if (flow == ActiveToolFlow.CONVERT_FROM_SOURCE_DIALOG) {
            val cfTitle = when (activeConvertFromKind) {
                io.github.syedmsidsm.smscanner.ui.screens.convert.ConvertFromKind.JPG -> stringResource(R.string.convfrom_jpg_title)
                io.github.syedmsidsm.smscanner.ui.screens.convert.ConvertFromKind.WORD -> stringResource(R.string.convfrom_word_title)
                io.github.syedmsidsm.smscanner.ui.screens.convert.ConvertFromKind.EXCEL -> stringResource(R.string.convfrom_excel_title)
                io.github.syedmsidsm.smscanner.ui.screens.convert.ConvertFromKind.POWERPOINT -> stringResource(R.string.convfrom_ppt_title)
                io.github.syedmsidsm.smscanner.ui.screens.convert.ConvertFromKind.MARKDOWN -> stringResource(R.string.convfrom_md_title)
                io.github.syedmsidsm.smscanner.ui.screens.convert.ConvertFromKind.PDFA -> stringResource(R.string.convfrom_pdfa_title)
                null -> stringResource(R.string.tools_title)
            }
            ToolSourceDialog(
                title = cfTitle,
                onDismiss = {
                    activeConvertFromKind = null
                    flow = ActiveToolFlow.NONE
                },
                onPickSmscanner = { flow = ActiveToolFlow.CONVERT_FROM_PICK_DOC },
                onPickPhonePdfs = {
                    activeOrgTool = null
                    activeEditTool = null
                    activeOptKind = null
                    activeSecKind = null
                    flow = ActiveToolFlow.NONE
                    singlePhonePdfPicker.launch(arrayOf("application/pdf"))
                },
            )
        }

        if (flow == ActiveToolFlow.EDIT_TOOL_SOURCE_DIALOG) {
            val editKind = activeEditTool
            val editTitle = when (editKind) {
                io.github.syedmsidsm.smscanner.ui.screens.edittools.Block23EditToolKind.PAGE_NUMBERS -> stringResource(R.string.edit_pn_title)
                io.github.syedmsidsm.smscanner.ui.screens.edittools.Block23EditToolKind.WATERMARK -> stringResource(R.string.edit_wm_title)
                io.github.syedmsidsm.smscanner.ui.screens.edittools.Block23EditToolKind.CROP_PAGES -> stringResource(R.string.edit_crop_title)
                io.github.syedmsidsm.smscanner.ui.screens.edittools.Block23EditToolKind.FORMS -> stringResource(R.string.edit_forms_title)
                null -> stringResource(R.string.tools_title)
            }
            ToolSourceDialog(
                title = editTitle,
                onDismiss = {
                    if (editToolAppendMode && editToolSources.isNotEmpty()) {
                        editToolAppendMode = false
                        flow = ActiveToolFlow.EDIT_TOOL_WORK
                    } else {
                        activeEditTool = null
                        flow = ActiveToolFlow.NONE
                    }
                },
                onPickSmscanner = {
                    pickedDocIds = emptyList()
                    flow = ActiveToolFlow.EDIT_TOOL_PICK_DOCS
                },
                onPickPhonePdfs = {
                    activeOrgTool = null
                    activeConvertFromKind = null
                    activeOptKind = null
                    activeSecKind = null
                    flow = ActiveToolFlow.NONE
                    if (editKind == io.github.syedmsidsm.smscanner.ui.screens.edittools.Block23EditToolKind.WATERMARK) {
                        editToolMultiPdfPicker.launch(arrayOf("application/pdf"))
                    } else {
                        singlePhonePdfPicker.launch(arrayOf("application/pdf"))
                    }
                },
            )
        }

        if (flow == ActiveToolFlow.OPTIMIZE_SOURCE_DIALOG) {
            val optTitle = when (activeOptKind) {
                io.github.syedmsidsm.smscanner.ui.screens.optimize.Block24OptimizeKind.COMPRESS -> stringResource(R.string.opt_compress_title)
                io.github.syedmsidsm.smscanner.ui.screens.optimize.Block24OptimizeKind.REPAIR -> stringResource(R.string.opt_repair_title)
                io.github.syedmsidsm.smscanner.ui.screens.optimize.Block24OptimizeKind.MAKE_SEARCHABLE -> stringResource(R.string.opt_searchable_title)
                null -> stringResource(R.string.tools_title)
            }
            ToolSourceDialog(
                title = optTitle,
                onDismiss = {
                    activeOptKind = null
                    flow = ActiveToolFlow.NONE
                },
                onPickSmscanner = { flow = ActiveToolFlow.OPTIMIZE_PICK_DOC },
                onPickPhonePdfs = {
                    activeOrgTool = null
                    activeConvertFromKind = null
                    activeEditTool = null
                    activeSecKind = null
                    flow = ActiveToolFlow.NONE
                    singlePhonePdfPicker.launch(arrayOf("application/pdf"))
                },
            )
        }

        if (flow == ActiveToolFlow.SECURITY_SOURCE_DIALOG) {
            val secTitle = when (activeSecKind) {
                io.github.syedmsidsm.smscanner.ui.screens.security.Block25SecurityKind.SIGN -> stringResource(R.string.sec_sign_title)
                io.github.syedmsidsm.smscanner.ui.screens.security.Block25SecurityKind.PROTECT -> stringResource(R.string.sec_protect_title)
                io.github.syedmsidsm.smscanner.ui.screens.security.Block25SecurityKind.UNLOCK -> stringResource(R.string.sec_unlock_title)
                io.github.syedmsidsm.smscanner.ui.screens.security.Block25SecurityKind.REDACT -> stringResource(R.string.sec_redact_title)
                io.github.syedmsidsm.smscanner.ui.screens.security.Block25SecurityKind.COMPARE -> if (!secPickingSecondForCompare) {
                    stringResource(R.string.sec_compare_pick_first)
                } else {
                    stringResource(R.string.sec_compare_pick_second)
                }
                null -> stringResource(R.string.tools_title)
            }
            ToolSourceDialog(
                title = secTitle,
                onDismiss = {
                    activeSecKind = null
                    secPickingSecondForCompare = false
                    flow = ActiveToolFlow.NONE
                },
                onPickSmscanner = { flow = ActiveToolFlow.SECURITY_PICK_DOC },
                onPickPhonePdfs = {
                    activeOrgTool = null
                    activeConvertFromKind = null
                    activeEditTool = null
                    activeOptKind = null
                    flow = ActiveToolFlow.NONE
                    if (activeSecKind == io.github.syedmsidsm.smscanner.ui.screens.security.Block25SecurityKind.UNLOCK) {
                        unlockRawPdfPicker.launch(arrayOf("application/pdf"))
                    } else {
                        singlePhonePdfPicker.launch(arrayOf("application/pdf"))
                    }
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
                                if (activeSecKind != null) {
                                    val src = io.github.syedmsidsm.smscanner.domain.edittools.EditToolSource.PhonePdf(
                                        pdfFile = res.pdf.unlockedFile,
                                        displayName = res.pdf.displayName,
                                        pageCount = res.pdf.pageCount,
                                    )
                                    if (activeSecKind == io.github.syedmsidsm.smscanner.ui.screens.security.Block25SecurityKind.COMPARE) {
                                        if (!secPickingSecondForCompare) {
                                            secSource = src
                                            secPickingSecondForCompare = true
                                            flow = ActiveToolFlow.SECURITY_SOURCE_DIALOG
                                        } else {
                                            secCompareSecondSource = src
                                            secPickingSecondForCompare = false
                                            flow = ActiveToolFlow.SECURITY_WORK
                                        }
                                    } else {
                                        secSource = src
                                        flow = ActiveToolFlow.SECURITY_WORK
                                    }
                                } else if (activeOptKind != null) {
                                    optSource = io.github.syedmsidsm.smscanner.domain.edittools.EditToolSource.PhonePdf(
                                        pdfFile = res.pdf.unlockedFile,
                                        displayName = res.pdf.displayName,
                                        pageCount = res.pdf.pageCount,
                                    )
                                    flow = ActiveToolFlow.OPTIMIZE_WORK
                                } else if (activeEditTool != null) {
                                    val src = io.github.syedmsidsm.smscanner.domain.edittools.EditToolSource.PhonePdf(
                                        pdfFile = res.pdf.unlockedFile,
                                        displayName = res.pdf.displayName,
                                        pageCount = res.pdf.pageCount,
                                    )
                                    editToolSources = if (editToolAppendMode) editToolSources + src else listOf(src)
                                    editToolAppendMode = false
                                    flow = ActiveToolFlow.EDIT_TOOL_WORK
                                } else if (activeConvertFromKind != null) {
                                    convertFromSource = io.github.syedmsidsm.smscanner.domain.convertfrom.ConvertFromSource.PhonePdf(
                                        pdfFile = res.pdf.unlockedFile,
                                        displayName = res.pdf.displayName,
                                        pageCount = res.pdf.pageCount,
                                        sizeBytes = res.pdf.sizeBytes,
                                    )
                                    flow = ActiveToolFlow.CONVERT_FROM_WORK
                                } else if (activeOrgTool != null) {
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
    // Convert-to-PDF tools use #tPage + green format badge (exact AllTools.html design)
    val pageBadge = when (toolId) {
        ToolCatalog.ToolId.PICTURES_TO_PDF -> "JPG"
        ToolCatalog.ToolId.WORD_TO_PDF -> "DOC"
        ToolCatalog.ToolId.EXCEL_TO_PDF -> "XLS"
        ToolCatalog.ToolId.POWERPOINT_TO_PDF -> "PPT"
        ToolCatalog.ToolId.WEB_TO_PDF -> "HTML"
        ToolCatalog.ToolId.PDF_TO_WORD -> "DOC"
        ToolCatalog.ToolId.PDF_TO_EXCEL -> "XLS"
        ToolCatalog.ToolId.PDF_TO_POWERPOINT -> "PPT"
        ToolCatalog.ToolId.PDF_TO_JPG -> "JPG"
        ToolCatalog.ToolId.PDF_TO_MARKDOWN -> "MD"
        ToolCatalog.ToolId.PDF_TO_PDFA -> "PDF/A"
        else -> null
    }
    if (pageBadge != null) {
        val pagePath = remember {
            androidx.compose.ui.graphics.vector.PathParser()
                .parsePathString("M6 2.5 H14 L19 7.5 V21.5 H6 Z M14 2.5 V7.5 H19")
                .toPath()
        }
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val scaleX = size.width / 24f
                val scaleY = size.height / 24f
                withTransform({ scale(scaleX, scaleY, pivot = Offset.Zero) }) {
                    drawPath(
                        path = pagePath,
                        color = ToolsGreen,
                        style = Stroke(width = 1.7f, join = androidx.compose.ui.graphics.StrokeJoin.Round),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 3.dp)
                    .background(ToolsGreen)
                    .padding(horizontal = 3.dp, vertical = 0.5.dp),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    text = pageBadge,
                    style = TextStyle(
                        fontFamily = HoloFonts.Roboto,
                        fontSize = if (pageBadge.length > 3) 6.5.sp else 7.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF06281C),
                    ),
                )
            }
        }
        return
    }

    // Exact 24x24 SVG paths from docs/design/tools/boards/AllTools.html
    val svgPathData = when (toolId) {
        ToolCatalog.ToolId.SCAN_TO_PDF ->
            "M4 8.5 V4 H8.5 M15.5 4 H20 V8.5 M20 15.5 V20 H15.5 M8.5 20 H4 V15.5 M8 9 H16 M8 12 H16 M8 15 H13"
        ToolCatalog.ToolId.ID_CARD ->
            "M3 6.5 H21 V18.5 H3 Z M6.5 10.5 A2 2 0 1 0 10.5 10.5 A2 2 0 1 0 6.5 10.5 M5.5 15.5 C6.2 13.6 10.8 13.6 11.5 15.5 M14 10 H18 M14 13 H18"
        ToolCatalog.ToolId.BOOK ->
            "M12 6.5 C10 5 6.5 4.8 3.5 5.5 V18.5 C6.5 17.8 10 18 12 19.5 C14 18 17.5 17.8 20.5 18.5 V5.5 C17.5 4.8 14 5 12 6.5 Z M12 6.5 V19.5"
        ToolCatalog.ToolId.QR_CODE ->
            "M4 4 H10 V10 H4 Z M14 4 H20 V10 H14 Z M4 14 H10 V20 H4 Z M14 14 H17 V17 H14 Z M20 14 V20 H17 M6.8 6.9 H7.2 M16.8 6.9 H17.2 M6.8 16.9 H7.2"
        ToolCatalog.ToolId.TO_TEXT ->
            "M4 6.5 V4.5 H14 V6.5 M9 4.5 V18 M7 18 H11 M15 11 H20 M15 14.5 H20 M15 18 H20"
        ToolCatalog.ToolId.COLLAGE ->
            "M4 4 H11 V13 H4 Z M13 4 H20 V9 H13 Z M13 11 H20 V20 H13 Z M4 15 H11 V20 H4 Z"
        ToolCatalog.ToolId.MERGE ->
            "M6 3.5 V8 C6 11 12 11.5 12 14.5 V20.5 M18 3.5 V8 C18 11 12 11.5 12 14.5 M9 17.5 L12 20.5 L15 17.5"
        ToolCatalog.ToolId.SPLIT ->
            "M12 3.5 V9.5 C12 12.5 6 12.5 6 15.5 V20.5 M12 9.5 C12 12.5 18 12.5 18 15.5 V20.5 M3.5 18 L6 20.5 L8.5 18 M15.5 18 L18 20.5 L20.5 18"
        ToolCatalog.ToolId.REMOVE_PAGES ->
            "M6 3 H14 L19 8 V21 H6 Z M14 3 V8 H19 M9.5 14.5 H15.5"
        ToolCatalog.ToolId.EXTRACT_PAGES ->
            "M13 3 H5 V21 H17 V17 M13 3 L17 7 V10 M10 13.5 H21 M18 10.5 L21 13.5 L18 16.5"
        ToolCatalog.ToolId.ORGANIZE_PAGES ->
            "M4 4 H10 V12 H4 Z M14 12 H20 V20 H14 Z M13 5.5 H18 V9.5 M16 7.5 L18 9.5 L20 7.5 M11 18.5 H6 V14.5 M4 16.5 L6 14.5 L8 16.5"
        ToolCatalog.ToolId.ROTATE ->
            "M19.5 12 A7.5 7.5 0 1 1 16.8 6.2 M19.5 3.5 V7.5 H15.5"
        ToolCatalog.ToolId.EDIT_PDF ->
            "M13 3 H5 V21 H11 M13 3 L17 7 V9.5 M14.5 20.5 L14 22 L15.5 21.5 L21.5 15.5 L20 14 Z"
        ToolCatalog.ToolId.PAGE_NUMBERS ->
            "M6 3 H14 L19 8 V21 H6 Z M14 3 V8 H19 M9 10.5 H16 M9 13.5 H16 M10.5 17.2 H14.5"
        ToolCatalog.ToolId.WATERMARK ->
            "M12 3.5 C12 3.5 6 10.5 6 14.5 A6 6 0 0 0 18 14.5 C18 10.5 12 3.5 12 3.5 Z M9.5 15 A2.5 2.5 0 0 0 12 17.5"
        ToolCatalog.ToolId.CROP_PAGES ->
            "M7 2.5 V17 H21.5 M2.5 7 H17 V21.5"
        ToolCatalog.ToolId.FORMS ->
            "M4 3.5 H20 V20.5 H4 Z M7 7.5 H9.5 V10 H7 Z M12 8.75 H17 M7 13.5 H9.5 V16 H7 Z M12 14.75 H17"
        ToolCatalog.ToolId.COMPRESS ->
            "M12 3 V9 M9 6 L12 9 L15 6 M12 21 V15 M9 18 L12 15 L15 18 M4.5 12 H19.5"
        ToolCatalog.ToolId.REPAIR ->
            "M15.6 4.0 L14.2 7.6 L16.4 9.8 L20.0 8.4 Q19.6 12.8 13.8 13.4 L7.0 20.2 L3.8 17.0 L10.6 10.2 Q11.2 4.4 15.6 4.0 Z"
        ToolCatalog.ToolId.MAKE_SEARCHABLE ->
            "M13 3 H5 V21 H10 M13 3 L17 7 V9.5 M8 8 H12 M8 11 H11 M17.6 17.6 L21 21"
        ToolCatalog.ToolId.SIGN ->
            "M3 17 C6 17 6.5 9 9 9 C11.5 9 9.5 17 12.5 17 C14.5 17 14.5 13.5 16.5 13.5 C18 13.5 17.5 16 21 16 M3 20.5 H21"
        ToolCatalog.ToolId.PROTECT ->
            "M5 10.5 H19 V21 H5 Z M8 10.5 V7.5 C8 4.4 16 4.4 16 7.5 V10.5 M12 14.5 V17"
        ToolCatalog.ToolId.UNLOCK ->
            "M5 10.5 H19 V21 H5 Z M8 10.5 V7.5 C8 4.6 14.2 3.8 15.8 5.8 M12 14.5 V17"
        ToolCatalog.ToolId.REDACT ->
            "M6 3 H14 L19 8 V21 H6 Z M14 3 V8 H19 M8.5 12 H16.5 M8.5 16.5 H13.5"
        ToolCatalog.ToolId.COMPARE ->
            "M3 5 H10 V19 H3 Z M14 5 H21 V19 H14 Z M5.5 9 H7.5 M16.5 9 H18.5 M5.5 12.5 H7.5 M16.5 12.5 H18.5"
        ToolCatalog.ToolId.WORKFLOWS ->
            "M3.5 4 H10 V9.5 H3.5 Z M14 14.5 H20.5 V20 H14 Z M6.75 9.5 V17.25 H14 M17.25 14.5 V6.75 H10"
        ToolCatalog.ToolId.TRANSLATE ->
            "M3 5.5 H12 M7.5 3.5 V5.5 M5 5.5 C5.5 9 8 11.5 11.5 12.5 M10 5.5 C9.5 9 7 11.5 3.5 12.5 M13 20.5 L16.75 11 L20.5 20.5 M14.4 17 H19.1"
        else -> ""
    }
    val parsedPath = remember(svgPathData) {
        androidx.compose.ui.graphics.vector.PathParser().parsePathString(svgPathData).toPath()
    }
    Canvas(modifier = modifier) {
        val scaleX = size.width / 24f
        val scaleY = size.height / 24f
        val strokePx = 1.7f
        withTransform({
            scale(scaleX, scaleY, pivot = Offset.Zero)
        }) {
            drawPath(
                path = parsedPath,
                color = ToolsGreen,
                style = Stroke(
                    width = strokePx,
                    cap = androidx.compose.ui.graphics.StrokeCap.Round,
                    join = androidx.compose.ui.graphics.StrokeJoin.Round,
                ),
            )
            if (toolId == ToolCatalog.ToolId.MAKE_SEARCHABLE) {
                drawCircle(
                    color = ToolsGreen,
                    radius = 3.6f,
                    center = Offset(15f, 15f),
                    style = Stroke(width = strokePx),
                )
            }
        }
    }
}

@Composable
private fun sectionHeaderText(section: ToolCatalog.ToolSection): String = when (section) {
    ToolCatalog.ToolSection.SCAN -> stringResource(R.string.tools_sec_scan)
    ToolCatalog.ToolSection.CONVERT_TO_PDF -> stringResource(R.string.tools_sec_convert_to_pdf)
    ToolCatalog.ToolSection.CONVERT_FROM_PDF -> stringResource(R.string.tools_sec_convert_from_pdf)
    ToolCatalog.ToolSection.ORGANIZE -> stringResource(R.string.tools_sec_organize)
    ToolCatalog.ToolSection.EDIT -> stringResource(R.string.tools_sec_edit)
    ToolCatalog.ToolSection.OPTIMIZE -> stringResource(R.string.tools_sec_optimize)
    ToolCatalog.ToolSection.SECURITY -> stringResource(R.string.tools_sec_security)
    ToolCatalog.ToolSection.AUTOMATE -> stringResource(R.string.tools_sec_automate)
    ToolCatalog.ToolSection.MORE -> stringResource(R.string.tools_sec_more)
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
