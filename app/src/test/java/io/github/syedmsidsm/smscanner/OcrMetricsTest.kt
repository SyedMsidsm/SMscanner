package io.github.syedmsidsm.smscanner

import io.github.syedmsidsm.smscanner.domain.ocr.OcrMetrics
import org.junit.Assert.assertEquals
import org.junit.Test

class OcrMetricsTest {

    @Test
    fun identicalTextHasZeroError() {
        val s = OcrMetrics.score("Hello world 123", "Hello world 123")
        assertEquals(0.0, s.cer, 1e-9)
        assertEquals(0.0, s.wer, 1e-9)
    }

    @Test
    fun oneWrongLetterIn100GivesOnePercentCer() {
        val ref = "a".repeat(100)
        val hyp = "a".repeat(99) + "b"
        val s = OcrMetrics.score(ref, hyp)
        assertEquals(0.01, s.cer, 1e-9)
        assertEquals(1.0, s.wer, 1e-9)
    }

    @Test
    fun oneWrongWordInFourGives25PercentWer() {
        val s = OcrMetrics.score("one two three four", "one two tree four")
        assertEquals(0.25, s.wer, 1e-9)
    }

    @Test
    fun arabicAndUrduVariantsFoldEqually() {
        // Alef with hamza, tashkeel, Arabic-Indic digits, Urdu yeh/kaf fold cleanly
        val ref = "فاتورة الكهرباء ٥٥٣٠"
        val hyp = "فاتوره الكهرباء 5530"
        val s = OcrMetrics.score(ref, hyp)
        assertEquals(0.0, s.cer, 1e-9)
        assertEquals(0.0, s.wer, 1e-9)
    }

    @Test
    fun whitespaceDifferencesAreCollapsed() {
        val s = OcrMetrics.score("line one\n\nline   two", "line one line two")
        assertEquals(0.0, s.cer, 1e-9)
        assertEquals(0.0, s.wer, 1e-9)
    }
}
