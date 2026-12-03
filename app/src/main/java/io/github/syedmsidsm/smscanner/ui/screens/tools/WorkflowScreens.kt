package io.github.syedmsidsm.smscanner.ui.screens.tools

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.syedmsidsm.smscanner.R
import io.github.syedmsidsm.smscanner.data.db.DocumentEntity
import io.github.syedmsidsm.smscanner.data.settings.OcrLanguage
import io.github.syedmsidsm.smscanner.data.settings.PageFilter
import io.github.syedmsidsm.smscanner.di.AppContainer
import io.github.syedmsidsm.smscanner.domain.edittools.PageNumbersEngine
import io.github.syedmsidsm.smscanner.domain.optimize.PdfCompressEngine
import io.github.syedmsidsm.smscanner.domain.security.PdfSecurityEngine
import io.github.syedmsidsm.smscanner.domain.tools.ToolCatalog
import io.github.syedmsidsm.smscanner.domain.translate.TranslateLang
import io.github.syedmsidsm.smscanner.domain.workflows.WorkflowCodec
import io.github.syedmsidsm.smscanner.domain.workflows.WorkflowDefinition
import io.github.syedmsidsm.smscanner.domain.workflows.WorkflowProgress
import io.github.syedmsidsm.smscanner.domain.workflows.WorkflowRunResult
import io.github.syedmsidsm.smscanner.domain.workflows.WorkflowRunner
import io.github.syedmsidsm.smscanner.domain.workflows.WorkflowStep
import io.github.syedmsidsm.smscanner.domain.workflows.WorkflowStepException
import io.github.syedmsidsm.smscanner.domain.workflows.WorkflowStepKind
import io.github.syedmsidsm.smscanner.ui.holo.HoloCheckbox
import io.github.syedmsidsm.smscanner.ui.holo.HoloDialog
import io.github.syedmsidsm.smscanner.ui.holo.HoloFonts
import io.github.syedmsidsm.smscanner.ui.holo.HoloRadio
import io.github.syedmsidsm.smscanner.ui.holo.HoloSectionHeader
import io.github.syedmsidsm.smscanner.ui.holo.HoloTheme
import io.github.syedmsidsm.smscanner.ui.holo.SMscannerLogo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private enum class WorkflowSubScreen {
    LIST,
    EDIT,
    PICK_DOCS,
}

private data class WorkflowEditDraft(
    val existingId: String?,
    val isFromBuiltIn: Boolean,
    val name: String,
    val steps: List<WorkflowStep>,
)

/**
 * Block 27 Workflows flow (SPEC Block 27, 08 Boards 37–43):
 * - Board 37: Ready-made & Your workflows list with ▶ Run + New workflow
 * - Board 38: Edit a workflow (Name, up to 5 steps, drag-to-reorder, ⋮ Options / Remove, Delete)
 * - Board 39: Add a step dialog (only built tools; Translate GitHub-only)
 * - Board 40: Step options dialog (saved to `workflows.stepsJson`; Protect password never stored)
 * - Board 41: Running a workflow dialog with progress & CANCEL (atomic rollback)
 * - Board 42: Workflow done dialog (SHARE | OPEN)
 * - Board 43: Step couldn't finish dialog naming the step & plain-English reason
 */
