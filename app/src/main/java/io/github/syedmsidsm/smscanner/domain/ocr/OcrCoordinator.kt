package io.github.syedmsidsm.smscanner.domain.ocr

import android.content.Context
import android.graphics.Bitmap
import io.github.syedmsidsm.smscanner.data.settings.OcrLanguage

/**
 * Selects the winning D26 offline OCR engine (SPEC Block 1 decision D26):
 * - English-only on GitHub flavor -> ML Kit Latin (fast, highest English accuracy)
 * - F-Droid flavor, mixed pages, Arabic, Urdu, Kannada -> Tesseract 5 tessdata_fast
 * - Always cross-checks against Latin so English pages are NEVER misread as Arabic/Urdu/Kannada
 *   even when multiple languages are enabled or English was unticked in Settings.
 */
class OcrCoordinator(context: Context) {
    private val appContext = context.applicationContext
    private val modelStore = OcrModelStore(appContext)
    private val latinProvider: LatinOcrProvider = PlatformLatinOcrProvider()

    suspend fun recognize(bitmap: Bitmap, languages: Set<OcrLanguage>): OcrResult {
        val activeLangs = languages.ifEmpty { setOf(OcrLanguage.ENGLISH) }
        // Always probe ML Kit Latin on GitHub (~70ms) so English pages cannot be garbled into
        // Arabic/Urdu/Kannada even if English was accidentally unchecked in Settings.
        val mlKit = latinProvider.createOrNull()
        val mlRes = if (mlKit != null && mlKit.isReady(setOf(OcrLanguage.ENGLISH))) {
            runCatching { mlKit.recognize(bitmap, setOf(OcrLanguage.ENGLISH)) }.getOrNull()
        } else {
            null
        }
        if (activeLangs == setOf(OcrLanguage.ENGLISH) && mlRes != null) {
            return mlRes
        }

        val tessRoot = modelStore.ensureModelsExtracted()
        val tess = TesseractOcrEngine(
            id = "tesseract-fast",
            displayName = "Tesseract 5 Fast",
            dataRoot = tessRoot,
        )
        val tessRes = tess.recognize(bitmap, activeLangs)

        // On F-Droid (no ML Kit), if multi-script or non-English Tesseract output looks garbled or
        // low-purity, cross-check against a clean English-only Tesseract pass.
        val latinRes = mlRes ?: if (
            activeLangs != setOf(OcrLanguage.ENGLISH) &&
            !isGenuineNonLatinResult(tessRes)
        ) {
            runCatching { tess.recognize(bitmap, setOf(OcrLanguage.ENGLISH)) }.getOrNull()
        } else {
            null
        }

        if (latinRes != null && shouldPreferMlKitEnglish(latinRes, tessRes)) {
            return latinRes
        }
        return tessRes
    }

    /**
     * Auto-detects the actual language(s) present on a page bitmap (used to pre-select accurate
     * languages in Make searchable instead of blindly showing Settings languages like [ar, ur] on an English PDF).
     */
    suspend fun detectDocumentLanguages(
        bitmap: Bitmap,
        fallbackLangs: Set<OcrLanguage>,
    ): Set<OcrLanguage> {
        val probeLangs = fallbackLangs.ifEmpty { setOf(OcrLanguage.ENGLISH) } + OcrLanguage.ENGLISH
        var res = runCatching { recognize(bitmap, probeLangs) }.getOrNull()
        if ((res?.text?.count { it.isLetter() } ?: 0) < 4 && probeLangs.size < OcrLanguage.entries.size) {
            res = runCatching { recognize(bitmap, OcrLanguage.entries.toSet()) }.getOrNull() ?: res
        }
        val text = res?.text.orEmpty()
        if (text.count { it.isLetter() } < 4) {
            return fallbackLangs.ifEmpty { setOf(OcrLanguage.ENGLISH) }
        }
        val codes = detectStoredLangCode(text, OcrLanguage.entries.toSet())
            .split(",")
            .mapNotNull { code -> OcrLanguage.entries.firstOrNull { it.code == code.trim() } }
            .toSet()
        return codes.ifEmpty { setOf(OcrLanguage.ENGLISH) }
    }

