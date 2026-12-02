package io.github.syedmsidsm.smscanner.domain.convertfrom

import android.content.Context
import android.graphics.Bitmap
import io.github.syedmsidsm.smscanner.di.AppContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Block 22.1 PDF to JPG converter:
 * Renders selected pages at Standard (1654 px, Q82) or High (2480 px, Q94)
 * and saves to Pictures/SMscanner (Gallery) or stages share files.
 */
object PdfToJpgConverter {

    enum class JpgQuality(val maxSidePx: Int, val jpegQuality: Int) {
        STANDARD(maxSidePx = 1654, jpegQuality = 82),
        HIGH(maxSidePx = 2480, jpegQuality = 94),
    }

    enum class JpgDestination { GALLERY, SHARE }

    data class JpgExportResult(
        val exportedCount: Int,
        val shareFiles: List<File>,
    )

    suspend fun export(
        context: Context,
        container: AppContainer,
        source: ConvertFromSource,
        pageIndices: List<Int>,
        quality: JpgQuality,
        destination: JpgDestination,
    ): JpgExportResult = withContext(Dispatchers.IO) {
        val safeBase = source.displayName.substringBeforeLast('.')
            .replace(Regex("[^a-zA-Z0-9._\\- ]"), "_")
            .trim()
            .ifEmpty { "SMscanner" }
        val stamp = System.currentTimeMillis() % 100_000
        val shareFiles = ArrayList<File>()
        var count = 0

        for (pageIdx in pageIndices) {
            val bmp = PdfPageExtractor.renderPageBitmap(container, source, pageIdx, quality.maxSidePx) ?: continue
            val tmp = File(context.cacheDir, "pdf2jpg_${pageIdx}_${System.nanoTime()}.jpg")
            try {
                FileOutputStream(tmp).use { out ->
                    bmp.compress(Bitmap.CompressFormat.JPEG, quality.jpegQuality, out)
                }
                val fileName = "${safeBase}_page_${pageIdx + 1}_$stamp.jpg"
                when (destination) {
                    JpgDestination.GALLERY -> {
                        PdfPageExtractor.saveJpgToGallery(context, tmp, fileName)
                        count++
                    }
                    JpgDestination.SHARE -> {
                        val shared = PdfPageExtractor.copyToShareCache(container, tmp, fileName)
                        shareFiles.add(shared)
                        count++
                    }
                }
            } finally {
                bmp.recycle()
                tmp.delete()
            }
        }
        JpgExportResult(exportedCount = count, shareFiles = shareFiles)
    }
}
