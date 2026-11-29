package io.github.syedmsidsm.smscanner.domain.scantools

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import io.github.syedmsidsm.smscanner.data.files.ScanSessionPage
import io.github.syedmsidsm.smscanner.data.settings.OcrLanguage
import io.github.syedmsidsm.smscanner.data.settings.PageFilter
import io.github.syedmsidsm.smscanner.data.settings.PageSize
import io.github.syedmsidsm.smscanner.di.AppContainer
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
import kotlin.math.roundToInt

/**
 * Pure & Android engines for Block 19 Scan tools:
 * - 19.1 To text (OCR -> TEXT document -> TextViewScreen)
 * - 19.3 ID card (85.6 x 54 mm ISO ID-1 real size on A4, auto-tagged "ID Card")
 * - 19.4 Book (automatic vertical fold detection + LTR/RTL split)
 * - 19.5 Collage (5 layouts, 3 spacing presets, A4/Letter/etc.)
 */
object ScanToolsEngine {

    enum class CollageLayout(val label: String, val maxSlots: Int) {
        TWO_STACKED("2 stacked", 2),
        TWO_SIDE_BY_SIDE("2 side by side", 2),
        FOUR_GRID("4", 4),
        SIX_GRID("6", 6),
        ONE_BIG_TWO_SMALL("1 big, 2 small", 3),
    }

    enum class CollageSpacing(val fraction: Float) {
        NONE(0f),
        THIN(0.02f),
        WIDE(0.05f),
    }

    /**
     * Pure normalized slot rectangles (0..1) for each collage layout.
     */
    fun collageSlotRects(layout: CollageLayout, spacing: CollageSpacing): List<RectF> {
        val margin = if (spacing == CollageSpacing.NONE) 0.02f else 0.04f + spacing.fraction * 0.5f
        val gap = spacing.fraction
        val innerW = 1f - 2f * margin
        val innerH = 1f - 2f * margin

        return when (layout) {
            CollageLayout.TWO_STACKED -> {
                val h = (innerH - gap) / 2f
                listOf(
                    RectF(margin, margin, margin + innerW, margin + h),
                    RectF(margin, margin + h + gap, margin + innerW, margin + innerH),
                )
            }
            CollageLayout.TWO_SIDE_BY_SIDE -> {
                val w = (innerW - gap) / 2f
                listOf(
                    RectF(margin, margin, margin + w, margin + innerH),
                    RectF(margin + w + gap, margin, margin + innerW, margin + innerH),
                )
            }
            CollageLayout.FOUR_GRID -> gridRects(2, 2, margin, gap, innerW, innerH)
            CollageLayout.SIX_GRID -> gridRects(2, 3, margin, gap, innerW, innerH)
            CollageLayout.ONE_BIG_TWO_SMALL -> {
                val topH = innerH * 0.55f - gap / 2f
                val botH = innerH - topH - gap
                val halfW = (innerW - gap) / 2f
                listOf(
                    RectF(margin, margin, margin + innerW, margin + topH),
                    RectF(margin, margin + topH + gap, margin + halfW, margin + innerH),
                    RectF(margin + halfW + gap, margin + topH + gap, margin + innerW, margin + innerH),
                )
            }
        }
    }