@Composable
fun WorkflowsFlowScreen(
    container: AppContainer,
    allDocs: List<DocumentEntity>,
    coverThumbs: Map<String, String>,
    onBack: () -> Unit,
    onOpenDocument: (String) -> Unit,
) {
    val c = HoloTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val includeTranslate = container.translator.isAvailable

    LaunchedEffect(includeTranslate) {
        container.workflowRepository.ensureBuiltInsSeeded(includeTranslate = includeTranslate)
    }

    val workflows by remember(includeTranslate) {
        container.workflowRepository.observeWorkflows(includeTranslate = includeTranslate)
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val tagsWithCounts by remember {
        container.documentRepository.observeTagsWithCounts()
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val eligibleDocs = remember(allDocs) { allDocs.filter { it.kind != "EXPORT_FILE" } }

    var subScreen by remember { mutableStateOf(WorkflowSubScreen.LIST) }
    var editDraft by remember { mutableStateOf<WorkflowEditDraft?>(null) }

    // Execution state
    var pendingRunWorkflow by remember { mutableStateOf<WorkflowDefinition?>(null) }
    var pickedDocIds by remember { mutableStateOf<List<String>>(emptyList()) }
    var showProtectPasswordDialog by remember { mutableStateOf(false) }
    var activeJob by remember { mutableStateOf<Job?>(null) }
    var runningWorkflowName by remember { mutableStateOf<String?>(null) }
    var runProgress by remember { mutableStateOf<WorkflowProgress?>(null) }
    var runDoneResult by remember { mutableStateOf<WorkflowRunResult?>(null) }
    var runFailure by remember { mutableStateOf<WorkflowStepException?>(null) }

    val noDocsToast = stringResource(R.string.wf_no_docs_toast)

    fun startRunExecution(wf: WorkflowDefinition, docs: List<DocumentEntity>, password: CharArray?) {
        runningWorkflowName = wf.name
        runProgress = WorkflowProgress(
            stepIndexOneBased = 1,
            totalSteps = wf.steps.size.coerceAtLeast(1),
            stepName = wf.steps.firstOrNull()?.let(WorkflowCodec::stepDisplayTitle) ?: wf.name,
            docIndexOneBased = 1,
            totalDocs = docs.size.coerceAtLeast(1),
            percent = 4,
        )
        runDoneResult = null
        runFailure = null
        subScreen = WorkflowSubScreen.LIST
        activeJob = scope.launch {
            try {
                val res = WorkflowRunner.runWorkflow(
                    context = context,
                    container = container,
                    workflow = wf,
                    documents = docs,
                    protectPassword = password,
                    onProgress = { p -> runProgress = p },
                )
                runDoneResult = res
            } catch (_: CancellationException) {
                // Cleanly rolled back inside WorkflowRunner
            } catch (e: WorkflowStepException) {
                runFailure = e
            } catch (t: Throwable) {
                runFailure = WorkflowStepException(
                    stepIndexOneBased = runProgress?.stepIndexOneBased ?: 1,
                    stepName = runProgress?.stepName ?: wf.name,
                    headline = t.message ?: "The workflow could not finish.",
                )
            } finally {
                password?.fill('\u0000')
                runningWorkflowName = null
                runProgress = null
                activeJob = null
                pendingRunWorkflow = null
                pickedDocIds = emptyList()
            }
        }
    }

    fun launchRunPicker(wf: WorkflowDefinition) {
        if (wf.steps.isEmpty()) {
            runFailure = WorkflowStepException(1, wf.name, "This workflow has no steps yet.")
            return
        }
        if (eligibleDocs.isEmpty()) {
            Toast.makeText(context, noDocsToast, Toast.LENGTH_SHORT).show()
            return
        }
        pendingRunWorkflow = wf
        pickedDocIds = emptyList()
        subScreen = WorkflowSubScreen.PICK_DOCS
    }

    BackHandler {
        when {
            runningWorkflowName != null -> {
                activeJob?.cancel()
            }
            subScreen == WorkflowSubScreen.PICK_DOCS -> {
                pendingRunWorkflow = null
                pickedDocIds = emptyList()
                subScreen = WorkflowSubScreen.LIST
            }
            subScreen == WorkflowSubScreen.EDIT -> {
                editDraft = null
                subScreen = WorkflowSubScreen.LIST
            }
            else -> onBack()
        }
    }

    when (subScreen) {
        WorkflowSubScreen.PICK_DOCS -> {
            val wf = pendingRunWorkflow
            if (wf != null) {
                ToolPickDocsScreen(
                    docs = eligibleDocs,
                    coverThumbPaths = coverThumbs,
                    fileStore = container.fileStore,
                    selectedOrderedIds = pickedDocIds,
                    minSelection = 1,
                    singlePick = false,
                    onToggleDoc = { id ->
                        pickedDocIds = if (id in pickedDocIds) pickedDocIds - id else pickedDocIds + id
                    },
                    onCancel = {
                        pendingRunWorkflow = null
                        pickedDocIds = emptyList()
                        subScreen = WorkflowSubScreen.LIST
                    },
                    onNext = {
                        val byId = eligibleDocs.associateBy { it.id }
                        val docs = pickedDocIds.mapNotNull { byId[it] }
                        if (docs.isEmpty()) return@ToolPickDocsScreen
                        if (wf.requiresProtectPassword) {
                            showProtectPasswordDialog = true
                        } else {
                            startRunExecution(wf, docs, password = null)
                        }
                    },
                )
            }
        }

        WorkflowSubScreen.EDIT -> {
            val draft = editDraft
            if (draft != null) {
                WorkflowEditScreen(
                    draft = draft,
                    includeTranslate = includeTranslate,
                    existingTagNames = tagsWithCounts.map { it.name },
                    onCancel = {
                        editDraft = null
                        subScreen = WorkflowSubScreen.LIST
                    },
                    onSave = { name, steps ->
                        scope.launch {
                            container.workflowRepository.saveCustomWorkflow(
                                existingId = if (draft.isFromBuiltIn) null else draft.existingId,
                                name = name,
                                steps = steps,
                            )
                            editDraft = null
                            subScreen = WorkflowSubScreen.LIST
                        }
                    },
                    onDelete = if (!draft.isFromBuiltIn && draft.existingId != null) {
                        {
                            scope.launch {
                                container.workflowRepository.deleteCustomWorkflow(draft.existingId)
                                editDraft = null
                                subScreen = WorkflowSubScreen.LIST
                            }
                        }
                    } else {
                        null
                    },
                )
            }
        }

        WorkflowSubScreen.LIST -> {
            val readyMade = remember(workflows) { workflows.filter { it.builtIn } }
            val custom = remember(workflows) { workflows.filter { !it.builtIn } }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(c.page)
                    .statusBarsPadding()
                    .navigationBarsPadding(),
            ) {
                // Action bar (Board 37)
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
                    Spacer(modifier = Modifier.width(10.dp))
                    BasicText(
                        text = stringResource(R.string.wf_title),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Light, fontSize = 21.sp, color = c.textStrong),
                    )
                }
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.actionBarEdge))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                ) {
                    HoloSectionHeader(title = stringResource(R.string.wf_sec_ready_made))
                    readyMade.forEach { wf ->
                        WorkflowListRow(
                            workflow = wf,
                            onTapRow = {
                                editDraft = WorkflowEditDraft(
                                    existingId = wf.id,
                                    isFromBuiltIn = true,
                                    name = "${wf.name} (copy)",
                                    steps = wf.steps,
                                )
                                subScreen = WorkflowSubScreen.EDIT
                            },
                            onRun = { launchRunPicker(wf) },
                        )
                        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))
                    }

                    HoloSectionHeader(title = stringResource(R.string.wf_sec_yours))
                    if (custom.isEmpty()) {
                        BasicText(
                            text = stringResource(R.string.wf_yours_empty),
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.sp, lineHeight = 19.sp, color = c.secondaryText),
                        )
                        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))
                    } else {
                        custom.forEach { wf ->
                            WorkflowListRow(
                                workflow = wf,
                                onTapRow = {
                                    editDraft = WorkflowEditDraft(
                                        existingId = wf.id,
                                        isFromBuiltIn = false,
                                        name = wf.name,
                                        steps = wf.steps,
                                    )
                                    subScreen = WorkflowSubScreen.EDIT
                                },
                                onRun = { launchRunPicker(wf) },
                            )
                            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))
                        }
                    }

                    BasicText(
                        text = stringResource(R.string.wf_list_hint),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.5.sp, lineHeight = 19.sp, color = c.secondaryText),
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }

                // Bottom green NEW WORKFLOW button (Board 37)
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(c.actionBar)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(c.accent)
                            .clickable(role = Role.Button) {
                                editDraft = WorkflowEditDraft(
                                    existingId = null,
                                    isFromBuiltIn = false,
                                    name = "",
                                    steps = emptyList(),
                                )
                                subScreen = WorkflowSubScreen.EDIT
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        BasicText(
                            text = "+  ${stringResource(R.string.wf_new_btn)}",
                            style = TextStyle(
                                fontFamily = HoloFonts.Roboto,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                letterSpacing = 0.8.sp,
                                color = c.textOnGreen,
                            ),
                        )
                    }
                }
            }
        }
    }

    // Protect password prompt right before running (SPEC 17.14 — password never stored)
    if (showProtectPasswordDialog) {
        val wf = pendingRunWorkflow
        var pw by remember { mutableStateOf("") }
        var showPw by remember { mutableStateOf(false) }
        val tooShort = pw.isNotEmpty() && pw.length < PdfSecurityEngine.MIN_PASSWORD_LENGTH
        HoloDialog(
            title = stringResource(R.string.wf_protect_pw_title),
            onDismissRequest = {
                showProtectPasswordDialog = false
                val idx = wf?.steps?.indexOfFirst { it.kind == WorkflowStepKind.PROTECT } ?: 0
                pendingRunWorkflow = null
                pickedDocIds = emptyList()
                subScreen = WorkflowSubScreen.LIST
                runFailure = WorkflowStepException(
                    stepIndexOneBased = idx + 1,
                    stepName = "Protect",
                    headline = "“Protect” needs a password, and none was entered.",
                    hint = "Nothing was saved. Run the workflow again and type a password when it asks.",
                )
            },
            negativeText = stringResource(R.string.dialog_cancel),
            onNegative = {
                showProtectPasswordDialog = false
                val idx = wf?.steps?.indexOfFirst { it.kind == WorkflowStepKind.PROTECT } ?: 0
                pendingRunWorkflow = null
                pickedDocIds = emptyList()
                subScreen = WorkflowSubScreen.LIST
                runFailure = WorkflowStepException(
                    stepIndexOneBased = idx + 1,
                    stepName = "Protect",
                    headline = "“Protect” needs a password, and none was entered.",
                    hint = "Nothing was saved. Run the workflow again and type a password when it asks.",
                )
            },
            positiveText = stringResource(R.string.wf_run_btn),
            onPositive = {
                if (wf != null && pw.length >= PdfSecurityEngine.MIN_PASSWORD_LENGTH) {
                    showProtectPasswordDialog = false
                    val byId = eligibleDocs.associateBy { it.id }
                    val docs = pickedDocIds.mapNotNull { byId[it] }
                    val chars = pw.toCharArray()
                    pw = ""
                    startRunExecution(wf, docs, password = chars)
                }
            },
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp)) {
                BasicText(
                    text = stringResource(R.string.wf_protect_pw_body),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.sp, lineHeight = 19.sp, color = c.secondaryText),
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BasicTextField(
                        value = pw,
                        onValueChange = { pw = it },
                        singleLine = true,
                        visualTransformation = if (showPw) VisualTransformation.None else PasswordVisualTransformation(),
                        cursorBrush = SolidColor(c.accent),
                        textStyle = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, color = c.textStrong),
                        modifier = Modifier.weight(1f),
                    )
                    BasicText(
                        text = if (showPw) "HIDE" else "SHOW",
                        modifier = Modifier
                            .clickable(role = Role.Button) { showPw = !showPw }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = c.accent),
                    )
                }
                Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(if (tooShort) c.error else c.accent))
                if (tooShort) {
                    Spacer(modifier = Modifier.height(6.dp))
                    BasicText(
                        text = stringResource(R.string.wf_protect_pw_min, PdfSecurityEngine.MIN_PASSWORD_LENGTH),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.5.sp, color = c.error),
                    )
                }
            }
        }
    }

    // Board 41 — Running a workflow dialog
    val runTitle = runningWorkflowName
    val prog = runProgress
    if (runTitle != null && prog != null) {
        val frac = (prog.percent / 100f).coerceIn(0.03f, 1f)
        HoloDialog(
            title = runTitle,
            onDismissRequest = {},
            negativeText = stringResource(R.string.dialog_cancel),
            onNegative = {
                activeJob?.cancel()
            },
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp)) {
                BasicText(
                    text = stringResource(R.string.wf_running_step, prog.stepIndexOneBased, prog.totalSteps, prog.stepName),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.sp, color = c.textStrong),
                )
                Spacer(modifier = Modifier.height(10.dp))
                Box(modifier = Modifier.fillMaxWidth().height(4.dp).background(c.dividerStrong)) {
                    Box(modifier = Modifier.fillMaxWidth(frac).fillMaxHeight().background(c.accent))
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    BasicText(
                        text = stringResource(R.string.wf_running_doc, prog.docIndexOneBased, prog.totalDocs),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, color = c.secondaryText),
                    )
                    BasicText(
                        text = "${prog.percent}%",
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, color = c.secondaryText),
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                BasicText(
                    text = stringResource(R.string.wf_running_note),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, lineHeight = 18.sp, color = c.secondaryText),
                )
            }
        }
    }

    // Board 42 — Workflow done dialog
    val done = runDoneResult
    if (done != null) {
        val summary = if (done.outputs.size == 1) {
            val out = done.outputs.first()
            val sizeStr = PdfCompressEngine.formatBytes(out.sizeBytes)
            if (out.isProtected) {
                stringResource(R.string.wf_done_one_protected, done.workflowName, out.displayName, sizeStr)
            } else {
                stringResource(R.string.wf_done_one, done.workflowName, out.displayName, sizeStr)
            }
        } else {
            val sizeStr = PdfCompressEngine.formatBytes(done.totalSizeBytes)
            val names = done.outputs.joinToString("\n") { "• ${it.displayName}" }
            "${stringResource(R.string.wf_done_many, done.workflowName, done.outputs.size, sizeStr)}\n$names"
        }
        HoloDialog(
            title = stringResource(R.string.wf_done_title),
            onDismissRequest = { runDoneResult = null },
            negativeText = stringResource(R.string.tools_done_share),
            onNegative = {
                val uris = done.shareUris
                runDoneResult = null
                if (uris.size == 1) {
                    val mime = if (done.outputs.first().isWordDoc) {
                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                    } else {
                        "application/pdf"
                    }
                    val share = Intent(Intent.ACTION_SEND).apply {
                        type = mime
                        putExtra(Intent.EXTRA_STREAM, uris.first())
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    runCatching { context.startActivity(Intent.createChooser(share, done.workflowName)) }
                } else if (uris.size > 1) {
                    val share = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                        type = "*/*"
                        putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    runCatching { context.startActivity(Intent.createChooser(share, done.workflowName)) }
                }
            },
            positiveText = stringResource(R.string.tools_done_open),
            onPositive = {
                val targetId = done.firstDocId
                runDoneResult = null
                if (targetId != null) {
                    onOpenDocument(targetId)
                }
            },
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp)) {
                BasicText(
                    text = summary,
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.sp, lineHeight = 21.sp, color = c.textStrong),
                )
                Spacer(modifier = Modifier.height(10.dp))
                BasicText(
                    text = stringResource(R.string.wf_done_originals_kept),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.5.sp, color = c.secondaryText),
                )
            }
        }
    }

    // Board 43 — A step couldn't finish dialog
    val fail = runFailure
    if (fail != null) {
        HoloDialog(
            title = stringResource(R.string.wf_failed_title, fail.stepIndexOneBased),
            onDismissRequest = { runFailure = null },
            negativeText = stringResource(R.string.dialog_ok),
            onNegative = { runFailure = null },
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp)) {
                BasicText(
                    text = fail.headline,
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.sp, lineHeight = 21.sp, color = c.textStrong),
                )
                Spacer(modifier = Modifier.height(10.dp))
                BasicText(
                    text = fail.hint,
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.5.sp, lineHeight = 19.sp, color = c.secondaryText),
                )
            }
        }
    }
}

