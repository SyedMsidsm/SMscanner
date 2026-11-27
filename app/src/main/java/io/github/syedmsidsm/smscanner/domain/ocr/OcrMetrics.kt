package io.github.syedmsidsm.smscanner.domain.ocr

import io.github.syedmsidsm.smscanner.domain.search.SearchNormalizer

data class OcrScore(
    val cer: Double,
    val wer: Double,
    val referenceChars: Int,
    val referenceWords: Int,
)

/**
 * Pure CER (Character Error Rate) and WER (Word Error Rate) scoring with NFC + Arabic/Urdu folding
 * (SPEC Block 1 step 3).
 */
object OcrMetrics {

    private val WHITESPACE_REGEX = Regex("\\s+")

    fun normalizeForScoring(text: String): String =
        SearchNormalizer.normalize(text).trim().replace(WHITESPACE_REGEX, " ")

    fun score(reference: String, hypothesis: String): OcrScore {
        val refNorm = normalizeForScoring(reference)
        val hypNorm = normalizeForScoring(hypothesis)

        val refChars = refNorm.toList()
        val hypChars = hypNorm.toList()
        val cer = if (refChars.isEmpty()) {
            if (hypChars.isEmpty()) 0.0 else 1.0
        } else {
            levenshtein(refChars, hypChars).toDouble() / refChars.size.toDouble()
        }

        val refWords = if (refNorm.isEmpty()) emptyList() else refNorm.split(" ")
        val hypWords = if (hypNorm.isEmpty()) emptyList() else hypNorm.split(" ")
        val wer = if (refWords.isEmpty()) {
            if (hypWords.isEmpty()) 0.0 else 1.0
        } else {
            levenshtein(refWords, hypWords).toDouble() / refWords.size.toDouble()
        }

        return OcrScore(
            cer = cer,
            wer = wer,
            referenceChars = refChars.size,
            referenceWords = refWords.size,
        )
    }

    fun <T> levenshtein(a: List<T>, b: List<T>): Int {
        if (a.isEmpty()) return b.size
        if (b.isEmpty()) return a.size
        var prev = IntArray(b.size + 1) { it }
        var curr = IntArray(b.size + 1)
        for (i in 1..a.size) {
            curr[0] = i
            val ai = a[i - 1]
            for (j in 1..b.size) {
                val cost = if (ai == b[j - 1]) 0 else 1
                curr[j] = minOf(
                    prev[j] + 1,
                    curr[j - 1] + 1,
                    prev[j - 1] + cost,
                )
            }
            val tmp = prev
            prev = curr
            curr = tmp
        }
        return prev[b.size]
    }
}