    private fun gridRects(cols: Int, rows: Int, margin: Float, gap: Float, innerW: Float, innerH: Float): List<RectF> {
        val cw = (innerW - gap * (cols - 1)) / cols
        val ch = (innerH - gap * (rows - 1)) / rows
        val out = ArrayList<RectF>(cols * rows)
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val l = margin + c * (cw + gap)
                val t = margin + r * (ch + gap)
                out.add(RectF(l, t, l + cw, t + ch))
            }
        }
        return out
    }

    /**
     * Composes a crisp A4-proportioned collage bitmap from [bitmaps].
     */
    fun renderCollageBitmap(
        bitmaps: List<Bitmap>,
        layout: CollageLayout,
        spacing: CollageSpacing,
        outWidth: Int = 1654,
        outHeight: Int = 2339,
    ): Bitmap {
        val out = Bitmap.createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.WHITE)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val slots = collageSlotRects(layout, spacing)

        for ((idx, slot) in slots.withIndex()) {
            val bmp = bitmaps.getOrNull(idx) ?: continue
            val dst = RectF(
                slot.left * outWidth,
                slot.top * outHeight,
                slot.right * outWidth,
                slot.bottom * outHeight,
            )
            // Center-crop image into slot
            val srcRatio = bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()
            val dstRatio = dst.width() / dst.height().coerceAtLeast(1f)
            val srcRect = if (srcRatio > dstRatio) {
                val newW = (bmp.height * dstRatio).roundToInt().coerceIn(1, bmp.width)
                val left = (bmp.width - newW) / 2
                Rect(left, 0, left + newW, bmp.height)
            } else {
                val newH = (bmp.width / dstRatio).roundToInt().coerceIn(1, bmp.height)
                val top = (bmp.height - newH) / 2
                Rect(0, top, bmp.width, top + newH)
            }
            canvas.drawBitmap(bmp, srcRect, dst, paint)
        }
        return out
    }

    /**
     * Renders Front & Back of an ID card onto one white A4 page at exact real ISO ID-1 size:
     * 85.6 x 54 mm on 210 x 297 mm A4 (40.76% width, 18.18% height).
     */
    fun renderIdCardOnePageA4(
        front: Bitmap,
        back: Bitmap?,
        outWidth: Int = 2480,
        outHeight: Int = 3508,
    ): Bitmap {
        val out = Bitmap.createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.WHITE)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        val cardW = outWidth * (85.6f / 210f)
        val cardH = outHeight * (54.0f / 297f)
        val left = (outWidth - cardW) / 2f
        val top1 = outHeight * 0.14f
        val gap = outHeight * 0.06f
        val top2 = top1 + cardH + gap

        canvas.drawBitmap(front, null, RectF(left, top1, left + cardW, top1 + cardH), paint)
        if (back != null) {
            canvas.drawBitmap(back, null, RectF(left, top2, left + cardW, top2 + cardH), paint)
        }
        return out
    }

    /**
     * Detects the book spine (vertical dark fold valley) near the center [0.35..0.65] of a spread.
     */
    fun detectBookFoldFraction(bitmap: Bitmap): Float {
        val w = bitmap.width
        val h = bitmap.height
        if (w < 20 || h < 20) return 0.5f

        val startX = (w * 0.35f).toInt()
        val endX = (w * 0.65f).toInt()
        val stepY = (h / 40).coerceAtLeast(1)
        var bestX = w / 2
        var minLuma = Long.MAX_VALUE

        for (x in startX..endX) {
            var sum = 0L
            var y = (h * 0.1f).toInt()
            val yEnd = (h * 0.9f).toInt()
            while (y < yEnd) {
                val px = bitmap.getPixel(x, y)
                val r = (px shr 16) and 0xFF
                val g = (px shr 8) and 0xFF
                val b = px and 0xFF
                sum += (r * 3 + g * 6 + b)
                y += stepY
            }
            if (sum < minLuma) {
                minLuma = sum
                bestX = x
            }
        }
        return (bestX.toFloat() / w.toFloat()).coerceIn(0.35f, 0.65f)
    }

    /**
     * Splits a book spread bitmap at [foldFraction] into 2 pages, ordered LTR or RTL.
     */
    fun splitBookSpread(
        spread: Bitmap,
        foldFraction: Float,
        rightToLeft: Boolean,
    ): Pair<Bitmap, Bitmap> {
        val w = spread.width.coerceAtLeast(2)
        val h = spread.height.coerceAtLeast(2)
        val splitX = (w * foldFraction.coerceIn(0.2f, 0.8f)).roundToInt().coerceIn(1, w - 1)
        val leftBmp = Bitmap.createBitmap(spread, 0, 0, splitX, h)
        val rightBmp = Bitmap.createBitmap(spread, splitX, 0, w - splitX, h)
        return if (rightToLeft) rightBmp to leftBmp else leftBmp to rightBmp
    }

    /**
     * 19.1 To Text: runs offline OCR on [photoFile], saves a TEXT document, and returns its docId.
     */
    suspend fun saveToTextDocument(
        context: Context,
        container: AppContainer,
        photoFile: File,
    ): String = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val settings = container.settingsRepository.settings.first()
        val dateStr = SimpleDateFormat("dd-MM-yyyy HH.mm", Locale.US).format(Date(now))
        val docName = "Text $dateStr"
        var session = container.scanSessionStore.createNewSession(now).copy(docName = docName)
        val (pageId, dest) = container.scanSessionStore.newPageFile(session.sessionId)
        photoFile.copyTo(dest, overwrite = true)

        session = session.copy(
            pages = listOf(
                ScanSessionPage(
                    id = pageId,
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
            ),
        )
        container.scanSessionStore.saveSession(session)

        val docId = container.addPagesUseCase.saveSession(
            session = session,
            settings = settings,
            kind = "TEXT",
            sourceName = null,
        )
        container.scanSessionStore.discardSession(session.sessionId)

        // Run offline OCR synchronously so TextViewScreen opens with text already ready
        val bmp = BitmapFactory.decodeFile(photoFile.absolutePath)
        if (bmp != null) {
            try {
                val langs = settings.ocrLanguages.ifEmpty { setOf(OcrLanguage.ENGLISH) }
                val res = runCatching { container.ocrCoordinator.recognize(bmp, langs) }.getOrNull()
                if (res != null) {
                    val page = container.database.pageDao().getPages(docId).firstOrNull()
                    if (page != null) {
                        container.database.pageDao().updateOcr(
                            pageId = page.id,
                            text = res.text,
                            langs = langs.joinToString(",") { it.name },
                            status = "DONE",
                            wordsPath = null,
                        )
                        val doc = container.database.documentDao().getById(docId)
                        if (doc != null) {
                            container.database.documentDao().upsertSearchIndex(doc.searchRowId, doc.name, res.text)
                        }
                    }
                }
            } finally {
                bmp.recycle()
            }
        }
        PdfRebuildWorker.enqueue(context.applicationContext, docId)
        docId
    }

    /**
     * Saves 1+ bitmaps as a new document (used by ID Card, Book, and Collage) with optional auto-tag.
     */
    suspend fun saveBitmapsAsDocument(
        context: Context,
        container: AppContainer,
        bitmaps: List<Bitmap>,
        docName: String,
        kind: String,
        autoTagName: String? = null,
        pageSizeOverride: PageSize? = null,
    ): String = withContext(Dispatchers.IO) {
        require(bitmaps.isNotEmpty()) { "Cannot save empty bitmap list" }
        val now = System.currentTimeMillis()
        val settings = container.settingsRepository.settings.first().let { s ->
            if (pageSizeOverride != null) s.copy(pageSize = pageSizeOverride) else s
        }
        var session = container.scanSessionStore.createNewSession(now).copy(docName = docName)
        val pages = ArrayList<ScanSessionPage>(bitmaps.size)
        for (bmp in bitmaps) {
            val (pid, dest) = container.scanSessionStore.newPageFile(session.sessionId)
            FileOutputStream(dest).use { bmp.compress(Bitmap.CompressFormat.JPEG, 92, it) }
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
        }
        session = session.copy(pages = pages)
        container.scanSessionStore.saveSession(session)

        val docId = container.addPagesUseCase.saveSession(
            session = session,
            settings = settings,
            kind = kind,
        )
        container.scanSessionStore.discardSession(session.sessionId)

        if (!autoTagName.isNullOrBlank()) {
            val tagId = container.documentRepository.createTag(autoTagName)
            if (tagId != null) {
                container.documentRepository.setDocumentTags(setOf(docId), setOf(tagId))
            }
        }
        PdfRebuildWorker.enqueue(context.applicationContext, docId)
        if (settings.readText) {
            ReadTextWorker.enqueue(context.applicationContext, docId)
        }
        docId
    }
}
