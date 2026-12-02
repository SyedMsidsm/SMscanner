package io.github.syedmsidsm.smscanner.domain.translate

import android.content.Context
import io.github.syedmsidsm.smscanner.data.db.DocumentEntity
import io.github.syedmsidsm.smscanner.data.db.PageEntity
import io.github.syedmsidsm.smscanner.di.AppContainer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * The four languages SMscanner reads and translates (SPEC Block 20).
 */
enum class TranslateLang(
    val code: String,
    val displayName: String,
    val nativeName: String,
    val approxMb: Int = 30,
) {
    ENGLISH("en", "English", ""),
    ARABIC("ar", "Arabic", "العربية"),
    URDU("ur", "Urdu", "اردو"),
    KANNADA("kn", "Kannada", "ಕನ್ನಡ"),
    ;

    companion object {
        fun fromCodeOrName(raw: String?): TranslateLang? {
            if (raw.isNullOrBlank()) return null
            val norm = raw.trim().lowercase()
            return entries.firstOrNull {
                it.code == norm || it.name.lowercase() == norm || it.displayName.lowercase() == norm
            } ?: when (norm) {
                "eng" -> ENGLISH
                "ara" -> ARABIC
                "urd" -> URDU
                "kan" -> KANNADA
                else -> null
            }
        }
    }
}

/**
 * Flavor-isolated on-device translator interface (SPEC 5.4, Block 20 step 2).
 * - `src/github`: ML Kit on-device translation (`com.google.mlkit:translate`)
 * - `src/fdroid`: returns `isAvailable = false` (zero Google dependencies)
 */
interface DocumentTranslator {
    val isAvailable: Boolean
    suspend fun downloadedLanguages(): Set<TranslateLang>
    suspend fun downloadLanguage(lang: TranslateLang, wifiOnly: Boolean): Result<Unit>
    suspend fun removeLanguage(lang: TranslateLang): Result<Unit>
    suspend fun translateText(text: String, source: TranslateLang, target: TranslateLang): Result<String>
}

/**
 * Metadata encoded in `DocumentEntity.sourceName` for translated TEXT documents
 * so `TextViewScreen` shows the Board 14 header, green banner, and `ORIGINAL` button.
 */
data class TranslationMeta(
    val origDocId: String,
    val sourceLang: TranslateLang,
    val targetLang: TranslateLang,
    val origName: String,
) {
    val viaEnglish: Boolean
        get() = TranslationEngine.needsEnglishPivot(sourceLang, targetLang)
}

/**
 * Pure Kotlin translation helpers (unit-tested with a fake [DocumentTranslator], SPEC Block 20 step 2):
 * source language detection, paragraph-preserving chunk splitting & joining, English-pivot routing,
 * and Board 14 metadata encoding/decoding.
 */
object TranslationEngine {

    private const val META_PREFIX = "TRANSLATION|"
    private val URDU_SPECIFIC_CHARS = setOf(
        '\u0679', '\u0688', '\u0691', '\u06BA', '\u06D2', '\u06BE', '\u06AF', '\u067E', '\u0686', '\u0698', '\u06C1',
    )

    fun needsEnglishPivot(source: TranslateLang, target: TranslateLang): Boolean =
        source != TranslateLang.ENGLISH && target != TranslateLang.ENGLISH && source != target

    /**
     * Returns the language packs that must be downloaded on-device to translate [source] -> [target].
     */
    fun requiredPacks(source: TranslateLang, target: TranslateLang): List<TranslateLang> =
        buildList {
            if (source != target) {
                add(source)
                if (needsEnglishPivot(source, target)) add(TranslateLang.ENGLISH)
                add(target)
            }
        }.distinct()

