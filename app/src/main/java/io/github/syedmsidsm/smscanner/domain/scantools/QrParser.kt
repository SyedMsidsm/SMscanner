package io.github.syedmsidsm.smscanner.domain.scantools

import java.util.Locale

/**
 * Safe QR code content parser (SPEC Block 19.2 & 17.14).
 * Security invariant: ONLY http://, https://, and www. become Link; dangerous schemes
 * (javascript:, intent:, file:, content:) are always classified as PlainText.
 */
object QrParser {

    enum class Kind {
        LINK,
        WIFI,
        PHONE,
        EMAIL,
        SMS,
        LOCATION,
        CONTACT,
        TEXT,
    }

    sealed class ParsedQr(val kind: Kind, val raw: String, val summary: String) {
        class Link(raw: String, val url: String) : ParsedQr(Kind.LINK, raw, url)
        class Wifi(
            raw: String,
            val ssid: String,
            val password: String,
            val security: String,
            val hidden: Boolean,
        ) : ParsedQr(Kind.WIFI, raw, ssid.ifBlank { raw })
        class Phone(raw: String, val number: String) : ParsedQr(Kind.PHONE, raw, number)
        class Email(raw: String, val address: String, val subject: String = "", val body: String = "") :
            ParsedQr(Kind.EMAIL, raw, address)
        class Sms(raw: String, val number: String, val body: String = "") :
            ParsedQr(Kind.SMS, raw, number)
        class Location(raw: String, val lat: Double, val lon: Double) :
            ParsedQr(Kind.LOCATION, raw, "$lat, $lon")
        class Contact(
            raw: String,
            val name: String,
            val phone: String = "",
            val email: String = "",
        ) : ParsedQr(Kind.CONTACT, raw, name.ifBlank { raw })
        class PlainText(raw: String) : ParsedQr(Kind.TEXT, raw, raw)
    }

    fun parse(rawContent: String): ParsedQr {
        val raw = rawContent.trim()
        if (raw.isEmpty()) return ParsedQr.PlainText("")
        val lower = raw.lowercase(Locale.ROOT)

        // 1. Safe HTTP / HTTPS / www. links ONLY
        if (lower.startsWith("http://") || lower.startsWith("https://")) {
            return ParsedQr.Link(raw, raw)
        }
        if (lower.startsWith("www.") && !raw.contains(' ')) {
            return ParsedQr.Link(raw, "https://$raw")
        }

        // 2. Wi-Fi: WIFI:T:WPA;S:MyNet;P:secret;H:false;;
        if (lower.startsWith("wifi:")) {
            val fields = parseSemiFields(raw.substring(5))
            val ssid = fields["S"].orEmpty()
            val pwd = fields["P"].orEmpty()
            val sec = fields["T"].orEmpty().uppercase(Locale.ROOT).ifBlank { if (pwd.isNotEmpty()) "WPA" else "OPEN" }
            val hidden = fields["H"].equals("true", ignoreCase = true)
            if (ssid.isNotEmpty()) {
                return ParsedQr.Wifi(raw, ssid, pwd, sec, hidden)
            }
        }

        // 3. Phone: tel:+97312345678
        if (lower.startsWith("tel:")) {
            val num = raw.substring(4).trim()
            if (num.isNotEmpty()) return ParsedQr.Phone(raw, num)
        }

        // 4. Email: mailto:a@b.com or MATMSG:TO:...;SUB:...;BODY:...;;
        if (lower.startsWith("mailto:")) {
            val rest = raw.substring(7)
            val addr = rest.substringBefore('?').trim()
            if (addr.isNotEmpty()) return ParsedQr.Email(raw, addr)
        }
        if (lower.startsWith("matmsg:")) {
            val fields = parseSemiFields(raw.substring(7))
            val to = fields["TO"].orEmpty()
            if (to.isNotEmpty()) {
                return ParsedQr.Email(raw, to, fields["SUB"].orEmpty(), fields["BODY"].orEmpty())
            }
        }

        // 5. SMS: smsto:1234:hello or sms:1234
        if (lower.startsWith("smsto:") || lower.startsWith("sms:")) {
            val rest = raw.substringAfter(':')
            val num = rest.substringBefore(':').trim()
            val body = rest.substringAfter(':', "").trim()
            if (num.isNotEmpty()) return ParsedQr.Sms(raw, num, body)
        }

        // 6. Location: geo:26.2235,50.5876
        if (lower.startsWith("geo:")) {
            val coords = raw.substring(4).substringBefore('?').split(',')
            if (coords.size >= 2) {
                val lat = coords[0].trim().toDoubleOrNull()
                val lon = coords[1].trim().toDoubleOrNull()
                if (lat != null && lon != null) return ParsedQr.Location(raw, lat, lon)
            }
        }

        // 7. Contact: BEGIN:VCARD or MECARD:
        if (lower.startsWith("begin:vcard")) {
            var name = ""
            var phone = ""
            var email = ""
            for (line in raw.lines()) {
                val up = line.uppercase(Locale.ROOT)
                when {
                    up.startsWith("FN:") -> name = line.substringAfter(':').trim()
                    up.startsWith("N:") && name.isEmpty() -> name = line.substringAfter(':').replace(';', ' ').trim()
                    up.startsWith("TEL") && phone.isEmpty() -> phone = line.substringAfter(':').trim()
                    up.startsWith("EMAIL") && email.isEmpty() -> email = line.substringAfter(':').trim()
                }
            }
            return ParsedQr.Contact(raw, name, phone, email)
        }
        if (lower.startsWith("mecard:")) {
            val fields = parseSemiFields(raw.substring(7))
            val name = fields["N"].orEmpty().replace(',', ' ').trim()
            return ParsedQr.Contact(raw, name, fields["TEL"].orEmpty(), fields["EMAIL"].orEmpty())
        }

        return ParsedQr.PlainText(raw)
    }

    private fun parseSemiFields(body: String): Map<String, String> {
        val map = LinkedHashMap<String, String>()
        var i = 0
        while (i < body.length) {
            val colon = body.indexOf(':', i)
            if (colon < 0) break
            val key = body.substring(i, colon).trim().uppercase(Locale.ROOT)
            val sb = StringBuilder()
            var j = colon + 1
            while (j < body.length) {
                val ch = body[j]
                if (ch == '\\' && j + 1 < body.length) {
                    sb.append(body[j + 1])
                    j += 2
                } else if (ch == ';') {
                    j++
                    break
                } else {
                    sb.append(ch)
                    j++
                }
            }
            if (key.isNotEmpty()) map[key] = sb.toString()
            i = j
        }
        return map
    }
}
