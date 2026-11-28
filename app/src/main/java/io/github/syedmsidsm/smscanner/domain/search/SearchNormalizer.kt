package io.github.syedmsidsm.smscanner.domain.search

/**
 * Ported from docs/reference/old-app/code/SearchNormalizer.kt (SPEC Block 8 step 4).
 * Normalizes Arabic/Urdu letter variants, diacritics (tashkeel/tatweel), and Arabic-Indic/Persian digits
 * so FTS4 search finds words regardless of spelling variants or digit form.
 */
object SearchNormalizer {

    private val TASHKEEL_REGEX = Regex("[\\u064B-\\u0652\\u0670\\u0640]")
    private val PUNCTUATION_STRIP_REGEX = Regex("[\"*():^\\-]")

    fun normalize(text: String): String {
        if (text.isEmpty()) return text

        var result = text.lowercase()

        // Remove Arabic tashkeel (diacritics) and tatweel
        result = result.replace(TASHKEEL_REGEX, "")

        val sb = StringBuilder(result.length)
        for (ch in result) {
            when (ch) {
                // Alef variants -> bare alef (ا)
                '\u0622', '\u0623', '\u0625', '\u0671' -> sb.append('\u0627')
                // Alif Maqsurah / Urdu Yeh -> Yaa (ي)
                '\u0649', '\u06CC', '\u06D2' -> sb.append('\u064A')
                // Taa Marbuta / Urdu Heh Goal -> Haa (ه)
                '\u0629', '\u06C1' -> sb.append('\u0647')
                // Urdu Kaf -> Arabic Kaf (ك)
                '\u06A9' -> sb.append('\u0643')
                // Waw with Hamza -> Waw (و)
                '\u0624' -> sb.append('\u0648')
                // Yaa with Hamza -> Yaa (ي)
                '\u0626' -> sb.append('\u064A')
                // Arabic-Indic digits ٠-٩ -> 0-9
                in '\u0660'..'\u0669' -> sb.append(('0'.code + (ch.code - 0x0660)).toChar())
                // Eastern Arabic-Indic / Persian digits ۰-۹ -> 0-9
                in '\u06F0'..'\u06F9' -> sb.append(('0'.code + (ch.code - 0x06F0)).toChar())
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    /**
     * Builds an FTS4 MATCH query: normalizes, splits on whitespace, strips FTS operators,
     * and wraps each token as "token"* (AND prefix match).
     */
    fun buildFtsQuery(rawQuery: String): String {
        val normalized = normalize(rawQuery)
        val tokens = normalized.split(Regex("\\s+"))
            .map { it.replace(PUNCTUATION_STRIP_REGEX, "").trim() }
            .filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return ""
        return tokens.joinToString(" ") { "\"$it\"*" }
    }
}
