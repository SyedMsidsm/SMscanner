package io.github.syedmsidsm.smscanner.domain.ocr

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Copies bundled Tesseract 5 tessdata_fast models from APK assets into filesDir/ocr-models/tessdata/
 * on first use (SPEC 7.1, decision D26).
 */
class OcrModelStore(private val context: Context) {

    val tessDataRoot: File
        get() = File(context.filesDir, "ocr-models")

    suspend fun ensureModelsExtracted(): File = withContext(Dispatchers.IO) {
        val tessDir = File(tessDataRoot, "tessdata").apply { mkdirs() }
        val assets = context.assets.list("tessdata").orEmpty()
        for (fileName in assets) {
            if (!fileName.endsWith(".traineddata")) continue
            val target = File(tessDir, fileName)
            if (target.exists() && target.length() > 0L) continue
            val tmp = File(tessDir, "$fileName.tmp")
            context.assets.open("tessdata/$fileName").use { input ->
                tmp.outputStream().use { output -> input.copyTo(output) }
            }
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
        }
        tessDataRoot
    }
}
