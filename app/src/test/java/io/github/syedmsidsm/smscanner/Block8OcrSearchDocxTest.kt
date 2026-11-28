package io.github.syedmsidsm.smscanner

import io.github.syedmsidsm.smscanner.domain.ocr.ReadingOrderFormatter
import io.github.syedmsidsm.smscanner.domain.ocr.StoredOcrWord
import io.github.syedmsidsm.smscanner.domain.office.DocxExporter
import io.github.syedmsidsm.smscanner.domain.search.SearchNormalizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

class Block8OcrSearchDocxTest {

    @Test
    fun searchNormalizer_normalizes_arabic_urdu_variants_and_digits() {
        assertEquals("احمد", SearchNormalizer.normalize("أَحْمَد"))
        assertEquals("فاتوره 5530", SearchNormalizer.normalize("فاتورة ٥٥٣٠"))
        assertEquals("كراچي 2026", SearchNormalizer.normalize("کراچی ۲۰۲۶"))
        assertEquals("\"bill\"* \"5530\"*", SearchNormalizer.buildFtsQuery("Bill ٥٥٣٠"))
    }

    @Test
    fun readingOrderFormatter_orders_ltr_rtl_and_suggests_top_heading() {
        val ltrWords = listOf(
            StoredOcrWord("Stationery", 220, 40, 400, 90, 0.95f),
            StoredOcrWord("Al", 40, 40, 100, 90, 0.95f),
            StoredOcrWord("Noor", 110, 40, 210, 90, 0.95f),
            StoredOcrWord("Total", 40, 400, 120, 425, 0.9f),
            StoredOcrWord("23.600", 130, 400, 220, 425, 0.9f),
        )
        assertEquals("Al Noor Stationery\nTotal 23.600", ReadingOrderFormatter.formatWords(ltrWords, joinBrokenLines = false))
        assertEquals("Al Noor Stationery", ReadingOrderFormatter.suggestNameFromPage(ltrWords, imageHeight = 1000))

        val rtlWords = listOf(
            StoredOcrWord("فاتورة", 300, 50, 420, 90, 0.9f),
            StoredOcrWord("ضريبية", 150, 50, 280, 90, 0.9f),
        )
        assertTrue(ReadingOrderFormatter.isRtlText("فاتورة ضريبية"))
        assertFalse(ReadingOrderFormatter.isRtlText("Tax Invoice 2026"))
        assertEquals("فاتورة ضريبية", ReadingOrderFormatter.formatWords(rtlWords, joinBrokenLines = false))
    }

    @Test
    fun docxExporter_writes_valid_ooxml_with_bidi_and_page_break() {
        val baos = ByteArrayOutputStream()
        DocxExporter.writeDocx(
            listOf("Invoice 2026\nTotal: 100", "فاتورة ضريبية ٥٥٣٠"),
            baos,
        )
        val entries = mutableMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(baos.toByteArray())).use { zis ->
            var e = zis.nextEntry
            while (e != null) {
                entries[e.name] = zis.readBytes().toString(Charsets.UTF_8)
                e = zis.nextEntry
            }
        }
        assertTrue(entries.containsKey("[Content_Types].xml"))
        assertTrue(entries.containsKey("_rels/.rels"))
        val xml = entries["word/document.xml"]!!
        assertTrue(xml.contains("Invoice 2026"))
        assertTrue(xml.contains("<w:br w:type=\"page\"/>"))
        assertTrue(xml.contains("<w:bidi/>"))
        assertTrue(xml.contains("فاتورة ضريبية ٥٥٣٠"))
    }

    @Test
    fun readingOrderFormatter_sorts_blocks_top_to_bottom_and_drops_noise() {
        val blocks = listOf(
            ReadingOrderFormatter.PositionedBlock("theM", 268, 694, 327, 709, 0.32f),
            ReadingOrderFormatter.PositionedBlock("Bottom Footer", 90, 1600, 400, 1640, 0.90f),
            ReadingOrderFormatter.PositionedBlock("THE NEW STANDARD OF CARE", 180, 200, 1000, 265, 0.85f),
            ReadingOrderFormatter.PositionedBlock("F", 100, 1500, 115, 1520, 0.55f),
            ReadingOrderFormatter.PositionedBlock("Middle Section", 100, 600, 500, 660, 0.88f),
        )
        val out = ReadingOrderFormatter.formatBlocksInReadingOrder(blocks)
        assertEquals(
            "THE NEW STANDARD OF CARE\n\nMiddle Section\n\nBottom Footer",
            out,
        )
    }
}
