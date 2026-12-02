package io.github.syedmsidsm.smscanner.domain.scantools

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import io.github.syedmsidsm.smscanner.data.files.ScanSessionPage
import io.github.syedmsidsm.smscanner.data.settings.OcrLanguage
import io.github.syedmsidsm.smscanner.data.settings.PageFilter
import io.github.syedmsidsm.smscanner.data.settings.PageSize
import io.github.syedmsidsm.smscanner.di.AppContainer
import io.github.syedmsidsm.smscanner.domain.ocr.OcrWordStore
import io.github.syedmsidsm.smscanner.domain.ocr.PageOcrData
import io.github.syedmsidsm.smscanner.domain.ocr.ReadingOrderFormatter
import io.github.syedmsidsm.smscanner.domain.ocr.StoredOcrWord
import io.github.syedmsidsm.smscanner.domain.scan.ImageOrientation
import io.github.syedmsidsm.smscanner.domain.imaging.RenderPipeline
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
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pure & Android engines for Block 19 Scan tools:
 * - 19.1 To text (OCR -> TEXT document -> TextViewScreen)
 * - 19.3 ID card (85.6 x 54 mm ISO ID-1 real size on A4, tight card crop, auto-tagged "ID Card")
 * - 19.4 Book (automatic vertical fold detection + LTR/RTL split + 90 deg rotation)
 * - 19.5 Collage (5 layouts, 3 spacings, portrait/landscape, background color, rounded corners, per-slot pan/zoom/rotate/fit)
 */
object ScanToolsEngine {

    /** ISO ID-1 credit/ID card aspect ratio (85.6 mm / 54.0 mm). */
    const val ID_CARD_ASPECT = 85.6f / 54.0f

    /** Fraction of viewfinder width occupied by the ID card framing box. */
    const val ID_CARD_GUIDE_WIDTH_FRAC = 0.86f

    enum class CollageLayout(val label: String, val maxSlots: Int) {
        TWO_STACKED("2 stacked", 2),
        TWO_SIDE_BY_SIDE("2 side by side", 2),
        ONE_BIG_TWO_SMALL("1 big, 2 small", 3),
        FOUR_GRID("4", 4),
        SIX_GRID("6", 6),
    }

    enum class CollageSpacing(val fraction: Float) {
        NONE(0f),
        THIN(0.02f),
        WIDE(0.05f),
    }

    data class CollageSlotTransform(
        val zoom: Float = 1f,
        val panX: Float = 0f, // normalized to slot width (-1..1)
        val panY: Float = 0f, // normalized to slot height (-1..1)
        val rotationDeg: Int = 0, // 0, 90, 180, 270
        val fitInside: Boolean = false, // false = fill/crop, true = fit entire photo
    )

