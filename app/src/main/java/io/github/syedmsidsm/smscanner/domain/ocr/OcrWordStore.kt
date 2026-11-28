package io.github.syedmsidsm.smscanner.domain.ocr

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
data class StoredOcrWord(
    val text: String,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
    val confidence: Float,
    val fixedByUser: Boolean = false,
)

@Serializable
data class PageOcrData(
    val imageWidth: Int,
    val imageHeight: Int,
    val words: List<StoredOcrWord>,
)

/**
 * Atomic JSON reader/writer for per-page word bounding boxes (filesDir/docs/{docId}/ocr/{pageId}.json).
 */
object OcrWordStore {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = false }

    fun save(file: File, data: PageOcrData) {
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, "${file.name}.tmp")
        val encoded = json.encodeToString(PageOcrData.serializer(), data)
        tmp.writeText(encoded, Charsets.UTF_8)
        if (!tmp.renameTo(file)) {
            file.writeText(encoded, Charsets.UTF_8)
            tmp.delete()
        }
    }

    fun load(file: File): PageOcrData? {
        if (!file.exists()) return null
        return runCatching {
            json.decodeFromString(PageOcrData.serializer(), file.readText(Charsets.UTF_8))
        }.getOrNull()
    }
}
