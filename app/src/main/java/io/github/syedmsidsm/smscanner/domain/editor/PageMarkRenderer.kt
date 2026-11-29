package io.github.syedmsidsm.smscanner.domain.editor

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import java.io.File
import kotlin.math.min

/**
 * Composites [PageMark] layers onto a rendered page bitmap/file without ever altering the source image.
 */
object PageMarkRenderer {

    fun drawMarks(canvas: Canvas, width: Float, height: Float, marks: List<PageMark>) {
        if (marks.isEmpty() || width <= 0f || height <= 0f) return
        val scaleRef = min(width, height) / 360f

        for (mark in marks) {
            val left = mark.x * width
            val top = mark.y * height
            val rect = RectF(left, top, left + mark.width * width, top + mark.height * height)
            val alpha = (mark.opacity.coerceIn(0f, 1f) * 255f).toInt()
            val argb = mark.colorArgb.toInt()

            canvas.save()
            if (mark.rotationDeg != 0f) {
                canvas.rotate(mark.rotationDeg, rect.centerX(), rect.centerY())
            }
            when (mark.type) {
                MarkType.SIGNATURE -> {
                    val file = File(mark.content)
                    if (mark.content.isNotBlank() && file.exists()) {
                        val sigBmp = BitmapFactory.decodeFile(file.absolutePath)
                        if (sigBmp != null) {
                            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                                this.alpha = alpha
                                this.colorFilter = PorterDuffColorFilter(argb, PorterDuff.Mode.SRC_IN)
                            }
                            canvas.drawBitmap(sigBmp, null, rect, paint)
                            sigBmp.recycle()
                        }
                    }
                }
                MarkType.TEXT -> {
                    if (mark.whiteBox) {
                        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = Color.WHITE
                            this.alpha = alpha
                        }
                        canvas.drawRect(rect, bg)
                    }
                    if (mark.content.isNotBlank()) {
                        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = argb
                            this.alpha = alpha
                            textSize = (mark.fontSizeSp * scaleRef).coerceAtLeast(10f)
                        }
                        val pad = 4f * scaleRef
                        val layoutW = (rect.width() - pad * 2f).toInt().coerceAtLeast(24)
                        val sl = StaticLayout.Builder.obtain(mark.content, 0, mark.content.length, tp, layoutW)
                            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                            .setIncludePad(false)
                            .build()
                        canvas.save()
                        canvas.translate(rect.left + pad, rect.top + pad)
                        sl.draw(canvas)
                        canvas.restore()
                    }
                }
                MarkType.DRAW, MarkType.HIGHLIGHT -> {
                    val pts = parseNormalizedStroke(mark.content)
                    if (pts.size >= 2) {
                        val path = Path().apply {
                            moveTo(pts[0].first * width, pts[0].second * height)
                            for (i in 1 until pts.size) {
                                lineTo(pts[i].first * width, pts[i].second * height)
                            }
                        }
                        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            style = Paint.Style.STROKE
                            color = argb
                            this.alpha = if (mark.type == MarkType.HIGHLIGHT) (alpha * 0.42f).toInt() else alpha
                            strokeWidth = (mark.strokeWidthDp * scaleRef).coerceAtLeast(2f)
                            strokeCap = Paint.Cap.ROUND
                            strokeJoin = Paint.Join.ROUND
                        }
                        canvas.drawPath(path, paint)
                    }
                }
                MarkType.WATERMARK -> {
                    if (mark.content.isNotBlank()) {
                        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = argb
                            this.alpha = alpha
                            textSize = (mark.fontSizeSp * 2.2f * scaleRef).coerceAtLeast(24f)
                            textAlign = Paint.Align.CENTER
                            isFakeBoldText = true
                        }
                        canvas.save()
                        if (mark.diagonal) {
                            canvas.rotate(-35f, width / 2f, height / 2f)
                        }
                        canvas.drawText(mark.content, width / 2f, height / 2f, paint)
                        canvas.restore()
                    }
                }
            }
            canvas.restore()
        }
    }

    fun applyMarksToFile(renderedFile: File, marks: List<PageMark>): Boolean {
        if (marks.isEmpty() || !renderedFile.exists()) return true
        val opts = BitmapFactory.Options().apply { inMutable = true }
        val bmp = BitmapFactory.decodeFile(renderedFile.absolutePath, opts) ?: return false
        return try {
            val canvas = Canvas(bmp)
            drawMarks(canvas, bmp.width.toFloat(), bmp.height.toFloat(), marks)
            val tmp = File(renderedFile.parentFile, "${renderedFile.name}.marks.tmp")
            tmp.outputStream().use { out ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 90, out)
            }
            if (!tmp.renameTo(renderedFile)) {
                tmp.copyTo(renderedFile, overwrite = true)
                tmp.delete()
            }
            true
        } finally {
            bmp.recycle()
        }
    }

    fun parseNormalizedStroke(raw: String): List<Pair<Float, Float>> {
        if (raw.isBlank()) return emptyList()
        return raw.split(';').mapNotNull { token ->
            val parts = token.split(',')
            if (parts.size != 2) return@mapNotNull null
            val x = parts[0].toFloatOrNull() ?: return@mapNotNull null
            val y = parts[1].toFloatOrNull() ?: return@mapNotNull null
            x to y
        }
    }
}
