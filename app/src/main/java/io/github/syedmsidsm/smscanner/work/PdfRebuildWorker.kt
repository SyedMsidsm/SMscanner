package io.github.syedmsidsm.smscanner.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import io.github.syedmsidsm.smscanner.SMscannerApp
import io.github.syedmsidsm.smscanner.data.files.SafePaths
import io.github.syedmsidsm.smscanner.data.settings.PageSize
import io.github.syedmsidsm.smscanner.domain.ocr.OcrWordStore
import io.github.syedmsidsm.smscanner.domain.pdf.PdfBuilder
import kotlinx.coroutines.flow.first

/**
 * Rebuilds docs/{docId}/pdf.pdf in the background via WorkManager (SPEC 5.5, Block 6 step 2).
 */
class PdfRebuildWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val docId = inputData.getString(KEY_DOC_ID) ?: return Result.failure()
        if (!SafePaths.isValidUuidV4(docId)) return Result.failure()

        val app = applicationContext as? SMscannerApp ?: return Result.failure()
        val container = app.container
        val docDao = container.database.documentDao()
        val pageDao = container.database.pageDao()

        val doc = docDao.getById(docId) ?: return Result.success()
        if (doc.deletedAt != null) return Result.success()
        val pages = pageDao.getPages(docId)
        if (pages.isEmpty()) return Result.success()

        val settings = container.settingsRepository.settings.first()
        val pageSize = runCatching { PageSize.valueOf(doc.pageSize) }.getOrDefault(settings.pageSize)
        val renderedFiles = pages.map { container.fileStore.resolve(it.renderedPath) }
        val ocrList = if (settings.searchablePdf) {
            pages.map { p -> p.ocrWordsPath?.let { OcrWordStore.load(container.fileStore.resolve(it)) } }
        } else {
            emptyList()
        }
        val destPdf = container.fileStore.pdfFile(docId)

        val ok = PdfBuilder.buildPdf(
            pageFiles = renderedFiles,
            destPdf = destPdf,
            title = doc.name,
            pageSize = pageSize,
            fileSize = settings.fileSize,
            appContext = applicationContext,
            pageOcrList = ocrList,
        )
        if (!ok) return Result.retry()

        docDao.markPdfBuilt(docId, doc.updatedAt)

        if (settings.mirrorPdf) {
            val newUri = container.mirrorStore.writeCopy(destPdf, doc.name, doc.mirrorUri)
            if (newUri != null && newUri != doc.mirrorUri) {
                docDao.updateMirrorUri(docId, newUri)
            }
        }
        return Result.success()
    }

    companion object {
        const val KEY_DOC_ID = "doc_id"

        fun enqueue(context: Context, docId: String) {
            if (!SafePaths.isValidUuidV4(docId)) return
            val req = OneTimeWorkRequestBuilder<PdfRebuildWorker>()
                .setInputData(Data.Builder().putString(KEY_DOC_ID, docId).build())
                .build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork("pdf_rebuild_$docId", ExistingWorkPolicy.REPLACE, req)
        }
    }
}
