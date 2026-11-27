package io.github.syedmsidsm.smscanner.domain.search

import java.text.Normalizer

/**
 * Normalizes text for full-text search and OCR CER/WER comparison (SPEC 6.3, Block 1 step 3).
 * Ported from docs/reference/old-app/code/SearchNormalizer.kt with Unicode NFC and Urdu letter folding.
 */
object SearchNormalizer {

    private val TASHKEEL_REGEX = Regex("[\\u064B-\\u0652\\u0670\\u0640]")
    private val PUNCTUATION_STRIP_REGEX = Regex("[\"*():^\\-]")

    fun normalize(text: String): String {
        if (text.isEmpty()) return text

        val nfc = Normalizer.normalize(text, Normalizer.Form.NFC)
        val lowered = nfc.lowercase().replace(TASHKEEL_REGEX, "")

        val sb = StringBuilder(lowered.length)
        for (ch in lowered) {
            when (ch) {
                // Alef variants -> bare alef (ا)
                '\u0622', '\u0623', '\u0625', '\u0671' -> sb.append('\u0627')
                // Alif Maqsurah, Farsi Yeh, Urdu Yeh Barree, Yaa with Hamza -> Yaa (ي)
                '\u0649', '\u06CC', '\u06D2', '\u0626' -> sb.append('\u064A')
                // Taa Marbuta, Urdu Gol Heh / Doachashmee Heh -> Haa (ه)
                '\u0629', '\u06C1', '\u06BE' -> sb.append('\u0647')
                // Keheh (Urdu/Persian ک) -> Arabic Kaf (ك)
                '\u06A9' -> sb.append('\u0643')
                // Waw with Hamza -> Waw (و)
                '\u0624' -> sb.append('\u0648')
                // Arabic-Indic digits ٠-٩ -> 0-9
                in '\u0660'..'\u0669' -> sb.append(('0'.code + (ch.code - 0x0660)).toChar())
                // Eastern Arabic-Indic / Urdu digits ۰-۹ -> 0-9
                in '\u06F0'..'\u06F9' -> sb.append(('0'.code + (ch.code - 0x06F0)).toChar())
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun buildFtsQuery(rawQuery: String): String {
        val normalized = normalize(rawQuery)
        val tokens = normalized.split(Regex("\\s+"))
            .map { it.replace(PUNCTUATION_STRIP_REGEX, "").trim() }
            .filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return ""
        return tokens.joinToString(" ") { "\"$it\"*" }
    }
}
