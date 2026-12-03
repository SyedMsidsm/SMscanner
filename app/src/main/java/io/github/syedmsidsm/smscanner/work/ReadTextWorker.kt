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
import io.github.syedmsidsm.smscanner.data.settings.OcrLanguage
import io.github.syedmsidsm.smscanner.data.settings.PageFilter
import io.github.syedmsidsm.smscanner.domain.imaging.RenderPipeline
import io.github.syedmsidsm.smscanner.domain.ocr.OcrWordStore
import io.github.syedmsidsm.smscanner.domain.ocr.PageOcrData
import io.github.syedmsidsm.smscanner.domain.ocr.ReadingOrderFormatter
import io.github.syedmsidsm.smscanner.domain.ocr.StoredOcrWord
import io.github.syedmsidsm.smscanner.domain.scan.ImageOrientation
import kotlinx.coroutines.flow.first

/**
 * Background OCR worker (SPEC Block 8 step 1): reads pages one by one in the chosen languages,
 * persists word boxes to ocr/{pageId}.json, updates pages.ocrText & FTS4 search index,
 * and triggers PdfRebuildWorker so the PDF becomes searchable. Resumable if killed midway.
 */
class ReadTextWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val docId = inputData.getString(KEY_DOC_ID) ?: return Result.failure()
        if (!SafePaths.isValidUuidV4(docId)) return Result.failure()
        val forceReread = inputData.getBoolean(KEY_FORCE_REREAD, false)
        val ignoreSetting = inputData.getBoolean(KEY_IGNORE_SETTING, false)
        val langCodesRaw = inputData.getString(KEY_LANG_CODES)

        val app = applicationContext as? SMscannerApp ?: return Result.failure()
        val container = app.container
        val docDao = container.database.documentDao()
        val pageDao = container.database.pageDao()
        val doc = docDao.getById(docId) ?: return Result.success()
        if (doc.deletedAt != null) return Result.success()

        val settings = container.settingsRepository.settings.first()
        if (!forceReread && !ignoreSetting && !settings.readText) return Result.success()

        val languages: Set<OcrLanguage> = langCodesRaw
            ?.split(",")
            ?.mapNotNull { code -> OcrLanguage.entries.firstOrNull { it.code == code.trim() } }
            ?.toSet()
            ?.takeIf { it.isNotEmpty() }
            ?: settings.ocrLanguages.ifEmpty { setOf(OcrLanguage.ENGLISH) }
        val langSpec = languages.joinToString(",") { it.code }

        val pages = pageDao.getPages(docId)
        if (pages.isEmpty()) return Result.success()

        if (forceReread) {
            pageDao.updateAllOcrStatus(docId, "PENDING")
        }

        for (page in pages) {
            if (isStopped) return Result.success()
            if (!forceReread && page.ocrStatus == "DONE") continue

            val renderedFile = container.fileStore.resolve(page.renderedPath)
            if (!renderedFile.exists()) {
                pageDao.updateOcr(page.id, "", langSpec, "FAILED", null)
                continue
            }
            val bmp = ImageOrientation.decodeThumbnail(renderedFile, maxSidePx = 2400)
            if (bmp == null) {
                pageDao.updateOcr(page.id, "", langSpec, "FAILED", null)
                continue
            }
            // Only lighten raw ORIGINAL photos when actually dim/dark so well-lit pages keep crisp ink over creases
            val ocrInput = if (page.filter == PageFilter.ORIGINAL.name && estimateMeanLuma(bmp) < 105) {
                RenderPipeline.applyFilterToBitmap(bmp, PageFilter.LIGHTEN, rotationDeg = 0)
            } else {
                bmp
            }
            try {
                val res = container.ocrCoordinator.recognize(ocrInput, languages)
                val storedWords = res.words.map { w ->
                    StoredOcrWord(
                        text = w.text,
                        left = w.left,
                        top = w.top,
                        right = w.right,
                        bottom = w.bottom,
                        confidence = w.confidence,
                    )
                }
                val wordsRel = container.fileStore.ocrWordsRelPath(docId, page.id)
                OcrWordStore.save(
                    container.fileStore.resolve(wordsRel),
                    PageOcrData(imageWidth = bmp.width, imageHeight = bmp.height, words = storedWords),
                )
                // Preserve ML Kit's layout-aware text (handles rotated/multi-column pages cleanly);
                // fall back to ReadingOrderFormatter when raw text is blank.
                val formatted = res.text.trim().ifBlank {
                    if (storedWords.isNotEmpty()) {
                        ReadingOrderFormatter.formatWords(storedWords, joinBrokenLines = settings.joinLines)
                    } else {
                        ""
                    }
                }
                val detectedLang = io.github.syedmsidsm.smscanner.domain.ocr.OcrCoordinator
                    .detectStoredLangCode(formatted, languages)
                pageDao.updateOcr(page.id, formatted, detectedLang, "DONE", wordsRel)
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                pageDao.updateOcr(page.id, page.ocrText, langSpec, "FAILED", page.ocrWordsPath)
            } finally {
                if (ocrInput !== bmp) ocrInput.recycle()
                bmp.recycle()
            }
            // Refresh search index after each page so partial results are searchable immediately
            container.documentRepository.rebuildSearchIndex(docId)
        }

        // Rebuild PDF now that OCR word boxes exist so scanned PDFs become searchable
        // (never overwrite an IMPORT_PDF that already carries its own vector/compressed/repaired PDF)
        if (settings.searchablePdf && doc.kind != "IMPORT_PDF") {
            PdfRebuildWorker.enqueue(applicationContext, docId)
        }
        return Result.success()
    }

    private fun estimateMeanLuma(bmp: android.graphics.Bitmap): Int {
        val w = bmp.width
        val h = bmp.height
        if (w <= 0 || h <= 0) return 128
        var sum = 0L
        var count = 0
        val stepX = (w / 8).coerceAtLeast(1)
        val stepY = (h / 8).coerceAtLeast(1)
        var y = stepY / 2
        while (y < h) {
            var x = stepX / 2
            while (x < w) {
                val px = bmp.getPixel(x, y)
                val r = (px shr 16) and 0xFF
                val g = (px shr 8) and 0xFF
                val b = px and 0xFF
                sum += (r * 77 + g * 150 + b * 29) shr 8
                count++
                x += stepX
            }
            y += stepY
        }
        return if (count == 0) 128 else (sum / count).toInt()
    }

    companion object {
        const val KEY_DOC_ID = "doc_id"
        const val KEY_FORCE_REREAD = "force_reread"
        const val KEY_IGNORE_SETTING = "ignore_setting"
        const val KEY_LANG_CODES = "lang_codes"

        fun workName(docId: String): String = "read_text_$docId"

        fun enqueue(
            context: Context,
            docId: String,
            forceReread: Boolean = false,
            languages: Set<OcrLanguage>? = null,
            keepExisting: Boolean = false,
            ignoreSetting: Boolean = false,
        ) {
            if (!SafePaths.isValidUuidV4(docId)) return
            val data = Data.Builder()
                .putString(KEY_DOC_ID, docId)
                .putBoolean(KEY_FORCE_REREAD, forceReread)
                .putBoolean(KEY_IGNORE_SETTING, ignoreSetting)
                .apply {
                    if (!languages.isNullOrEmpty()) {
                        putString(KEY_LANG_CODES, languages.joinToString(",") { it.code })
                    }
                }
                .build()
            val req = OneTimeWorkRequestBuilder<ReadTextWorker>()
                .setInputData(data)
                .build()
            val policy = if (keepExisting) ExistingWorkPolicy.KEEP else ExistingWorkPolicy.REPLACE
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork(workName(docId), policy, req)
        }

        fun cancel(context: Context, docId: String) {
            WorkManager.getInstance(context.applicationContext).cancelUniqueWork(workName(docId))
        }
    }
}