    /**
     * Detects the dominant language of a document from its text script (strict majority wins),
     * falling back to page `ocrLangs` only when no script letters are present.
     */
    fun detectSourceLanguage(ocrLangsList: List<String?>, sampleText: String): TranslateLang {
        var kannada = 0
        var arabicScript = 0
        var urduSpecific = 0
        var latin = 0
        for (ch in sampleText) {
            when {
                ch in '\u0C80'..'\u0CFF' && ch.isLetter() -> kannada++
                ch in URDU_SPECIFIC_CHARS -> {
                    urduSpecific++
                    arabicScript++
                }
                ch.isLetter() &&
                    ch.code !in 0x0660..0x0669 &&
                    ch.code !in 0x06F0..0x06F9 &&
                    (ch in '\u0600'..'\u06FF' || ch in '\u0750'..'\u077F' || ch in '\u08A0'..'\u08FF') -> arabicScript++
                ch in 'A'..'Z' || ch in 'a'..'z' -> latin++
            }
        }
        val total = kannada + arabicScript + latin
        if (total > 0) {
            return when {
                latin >= arabicScript && latin >= kannada -> TranslateLang.ENGLISH
                kannada >= arabicScript -> TranslateLang.KANNADA
                else -> {
                    if (urduSpecific > 0) {
                        TranslateLang.URDU
                    } else {
                        val langsFlat = ocrLangsList.filterNotNull().joinToString(",").lowercase()
                        val tokens = langsFlat.split(',', ' ').map { it.trim() }
                        if ("ur" in tokens || "urd" in tokens || "urdu" in tokens) {
                            TranslateLang.URDU
                        } else {
                            TranslateLang.ARABIC
                        }
                    }
                }
            }
        }

        // Fallback to the first recognized language code in page ocrLangs when text has no script letters
        for (raw in ocrLangsList) {
            val tokens = raw.orEmpty().split(',')
            for (t in tokens) {
                TranslateLang.fromCodeOrName(t)?.let { return it }
            }
        }
        return TranslateLang.ENGLISH
    }

    /**
     * Splits a page's text into chunks of at most [maxChars] along paragraph/line boundaries so
     * ML Kit translates cleanly without truncating long pages, preserving paragraph breaks.
     */
    fun splitIntoChunks(pageText: String, maxChars: Int = 1200): List<String> {
        val trimmed = pageText.trim()
        if (trimmed.isEmpty()) return emptyList()
        if (trimmed.length <= maxChars) return listOf(trimmed)

        val paragraphs = trimmed.split(Regex("\\n\\s*\\n"))
        val chunks = mutableListOf<String>()
        val current = StringBuilder()

        fun flush() {
            if (current.isNotEmpty()) {
                chunks.add(current.toString().trim())
                current.setLength(0)
            }
        }

        for (para in paragraphs) {
            val p = para.trim()
            if (p.isEmpty()) continue
            if (current.isNotEmpty() && current.length + 2 + p.length > maxChars) {
                flush()
            }
            if (p.length <= maxChars) {
                if (current.isNotEmpty()) current.append("\n\n")
                current.append(p)
            } else {
                // Split an extra-long paragraph by single lines or spaces
                var start = 0
                while (start < p.length) {
                    val end = (start + maxChars).coerceAtMost(p.length)
                    val cut = if (end < p.length) {
                        val sp = p.lastIndexOf(' ', end)
                        if (sp > start + maxChars / 2) sp else end
                    } else {
                        end
                    }
                    chunks.add(p.substring(start, cut).trim())
                    start = cut
                    while (start < p.length && p[start] == ' ') start++
                }
            }
        }
        flush()
        return chunks
    }

