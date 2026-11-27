package io.github.syedmsidsm.smscanner

import io.github.syedmsidsm.smscanner.data.settings.OcrLanguage
import io.github.syedmsidsm.smscanner.domain.ocr.BenchmarkRow
import io.github.syedmsidsm.smscanner.domain.ocr.BenchmarkRunner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BenchmarkRunnerTest {

    @Test
    fun infersLanguagesFromSheetNames() {
        assertEquals(setOf(OcrLanguage.ENGLISH), BenchmarkRunner.inferLanguages("en_01_plain_12pt"))
        assertEquals(setOf(OcrLanguage.ARABIC), BenchmarkRunner.inferLanguages("ar_02_small_9pt"))
        assertEquals(setOf(OcrLanguage.URDU), BenchmarkRunner.inferLanguages("ur_01_plain_12pt"))
        assertEquals(setOf(OcrLanguage.KANNADA), BenchmarkRunner.inferLanguages("kn_04_receipt"))
        assertEquals(
            setOf(OcrLanguage.ARABIC, OcrLanguage.ENGLISH),
            BenchmarkRunner.inferLanguages("ar_05_mixed_en"),
        )
        assertEquals(
            setOf(OcrLanguage.KANNADA, OcrLanguage.ENGLISH),
            BenchmarkRunner.inferLanguages("kn_05_mixed_en"),
        )
    }

    @Test
    fun exportsCsvWithHeaderAndFormattedValues() {
        val csv = BenchmarkRunner.toCsv(
            listOf(
                BenchmarkRow(
                    engineId = "tess_fast",
                    pageName = "en_01_plain_12pt",
                    languages = "en",
                    cer = 0.0125,
                    wer = 0.05,
                    seconds = 0.28,
                    peakMemoryMb = 11.4,
                    status = "OK",
                ),
            ),
        )
        assertTrue(csv.startsWith("engine,page,languages,cer_pct,wer_pct,seconds,peak_mem_mb,status"))
        assertTrue(csv.contains("tess_fast,en_01_plain_12pt,en,1.25,5.00,0.28,11.4,OK"))
    }
}
