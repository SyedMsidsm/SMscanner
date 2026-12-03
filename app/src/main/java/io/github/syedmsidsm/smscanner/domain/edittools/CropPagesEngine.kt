package io.github.syedmsidsm.smscanner.domain.edittools

import android.content.Context
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 23.3 Crop pages engine (SPEC Block 23.3, 08 Board 26).
 * Losslessly updates PDF page CropBox (zero re-encoding!) for ALL pages or chosen per-page boxes,
 * honoring PDF `/Rotate` (0°, 90°, 180°, 270°).
 */
object CropPagesEngine {

    /**
     * Normalized crop box in upright top-down visual coordinates (`0f..1f`),
     * where `(0, 0)` is top-left of the displayed page and `(1, 1)` is bottom-right.
     */
    data class NormalizedCropBox(
        val left: Float = 0f,
        val top: Float = 0f,
        val right: Float = 1f,
        val bottom: Float = 1f,
    ) {
        val isFullPage: Boolean
            get() = left <= 0.002f && top <= 0.002f && right >= 0.998f && bottom >= 0.998f

        fun clamped(minSpan: Float = 0.08f): NormalizedCropBox {
            val l = left.coerceIn(0f, 1f - minSpan)
            val t = top.coerceIn(0f, 1f - minSpan)
            val r = right.coerceIn(l + minSpan, 1f)
            val b = bottom.coerceIn(t + minSpan, 1f)
            return NormalizedCropBox(l, t, r, b)
        }
    }

    /**
     * Converts upright top-down [norm] coordinates into a PDF [PDRectangle] inside [baseBox],
     * correctly inverting `/Rotate` (`rotationDeg` in {0, 90, 180, 270}).
     */
    fun computePdfCropBox(
        baseBox: PDRectangle,
        norm: NormalizedCropBox,
        rotationDeg: Int = 0,
    ): PDRectangle {
        val c = norm.clamped()
        val rot = ((rotationDeg % 360) + 360) % 360
        // First map top-down (left, top, right, bottom) to upright PDF bottom-up fractions (uL, uB, uR, uT)
        val uL = c.left
        val uR = c.right
        val uB = 1f - c.bottom
        val uT = 1f - c.top

        // Map upright fractions back into unrotated PDF page space
        val (pL, pB, pR, pT) = when (rot) {
            90 -> arrayOf(1f - uT, uL, 1f - uB, uR)
            180 -> arrayOf(1f - uR, 1f - uT, 1f - uL, 1f - uB)
            270 -> arrayOf(uB, 1f - uR, uT, 1f - uL)
            else -> arrayOf(uL, uB, uR, uT)
        }

        val llx = baseBox.lowerLeftX + baseBox.width * pL
        val lly = baseBox.lowerLeftY + baseBox.height * pB
        val urx = baseBox.lowerLeftX + baseBox.width * pR
        val ury = baseBox.lowerLeftY + baseBox.height * pT
        val w = (urx - llx).coerceAtLeast(18f)
        val h = (ury - lly).coerceAtLeast(18f)
        return PDRectangle(llx, lly, w, h)
    }

    /**
     * Applies [allPagesBox] (when [applyToAll] is true) or per-page [perPageBoxes] (when false)
     * losslessly via `page.cropBox = ...` without re-encoding page content or images.
     */
    suspend fun cropPdfFile(
        context: Context?,
        inputPdf: File,
        outputPdf: File,
        applyToAll: Boolean,
        allPagesBox: NormalizedCropBox,
        perPageBoxes: Map<Int, NormalizedCropBox> = emptyMap(),
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ): Int = withContext(Dispatchers.IO) {
        if (context != null) PDFBoxResourceLoader.init(context.applicationContext)
        outputPdf.parentFile?.mkdirs()
        var croppedPages = 0
        PDDocument.load(inputPdf).use { doc ->
            val total = doc.numberOfPages
            for (idx in 0 until total) {
                coroutineContext.ensureActive()
                val boxNorm = if (applyToAll) allPagesBox else perPageBoxes[idx]
                if (boxNorm != null && !boxNorm.isFullPage) {
                    val page = doc.getPage(idx)
                    val base = page.cropBox ?: page.mediaBox ?: PDRectangle.A4
                    val nextBox = computePdfCropBox(base, boxNorm, page.rotation)
                    page.cropBox = nextBox
                    croppedPages++
                }
                onProgress(idx + 1, total.coerceAtLeast(1))
            }
            doc.save(outputPdf)
        }
        croppedPages
    }
}
