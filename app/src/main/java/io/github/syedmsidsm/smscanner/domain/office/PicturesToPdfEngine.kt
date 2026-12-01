package io.github.syedmsidsm.smscanner.domain.office

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import io.github.syedmsidsm.smscanner.data.files.ScanSessionPage
import io.github.syedmsidsm.smscanner.data.settings.PageFilter
import io.github.syedmsidsm.smscanner.data.settings.PageSize
import io.github.syedmsidsm.smscanner.di.AppContainer
import io.github.syedmsidsm.smscanner.domain.scan.ImageOrientation
import io.github.syedmsidsm.smscanner.work.PdfRebuildWorker
import io.github.syedmsidsm.smscanner.work.ReadTextWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Block 21.1 Pictures to PDF engine:
 * Fits ordered pictures onto A4 / Letter / Same-as-picture pages with None / Small / Big margins,
 * saves as an SMscanner document, and optionally queues OCR for a searchable PDF.
 */
object PicturesToPdfEngine {

    enum class PictureMargin(val fraction: Float) {
        NONE(0f),
        SMALL(0.04f),
        BIG(0.10f),
    }

    suspend fun buildFromUris(
        context: Context,
        container: AppContainer,
        uris: List<Uri>,
        pageSize: PageSize,
        margin: PictureMargin,
        readText: Boolean,
    ): String? = withContext(Dispatchers.IO) {
        if (uris.isEmpty()) return@withContext null
        val now = System.currentTimeMillis()
        val settings = container.settingsRepository.settings.first().copy(pageSize = pageSize)
        val dateStr = SimpleDateFormat("dd-MM-yyyy HH.mm", Locale.US).format(Date(now))
        val docName = "Pictures $dateStr"

        var session = container.scanSessionStore.createNewSession(now).copy(docName = docName)
        val pages = mutableListOf<ScanSessionPage>()

        for (uri in uris) {
            val (pid, dest) = container.scanSessionStore.newPageFile(session.sessionId)
            val tmp = File(context.cacheDir, "pic2pdf_${System.nanoTime()}.jpg")
            try {
                if (!ImageOrientation.copyUriToUprightJpeg(context.contentResolver, uri, tmp)) continue
                val src = ImageOrientation.decodeThumbnail(tmp, maxSidePx = 2200) ?: continue
                try {
                    val composed = composePageBitmap(src, pageSize, margin)
                    try {
                        FileOutputStream(dest).use { composed.compress(Bitmap.CompressFormat.JPEG, 92, it) }
                    } finally {
                        if (composed !== src) composed.recycle()
                    }
                } finally {
                    src.recycle()
                }
                pages.add(
                    ScanSessionPage(
                        id = pid,
                        fileName = dest.name,
                        capturedAt = now,
                        blurry = false,
                        corners = null,
                        edgeConfidence = 1f,
                        unsure = false,
                        croppedFileName = null,
                        rotationDeg = 0,
                        filter = PageFilter.ORIGINAL,
                        blurryDismissed = true,
                    ),
                )
            } finally {
                tmp.delete()
            }
        }

        if (pages.isEmpty()) {
            container.scanSessionStore.discardSession(session.sessionId)
            return@withContext null
        }

        session = session.copy(pages = pages)
        container.scanSessionStore.saveSession(session)
        val docId = container.addPagesUseCase.saveSession(
            session = session,
            settings = settings,
            kind = "IMPORT_IMAGES",
        )
        container.scanSessionStore.discardSession(session.sessionId)

        PdfRebuildWorker.enqueue(context.applicationContext, docId)
        if (readText) {
            ReadTextWorker.enqueue(context.applicationContext, docId)
        }
        docId
    }

    private fun composePageBitmap(src: Bitmap, pageSize: PageSize, margin: PictureMargin): Bitmap {
        if (pageSize == PageSize.AUTO && margin == PictureMargin.NONE) return src
        val (outW, outH) = when (pageSize) {
            PageSize.AUTO -> {
                val pad = (min(src.width, src.height) * margin.fraction).roundToInt()
                (src.width + pad * 2) to (src.height + pad * 2)
            }
            PageSize.LETTER -> 1700 to 2200
            PageSize.LEGAL -> 1700 to 2800
            else -> 1654 to 2339 // A4 @ 200 dpi
        }
        val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.WHITE)
        val padX = outW * margin.fraction
        val padY = outH * margin.fraction
        val availW = (outW - 2f * padX).coerceAtLeast(1f)
        val availH = (outH - 2f * padY).coerceAtLeast(1f)
        val scale = min(availW / src.width.coerceAtLeast(1), availH / src.height.coerceAtLeast(1))
        val drawW = src.width * scale
        val drawH = src.height * scale
        val left = (outW - drawW) * 0.5f
        val top = (outH - drawH) * 0.5f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(src, null, RectF(left, top, left + drawW, top + drawH), paint)
        return out
    }
}