    /**
     * Pure normalized slot rectangles (0..1) for each collage layout.
     */
    fun collageSlotRects(layout: CollageLayout, spacing: CollageSpacing): List<RectF> {
        val margin = if (spacing == CollageSpacing.NONE) 0.015f else 0.035f + spacing.fraction * 0.5f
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
     * Composes a customizable A4-proportioned collage bitmap from [bitmaps], applying per-slot
     * pan, zoom, rotation, fit/fill mode, background color, and optional rounded corners.
     */
    fun renderCollageBitmap(
        bitmaps: List<Bitmap>,
        layout: CollageLayout,
        spacing: CollageSpacing,
        transforms: List<CollageSlotTransform> = emptyList(),
        backgroundColor: Int = Color.WHITE,
        roundedCorners: Boolean = false,
        landscape: Boolean = false,
        outWidth: Int = 1654,
        outHeight: Int = 2339,
    ): Bitmap {
        val finalW = if (landscape) max(outWidth, outHeight) else min(outWidth, outHeight)
        val finalH = if (landscape) min(outWidth, outHeight) else max(outWidth, outHeight)
        val out = Bitmap.createBitmap(finalW, finalH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(backgroundColor)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val slots = collageSlotRects(layout, spacing)
        val cornerRadius = if (roundedCorners) min(finalW, finalH) * 0.018f else 0f

        for ((idx, slot) in slots.withIndex()) {
            val bmp = bitmaps.getOrNull(idx) ?: continue
            val t = transforms.getOrNull(idx) ?: CollageSlotTransform()
            val dst = RectF(
                slot.left * finalW,
                slot.top * finalH,
                slot.right * finalW,
                slot.bottom * finalH,
            )

            canvas.save()
            if (cornerRadius > 0f) {
                val clipPath = Path().apply {
                    addRoundRect(dst, cornerRadius, cornerRadius, Path.Direction.CW)
                }
                canvas.clipPath(clipPath)
            } else {
                canvas.clipRect(dst)
            }

            val rot = ((t.rotationDeg % 360) + 360) % 360
            val effW = if (rot == 90 || rot == 270) bmp.height.toFloat() else bmp.width.toFloat()
            val effH = if (rot == 90 || rot == 270) bmp.width.toFloat() else bmp.height.toFloat()
            val baseScale = if (t.fitInside) {
                min(dst.width() / effW.coerceAtLeast(1f), dst.height() / effH.coerceAtLeast(1f))
            } else {
                max(dst.width() / effW.coerceAtLeast(1f), dst.height() / effH.coerceAtLeast(1f))
            }
            val finalScale = baseScale * t.zoom.coerceIn(0.4f, 3.0f)

            val matrix = Matrix().apply {
                postTranslate(-bmp.width * 0.5f, -bmp.height * 0.5f)
                if (rot != 0) postRotate(rot.toFloat())
                postScale(finalScale, finalScale)
                postTranslate(
                    dst.centerX() + t.panX * dst.width(),
                    dst.centerY() + t.panY * dst.height(),
                )
            }
            canvas.drawBitmap(bmp, matrix, paint)
            canvas.restore()
        }
        return out
    }

    /**
     * Crops an upright camera photo tightly to the centered ISO ID-1 framing rectangle shown in
     * the viewfinder, overwriting [photoFile] so no desk/surroundings leak onto the ID card page.
     */
    fun cropIdCardToGuideFrame(photoFile: File): Boolean {
        val src = ImageOrientation.decodeThumbnail(photoFile, maxSidePx = 2400) ?: return false
        try {
            val w = src.width
            val h = src.height
            if (w < 64 || h < 64) return false

            val cropW = (w * ID_CARD_GUIDE_WIDTH_FRAC).roundToInt().coerceIn(32, w)
            val cropH = (cropW / ID_CARD_ASPECT).roundToInt().coerceIn(32, h)
            val left = ((w - cropW) / 2).coerceIn(0, w - cropW)
            val top = ((h - cropH) / 2).coerceIn(0, h - cropH)

            val cropped = Bitmap.createBitmap(src, left, top, cropW, cropH)
            try {
                FileOutputStream(photoFile).use { cropped.compress(Bitmap.CompressFormat.JPEG, 94, it) }
            } finally {
                cropped.recycle()
            }
            return true
        } finally {
            src.recycle()
        }
    }

    /**
     * Renders Front & Back of an ID card onto one white A4 page at exact real ISO ID-1 size:
     * 85.6 x 54 mm on 210 x 297 mm A4 (40.76% width, 18.18% height), with a subtle hairline border.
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
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.argb(45, 0, 0, 0)
            strokeWidth = max(2f, outWidth * 0.0012f)
        }

        val cardW = outWidth * (85.6f / 210f)
        val cardH = outHeight * (54.0f / 297f)
        val left = (outWidth - cardW) / 2f
        val top1 = outHeight * 0.14f
        val gap = outHeight * 0.06f
        val top2 = top1 + cardH + gap

        fun drawCard(bmp: Bitmap, dst: RectF) {
            // Center-crop to exact ID-1 ratio so card never stretches
            val scale = max(dst.width() / bmp.width.coerceAtLeast(1), dst.height() / bmp.height.coerceAtLeast(1))
            canvas.save()
            canvas.clipRect(dst)
            val m = Matrix().apply {
                postTranslate(-bmp.width * 0.5f, -bmp.height * 0.5f)
                postScale(scale, scale)
                postTranslate(dst.centerX(), dst.centerY())
            }
            canvas.drawBitmap(bmp, m, paint)
            canvas.restore()
            canvas.drawRect(dst, borderPaint)
        }

        drawCard(front, RectF(left, top1, left + cardW, top1 + cardH))
        if (back != null) {
            drawCard(back, RectF(left, top2, left + cardW, top2 + cardH))
        }
        return out
    }

    /**
     * Rotates a bitmap clockwise by 90 degrees (used by BookSplitScreen if phone was held sideways).
     */
    fun rotateBitmap90(src: Bitmap): Bitmap {
        val m = Matrix().apply { postRotate(90f) }
        return Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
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
     * 19.1 To Text: runs offline OCR on [photoFile] using the exact same preprocessing & word-box
     * pipeline as ReadTextWorker, saves a TEXT document, and returns its docId.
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

        // Run offline OCR synchronously with ReadTextWorker-grade preprocessing so TextViewScreen opens ready
        val page = container.database.pageDao().getPages(docId).firstOrNull()
        val renderedFile = page?.let { container.fileStore.resolve(it.renderedPath) } ?: photoFile
        val bmp = ImageOrientation.decodeThumbnail(renderedFile, maxSidePx = 2400)
        if (bmp != null && page != null) {
            val ocrInput = if (estimateMeanLuma(bmp) < 105) {
                RenderPipeline.applyFilterToBitmap(bmp, PageFilter.LIGHTEN, rotationDeg = 0)
            } else {
                bmp
            }
            try {
                val langs = settings.ocrLanguages.ifEmpty { setOf(OcrLanguage.ENGLISH) }
                val langSpec = langs.joinToString(",") { it.code }
                val res = runCatching { container.ocrCoordinator.recognize(ocrInput, langs) }.getOrNull()
                if (res != null) {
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
                    val formatted = res.text.trim().ifBlank {
                        if (storedWords.isNotEmpty()) {
                            ReadingOrderFormatter.formatWords(storedWords, joinBrokenLines = settings.joinLines)
                        } else {
                            ""
                        }
                    }
                    val detectedLang = io.github.syedmsidsm.smscanner.domain.ocr.OcrCoordinator
                        .detectStoredLangCode(formatted, langs)
                    container.database.pageDao().updateOcr(
                        pageId = page.id,
                        text = formatted,
                        langs = detectedLang,
                        status = "DONE",
                        wordsPath = wordsRel,
                    )
                    container.documentRepository.rebuildSearchIndex(docId)
                }
            } finally {
                if (ocrInput !== bmp) ocrInput.recycle()
                bmp.recycle()
            }
        }
        PdfRebuildWorker.enqueue(context.applicationContext, docId)
        docId
    }

    private fun estimateMeanLuma(bmp: Bitmap): Int {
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
