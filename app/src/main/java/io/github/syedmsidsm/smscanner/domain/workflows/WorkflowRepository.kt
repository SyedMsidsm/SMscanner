package io.github.syedmsidsm.smscanner.domain.workflows

import io.github.syedmsidsm.smscanner.data.db.WorkflowDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * Persistence and seeding repository for Block 27 Workflows backed by Room `workflows`.
 * - Seeds ready-made workflows idempotently without modifying user-created custom workflows.
 * - Ready-made workflows can be copied into custom workflows, never deleted.
 */
class WorkflowRepository(
    private val dao: WorkflowDao,
) {
    suspend fun ensureBuiltInsSeeded(includeTranslate: Boolean) = withContext(Dispatchers.IO) {
        val entities = ReadyMadeWorkflows.all(includeTranslate = includeTranslate).map(WorkflowCodec::toEntity)
        dao.insertMissing(entities)
    }

    fun observeWorkflows(includeTranslate: Boolean): Flow<List<WorkflowDefinition>> =
        dao.observeAll().map { rows ->
            rows.map(WorkflowCodec::fromEntity)
                .filter { includeTranslate || !it.requiresTranslate }
        }

    suspend fun getAll(includeTranslate: Boolean): List<WorkflowDefinition> = withContext(Dispatchers.IO) {
        dao.getAll()
            .map(WorkflowCodec::fromEntity)
            .filter { includeTranslate || !it.requiresTranslate }
    }

    suspend fun saveCustomWorkflow(
        existingId: String?,
        name: String,
        steps: List<WorkflowStep>,
    ): WorkflowDefinition = withContext(Dispatchers.IO) {
        val cleanName = name.trim().ifBlank { "My workflow" }
        val cleanSteps = steps.take(WorkflowCodec.MAX_STEPS)
        val existing = existingId?.let { dao.getById(it) }
        val now = System.currentTimeMillis()
        // Never overwrite a built-in workflow; saving a built-in always makes a custom copy.
        val isUpdatingCustom = existing != null && existing.builtIn == 0
        val def = WorkflowDefinition(
            id = if (isUpdatingCustom) existing!!.id else UUID.randomUUID().toString(),
            name = cleanName,
            steps = cleanSteps,
            builtIn = false,
            sortOrder = if (isUpdatingCustom) existing!!.sortOrder else (dao.getAll().maxOfOrNull { it.sortOrder } ?: 10) + 1,
            createdAt = if (isUpdatingCustom) existing!!.createdAt else now,
        )
        dao.upsert(WorkflowCodec.toEntity(def))
        def
    }

    /** Deletes a custom workflow; returns true if deleted, false if built-in or not found. */
    suspend fun deleteCustomWorkflow(id: String): Boolean = withContext(Dispatchers.IO) {
        dao.deleteCustomById(id) > 0
    }
}
