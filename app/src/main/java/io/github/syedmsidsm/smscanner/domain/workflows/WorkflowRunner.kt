package io.github.syedmsidsm.smscanner.domain.workflows

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.core.content.FileProvider
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.multipdf.PDFMergerUtility
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import io.github.syedmsidsm.smscanner.data.db.DocumentEntity
import io.github.syedmsidsm.smscanner.data.db.DocumentTagCrossRef
import io.github.syedmsidsm.smscanner.data.db.PageEntity
import io.github.syedmsidsm.smscanner.data.files.SafePaths
import io.github.syedmsidsm.smscanner.data.settings.OcrLanguage
import io.github.syedmsidsm.smscanner.data.settings.PageFilter
import io.github.syedmsidsm.smscanner.di.AppContainer
import io.github.syedmsidsm.smscanner.domain.convertfrom.ConvertFromSource
import io.github.syedmsidsm.smscanner.domain.convertfrom.PdfPageExtractor
import io.github.syedmsidsm.smscanner.domain.convertfrom.PdfToWordConverter
import io.github.syedmsidsm.smscanner.domain.edittools.EditToolSource
import io.github.syedmsidsm.smscanner.domain.edittools.EditToolsRunner
import io.github.syedmsidsm.smscanner.domain.edittools.PageNumbersEngine
import io.github.syedmsidsm.smscanner.domain.edittools.WatermarkToolEngine
import io.github.syedmsidsm.smscanner.domain.imaging.Filters
import io.github.syedmsidsm.smscanner.domain.office.DocxExporter
import io.github.syedmsidsm.smscanner.domain.office.HtmlPdfPrinter
import io.github.syedmsidsm.smscanner.domain.optimize.MakeSearchableEngine
import io.github.syedmsidsm.smscanner.domain.optimize.PdfCompressEngine
import io.github.syedmsidsm.smscanner.domain.pdf.PdfBuilder
import io.github.syedmsidsm.smscanner.domain.security.PdfSecurityEngine
import io.github.syedmsidsm.smscanner.domain.tools.ToolCatalog
import io.github.syedmsidsm.smscanner.domain.translate.TranslateLang
import io.github.syedmsidsm.smscanner.domain.translate.TranslationEngine
import io.github.syedmsidsm.smscanner.domain.viewer.IncomingFileValidator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/**
 * Thrown when a workflow step cannot finish (SPEC Block 27 step 5, 08 Board 43).
 * Nothing is committed when this is thrown; the UI displays the exact step number and plain-English reason.
 */
class WorkflowStepException(
    val stepIndexOneBased: Int,
    val stepName: String,
    val headline: String,
    val hint: String = "Nothing was saved. Check the step options and try again.",
) : Exception(headline)

data class WorkflowProgress(
    val stepIndexOneBased: Int,
    val totalSteps: Int,
    val stepName: String,
    val docIndexOneBased: Int,
    val totalDocs: Int,
    val percent: Int,
)

data class WorkflowOutputItem(
    val docId: String?,
    val displayName: String,
    val sizeBytes: Long,
    val shareUri: Uri?,
    val isProtected: Boolean,
    val isWordDoc: Boolean,
)

data class WorkflowRunResult(
    val workflowName: String,
    val outputs: List<WorkflowOutputItem>,
) {
    val firstDocId: String? get() = outputs.firstOrNull()?.docId
    val totalSizeBytes: Long get() = outputs.sumOf { it.sizeBytes }
    val anyProtected: Boolean get() = outputs.any { it.isProtected }
    val shareUris: List<Uri> get() = outputs.mapNotNull { it.shareUri }
}

/**
 * Atomic, cancellation-safe execution engine for Block 27 Workflows (SPEC Block 27 steps 2–5).
 *
 * - Runs all steps in order inside a private scratch directory (`cacheDir/workflow_run/<runId>/`).
 * - Never modifies original documents.
 * - Commits outputs to `Documents/SMscanner` and Room DB ONLY after every step on every document completes.
 * - Cancellation or any step failure wipes the scratch directory in `finally`, leaving zero partial files.
 */
object WorkflowRunner {

    private enum class OutputKind { PDF, PROTECTED_PDF, WORD_DOCX, TEXT_DOC }

    private data class StagedDocumentOutput(
        val finalName: String,
        val outputKind: OutputKind,
        val outputFile: File?,
        val pageCount: Int,
        val pageTexts: List<String>,
        val tags: List<String>,
        val sourcePdfForCover: File?,
    )