    /**
     * Translates every page in [pages] from [source] to [target] using [translator],
     * pivoting through English when both languages are non-English.
     */
    suspend fun translatePages(
        pages: List<String>,
        source: TranslateLang,
        target: TranslateLang,
        translator: DocumentTranslator,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ): Result<List<String>> {
        if (source == target) return Result.success(pages)
        val total = pages.size.coerceAtLeast(1)
        val out = ArrayList<String>(pages.size)
        val pivot = needsEnglishPivot(source, target)

        for ((idx, pageText) in pages.withIndex()) {
            currentCoroutineContext().ensureActive()
            onProgress(idx, total)
            val chunks = splitIntoChunks(pageText)
            if (chunks.isEmpty()) {
                out.add("")
                continue
            }
            val translatedChunks = ArrayList<String>(chunks.size)
            for (chunk in chunks) {
                currentCoroutineContext().ensureActive()
                val res = if (pivot) {
                    val mid = translator.translateText(chunk, source, TranslateLang.ENGLISH)
                    mid.fold(
                        onSuccess = { en -> translator.translateText(en, TranslateLang.ENGLISH, target) },
                        onFailure = { return Result.failure(it) },
                    )
                } else {
                    translator.translateText(chunk, source, target)
                }
                res.fold(
                    onSuccess = { translatedChunks.add(it.trim()) },
                    onFailure = {
                        if (it is CancellationException) throw it
                        return Result.failure(it)
                    },
                )
            }
            out.add(translatedChunks.joinToString("\n\n"))
            onProgress(idx + 1, total)
        }
        return Result.success(out)
    }

    fun encodeTranslationMeta(meta: TranslationMeta): String =
        "$META_PREFIX${meta.origDocId}|${meta.sourceLang.code}|${meta.targetLang.code}|${meta.origName.replace("|", " ")}"

    fun parseTranslationMeta(sourceName: String?): TranslationMeta? {
        if (sourceName == null || !sourceName.startsWith(META_PREFIX)) return null
        val parts = sourceName.removePrefix(META_PREFIX).split('|', limit = 4)
        if (parts.size < 4) return null
        val src = TranslateLang.fromCodeOrName(parts[1]) ?: return null
        val dst = TranslateLang.fromCodeOrName(parts[2]) ?: return null
        return TranslationMeta(
            origDocId = parts[0],
            sourceLang = src,
            targetLang = dst,
            origName = parts[3],
        )
    }

    /**
     * Saves translated pages as a new `TEXT` document linked to [origDoc] via `sourceName`,
     * leaving the original document completely untouched (SPEC Block 20 step 4).
     */
    suspend fun saveTranslationDocument(
        context: Context,
        container: AppContainer,
        origDoc: DocumentEntity,
        origPages: List<PageEntity>,
        translatedTexts: List<String>,
        sourceLang: TranslateLang,
        targetLang: TranslateLang,
    ): String = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val newDocId = UUID.randomUUID().toString()
        val docDao = container.database.documentDao()
        val pageDao = container.database.pageDao()
        val searchRowId = docDao.nextSearchRowId()
        val meta = TranslationMeta(
            origDocId = origDoc.id,
            sourceLang = sourceLang,
            targetLang = targetLang,
            origName = origDoc.name,
        )
        val newDocName = "${origDoc.name} (${targetLang.displayName})"
        val newPages = translatedTexts.mapIndexed { idx, text ->
            val srcPage = origPages.getOrNull(idx)
            PageEntity(
                id = UUID.randomUUID().toString(),
                documentId = newDocId,
                position = idx,
                sourcePath = "",
                originalPath = null,
                renderedPath = "",
                thumbPath = "",
                widthPx = srcPage?.widthPx ?: 1654,
                heightPx = srcPage?.heightPx ?: 2339,
                cropQuad = null,
                rotation = 0,
                filter = "ORIGINAL",
                brightness = 0,
                contrast = 0,
                marks = "[]",
                ocrText = text,
                ocrLangs = targetLang.code,
                ocrStatus = "DONE",
                ocrWordsPath = null,
                createdAt = now,
            )
        }
        val doc = DocumentEntity(
            id = newDocId,
            searchRowId = searchRowId,
            name = newDocName,
            kind = "TEXT",
            createdAt = now,
            updatedAt = now,
            pageCount = newPages.size,
            coverPageId = newPages.firstOrNull()?.id,
            pageSize = origDoc.pageSize,
            locked = 0,
            deletedAt = null,
            pdfBuiltAt = null,
            mirrorUri = null,
            sourceName = encodeTranslationMeta(meta),
        )
        docDao.upsert(doc)
        pageDao.insertAll(newPages)
        container.documentRepository.rebuildSearchIndex(newDocId)
        newDocId
    }
}