    companion object {
        private val URDU_SPECIFIC_CHARS = setOf(
            '\u0679', '\u0688', '\u0691', '\u06BA', '\u06D2', '\u06BE', '\u06AF', '\u067E', '\u0686', '\u0698', '\u06C1',
        )
        private const val TRIM_CHARS = " \t\r\n.,;:!?\"'()[]{}<>-_/\\|،؛؟\u200E\u200F\u200C\u200D"

        internal fun isArabicIndicDigit(ch: Char): Boolean {
            val code = ch.code
            return code in 0x0660..0x0669 || code in 0x06F0..0x06F9
        }

        internal fun isNonLatinLetter(ch: Char): Boolean {
            if (!ch.isLetter() || isArabicIndicDigit(ch)) return false
            val code = ch.code
            return code in 0x0600..0x06FF || code in 0x0750..0x077F || code in 0x08A0..0x08FF || code in 0x0C80..0x0CFF
        }

        private fun isCleanLatinWord(w: OcrWord): Boolean {
            if (w.confidence < 0.60f) return false
            val s = w.text.trim { it in TRIM_CHARS }
            if (s.length < 2) return false
            val letters = s.count { it in 'A'..'Z' || it in 'a'..'z' }
            val allowed = s.count { it in 'A'..'Z' || it in 'a'..'z' || it == '\'' || it == '-' }
            return letters >= 2 && allowed.toFloat() / s.length >= 0.75f
        }

        private fun isCleanNonLatinWord(w: OcrWord): Boolean {
            if (w.confidence < 0.55f) return false
            val s = w.text.trim { it in TRIM_CHARS }
            if (s.length < 2) return false
            var nl = 0
            for (ch in s) {
                if (ch in '0'..'9' || ch in 'A'..'Z' || ch in 'a'..'z' || isArabicIndicDigit(ch)) {
                    return false
                }
                if (isNonLatinLetter(ch)) nl++
            }
            return nl >= 2 && nl.toFloat() / s.length >= 0.80f
        }

        internal fun isGenuineNonLatinResult(tessRes: OcrResult): Boolean {
            if (tessRes.words.isEmpty() || looksLikeHallucinatedOcr(tessRes.text)) return false
            val cleanNl = tessRes.words.filter { isCleanNonLatinWord(it) }
            if (cleanNl.size < 4) return false
            val cleanRatio = cleanNl.size.toFloat() / tessRes.words.size.coerceAtLeast(1)
            val cleanConf = cleanNl.map { it.confidence }.average().toFloat()
            val overallConf = tessRes.words.map { it.confidence }.average().toFloat()
            return cleanRatio >= 0.25f && cleanConf >= 0.62f && overallConf >= 0.52f
        }

        internal fun shouldPreferMlKitEnglish(mlRes: OcrResult, tessRes: OcrResult): Boolean {
            val mlLatinLetters = mlRes.text.count { it in 'A'..'Z' || it in 'a'..'z' }
            val mlCleanWords = mlRes.words.filter { isCleanLatinWord(it) }
            if (mlLatinLetters < 6 || mlCleanWords.size < 2) return false

            if (looksLikeHallucinatedOcr(tessRes.text)) return true
            if (tessRes.words.isEmpty()) return true

            val cleanNl = tessRes.words.filter { isCleanNonLatinWord(it) }
            val tessCleanLatin = tessRes.words.filter { isCleanLatinWord(it) }
            val cleanNlConf = if (cleanNl.isEmpty()) 0f else cleanNl.map { it.confidence }.average().toFloat()
            val overallTessConf = tessRes.words.map { it.confidence }.average().toFloat()
            val cleanRatio = cleanNl.size.toFloat() / tessRes.words.size.coerceAtLeast(1)

            // Keep Tesseract ONLY when it found genuinely clean, high-purity non-Latin words:
            // - either non-Latin words actually outnumber clean English words (true Arabic/Urdu/Kannada page), OR
            // - true bilingual page where Tesseract ALSO preserved clean English words (never ara+urd-only hallucination over English).
            val minBilingualLatin = (mlCleanWords.size * 0.35f).toInt().coerceAtLeast(2)
            val genuineNonLatin = cleanNl.size >= 4 &&
                cleanNlConf >= 0.62f &&
                overallTessConf >= 0.52f &&
                cleanRatio >= 0.25f &&
                (
                    cleanNl.size > mlCleanWords.size ||
                        (tessCleanLatin.size >= minBilingualLatin && cleanNl.size >= 6 && cleanRatio >= 0.30f && cleanNlConf >= 0.68f)
                )
            return !genuineNonLatin
        }

        /**
         * Detects Tesseract Arabic/Urdu/Kannada hallucination produced when an English page is
         * forced through non-Latin models (e.g. "0۸۸۸۲6۸1077", "5110م (نهقع7 أععزممم ۴۲۵۳۲۰)").
         */
        fun looksLikeHallucinatedOcr(text: String): Boolean {
            val trimmed = text.trim()
            if (trimmed.isEmpty()) return false
            val tokens = trimmed.split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (tokens.size < 4) return false

            val nonSpace = trimmed.count { !it.isWhitespace() }.coerceAtLeast(1)
            val arabicDigits = trimmed.count { isArabicIndicDigit(it) }
            if (arabicDigits >= 6 && arabicDigits.toFloat() / nonSpace > 0.15f) return true

            val nonLatinLetters = trimmed.count { isNonLatinLetter(it) }
            if (nonLatinLetters == 0) return false

            var mixedSoup = 0
            var cleanNl = 0
            for (t in tokens) {
                val s = t.trim { it in TRIM_CHARS }
                if (s.isEmpty()) continue
                var hasNl = false
                var hasAd = false
                var hasAsciiDig = false
                var hasLatin = false
                var nlCount = 0
                for (ch in s) {
                    when {
                        isNonLatinLetter(ch) -> { hasNl = true; nlCount++ }
                        isArabicIndicDigit(ch) -> hasAd = true
                        ch in '0'..'9' -> hasAsciiDig = true
                        ch in 'A'..'Z' || ch in 'a'..'z' -> hasLatin = true
                    }
                }
                if ((hasNl && (hasAsciiDig || hasLatin || hasAd)) || (hasAd && (hasAsciiDig || hasLatin))) {
                    mixedSoup++
                } else if (hasNl && s.length >= 2 && nlCount.toFloat() / s.length >= 0.80f) {
                    cleanNl++
                }
            }
            if (mixedSoup >= 3 && mixedSoup.toFloat() / tokens.size >= 0.08f) return true

            val asciiNoise = trimmed.count { it in '0'..'9' || it in "\"'()[]{}|~`^<>•" }
            val shortTokens = tokens.count { it.length <= 2 }
            if (shortTokens.toFloat() / tokens.size > 0.50f && asciiNoise >= 3) return true

            if (nonLatinLetters >= 15 && cleanNl.toFloat() / tokens.size < 0.20f && (mixedSoup >= 2 || arabicDigits >= 4)) {
                return true
            }
            return false
        }

        /**
         * Returns the actual detected language code(s) from recognized text (e.g. "en", "ur", "ar", "kn")
         * so `pages.ocrLangs` reflects what was actually read instead of blindly saving all ticked settings.
         */
        fun detectStoredLangCode(text: String, fallbackLangs: Set<OcrLanguage>): String {
            var latin = 0
            var kannada = 0
            var arabicScript = 0
            var urduSpecific = 0
            for (ch in text) {
                when {
                    ch in 'A'..'Z' || ch in 'a'..'z' -> latin++
                    ch.code in 0x0C80..0x0CFF && ch.isLetter() -> kannada++
                    ch in URDU_SPECIFIC_CHARS -> { urduSpecific++; arabicScript++ }
                    isNonLatinLetter(ch) -> arabicScript++
                }
            }
            val total = latin + kannada + arabicScript
            if (total == 0) {
                return fallbackLangs.ifEmpty { setOf(OcrLanguage.ENGLISH) }.joinToString(",") { it.code }
            }
            val detected = linkedSetOf<OcrLanguage>()
            if (latin >= 4 && latin.toFloat() / total >= 0.20f) detected += OcrLanguage.ENGLISH
            if (kannada >= 4 && kannada.toFloat() / total >= 0.20f) detected += OcrLanguage.KANNADA
            if (arabicScript >= 4 && arabicScript.toFloat() / total >= 0.20f) {
                detected += if (urduSpecific > 0 || (OcrLanguage.URDU in fallbackLangs && OcrLanguage.ARABIC !in fallbackLangs)) {
                    OcrLanguage.URDU
                } else {
                    OcrLanguage.ARABIC
                }
            }
            if (detected.isEmpty()) {
                detected += when {
                    latin >= arabicScript && latin >= kannada -> OcrLanguage.ENGLISH
                    kannada >= arabicScript -> OcrLanguage.KANNADA
                    urduSpecific > 0 -> OcrLanguage.URDU
                    else -> OcrLanguage.ARABIC
                }
            }
            return detected.joinToString(",") { it.code }
        }
    }
}