    suspend fun runWorkflow(
        context: Context,
        container: AppContainer,
        workflow: WorkflowDefinition,
        documents: List<DocumentEntity>,
        protectPassword: CharArray? = null,
        onProgress: (WorkflowProgress) -> Unit = {},
    ): WorkflowRunResult = withContext(Dispatchers.IO) {
        if (workflow.steps.isEmpty()) {
            throw WorkflowStepException(1, workflow.name, "This workflow has no steps yet.")
        }
        if (documents.isEmpty()) {
            throw WorkflowStepException(1, workflow.name, "Pick at least one document to run this workflow.")
        }

        // Pre-validate Protect password before doing any heavy work so Board 43 reports cleanly (SPEC 17.14).
        val protectIdx = workflow.steps.indexOfFirst { it.kind == WorkflowStepKind.PROTECT }
        if (protectIdx >= 0) {
            val pwLen = protectPassword?.size ?: 0
            if (pwLen == 0) {
                throw WorkflowStepException(
                    stepIndexOneBased = protectIdx + 1,
                    stepName = "Protect",
                    headline = "“Protect” needs a password, and none was entered.",
                    hint = "Nothing was saved. Run the workflow again and type a password when it asks.",
                )
            }
            if (pwLen < PdfSecurityEngine.MIN_PASSWORD_LENGTH) {
                throw WorkflowStepException(
                    stepIndexOneBased = protectIdx + 1,
                    stepName = "Protect",
                    headline = "“Protect” needs a password of at least ${PdfSecurityEngine.MIN_PASSWORD_LENGTH} characters.",
                    hint = "Nothing was saved. Run the workflow again and enter a longer password.",
                )
            }
        }

        PDFBoxResourceLoader.init(context.applicationContext)
        val scratchRoot = File(container.fileStore.cacheDir, "workflow_run/${UUID.randomUUID()}").apply { mkdirs() }
        val settings = container.settingsRepository.settings.first()
        val now = System.currentTimeMillis()

        try {
            val stagedOutputs = mutableListOf<StagedDocumentOutput>()
            val totalSteps = workflow.steps.size

            if (workflow.includesMerge) {
                // Merge workflows combine all picked docs into 1 output document.
                val mergeIdx = workflow.steps.indexOfFirst { it.kind == WorkflowStepKind.MERGE }
                val preMergePdfs = mutableListOf<File>()
                val totalUnits = (documents.size * mergeIdx + (totalSteps - mergeIdx)).coerceAtLeast(1)
                var completedUnits = 0

                for ((dIdx, doc) in documents.withIndex()) {
                    coroutineContext.ensureActive()
                    var currentPdf = resolveInputPdf(context, container, doc, File(scratchRoot, "in_$dIdx.pdf"))
                    for (sIdx in 0 until mergeIdx) {
                        coroutineContext.ensureActive()
                        val step = workflow.steps[sIdx]
                        onProgress(
                            WorkflowProgress(
                                stepIndexOneBased = sIdx + 1,
                                totalSteps = totalSteps,
                                stepName = WorkflowCodec.stepDisplayTitle(step),
                                docIndexOneBased = dIdx + 1,
                                totalDocs = documents.size,
                                percent = ((completedUnits * 100) / totalUnits).coerceIn(2, 95),
                            ),
                        )
                        val nextPdf = File(scratchRoot, "pre_${dIdx}_${sIdx}.pdf")
                        currentPdf = applyPdfTransformStep(
                            context = context,
                            container = container,
                            step = step,
                            stepNumber = sIdx + 1,
                            inputPdf = currentPdf,
                            outputPdf = nextPdf,
                            fallbackOcrLangs = settings.ocrLanguages,
                            protectPassword = protectPassword,
                        )
                        completedUnits++
                    }
                    preMergePdfs += currentPdf
                }

                // Execute MERGE step
                onProgress(
                    WorkflowProgress(
                        stepIndexOneBased = mergeIdx + 1,
                        totalSteps = totalSteps,
                        stepName = "Merge",
                        docIndexOneBased = 1,
                        totalDocs = 1,
                        percent = ((completedUnits * 100) / totalUnits).coerceIn(5, 95),
                    ),
                )
                val mergedPdf = File(scratchRoot, "merged.pdf")
                mergePdfFiles(preMergePdfs, mergedPdf, mergeIdx + 1)
                completedUnits++

                val baseName = if (documents.size >= 2) {
                    ToolCatalog.formatMergedDocName(now)
                } else {
                    documents.first().name
                }
                val remaining = workflow.steps.drop(mergeIdx + 1)
                val staged = executeChainOnSinglePdf(
                    context = context,
                    container = container,
                    initialPdf = mergedPdf,
                    initialBaseName = baseName,
                    steps = remaining,
                    stepIndexOffset = mergeIdx + 1,
                    totalWorkflowSteps = totalSteps,
                    docIndexOneBased = 1,
                    totalDocs = 1,
                    scratchDir = File(scratchRoot, "merged_out").apply { mkdirs() },
                    fallbackOcrLangs = settings.ocrLanguages,
                    translateWifiOnly = settings.translateWifiOnly,
                    protectPassword = protectPassword,
                    nowMs = now,
                    onStepProgress = { stepNo, stepName, localDone ->
                        val pct = (((completedUnits + localDone) * 100) / totalUnits).coerceIn(5, 96)
                        onProgress(WorkflowProgress(stepNo, totalSteps, stepName, 1, 1, pct))
                    },
                )
                stagedOutputs += staged
            } else {
                // Non-merge workflows run every step independently on each picked document.
                val totalUnits = (documents.size * totalSteps).coerceAtLeast(1)
                for ((dIdx, doc) in documents.withIndex()) {
                    coroutineContext.ensureActive()
                    val docScratch = File(scratchRoot, "doc_$dIdx").apply { mkdirs() }
                    val initialPdf = resolveInputPdf(context, container, doc, File(docScratch, "input.pdf"))
                    val staged = executeChainOnSinglePdf(
                        context = context,
                        container = container,
                        initialPdf = initialPdf,
                        initialBaseName = doc.name,
                        steps = workflow.steps,
                        stepIndexOffset = 0,
                        totalWorkflowSteps = totalSteps,
                        docIndexOneBased = dIdx + 1,
                        totalDocs = documents.size,
                        scratchDir = docScratch,
                        fallbackOcrLangs = settings.ocrLanguages,
                        translateWifiOnly = settings.translateWifiOnly,
                        protectPassword = protectPassword,
                        nowMs = now,
                        onStepProgress = { stepNo, stepName, localIdx ->
                            val doneUnits = dIdx * totalSteps + localIdx
                            val pct = ((doneUnits * 100) / totalUnits).coerceIn(3, 96)
                            onProgress(WorkflowProgress(stepNo, totalSteps, stepName, dIdx + 1, documents.size, pct))
                        },
                    )
                    stagedOutputs += staged
                }
            }

            // Atomic commit phase: only runs once EVERY step on EVERY document succeeded!
            coroutineContext.ensureActive()
            val finalItems = mutableListOf<WorkflowOutputItem>()
            for ((idx, staged) in stagedOutputs.withIndex()) {
                coroutineContext.ensureActive()
                val uniqueName = if (stagedOutputs.size > 1 && workflow.steps.any { it.kind == WorkflowStepKind.RENAME }) {
                    "${staged.finalName} (${idx + 1})"
                } else {
                    staged.finalName
                }
                finalItems += commitStagedOutput(
                    context = context,
                    container = container,
                    staged = staged.copy(finalName = uniqueName),
                    pageSize = settings.pageSize,
                )
            }

            onProgress(
                WorkflowProgress(
                    stepIndexOneBased = totalSteps,
                    totalSteps = totalSteps,
                    stepName = workflow.name,
                    docIndexOneBased = documents.size,
                    totalDocs = documents.size,
                    percent = 100,
                ),
            )
            WorkflowRunResult(workflowName = workflow.name, outputs = finalItems)
        } catch (e: CancellationException) {
            throw e
        } finally {
            // Wipe scratch files unconditionally so cancel/failure leaves ZERO half-made files (SPEC 17.14).
            scratchRoot.deleteRecursively()
        }
    }