@Composable
private fun WorkflowListRow(
    workflow: WorkflowDefinition,
    onTapRow: () -> Unit,
    onRun: () -> Unit,
) {
    val c = HoloTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onTapRow)
            .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WorkflowFlowIcon(modifier = Modifier.size(24.dp), tint = c.accent)
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            BasicText(
                text = workflow.name,
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.5.sp, color = c.textStrong),
            )
            Spacer(modifier = Modifier.height(3.dp))
            BasicText(
                text = WorkflowCodec.chainSummary(workflow.steps),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, lineHeight = 18.sp, color = c.secondaryText),
            )
        }
        val runCd = stringResource(R.string.wf_run_cd, workflow.name)
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(4.dp))
                .semantics { contentDescription = runCd }
                .clickable(role = Role.Button, onClick = onRun),
            contentAlignment = Alignment.Center,
        ) {
            PlayTriangleIcon(modifier = Modifier.size(20.dp), tint = c.accent)
        }
    }
}

/**
 * Board 38 — Edit a workflow screen with drag-to-reorder grip, step menu (⋮),
 * Board 39 Add a step dialog, Board 40 Step options dialog, and Delete confirmation.
 */
@Composable
private fun WorkflowEditScreen(
    draft: WorkflowEditDraft,
    includeTranslate: Boolean,
    existingTagNames: List<String>,
    onCancel: () -> Unit,
    onSave: (name: String, steps: List<WorkflowStep>) -> Unit,
    onDelete: (() -> Unit)?,
) {
    val c = HoloTheme.colors
    val density = LocalDensity.current
    var name by remember(draft) { mutableStateOf(draft.name) }
    var steps by remember(draft) { mutableStateOf(draft.steps) }
    var showAddStepDialog by remember { mutableStateOf(false) }
    var menuStepIndex by remember { mutableStateOf<Int?>(null) }
    var editingStepIndex by remember { mutableStateOf<Int?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var draggingIndex by remember { mutableIntStateOf(-1) }
    var dragAccumPx by remember { mutableFloatStateOf(0f) }

    val canSave = name.trim().isNotEmpty() && steps.isNotEmpty()
    val rowHeightPx = with(density) { 68.dp.toPx() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.page)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Done bar: CANCEL | SAVE (or SAVE COPY) (Board 38)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .background(c.actionBar)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            BasicText(
                text = stringResource(R.string.dialog_cancel),
                modifier = Modifier
                    .clickable(role = Role.Button, onClick = onCancel)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Medium, fontSize = 14.sp, letterSpacing = 0.6.sp, color = c.textStrong),
            )
            BasicText(
                text = if (draft.isFromBuiltIn) stringResource(R.string.wf_save_copy_btn) else stringResource(R.string.editor_save_action),
                modifier = Modifier
                    .clickable(enabled = canSave, role = Role.Button) {
                        onSave(name.trim(), steps)
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                style = TextStyle(
                    fontFamily = HoloFonts.Roboto,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    letterSpacing = 0.6.sp,
                    color = if (canSave) c.accent else c.secondaryText,
                ),
            )
        }
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.actionBarEdge))

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            // Name field
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp)) {
                BasicText(
                    text = stringResource(R.string.wf_edit_name_label),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.5.sp, color = c.secondaryText),
                )
                Spacer(modifier = Modifier.height(6.dp))
                Box(modifier = Modifier.fillMaxWidth()) {
                    if (name.isEmpty()) {
                        BasicText(
                            text = stringResource(R.string.wf_edit_name_hint),
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.5.sp, color = c.secondaryText.copy(alpha = 0.6f)),
                        )
                    }
                    BasicTextField(
                        value = name,
                        onValueChange = { name = it.take(60) },
                        singleLine = true,
                        cursorBrush = SolidColor(c.accent),
                        textStyle = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.5.sp, color = c.textStrong),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(c.accent))
            }

            // STEPS header with "N of 5" aside (Board 38)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicText(
                    text = stringResource(R.string.wf_edit_steps_header),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, letterSpacing = 0.8.sp, color = c.accent),
                )
                BasicText(
                    text = stringResource(R.string.wf_edit_steps_count, steps.size, WorkflowCodec.MAX_STEPS),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.5.sp, color = c.secondaryText),
                )
            }
            Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(2.dp).background(c.accent))

            // Ordered steps with drag grip + ⋮ options menu
            steps.forEachIndexed { idx, step ->
                val isDragging = draggingIndex == idx
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (isDragging) c.accent.copy(alpha = 0.12f) else Color.Transparent)
                        .clickable(role = Role.Button) { editingStepIndex = idx }
                        .padding(start = 8.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val stepLabelForCd = WorkflowCodec.stepDisplayTitle(step)
                    val dragCd = stringResource(R.string.wf_drag_reorder_cd, stepLabelForCd)
                    val moreCd = stringResource(R.string.wf_step_options_cd, stepLabelForCd)
                    // 6-dot drag grip handle
                    Box(
                        modifier = Modifier
                            .size(width = 48.dp, height = 48.dp)
                            .semantics { contentDescription = dragCd }
                            .pointerInput(step.id, steps.size) {
                                detectDragGestures(
                                    onDragStart = {
                                        draggingIndex = steps.indexOfFirst { it.id == step.id }
                                        dragAccumPx = 0f
                                    },
                                    onDragEnd = {
                                        draggingIndex = -1
                                        dragAccumPx = 0f
                                    },
                                    onDragCancel = {
                                        draggingIndex = -1
                                        dragAccumPx = 0f
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        val cur = draggingIndex
                                        if (cur !in steps.indices) return@detectDragGestures
                                        dragAccumPx += dragAmount.y
                                        if (dragAccumPx > rowHeightPx * 0.65f && cur < steps.lastIndex) {
                                            steps = ToolCatalog.reorderItems(steps, cur, cur + 1)
                                            draggingIndex = cur + 1
                                            dragAccumPx = 0f
                                        } else if (dragAccumPx < -rowHeightPx * 0.65f && cur > 0) {
                                            steps = ToolCatalog.reorderItems(steps, cur, cur - 1)
                                            draggingIndex = cur - 1
                                            dragAccumPx = 0f
                                        }
                                    },
                                )
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        GripDotsIcon(modifier = Modifier.size(16.dp), tint = c.secondaryText)
                    }

                    Spacer(modifier = Modifier.width(6.dp))
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        BasicText(
                            text = WorkflowCodec.stepDisplayTitle(step),
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, color = c.textStrong),
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        BasicText(
                            text = WorkflowCodec.stepSubtitle(step),
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, color = c.secondaryText),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .semantics { contentDescription = moreCd }
                            .clickable(role = Role.Button) { menuStepIndex = idx },
                        contentAlignment = Alignment.Center,
                    ) {
                        BasicText(
                            text = "⋮",
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = c.secondaryText),
                        )
                    }
                }
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))
            }

            // + Add a step row (Board 38)
            if (steps.size < WorkflowCodec.MAX_STEPS) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Button) { showAddStepDialog = true }
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BasicText(
                        text = "+",
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Medium, fontSize = 22.sp, color = c.accent),
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    BasicText(
                        text = stringResource(R.string.wf_add_step),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Medium, fontSize = 16.sp, color = c.accent),
                    )
                }
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))
            }

            BasicText(
                text = stringResource(R.string.wf_edit_hint),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.5.sp, lineHeight = 19.sp, color = c.secondaryText),
            )

            if (draft.isFromBuiltIn) {
                BasicText(
                    text = stringResource(R.string.wf_edit_builtin_note),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, lineHeight = 18.sp, color = c.accent),
                )
            }

            if (onDelete != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .border(1.dp, c.error.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                        .clickable(role = Role.Button) { showDeleteConfirm = true }
                        .padding(vertical = 13.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText(
                        text = stringResource(R.string.wf_delete_btn),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, letterSpacing = 0.6.sp, color = c.error),
                    )
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    // Board 39 — Add a step dialog
    if (showAddStepDialog) {
        val kinds = remember(includeTranslate) { WorkflowCodec.availableStepKinds(includeTranslate) }
        HoloDialog(
            title = stringResource(R.string.wf_add_step),
            onDismissRequest = { showAddStepDialog = false },
            negativeText = stringResource(R.string.dialog_cancel),
            onNegative = { showAddStepDialog = false },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                kinds.forEachIndexed { idx, kind ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.Button) {
                                val added = WorkflowCodec.defaultStep(kind)
                                val newIdx = steps.size
                                steps = steps + added
                                showAddStepDialog = false
                                // Open options immediately for configurable steps
                                if (kind != WorkflowStepKind.MERGE && kind != WorkflowStepKind.TO_TEXT) {
                                    editingStepIndex = newIdx
                                }
                            }
                            .padding(horizontal = 18.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            BasicText(
                                text = kind.displayName,
                                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, color = c.textStrong),
                            )
                            if (kind.githubOnly) {
                                BasicText(
                                    text = stringResource(R.string.wf_github_version_tag),
                                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.sp, color = c.secondaryText),
                                )
                            }
                        }
                    }
                    if (idx < kinds.lastIndex) {
                        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))
                    }
                }
            }
        }
    }

    // Step ⋮ menu dialog (Options, Move up, Move down, Remove)
    val mIdx = menuStepIndex
    if (mIdx != null && mIdx in steps.indices) {
        val target = steps[mIdx]
        HoloDialog(
            title = WorkflowCodec.stepDisplayTitle(target),
            onDismissRequest = { menuStepIndex = null },
            negativeText = stringResource(R.string.dialog_cancel),
            onNegative = { menuStepIndex = null },
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                StepMenuItem(stringResource(R.string.wf_step_menu_options)) {
                    menuStepIndex = null
                    editingStepIndex = mIdx
                }
                if (mIdx > 0) {
                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))
                    StepMenuItem(stringResource(R.string.wf_step_menu_up)) {
                        steps = ToolCatalog.reorderItems(steps, mIdx, mIdx - 1)
                        menuStepIndex = null
                    }
                }
                if (mIdx < steps.lastIndex) {
                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))
                    StepMenuItem(stringResource(R.string.wf_step_menu_down)) {
                        steps = ToolCatalog.reorderItems(steps, mIdx, mIdx + 1)
                        menuStepIndex = null
                    }
                }
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))
                StepMenuItem(stringResource(R.string.wf_step_menu_remove), color = c.error) {
                    steps = steps.filterIndexed { i, _ -> i != mIdx }
                    menuStepIndex = null
                }
            }
        }
    }

    // Board 40 — Step options dialog
    val eIdx = editingStepIndex
    if (eIdx != null && eIdx in steps.indices) {
        WorkflowStepOptionsDialog(
            step = steps[eIdx],
            existingTagNames = existingTagNames,
            onDismiss = { editingStepIndex = null },
            onSave = { updated ->
                steps = steps.mapIndexed { i, s -> if (i == eIdx) updated else s }
                editingStepIndex = null
            },
        )
    }

    // Delete custom workflow confirmation
    if (showDeleteConfirm && onDelete != null) {
        HoloDialog(
            title = stringResource(R.string.wf_delete_confirm_title),
            onDismissRequest = { showDeleteConfirm = false },
            negativeText = stringResource(R.string.dialog_cancel),
            onNegative = { showDeleteConfirm = false },
            positiveText = stringResource(R.string.editor_pages_delete),
            onPositive = {
                showDeleteConfirm = false
                onDelete()
            },
        ) {
            BasicText(
                text = stringResource(R.string.wf_delete_confirm_body, name.ifBlank { "this workflow" }),
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.sp, lineHeight = 21.sp, color = c.textStrong),
            )
        }
    }
}

