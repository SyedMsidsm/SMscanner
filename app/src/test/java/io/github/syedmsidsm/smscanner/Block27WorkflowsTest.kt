package io.github.syedmsidsm.smscanner

import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.text.PDFTextStripper
import io.github.syedmsidsm.smscanner.data.db.WorkflowDao
import io.github.syedmsidsm.smscanner.data.db.WorkflowEntity
import io.github.syedmsidsm.smscanner.data.files.SafePaths
import io.github.syedmsidsm.smscanner.domain.edittools.PageNumbersEngine
import io.github.syedmsidsm.smscanner.domain.optimize.PdfCompressEngine
import io.github.syedmsidsm.smscanner.domain.tools.ToolCatalog
import io.github.syedmsidsm.smscanner.domain.workflows.ReadyMadeWorkflows
import io.github.syedmsidsm.smscanner.domain.workflows.WorkflowCodec
import io.github.syedmsidsm.smscanner.domain.workflows.WorkflowRepository
import io.github.syedmsidsm.smscanner.domain.workflows.WorkflowRunner
import io.github.syedmsidsm.smscanner.domain.workflows.WorkflowStep
import io.github.syedmsidsm.smscanner.domain.workflows.WorkflowStepException
import io.github.syedmsidsm.smscanner.domain.workflows.WorkflowStepKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class Block27WorkflowsTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private class FakeWorkflowDao : WorkflowDao {
        private val store = MutableStateFlow<LinkedHashMap<String, WorkflowEntity>>(linkedMapOf())

        override fun observeAll(): Flow<List<WorkflowEntity>> = store.map { map ->
            map.values.sortedWith(compareByDescending<WorkflowEntity> { it.builtIn }.thenBy { it.sortOrder }.thenBy { it.createdAt })
        }

        override suspend fun getAll(): List<WorkflowEntity> =
            store.value.values.sortedWith(compareByDescending<WorkflowEntity> { it.builtIn }.thenBy { it.sortOrder }.thenBy { it.createdAt })

        override suspend fun getById(id: String): WorkflowEntity? = store.value[id]

        override suspend fun upsert(workflow: WorkflowEntity) {
            val next = LinkedHashMap(store.value)
            next[workflow.id] = workflow
            store.value = next
        }

        override suspend fun insertMissing(items: List<WorkflowEntity>) {
            val next = LinkedHashMap(store.value)
            for (it in items) {
                if (!next.containsKey(it.id)) next[it.id] = it
            }
            store.value = next
        }

        override suspend fun deleteCustomById(id: String): Int {
            val cur = store.value[id] ?: return 0
            if (cur.builtIn != 0) return 0
            val next = LinkedHashMap(store.value)
            next.remove(id)
            store.value = next
            return 1
        }
    }

    private fun makeSamplePdf(file: File, pages: Int = 2): File {
        PDDocument().use { doc ->
            repeat(pages) {
                doc.addPage(PDPage(PDRectangle.A4))
            }
            doc.save(file)
        }
        return file
    }

    @Test
    fun `ready-made workflows have valid UUID v4 IDs and F-Droid hides Translate`() {
        val githubAll = ReadyMadeWorkflows.all(includeTranslate = true)
        assertEquals(4, githubAll.size)
        for (wf in githubAll) {
            assertTrue("Built-in workflow ID must be UUID v4 for backup S1: ${wf.id}", SafePaths.isValidUuidV4(wf.id))
            val encoded = WorkflowCodec.encodeSteps(wf.steps)
            val decoded = WorkflowCodec.decodeSteps(encoded)
            assertEquals(wf.steps, decoded)
        }

        val fdroidAll = ReadyMadeWorkflows.all(includeTranslate = false)
        assertEquals(3, fdroidAll.size)
        assertFalse(fdroidAll.any { it.requiresTranslate })
        assertFalse(WorkflowCodec.availableStepKinds(includeTranslate = false).any { it == WorkflowStepKind.TRANSLATE })
        assertTrue(WorkflowCodec.availableStepKinds(includeTranslate = true).any { it == WorkflowStepKind.TRANSLATE })
    }

    @Test
    fun `repository seeds built-ins, saves custom copy without touching built-in, and refuses built-in delete`() = runBlocking {
        val repo = WorkflowRepository(FakeWorkflowDao())
        repo.ensureBuiltInsSeeded(includeTranslate = true)

        val seeded = repo.getAll(includeTranslate = true)
        assertEquals(4, seeded.size)
        assertTrue(seeded.all { it.builtIn })

        // Saving a built-in ID creates a new custom copy without overwriting built-in
        val copy = repo.saveCustomWorkflow(
            existingId = ReadyMadeWorkflows.ID_EMAIL_READY,
            name = "My Accountant Pack",
            steps = listOf(
                WorkflowCodec.defaultStep(WorkflowStepKind.MERGE),
                WorkflowStep(kind = WorkflowStepKind.COMPRESS, options = mapOf(WorkflowCodec.OPT_COMPRESS_PRESET to PdfCompressEngine.Preset.UNDER_2_MB.name)),
                WorkflowCodec.defaultStep(WorkflowStepKind.PROTECT),
            ),
        )
        assertNotEquals(ReadyMadeWorkflows.ID_EMAIL_READY, copy.id)
        assertFalse(copy.builtIn)
        assertTrue(SafePaths.isValidUuidV4(copy.id))
        assertEquals(5, repo.getAll(includeTranslate = true).size)

        // Updating custom keeps same ID
        val updated = repo.saveCustomWorkflow(
            existingId = copy.id,
            name = "Accountant Pack v2",
            steps = copy.steps + WorkflowCodec.defaultStep(WorkflowStepKind.TAG),
        )
        assertEquals(copy.id, updated.id)
        assertEquals(4, updated.steps.size)
        assertEquals("Accountant Pack v2", updated.name)

        // Built-in cannot be deleted; custom can be deleted
        assertFalse(repo.deleteCustomWorkflow(ReadyMadeWorkflows.ID_EMAIL_READY))
        assertTrue(repo.deleteCustomWorkflow(copy.id))
        assertEquals(4, repo.getAll(includeTranslate = true).size)
    }

    @Test
    fun `3-step PDF chain runs end-to-end and cleans up scratch dir`() = runBlocking {
        val inputPdf = makeSamplePdf(tmp.newFile("sample.pdf"), pages = 2)
        val scratch = File(tmp.root, "scratch_ok")
        val outputPdf = File(tmp.root, "office_copy.pdf")

        val steps = listOf(
            WorkflowStep(
                kind = WorkflowStepKind.PAGE_NUMBERS,
                options = mapOf(
                    WorkflowCodec.OPT_PN_POSITION to PageNumbersEngine.Position.BOTTOM_CENTER.name,
                    WorkflowCodec.OPT_PN_FORMAT to PageNumbersEngine.NumberFormat.PAGE_X_OF_N.name,
                    WorkflowCodec.OPT_PN_SKIP_FIRST to "false",
                ),
            ),
            WorkflowStep(
                kind = WorkflowStepKind.WATERMARK,
                options = mapOf(
                    WorkflowCodec.OPT_WM_TEXT to "COPY",
                    WorkflowCodec.OPT_WM_STRENGTH to "20",
                    WorkflowCodec.OPT_WM_DIAGONAL to "true",
                ),
            ),
            WorkflowStep(
                kind = WorkflowStepKind.PROTECT,
                options = mapOf(
                    WorkflowCodec.OPT_PROTECT_BLOCK_PRINT to "true",
                    WorkflowCodec.OPT_PROTECT_BLOCK_COPY to "false",
                ),
            ),
        )

        WorkflowRunner.runPdfStepsOnFile(
            inputPdf = inputPdf,
            steps = steps,
            scratchDir = scratch,
            outputPdf = outputPdf,
            protectPassword = "Secret123".toCharArray(),
        )

        assertTrue(outputPdf.exists() && outputPdf.length() > 0L)
        assertFalse("Scratch directory must be wiped after run", scratch.exists())

        PDDocument.load(outputPdf, "Secret123").use { doc ->
            assertTrue(doc.isEncrypted)
            assertEquals(2, doc.numberOfPages)
            val text = PDFTextStripper().getText(doc)
            assertTrue("Expected page numbers in output PDF: $text", text.contains("Page 1 of 2") && text.contains("Page 2 of 2"))
            assertTrue("Expected watermark COPY in output PDF: $text", text.contains("COPY"))
        }
    }

    @Test
    fun `missing Protect password fails cleanly at exact step with zero saved output`() = runBlocking {
        val inputPdf = makeSamplePdf(tmp.newFile("sample2.pdf"), pages = 1)
        val scratch = File(tmp.root, "scratch_fail")
        val outputPdf = File(tmp.root, "should_not_exist.pdf")

        val steps = listOf(
            WorkflowCodec.defaultStep(WorkflowStepKind.ROTATE),
            WorkflowCodec.defaultStep(WorkflowStepKind.WATERMARK),
            WorkflowCodec.defaultStep(WorkflowStepKind.PROTECT),
        )

        val err = runCatching {
            WorkflowRunner.runPdfStepsOnFile(
                inputPdf = inputPdf,
                steps = steps,
                scratchDir = scratch,
                outputPdf = outputPdf,
                protectPassword = null,
            )
        }.exceptionOrNull()

        assertTrue(err is WorkflowStepException)
        val stepErr = err as WorkflowStepException
        assertEquals(3, stepErr.stepIndexOneBased)
        assertEquals("Protect", stepErr.stepName)
        assertTrue(stepErr.headline.contains("password", ignoreCase = true))
        assertFalse("Failed workflow must not write output", outputPdf.exists())
        assertFalse("Scratch directory must be deleted on failure", scratch.exists())
    }

    @Test
    fun `cancelling mid-chain leaves zero partial files`() = runBlocking {
        val inputPdf = makeSamplePdf(tmp.newFile("sample3.pdf"), pages = 1)
        val scratch = File(tmp.root, "scratch_cancel")
        val outputPdf = File(tmp.root, "cancelled_out.pdf")
        val cancelledJob = Job().apply { cancel() }

        val err = runCatching {
            kotlinx.coroutines.withContext(cancelledJob) {
                WorkflowRunner.runPdfStepsOnFile(
                    inputPdf = inputPdf,
                    steps = listOf(
                        WorkflowCodec.defaultStep(WorkflowStepKind.ROTATE),
                        WorkflowCodec.defaultStep(WorkflowStepKind.WATERMARK),
                    ),
                    scratchDir = scratch,
                    outputPdf = outputPdf,
                )
            }
        }.exceptionOrNull()

        assertTrue(err is CancellationException)
        assertFalse(outputPdf.exists())
        assertFalse(scratch.exists())
    }

    @Test
    fun `ToolCatalog exposes Workflows under AUTOMATE and name pattern formats dates`() {
        val sections = ToolCatalog.visibleSections(includeTranslate = false, includeWebToPdf = false)
        val automate = sections.firstOrNull { it.first == ToolCatalog.ToolSection.AUTOMATE }?.second
        assertEquals(listOf(ToolCatalog.ToolId.WORKFLOWS), automate?.map { it.id })

        val found = ToolCatalog.search("automate", includeTranslate = false, includeWebToPdf = false)
        assertTrue(found.any { it.id == ToolCatalog.ToolId.WORKFLOWS })

        val formatted = WorkflowCodec.formatOutputName("Receipt dd-MM-yyyy", "Scan 1", epochMs = 1796342400000L)
        assertTrue(formatted.startsWith("Receipt "))
        assertFalse(formatted.contains("dd-MM-yyyy"))
    }
}