    /**
     * Pure JVM-testable PDF pipeline runner used by unit tests to verify multi-step chains,
     * cancellation rollback, and step-failure reporting directly on real PDFs.
     */
    suspend fun runPdfStepsOnFile(
        inputPdf: File,
        steps: List<WorkflowStep>,
        scratchDir: File,
        outputPdf: File,
        protectPassword: CharArray? = null,
    ): File = withContext(Dispatchers.IO) {
        scratchDir.mkdirs()
        try {
            var current = inputPdf
            for ((idx, step) in steps.withIndex()) {
                coroutineContext.ensureActive()
                val stepNo = idx + 1
                val next = File(scratchDir, "step_$stepNo.pdf")
                current = when (step.kind) {
                    WorkflowStepKind.PAGE_NUMBERS -> {
                        val cfg = PageNumbersEngine.Config(
                            position = WorkflowCodec.parsePageNumberPosition(step),
                            format = WorkflowCodec.parsePageNumberFormat(step),
                            skipFirstPage = step.options[WorkflowCodec.OPT_PN_SKIP_FIRST] == "true",
                            arabicIndicDigits = step.options[WorkflowCodec.OPT_PN_ARABIC] == "true",
                        )
                        PageNumbersEngine.applyToPdfFile(null, current, next, cfg)
                        next
                    }
                    WorkflowStepKind.WATERMARK -> {
                        val cfg = WatermarkToolEngine.Config(
                            kind = WatermarkToolEngine.Kind.TEXT,
                            text = step.options[WorkflowCodec.OPT_WM_TEXT].orEmpty().ifBlank { "COPY" },
                            strengthPercent = step.options[WorkflowCodec.OPT_WM_STRENGTH]?.toIntOrNull()?.coerceIn(5, 60) ?: 15,
                            diagonal = step.options[WorkflowCodec.OPT_WM_DIAGONAL] != "false",
                        )
                        WatermarkToolEngine.applyToPdfFile(null, current, next, cfg)
                        next
                    }
                    WorkflowStepKind.ROTATE -> {
                        rotatePdf(current, next, WorkflowCodec.parseRotateDegrees(step))
                        next
                    }
                    WorkflowStepKind.COMPRESS -> {
                        PdfCompressEngine.compressPdf(null, current, next, WorkflowCodec.parseCompressPreset(step))
                        next
                    }
                    WorkflowStepKind.PROTECT -> {
                        val pw = protectPassword?.concatToString().orEmpty()
                        if (pw.length < PdfSecurityEngine.MIN_PASSWORD_LENGTH) {
                            throw WorkflowStepException(
                                stepIndexOneBased = stepNo,
                                stepName = "Protect",
                                headline = if (pw.isEmpty()) {
                                    "“Protect” needs a password, and none was entered."
                                } else {
                                    "“Protect” needs a password of at least ${PdfSecurityEngine.MIN_PASSWORD_LENGTH} characters."
                                },
                                hint = "Nothing was saved. Run the workflow again and type a password when it asks.",
                            )
                        }
                        PdfSecurityEngine.protectPdf(
                            context = null,
                            inputPdf = current,
                            outputPdf = next,
                            password = pw,
                            blockPrinting = step.options[WorkflowCodec.OPT_PROTECT_BLOCK_PRINT] == "true",
                            blockCopying = step.options[WorkflowCodec.OPT_PROTECT_BLOCK_COPY] == "true",
                        )
                        next
                    }
                    WorkflowStepKind.TAG, WorkflowStepKind.RENAME, WorkflowStepKind.MERGE -> current
                    else -> throw WorkflowStepException(
                        stepIndexOneBased = stepNo,
                        stepName = step.kind.displayName,
                        headline = "Step “${step.kind.displayName}” requires Android runtime services.",
                    )
                }
            }
            coroutineContext.ensureActive()
            outputPdf.parentFile?.mkdirs()
            current.copyTo(outputPdf, overwrite = true)
            outputPdf
        } catch (e: CancellationException) {
            outputPdf.delete()
            throw e
        } finally {
            scratchDir.deleteRecursively()
        }
    }