@Composable
private fun StepMenuItem(label: String, color: Color = HoloTheme.colors.textStrong, onClick: () -> Unit) {
    BasicText(
        text = label,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, color = color),
    )
}

/** Board 40 — Per-step options dialog. Passwords are NEVER configured or stored here. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WorkflowStepOptionsDialog(
    step: WorkflowStep,
    existingTagNames: List<String>,
    onDismiss: () -> Unit,
    onSave: (WorkflowStep) -> Unit,
) {
    val c = HoloTheme.colors
    var opts by remember(step) { mutableStateOf(step.options) }

    HoloDialog(
        title = step.kind.displayName,
        onDismissRequest = onDismiss,
        negativeText = stringResource(R.string.dialog_cancel),
        onNegative = onDismiss,
        positiveText = stringResource(R.string.wf_done_btn),
        onPositive = { onSave(step.copy(options = opts)) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 420.dp)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 6.dp),
        ) {
            when (step.kind) {
                WorkflowStepKind.COMPRESS -> {
                    val selected = WorkflowCodec.parseCompressPreset(step.copy(options = opts))
                    val choices = listOf(
                        Triple(PdfCompressEngine.Preset.SMALLEST, "Smallest", null),
                        Triple(PdfCompressEngine.Preset.BALANCED, "Balanced", null),
                        Triple(PdfCompressEngine.Preset.UNDER_5_MB, "Under 5 MB", "For email"),
                        Triple(PdfCompressEngine.Preset.UNDER_2_MB, "Under 2 MB", "For upload forms"),
                    )
                    choices.forEach { (preset, label, sub) ->
                        StepRadioRow(
                            title = label,
                            subtitle = sub,
                            selected = selected == preset,
                            onSelect = { opts = opts + (WorkflowCodec.OPT_COMPRESS_PRESET to preset.name) },
                        )
                    }
                }

                WorkflowStepKind.FILTER -> {
                    val selected = WorkflowCodec.parseFilter(step.copy(options = opts))
                    val choices = listOf(
                        PageFilter.MAGIC_COLOR,
                        PageFilter.NO_SHADOW,
                        PageFilter.LIGHTEN,
                        PageFilter.GRAYSCALE,
                        PageFilter.BW,
                        PageFilter.ECO,
                    )
                    choices.forEach { f ->
                        StepRadioRow(
                            title = WorkflowCodec.filterLabel(f),
                            subtitle = null,
                            selected = selected == f,
                            onSelect = { opts = opts + (WorkflowCodec.OPT_FILTER to f.name) },
                        )
                    }
                }

                WorkflowStepKind.MAKE_SEARCHABLE -> {
                    val raw = opts[WorkflowCodec.OPT_OCR_LANGS].orEmpty()
                    val isAuto = raw.isBlank() || raw == "auto"
                    val selected = if (isAuto) emptySet() else WorkflowCodec.parseOcrLanguages(step.copy(options = opts))
                    StepCheckboxRow(
                        title = "Auto-detect languages",
                        checked = isAuto,
                        onCheckedChange = { checked ->
                            opts = if (checked) {
                                opts + (WorkflowCodec.OPT_OCR_LANGS to "auto")
                            } else {
                                opts + (WorkflowCodec.OPT_OCR_LANGS to OcrLanguage.ENGLISH.code)
                            }
                        },
                    )
                    OcrLanguage.entries.forEach { lang ->
                        val checked = !isAuto && lang in selected
                        StepCheckboxRow(
                            title = WorkflowCodec.ocrLanguageLabel(lang),
                            checked = checked,
                            onCheckedChange = { on ->
                                val next = (if (isAuto) emptySet() else selected).toMutableSet()
                                if (on) next += lang else next -= lang
                                opts = if (next.isEmpty()) {
                                    opts + (WorkflowCodec.OPT_OCR_LANGS to "auto")
                                } else {
                                    opts + (WorkflowCodec.OPT_OCR_LANGS to next.joinToString(",") { it.code })
                                }
                            },
                        )
                    }
                }

                WorkflowStepKind.PAGE_NUMBERS -> {
                    val pos = WorkflowCodec.parsePageNumberPosition(step.copy(options = opts))
                    val fmt = WorkflowCodec.parsePageNumberFormat(step.copy(options = opts))
                    val skipFirst = opts[WorkflowCodec.OPT_PN_SKIP_FIRST] == "true"
                    val arabic = opts[WorkflowCodec.OPT_PN_ARABIC] == "true"
                    BasicText(
                        text = "Position",
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Medium, fontSize = 13.sp, color = c.accent),
                    )
                    listOf(
                        PageNumbersEngine.Position.BOTTOM_CENTER to "Bottom center",
                        PageNumbersEngine.Position.BOTTOM_RIGHT to "Bottom right",
                        PageNumbersEngine.Position.TOP_CENTER to "Top center",
                        PageNumbersEngine.Position.TOP_RIGHT to "Top right",
                    ).forEach { (p, label) ->
                        StepRadioRow(label, null, pos == p) {
                            opts = opts + (WorkflowCodec.OPT_PN_POSITION to p.name)
                        }
                    }
                    BasicText(
                        text = "Format",
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Medium, fontSize = 13.sp, color = c.accent),
                    )
                    listOf(
                        PageNumbersEngine.NumberFormat.PLAIN to "1",
                        PageNumbersEngine.NumberFormat.PAGE_X_OF_N to "Page 1 of N",
                        PageNumbersEngine.NumberFormat.X_SLASH_N to "1 / N",
                    ).forEach { (f, label) ->
                        StepRadioRow(label, null, fmt == f) {
                            opts = opts + (WorkflowCodec.OPT_PN_FORMAT to f.name)
                        }
                    }
                    StepCheckboxRow("Skip first page", skipFirst) {
                        opts = opts + (WorkflowCodec.OPT_PN_SKIP_FIRST to it.toString())
                    }
                    StepCheckboxRow("Arabic-Indic digits (١ ٢ ٣)", arabic) {
                        opts = opts + (WorkflowCodec.OPT_PN_ARABIC to it.toString())
                    }
                }

                WorkflowStepKind.WATERMARK -> {
                    val text = opts[WorkflowCodec.OPT_WM_TEXT].orEmpty().ifBlank { "COPY" }
                    val strength = opts[WorkflowCodec.OPT_WM_STRENGTH]?.toIntOrNull() ?: 15
                    val diagonal = opts[WorkflowCodec.OPT_WM_DIAGONAL] != "false"
                    StepTextField(
                        label = "Watermark text",
                        value = text,
                        onValueChange = { opts = opts + (WorkflowCodec.OPT_WM_TEXT to it.take(40)) },
                    )
                    BasicText(
                        text = "Strength",
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontWeight = FontWeight.Medium, fontSize = 13.sp, color = c.accent),
                    )
                    FlowRow(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(10, 15, 25, 40).forEach { pct ->
                            StepChip(label = "$pct%", selected = strength == pct) {
                                opts = opts + (WorkflowCodec.OPT_WM_STRENGTH to pct.toString())
                            }
                        }
                    }
                    StepCheckboxRow("Diagonal across page", diagonal) {
                        opts = opts + (WorkflowCodec.OPT_WM_DIAGONAL to it.toString())
                    }
                }

                WorkflowStepKind.ROTATE -> {
                    val deg = WorkflowCodec.parseRotateDegrees(step.copy(options = opts))
                    listOf(90 to "Right 90°", 270 to "Left 90°", 180 to "180°").forEach { (d, label) ->
                        StepRadioRow(label, null, deg == d) {
                            opts = opts + (WorkflowCodec.OPT_ROTATE_DEGREES to d.toString())
                        }
                    }
                }

                WorkflowStepKind.PROTECT -> {
                    val blockPrint = opts[WorkflowCodec.OPT_PROTECT_BLOCK_PRINT] == "true"
                    val blockCopy = opts[WorkflowCodec.OPT_PROTECT_BLOCK_COPY] == "true"
                    BasicText(
                        text = stringResource(R.string.wf_protect_options_note),
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.5.sp, lineHeight = 19.sp, color = c.secondaryText),
                    )
                    StepCheckboxRow("Block printing", blockPrint) {
                        opts = opts + (WorkflowCodec.OPT_PROTECT_BLOCK_PRINT to it.toString())
                    }
                    StepCheckboxRow("Block copying text", blockCopy) {
                        opts = opts + (WorkflowCodec.OPT_PROTECT_BLOCK_COPY to it.toString())
                    }
                }

                WorkflowStepKind.TAG -> {
                    val tag = opts[WorkflowCodec.OPT_TAG_NAME].orEmpty()
                    StepTextField(
                        label = "Tag name",
                        value = tag,
                        onValueChange = { opts = opts + (WorkflowCodec.OPT_TAG_NAME to it.take(40)) },
                    )
                    val suggestions = (existingTagNames + listOf("Receipts", "Bills", "ID Card", "Notes", "Agreements")).distinct()
                    FlowRow(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        suggestions.take(8).forEach { name ->
                            StepChip(label = name, selected = tag.equals(name, ignoreCase = true)) {
                                opts = opts + (WorkflowCodec.OPT_TAG_NAME to name)
                            }
                        }
                    }
                }

                WorkflowStepKind.RENAME -> {
                    val pattern = opts[WorkflowCodec.OPT_NAME_PATTERN].orEmpty()
                    StepTextField(
                        label = "Name pattern",
                        value = pattern,
                        onValueChange = { opts = opts + (WorkflowCodec.OPT_NAME_PATTERN to it.take(60)) },
                    )
                    BasicText(
                        text = "Example: “${WorkflowCodec.formatOutputName(pattern, "Invoice")}”\nUse dd-MM-yyyy for the date or {orig} for the document name.",
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.5.sp, lineHeight = 18.sp, color = c.secondaryText),
                    )
                }

                WorkflowStepKind.TRANSLATE -> {
                    val target = WorkflowCodec.parseTranslateTarget(step.copy(options = opts))
                    TranslateLang.entries.forEach { lang ->
                        StepRadioRow(
                            title = lang.displayName,
                            subtitle = lang.nativeName.takeIf { it.isNotBlank() },
                            selected = target == lang,
                            onSelect = { opts = opts + (WorkflowCodec.OPT_TRANSLATE_TARGET to lang.code) },
                        )
                    }
                }

                WorkflowStepKind.SAVE_AS_WORD -> {
                    val isImage = opts[WorkflowCodec.OPT_WORD_LAYOUT] == "image"
                    StepRadioRow("Editable text", "Clean paragraphs & headings", !isImage) {
                        opts = opts + (WorkflowCodec.OPT_WORD_LAYOUT to "editable")
                    }
                    StepRadioRow("Text over picture", "Keeps page picture behind text", isImage) {
                        opts = opts + (WorkflowCodec.OPT_WORD_LAYOUT to "image")
                    }
                }

                WorkflowStepKind.MERGE, WorkflowStepKind.TO_TEXT -> {
                    BasicText(
                        text = WorkflowCodec.stepSubtitle(step),
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.5.sp, color = c.secondaryText),
                    )
                }
            }
        }
    }
}

@Composable
private fun StepRadioRow(title: String, subtitle: String?, selected: Boolean, onSelect: () -> Unit) {
    val c = HoloTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.RadioButton, onClick = onSelect)
            .padding(horizontal = 18.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            BasicText(text = title, style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.5.sp, color = c.textStrong))
            if (!subtitle.isNullOrBlank()) {
                BasicText(text = subtitle, style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.5.sp, color = c.secondaryText))
            }
        }
        HoloRadio(selected = selected, onClick = onSelect)
    }
}

@Composable
private fun StepCheckboxRow(title: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val c = HoloTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Checkbox) { onCheckedChange(!checked) }
            .padding(horizontal = 18.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            text = title,
            modifier = Modifier.weight(1f).padding(end = 10.dp),
            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.5.sp, color = c.textStrong),
        )
        HoloCheckbox(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun StepTextField(label: String, value: String, onValueChange: (String) -> Unit) {
    val c = HoloTheme.colors
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp)) {
        BasicText(text = label, style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.5.sp, color = c.secondaryText))
        Spacer(modifier = Modifier.height(6.dp))
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            cursorBrush = SolidColor(c.accent),
            textStyle = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, color = c.textStrong),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(5.dp))
        Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(c.accent))
    }
}

@Composable
private fun StepChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val c = HoloTheme.colors
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(if (selected) c.accent.copy(alpha = 0.2f) else c.card)
            .border(1.dp, if (selected) c.accent else c.cardBorder, RoundedCornerShape(4.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        BasicText(
            text = label,
            style = TextStyle(
                fontFamily = HoloFonts.Roboto,
                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                fontSize = 13.sp,
                color = if (selected) c.accent else c.textStrong,
            ),
        )
    }
}

@Composable
private fun WorkflowFlowIcon(modifier: Modifier, tint: Color) {
    val path = remember {
        androidx.compose.ui.graphics.vector.PathParser()
            .parsePathString("M3.5 4 H10 V9.5 H3.5 Z M14 14.5 H20.5 V20 H14 Z M6.75 9.5 V17.25 H14 M17.25 14.5 V6.75 H10")
            .toPath()
    }
    Canvas(modifier = modifier) {
        withTransform({ scale(size.width / 24f, size.height / 24f, pivot = Offset.Zero) }) {
            drawPath(
                path = path,
                color = tint,
                style = Stroke(width = 1.7f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }
}

@Composable
private fun PlayTriangleIcon(modifier: Modifier, tint: Color) {
    Canvas(modifier = modifier) {
        val p = Path().apply {
            moveTo(size.width * 0.22f, size.height * 0.14f)
            lineTo(size.width * 0.86f, size.height * 0.50f)
            lineTo(size.width * 0.22f, size.height * 0.86f)
            close()
        }
        drawPath(p, color = tint)
    }
}

@Composable
private fun GripDotsIcon(modifier: Modifier, tint: Color) {
    Canvas(modifier = modifier) {
        val r = size.minDimension * 0.10f
        val xs = listOf(size.width * 0.32f, size.width * 0.68f)
        val ys = listOf(size.height * 0.22f, size.height * 0.50f, size.height * 0.78f)
        for (x in xs) {
            for (y in ys) {
                drawCircle(color = tint, radius = r, center = Offset(x, y))
            }
        }
    }
}
