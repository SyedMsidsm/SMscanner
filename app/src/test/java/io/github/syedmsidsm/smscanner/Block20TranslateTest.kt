package io.github.syedmsidsm.smscanner

import io.github.syedmsidsm.smscanner.domain.tools.ToolCatalog
import io.github.syedmsidsm.smscanner.domain.translate.DocumentTranslator
import io.github.syedmsidsm.smscanner.domain.translate.TranslateLang
import io.github.syedmsidsm.smscanner.domain.translate.TranslationEngine
import io.github.syedmsidsm.smscanner.domain.translate.TranslationMeta
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for Block 20 Translate:
 * - source language detection from script & ocrLangs
 * - paragraph-preserving page chunk splitting & joining
 * - multi-page translation & English-pivot routing via a fake DocumentTranslator
 * - Board 14 metadata encoding/decoding
 * - GitHub vs F-Droid ToolCatalog visibility
 */
class Block20TranslateTest {

    private class FakeTranslator : DocumentTranslator {
        override val isAvailable: Boolean = true
        val calls = mutableListOf<Triple<TranslateLang, TranslateLang, String>>()

        override suspend fun downloadedLanguages(): Set<TranslateLang> = TranslateLang.entries.toSet()
        override suspend fun downloadLanguage(lang: TranslateLang, wifiOnly: Boolean): Result<Unit> = Result.success(Unit)
        override suspend fun removeLanguage(lang: TranslateLang): Result<Unit> = Result.success(Unit)
        override suspend fun translateText(text: String, source: TranslateLang, target: TranslateLang): Result<String> {
            calls.add(Triple(source, target, text))
            return Result.success("[${source.code}->${target.code}] $text")
        }
    }

    @Test
    fun detectsSourceLanguageFromScriptAndOcrLangs() {
        assertEquals(
            TranslateLang.ENGLISH,
            TranslationEngine.detectSourceLanguage(listOf("en"), "This is a rental agreement for shop 14."),
        )
        assertEquals(
            TranslateLang.URDU,
            TranslationEngine.detectSourceLanguage(listOf("ur"), "یہ معاہدہ دکان نمبر ۱۴ کے مالک اور کرایہ دار کے درمیان طے پایا۔"),
        )
        assertEquals(
            TranslateLang.ARABIC,
            TranslationEngine.detectSourceLanguage(listOf("ar"), "هذا عقد إيجار بين المالك والمستأجر في السوق الرئيسي."),
        )
        assertEquals(
            TranslateLang.KANNADA,
            TranslationEngine.detectSourceLanguage(listOf("kn"), "ಇದು ಅಂಗಡಿ ಸಂಖ್ಯೆ 14 ರ ಬಾಡಿಗೆ ಒಪ್ಪಂದವಾಗಿದೆ."),
        )
        // English doc even with Urdu in ocrLangs or short text or minor OCR noise must still detect as English
        assertEquals(
            TranslateLang.ENGLISH,
            TranslationEngine.detectSourceLanguage(listOf("ur,en"), "Hello"),
        )
        assertEquals(
            TranslateLang.ENGLISH,
            TranslationEngine.detectSourceLanguage(listOf("ur,en"), "Invoice total 250 dinars paid in full کرایہ"),
        )
    }

    @Test
    fun splitsLongPageOnParagraphBoundariesAndJoinsCleanly() {
        val para1 = "A".repeat(700)
        val para2 = "B".repeat(700)
        val para3 = "C".repeat(300)
        val chunks = TranslationEngine.splitIntoChunks("$para1\n\n$para2\n\n$para3", maxChars = 1000)
        assertEquals(3, chunks.size)
        assertEquals(para1, chunks[0])
        assertEquals(para2, chunks[1])
        assertEquals(para3, chunks[2])
    }

    @Test
    fun translatesMultiPageDocumentDirectlyAndViaEnglishPivot() = runTest {
        val fake = FakeTranslator()
        val progress = mutableListOf<Pair<Int, Int>>()

        // Direct Urdu -> English (5 pages)
        val direct = TranslationEngine.translatePages(
            pages = List(5) { "Page ${it + 1}" },
            source = TranslateLang.URDU,
            target = TranslateLang.ENGLISH,
            translator = fake,
            onProgress = { done, total -> progress.add(done to total) },
        )
        assertTrue(direct.isSuccess)
        assertEquals(5, direct.getOrThrow().size)
        assertEquals("[ur->en] Page 1", direct.getOrThrow()[0])
        assertEquals(5 to 5, progress.last())

        // Non-English Urdu -> Arabic must pivot through English
        fake.calls.clear()
        val pivot = TranslationEngine.translatePages(
            pages = listOf("Salam"),
            source = TranslateLang.URDU,
            target = TranslateLang.ARABIC,
            translator = fake,
        )
        assertTrue(pivot.isSuccess)
        assertEquals(2, fake.calls.size)
        assertEquals(TranslateLang.URDU to TranslateLang.ENGLISH, fake.calls[0].first to fake.calls[0].second)
        assertEquals(TranslateLang.ENGLISH to TranslateLang.ARABIC, fake.calls[1].first to fake.calls[1].second)
        assertTrue(TranslationEngine.needsEnglishPivot(TranslateLang.URDU, TranslateLang.ARABIC))
        assertFalse(TranslationEngine.needsEnglishPivot(TranslateLang.URDU, TranslateLang.ENGLISH))
    }

    @Test
    fun translationMetaRoundTripsAndTracksViaEnglish() {
        val meta = TranslationMeta(
            origDocId = "doc-42",
            sourceLang = TranslateLang.URDU,
            targetLang = TranslateLang.ARABIC,
            origName = "Shop rent agreement",
        )
        val encoded = TranslationEngine.encodeTranslationMeta(meta)
        val decoded = TranslationEngine.parseTranslationMeta(encoded)
        assertNotNull(decoded)
        assertEquals(meta, decoded)
        assertTrue(decoded!!.viaEnglish)
    }

    @Test
    fun toolCatalogHidesTranslateOnFdroidAndShowsOnGithub() {
        val ghIds = ToolCatalog.visibleSections(includeTranslate = true).flatMap { it.second }.map { it.id }
        val fdIds = ToolCatalog.visibleSections(includeTranslate = false).flatMap { it.second }.map { it.id }
        assertTrue(ToolCatalog.ToolId.TRANSLATE in ghIds)
        assertFalse(ToolCatalog.ToolId.TRANSLATE in fdIds)
        assertEquals(listOf(ToolCatalog.ToolId.TRANSLATE), ToolCatalog.search("translate", includeTranslate = true).map { it.id })
        assertTrue(ToolCatalog.search("translate", includeTranslate = false).isEmpty())
    }
}