    private suspend fun executeChainOnSinglePdf(
        context: Context,
        container: AppContainer,
        initialPdf: File,
        initialBaseName: String,
        steps: List<WorkflowStep>,
        stepIndexOffset: Int,
        totalWorkflowSteps: Int,
        docIndexOneBased: Int,
        totalDocs: Int,
        scratchDir: File,
        fallbackOcrLangs: Set<OcrLanguage>,
        translateWifiOnly: Boolean,
        protectPassword: CharArray?,
        nowMs: Long,
        onStepProgress: (stepNumber: Int, stepName: String, localIdx: Int) -> Unit,
    ): StagedDocumentOutput {
        var currentPdf = initialPdf
        var isProtected = false
        var pageTexts: List<String>? = null
        var wordDocFile: File? = null
        val tags = mutableListOf<String>()
        var customName: String? = null
        var pageCount = countPdfPages(initialPdf)

        for ((localIdx, step) in steps.withIndex()) {
            currentCoroutineContext().ensureActive()
            val stepNo = stepIndexOffset + localIdx + 1
            val stepLabel = WorkflowCodec.stepDisplayTitle(step)
            onStepProgress(stepNo, stepLabel, localIdx)

            try {
                when (step.kind) {
                    WorkflowStepKind.MERGE -> Unit // Already handled at workflow level
                    WorkflowStepKind.FILTER,
                    WorkflowStepKind.MAKE_SEARCHABLE,
                    WorkflowStepKind.COMPRESS,
                    WorkflowStepKind.PAGE_NUMBERS,
                    WorkflowStepKind.WATERMARK,
                    WorkflowStepKind.ROTATE,
                    WorkflowStepKind.PROTECT,
                    -> {
                        if (isProtected) {
                            throw WorkflowStepException(
                                stepIndexOneBased = stepNo,
                                stepName = stepLabel,
                                headline = "“$stepLabel” can’t run after “Protect”.",
                                hint = "Nothing was saved. Edit the workflow and move “Protect” to the last step.",
                            )
                        }
                        val nextPdf = File(scratchDir, "s_${stepNo}.pdf")
                        currentPdf = applyPdfTransformStep(
                            context = context,
                            container = container,
                            step = step,
                            stepNumber = stepNo,
                            inputPdf = currentPdf,
                            outputPdf = nextPdf,
                            fallbackOcrLangs = fallbackOcrLangs,
                            protectPassword = protectPassword,
                        )
                        if (step.kind == WorkflowStepKind.PROTECT) {
                            isProtected = true
                        } else {
                            pageCount = countPdfPages(currentPdf)
                        }
                    }
                    WorkflowStepKind.TAG -> {
                        val tag = step.options[WorkflowCodec.OPT_TAG_NAME].orEmpty().trim()
                        if (tag.isNotEmpty() && tag !in tags) tags += tag
                    }
                    WorkflowStepKind.RENAME -> {
                        val pattern = step.options[WorkflowCodec.OPT_NAME_PATTERN].orEmpty()
                        customName = WorkflowCodec.formatOutputName(pattern, initialBaseName, nowMs)
                    }
                    WorkflowStepKind.TO_TEXT -> {
                        if (isProtected) {
                            throw WorkflowStepException(
                                stepIndexOneBased = stepNo,
                                stepName = stepLabel,
                                headline = "“To text” can’t read a password-protected PDF.",
                                hint = "Nothing was saved. Move “Protect” after “To text”.",
                            )
                        }
                        pageTexts = extractOrOcrPages(context, container, currentPdf, fallbackOcrLangs)
                    }
                    WorkflowStepKind.TRANSLATE -> {
                        if (!container.translator.isAvailable) {
                            throw WorkflowStepException(
                                stepIndexOneBased = stepNo,
                                stepName = stepLabel,
                                headline = "Translate is only available in the GitHub version of SMscanner.",
                            )
                        }
                        val texts = pageTexts ?: extractOrOcrPages(context, container, currentPdf, fallbackOcrLangs)
                        val combined = texts.joinToString("\n").trim()
                        if (combined.isEmpty()) {
                            throw WorkflowStepException(
                                stepIndexOneBased = stepNo,
                                stepName = stepLabel,
                                headline = "No readable text was found to translate.",
                            )
                        }
                        val sourceLang = TranslationEngine.detectSourceLanguage(emptyList(), combined)
                        val targetLang = WorkflowCodec.parseTranslateTarget(step)
                        val needed = TranslationEngine.requiredPacks(sourceLang, targetLang)
                        val downloaded = container.translator.downloadedLanguages()
                        for (lang in needed) {
                            if (lang !in downloaded) {
                                val dl = container.translator.downloadLanguage(lang, wifiOnly = translateWifiOnly)
                                if (dl.isFailure) {
                                    throw WorkflowStepException(
                                        stepIndexOneBased = stepNo,
                                        stepName = stepLabel,
                                        headline = "Couldn’t download the ${lang.displayName} language pack.",
                                        hint = "Nothing was saved. Connect to the internet (or download the pack in Settings › Online & updates) and try again.",
                                    )
                                }
                            }
                        }
                        val translated = TranslationEngine.translatePages(
                            pages = texts,
                            source = sourceLang,
                            target = targetLang,
                            translator = container.translator,
                        )
                        pageTexts = translated.getOrElse {
                            throw WorkflowStepException(
                                stepIndexOneBased = stepNo,
                                stepName = stepLabel,
                                headline = "Couldn’t translate this document to ${targetLang.displayName}.",
                            )
                        }
                    }
                    WorkflowStepKind.SAVE_AS_WORD -> {
                        if (isProtected) {
                            throw WorkflowStepException(
                                stepIndexOneBased = stepNo,
                                stepName = stepLabel,
                                headline = "“Save as Word” can’t run after “Protect”.",
                                hint = "Nothing was saved. Remove “Protect” or place it on a PDF workflow.",
                            )
                        }
                        val docxOut = File(scratchDir, "out_${stepNo}.docx")
                        val existingTexts = pageTexts
                        if (existingTexts != null) {
                            FileOutputStream(docxOut).use { fos ->
                                DocxExporter.writeDocx(existingTexts, fos)
                            }
                        } else {
                            val src = ConvertFromSource.PhonePdf(currentPdf, initialBaseName, pageCount, currentPdf.length())
                            val extracted = PdfPageExtractor.extractPages(context, container, src)
                            val layout = if (step.options[WorkflowCodec.OPT_WORD_LAYOUT] == "image") {
                                PdfToWordConverter.WordLayout.TEXT_OVER_IMAGE
                            } else {
                                PdfToWordConverter.WordLayout.EDITABLE_TEXT
                            }
                            FileOutputStream(docxOut).use { fos ->
                                PdfToWordConverter.convertToDocx(container, src, extracted, layout, fos)
                            }
                        }
                        wordDocFile = docxOut
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: WorkflowStepException) {
                throw e
            } catch (t: Throwable) {
                throw WorkflowStepException(
                    stepIndexOneBased = stepNo,
                    stepName = stepLabel,
                    headline = "“$stepLabel” failed: ${t.message?.take(120) ?: "unexpected error"}.",
                )
            }
        }

        val cleanBase = SafePaths.sanitizeFileName(IncomingFileValidator.stripExtension(initialBaseName)).ifBlank { "Document" }
        val finalName = customName ?: cleanBase

        val outputKind = when {
            wordDocFile != null -> OutputKind.WORD_DOCX
            isProtected -> OutputKind.PROTECTED_PDF
            pageTexts != null && steps.lastOrNull()?.kind in setOf(WorkflowStepKind.TO_TEXT, WorkflowStepKind.TRANSLATE) ->
                OutputKind.TEXT_DOC
            else -> OutputKind.PDF
        }

        return StagedDocumentOutput(
            finalName = finalName,
            outputKind = outputKind,
            outputFile = wordDocFile ?: currentPdf,
            pageCount = pageCount.coerceAtLeast(1),
            pageTexts = pageTexts.orEmpty(),
            tags = tags,
            sourcePdfForCover = if (!isProtected) currentPdf else null,
        )
    }

    private suspend fun applyPdfTransformStep(
        context: Context,
        container: AppContainer,
        step: WorkflowStep,
        stepNumber: Int,
        inputPdf: File,
        outputPdf: File,
        fallbackOcrLangs: Set<OcrLanguage>,
        protectPassword: CharArray?,
    ): File = when (step.kind) {
        WorkflowStepKind.FILTER -> {
            applyFilterToPdf(context, inputPdf, outputPdf, WorkflowCodec.parseFilter(step))
            outputPdf
        }
        WorkflowStepKind.MAKE_SEARCHABLE -> {
            val configured = WorkflowCodec.parseOcrLanguages(step)
            val langs = configured.ifEmpty { fallbackOcrLangs.ifEmpty { setOf(OcrLanguage.ENGLISH) } }
            MakeSearchableEngine.makeSearchable(
                context = context,
                container = container,
                inputPdf = inputPdf,
                outputPdf = outputPdf,
                languages = langs,
            )
            outputPdf
        }
        WorkflowStepKind.COMPRESS -> {
            PdfCompressEngine.compressPdf(
                context = context,
                inputPdf = inputPdf,
                outputPdf = outputPdf,
                preset = WorkflowCodec.parseCompressPreset(step),
            )
            outputPdf
        }
        WorkflowStepKind.PAGE_NUMBERS -> {
            val cfg = PageNumbersEngine.Config(
                position = WorkflowCodec.parsePageNumberPosition(step),
                format = WorkflowCodec.parsePageNumberFormat(step),
                skipFirstPage = step.options[WorkflowCodec.OPT_PN_SKIP_FIRST] == "true",
                arabicIndicDigits = step.options[WorkflowCodec.OPT_PN_ARABIC] == "true",
            )
            PageNumbersEngine.applyToPdfFile(context, inputPdf, outputPdf, cfg)
            outputPdf
        }
        WorkflowStepKind.WATERMARK -> {
            val cfg = WatermarkToolEngine.Config(
                kind = WatermarkToolEngine.Kind.TEXT,
                text = step.options[WorkflowCodec.OPT_WM_TEXT].orEmpty().ifBlank { "COPY" },
                strengthPercent = step.options[WorkflowCodec.OPT_WM_STRENGTH]?.toIntOrNull()?.coerceIn(5, 60) ?: 15,
                diagonal = step.options[WorkflowCodec.OPT_WM_DIAGONAL] != "false",
            )
            WatermarkToolEngine.applyToPdfFile(context, inputPdf, outputPdf, cfg)
            outputPdf
        }
        WorkflowStepKind.ROTATE -> {
            rotatePdf(inputPdf, outputPdf, WorkflowCodec.parseRotateDegrees(step))
            outputPdf
        }
        WorkflowStepKind.PROTECT -> {
            val pw = protectPassword?.concatToString().orEmpty()
            if (pw.length < PdfSecurityEngine.MIN_PASSWORD_LENGTH) {
                throw WorkflowStepException(
                    stepIndexOneBased = stepNumber,
                    stepName = "Protect",
                    headline = "“Protect” needs a password, and none was entered.",
                    hint = "Nothing was saved. Run the workflow again and type a password when it asks.",
                )
            }
            PdfSecurityEngine.protectPdf(
                context = context,
                inputPdf = inputPdf,
                outputPdf = outputPdf,
                password = pw,
                blockPrinting = step.options[WorkflowCodec.OPT_PROTECT_BLOCK_PRINT] == "true",
                blockCopying = step.options[WorkflowCodec.OPT_PROTECT_BLOCK_COPY] == "true",
            )
            outputPdf
        }
        else -> inputPdf
    }

    private suspend fun resolveInputPdf(
        context: Context,
        container: AppContainer,
        doc: DocumentEntity,
        destCopy: File,
    ): File {
        val src = EditToolSource.SmscannerDoc(doc.id, doc.name, doc.pageCount)
        val resolved = EditToolsRunner.resolveSourcePdf(context, container, src)
        destCopy.parentFile?.mkdirs()
        resolved.copyTo(destCopy, overwrite = true)
        return destCopy
    }

    private suspend fun mergePdfFiles(inputs: List<File>, dest: File, stepNumber: Int) = withContext(Dispatchers.IO) {
        if (inputs.size == 1) {
            inputs.first().copyTo(dest, overwrite = true)
            return@withContext
        }
        try {
            val merger = PDFMergerUtility()
            for (f in inputs) {
                coroutineContext.ensureActive()
                merger.addSource(f)
            }
            merger.destinationFileName = dest.absolutePath
            merger.mergeDocuments(null)
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            throw WorkflowStepException(
                stepIndexOneBased = stepNumber,
                stepName = "Merge",
                headline = "Couldn’t merge the chosen documents: ${t.message?.take(100) ?: "unreadable PDF"}.",
            )
        }
    }

    private suspend fun applyFilterToPdf(
        context: Context,
        inputPdf: File,
        outputPdf: File,
        filter: PageFilter,
    ) = withContext(Dispatchers.IO) {
        if (filter == PageFilter.ORIGINAL) {
            inputPdf.copyTo(outputPdf, overwrite = true)
            return@withContext
        }
        val pageCount = countPdfPages(inputPdf)
        val tmpDir = File(outputPdf.parentFile, "flt_${UUID.randomUUID()}").apply { mkdirs() }
        try {
            val filteredFiles = mutableListOf<File>()
            for (idx in 0 until pageCount) {
                coroutineContext.ensureActive()
                val bmp = EditToolsRunner.renderPdfPagePreview(inputPdf, idx, maxWidthPx = 1600)
                    ?: error("Could not render page ${idx + 1}")
                val filteredBmp = try {
                    val w = bmp.width
                    val h = bmp.height
                    val px = IntArray(w * h)
                    bmp.getPixels(px, 0, w, 0, 0, w, h)
                    val outPx = Filters.applyFilter(px, w, h, filter)
                    Bitmap.createBitmap(outPx, w, h, Bitmap.Config.ARGB_8888)
                } finally {
                    bmp.recycle()
                }
                val jpg = File(tmpDir, "p_$idx.jpg")
                try {
                    FileOutputStream(jpg).use { filteredBmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
                } finally {
                    filteredBmp.recycle()
                }
                filteredFiles += jpg
            }
            val built = PdfBuilder.buildPdf(
                pageFiles = filteredFiles,
                destPdf = outputPdf,
                title = "Filtered",
                pageSize = io.github.syedmsidsm.smscanner.data.settings.PageSize.A4,
                fileSize = io.github.syedmsidsm.smscanner.data.settings.FileSizePreset.BALANCED,
                appContext = context.applicationContext,
            )
            if (!built || !outputPdf.exists()) error("Could not rebuild filtered PDF")
        } finally {
            tmpDir.deleteRecursively()
        }
    }

    private fun rotatePdf(inputPdf: File, outputPdf: File, deltaDegrees: Int) {
        outputPdf.parentFile?.mkdirs()
        PDDocument.load(inputPdf).use { doc ->
            for (i in 0 until doc.numberOfPages) {
                val page = doc.getPage(i)
                page.rotation = ((page.rotation + deltaDegrees) % 360 + 360) % 360
            }
            doc.save(outputPdf)
        }
    }

    private suspend fun extractOrOcrPages(
        context: Context,
        container: AppContainer,
        pdfFile: File,
        fallbackLangs: Set<OcrLanguage>,
    ): List<String> = withContext(Dispatchers.IO) {
        val activeLangs = fallbackLangs.ifEmpty { setOf(OcrLanguage.ENGLISH) }
        val result = mutableListOf<String>()
        val total = countPdfPages(pdfFile)
        PDDocument.load(pdfFile).use { doc ->
            for (idx in 0 until total) {
                coroutineContext.ensureActive()
                val embedded = runCatching {
                    PDFTextStripper().apply {
                        startPage = idx + 1
                        endPage = idx + 1
                    }.getText(doc).trim()
                }.getOrDefault("")
                if (MakeSearchableEngine.hasMeaningfulEmbeddedText(embedded)) {
                    result += embedded
                } else {
                    val bmp = EditToolsRunner.renderPdfPagePreview(pdfFile, idx, maxWidthPx = 1800)
                    val ocrText = if (bmp != null) {
                        try {
                            container.ocrCoordinator.recognize(bmp, activeLangs).text.trim()
                        } finally {
                            bmp.recycle()
                        }
                    } else {
                        ""
                    }
                    result += ocrText
                }
            }
        }
        result
    }

    private suspend fun commitStagedOutput(
        context: Context,
        container: AppContainer,
        staged: StagedDocumentOutput,
        pageSize: io.github.syedmsidsm.smscanner.data.settings.PageSize,
    ): WorkflowOutputItem = withContext(Dispatchers.IO) {
        val cleanName = SafePaths.sanitizeFileName(staged.finalName).ifBlank { "Document" }
        when (staged.outputKind) {
            OutputKind.PROTECTED_PDF -> {
                val file = requireNotNull(staged.outputFile)
                val res = EditToolsRunner.finalizeProtectedPdf(
                    context = context,
                    container = container,
                    tempPdf = file,
                    sourceName = cleanName,
                    pageCount = staged.pageCount,
                    suffix = "",
                )
                if (res.docId != null && staged.tags.isNotEmpty()) {
                    attachTags(container, res.docId, staged.tags)
                }
                WorkflowOutputItem(
                    docId = res.docId,
                    displayName = cleanName,
                    sizeBytes = res.sizeBytes,
                    shareUri = res.shareUri,
                    isProtected = true,
                    isWordDoc = false,
                )
            }
            OutputKind.WORD_DOCX -> {
                val file = requireNotNull(staged.outputFile)
                val docxMime = "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                PdfPageExtractor.saveToDocumentsFolder(
                    context = context,
                    srcFile = file,
                    baseName = cleanName,
                    extension = "docx",
                    mimeType = docxMime,
                )
                val coverSrc = staged.sourcePdfForCover?.let {
                    ConvertFromSource.PhonePdf(it, cleanName, staged.pageCount, it.length())
                }
                val docId = if (coverSrc != null) {
                    runCatching {
                        PdfPageExtractor.registerExportedFileInDocs(
                            container = container,
                            source = coverSrc,
                            exportedFile = file,
                            displayName = "$cleanName.docx",
                            mimeType = docxMime,
                            pageCount = staged.pageCount,
                            markdownText = staged.pageTexts.joinToString("\n\n").takeIf { it.isNotBlank() },
                        )
                    }.getOrNull()
                } else {
                    null
                }
                if (docId != null && staged.tags.isNotEmpty()) {
                    attachTags(container, docId, staged.tags)
                }
                val shareCopy = container.fileStore.copyToShareCache(file, "$cleanName.docx")
                val shareUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", shareCopy)
                WorkflowOutputItem(
                    docId = docId,
                    displayName = "$cleanName.docx",
                    sizeBytes = file.length(),
                    shareUri = shareUri,
                    isProtected = false,
                    isWordDoc = true,
                )
            }
            OutputKind.TEXT_DOC -> {
                val docId = UUID.randomUUID().toString()
                val now = System.currentTimeMillis()
                val texts = staged.pageTexts.ifEmpty { listOf("") }
                val pages = texts.mapIndexed { idx, txt ->
                    PageEntity(
                        id = UUID.randomUUID().toString(),
                        documentId = docId,
                        position = idx,
                        sourcePath = "",
                        renderedPath = "",
                        thumbPath = "",
                        widthPx = 595,
                        heightPx = 842,
                        ocrText = txt,
                        ocrStatus = "DONE",
                        createdAt = now,
                    )
                }
                val searchRowId = container.database.documentDao().nextSearchRowId()
                val docEntity = DocumentEntity(
                    id = docId,
                    searchRowId = searchRowId,
                    name = cleanName,
                    kind = "TEXT",
                    createdAt = now,
                    updatedAt = now,
                    pageCount = pages.size,
                    coverPageId = pages.first().id,
                    pageSize = pageSize.name,
                )
                container.database.documentDao().upsert(docEntity)
                container.database.pageDao().insertAll(pages)
                container.documentRepository.rebuildSearchIndex(docId)
                if (staged.tags.isNotEmpty()) attachTags(container, docId, staged.tags)

                val txtFile = File(container.fileStore.shareCacheDir, "$cleanName.txt").apply {
                    writeText(texts.joinToString("\n\n---\n\n"), Charsets.UTF_8)
                }
                val shareUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", txtFile)
                WorkflowOutputItem(
                    docId = docId,
                    displayName = cleanName,
                    sizeBytes = txtFile.length(),
                    shareUri = shareUri,
                    isProtected = false,
                    isWordDoc = false,
                )
            }
            OutputKind.PDF -> {
                val file = requireNotNull(staged.outputFile)
                PdfPageExtractor.saveToDocumentsFolder(
                    context = context,
                    srcFile = file,
                    baseName = cleanName,
                    extension = "pdf",
                    mimeType = "application/pdf",
                )
                val importedDocId = runCatching {
                    HtmlPdfPrinter.importGeneratedPdfAsDocument(
                        context = context,
                        container = container,
                        pdfFile = file,
                        docName = cleanName,
                        pageSize = pageSize,
                        runOcr = false,
                    )
                }.getOrNull()
                if (importedDocId != null && staged.tags.isNotEmpty()) {
                    attachTags(container, importedDocId, staged.tags)
                }
                val shareCopy = container.fileStore.copyToShareCache(file, "$cleanName.pdf")
                val shareUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", shareCopy)
                WorkflowOutputItem(
                    docId = importedDocId,
                    displayName = cleanName,
                    sizeBytes = file.length(),
                    shareUri = shareUri,
                    isProtected = false,
                    isWordDoc = false,
                )
            }
        }
    }

    private suspend fun attachTags(container: AppContainer, docId: String, tagNames: List<String>) {
        val tagDao = container.database.tagDao()
        for (raw in tagNames) {
            val clean = raw.trim()
            if (clean.isEmpty()) continue
            val existing = tagDao.findByName(clean)
            val tagId = existing?.id ?: container.documentRepository.createTag(clean) ?: continue
            tagDao.insertCrossRef(DocumentTagCrossRef(documentId = docId, tagId = tagId))
        }
    }

    private fun countPdfPages(pdfFile: File): Int = runCatching {
        PDDocument.load(pdfFile).use { it.numberOfPages.coerceAtLeast(1) }
    }.getOrDefault(1)
}
