package io.github.syedmsidsm.smscanner

import io.github.syedmsidsm.smscanner.domain.scantools.QrHistoryStore
import io.github.syedmsidsm.smscanner.domain.scantools.QrParser
import io.github.syedmsidsm.smscanner.domain.tools.ToolCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

/**
 * Unit tests for Block 19 Scan tools: QrParser link safety (only http/https/www.), Wi-Fi/Phone/Email/
 * SMS/Geo/Contact parsing, QrHistoryStore persistence, and Tools catalog search.
 */
class Block19ScanToolsTest {

    @Test
    fun qrParserAcceptsOnlySafeWebLinksAndBlocksDangerousSchemes() {
        val https = QrParser.parse("https://example.com/pay?a=1")
        assertTrue(https is QrParser.ParsedQr.Link)
        assertEquals("https://example.com/pay?a=1", (https as QrParser.ParsedQr.Link).url)

        val www = QrParser.parse("www.example.com/docs")
        assertTrue(www is QrParser.ParsedQr.Link)
        assertEquals("https://www.example.com/docs", (www as QrParser.ParsedQr.Link).url)

        // Security invariant: dangerous schemes stay PlainText
        assertTrue(QrParser.parse("javascript:alert(1)") is QrParser.ParsedQr.PlainText)
        assertTrue(QrParser.parse("intent://scan/#Intent;end") is QrParser.ParsedQr.PlainText)
        assertTrue(QrParser.parse("file:///etc/passwd") is QrParser.ParsedQr.PlainText)
    }

    @Test
    fun qrParserHandlesWifiPhoneEmailSmsGeoAndContact() {
        val wifi = QrParser.parse("WIFI:T:WPA2;S:AlNoor-Guest;P:pass\\;123;H:false;;")
        assertTrue(wifi is QrParser.ParsedQr.Wifi)
        wifi as QrParser.ParsedQr.Wifi
        assertEquals("AlNoor-Guest", wifi.ssid)
        assertEquals("pass;123", wifi.password)
        assertEquals("WPA2", wifi.security)

        val phone = QrParser.parse("tel:+97312345678")
        assertEquals("+97312345678", (phone as QrParser.ParsedQr.Phone).number)

        val email = QrParser.parse("mailto:info@example.com")
        assertEquals("info@example.com", (email as QrParser.ParsedQr.Email).address)

        val sms = QrParser.parse("smsto:1234:hello")
        assertEquals("1234", (sms as QrParser.ParsedQr.Sms).number)
        assertEquals("hello", sms.body)

        val geo = QrParser.parse("geo:26.2235,50.5876")
        assertEquals(26.2235, (geo as QrParser.ParsedQr.Location).lat, 0.0001)

        val vcard = QrParser.parse("BEGIN:VCARD\nFN:Ahmed Ali\nTEL:+97311112222\nEND:VCARD")
        assertEquals("Ahmed Ali", (vcard as QrParser.ParsedQr.Contact).name)
        assertEquals("+97311112222", vcard.phone)
    }

    @Test
    fun qrHistoryStorePersistsNewestFirstAndDeletesCleanly() {
        val dir = Files.createTempDirectory("qr_hist_test").toFile()
        try {
            val store = QrHistoryStore(dir)
            val e1 = store.record("https://one.test", "camera", 1000L)
            val e2 = store.record("WIFI:T:WPA;S:Net;P:pw;;", "from a picture", 2000L)
            assertEquals(listOf(e2.id, e1.id), store.list().map { it.id })

            store.delete(e2.id)
            assertEquals(listOf(e1.id), store.list().map { it.id })

            store.clearAll()
            assertTrue(store.list().isEmpty())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun toolCatalogIncludesAllFiveScanTools() {
        assertEquals(listOf(ToolCatalog.ToolId.QR_CODE), ToolCatalog.search("barcode").map { it.id })
        assertEquals(listOf(ToolCatalog.ToolId.ID_CARD), ToolCatalog.search("passport").map { it.id })
        assertEquals(listOf(ToolCatalog.ToolId.BOOK), ToolCatalog.search("open book").map { it.id })
        assertEquals(
            listOf(ToolCatalog.ToolId.TO_TEXT, ToolCatalog.ToolId.MAKE_SEARCHABLE),
            ToolCatalog.search("ocr").map { it.id },
        )
        assertEquals(listOf(ToolCatalog.ToolId.COLLAGE), ToolCatalog.search("collage").map { it.id })
    }
}
