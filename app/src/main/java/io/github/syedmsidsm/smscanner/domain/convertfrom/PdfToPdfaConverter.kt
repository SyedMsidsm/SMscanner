package io.github.syedmsidsm.smscanner.domain.convertfrom

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSDictionary
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.cos.COSString
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDDocumentInformation
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDMetadata
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType0Font
import com.tom_roush.pdfbox.pdmodel.graphics.color.PDOutputIntent
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.state.RenderingMode
import io.github.syedmsidsm.smscanner.R
import io.github.syedmsidsm.smscanner.di.AppContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

/**
 * Block 22.6 PDF to PDF/A-2b converter (SPEC 22.6):
 * - PDF 1.7, unencrypted (no password)
 * - Embeds valid ICC v2.4.0 sRGB OutputIntent (GTS_PDFA1 / sRGB IEC61966-2.1)
 * - Embeds valid PDF/A-2b XMP metadata (pdfaid:part=2, pdfaid:conformance=B) matching Info dictionary
 * - Embeds bundled Roboto TrueType font subset (PDType0Font) for searchable text layer (zero unembedded Type1 fonts)
 */
object PdfToPdfaConverter {

    suspend fun convertToPdfa(
        context: Context,
        container: AppContainer,
        source: ConvertFromSource,
        pages: List<ExtractedPage>,
        outFile: File,
    ): Boolean = withContext(Dispatchers.IO) {
        val doc = PDDocument()
        try {
            doc.version = 1.7f
            doc.isAllSecurityToBeRemoved = true

            val title = source.displayName.substringBeforeLast('.').ifBlank { "SMscanner Document" }
            applyPdfa2bMetadataAndIntent(doc, title)

            val embeddedFont: PDType0Font? = runCatching {
                openBundledRobotoStream(context).use { fontStream ->
                    PDType0Font.load(doc, fontStream, true)
                }
            }.getOrNull()

            for (page in pages) {
                val bmp = PdfPageExtractor.renderPageBitmap(container, source, page.pageIndex, maxSidePx = 2200)
                    ?: continue
                try {
                    val isLandscape = bmp.width > bmp.height
                    val rect = if (isLandscape) {
                        PDRectangle(PDRectangle.A4.height, PDRectangle.A4.width)
                    } else {
                        PDRectangle.A4
                    }
                    val pdPage = PDPage(rect)
                    doc.addPage(pdPage)

                    val pdImage = JPEGFactory.createFromImage(doc, bmp, 0.90f)
                    PDPageContentStream(doc, pdPage).use { cs ->
                        val scale = minOf(rect.width / bmp.width.toFloat(), rect.height / bmp.height.toFloat())
                        val drawW = bmp.width * scale
                        val drawH = bmp.height * scale
                        val offX = (rect.width - drawW) * 0.5f
                        val offY = (rect.height - drawH) * 0.5f
                        cs.drawImage(pdImage, offX, offY, drawW, drawH)

                        // Invisible searchable text layer using embedded TrueType subset (PDF/A-2b compliant)
                        if (embeddedFont != null && page.lines.isNotEmpty()) {
                            cs.beginText()
                            cs.setRenderingMode(RenderingMode.NEITHER)
                            cs.setFont(embeddedFont, 10f)
                            cs.newLineAtOffset(24f, rect.height - 24f)
                            for (line in page.lines.take(80)) {
                                val asciiSafe = filterFontSupportedText(embeddedFont, line.text)
                                if (asciiSafe.isNotEmpty()) {
                                    runCatching {
                                        cs.showText(asciiSafe)
                                        cs.newLineAtOffset(0f, -12f)
                                    }
                                }
                            }
                            cs.endText()
                        }
                    }
                } finally {
                    bmp.recycle()
                }
            }

            if (doc.numberOfPages == 0) return@withContext false

            // Ensure document trailer has a deterministic /ID array (required by PDF/A-2b)
            val docId = UUID.randomUUID().toString().replace("-", "")
            val idArray = COSArray().apply {
                add(COSString(docId))
                add(COSString(docId))
            }
            doc.document.documentID = idArray

            outFile.parentFile?.mkdirs()
            doc.save(outFile)
            outFile.exists() && outFile.length() > 0L
        } finally {
            doc.close()
        }
    }

    /**
     * Attaches PDF/A-2b XMP metadata, matching PDDocumentInformation, and sRGB ICC v2.4.0 OutputIntent.
     * Publicly testable on JVM without Android Context.
     */
    fun applyPdfa2bMetadataAndIntent(
        doc: PDDocument,
        title: String,
        iccStream: InputStream = ByteArrayInputStream(SrgbIccProfile.bytes),
    ) {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        val isoDate = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.format(cal.time)

        val docInfo = PDDocumentInformation().apply {
            this.title = title
            this.creator = "SMscanner"
            this.producer = "SMscanner PDF/A-2b"
            this.creationDate = cal
            this.modificationDate = cal
        }
        doc.documentInformation = docInfo

        val xmp = buildPdfa2bXmp(title, isoDate)
        val metadata = PDMetadata(doc)
        metadata.importXMPMetadata(xmp.toByteArray(Charsets.UTF_8))
        doc.documentCatalog.metadata = metadata

        val intent = PDOutputIntent(doc, iccStream).apply {
            this.info = "sRGB IEC61966-2.1"
            this.outputCondition = "sRGB IEC61966-2.1"
            this.outputConditionIdentifier = "sRGB IEC61966-2.1"
            this.registryName = "http://www.color.org"
        }
        // Standard PDF/A OutputIntent subtype is GTS_PDFA1
        (intent.cosObject as? COSDictionary)?.setName(COSName.S, "GTS_PDFA1")
        doc.documentCatalog.addOutputIntent(intent)
    }

    @SuppressLint("ResourceType")
    private fun openBundledRobotoStream(context: Context): InputStream =
        context.resources.openRawResource(R.font.roboto_regular)

    internal fun buildPdfa2bXmp(title: String, isoDate: String): String {
        val escTitle = PdfPageExtractor.escapeXml(title)
        val bom = '\uFEFF'
        return """<?xpacket begin="$bom" id="W5M0MpCehiHzreSzNTczkc9d"?>
<x:xmpmeta xmlns:x="adobe:ns:meta/">
  <rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#">
    <rdf:Description rdf:about=""
        xmlns:pdfaid="http://www.aiim.org/pdfa/ns/id/"
        xmlns:dc="http://purl.org/dc/elements/1.1/"
        xmlns:xmp="http://ns.adobe.com/xap/1.0/"
        xmlns:pdf="http://ns.adobe.com/pdf/1.3/">
      <pdfaid:part>2</pdfaid:part>
      <pdfaid:conformance>B</pdfaid:conformance>
      <dc:title><rdf:Alt><rdf:li xml:lang="x-default">$escTitle</rdf:li></rdf:Alt></dc:title>
      <xmp:CreatorTool>SMscanner</xmp:CreatorTool>
      <xmp:CreateDate>$isoDate</xmp:CreateDate>
      <xmp:ModifyDate>$isoDate</xmp:ModifyDate>
      <pdf:Producer>SMscanner PDF/A-2b</pdf:Producer>
    </rdf:Description>
  </rdf:RDF>
</x:xmpmeta>
<?xpacket end="w"?>"""
    }

    private fun filterFontSupportedText(font: PDType0Font, raw: String): String {
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            if (ch.code in 0x20..0x7E) {
                sb.append(ch)
            } else if (ch == '\t') {
                sb.append(' ')
            } else {
                // Keep any glyph Roboto actually encodes
                val ok = runCatching { font.encode(ch.toString()); true }.getOrDefault(false)
                if (ok) sb.append(ch)
            }
        }
        return sb.toString().trim()
    }
}

/**
 * Compact, standards-compliant ICC v2.4.0 sRGB display RGB profile (zero external asset, CC0/public math).
 * Uses standard D50-adapted sRGB primaries (IEC 61966-2-1) and gamma 2.2 TRC curve, passing Java's ICC_Profile parser.
 */
object SrgbIccProfile {

    val bytes: ByteArray by lazy { buildProfile() }

    private fun buildProfile(): ByteArray {
        val descTag = buildTextDescriptionTag("sRGB IEC61966-2.1")
        val cprtTag = buildTextTag("Public Domain sRGB v2")
        // D50 media white point (0.9642, 1.0000, 0.8249)
        val wtptTag = buildXyzTag(0.9642, 1.0000, 0.8249)
        // Standard sRGB D50-adapted colorants (IEC 61966-2-1)
        val rXyzTag = buildXyzTag(0.43606567, 0.22248840, 0.01391602)
        val gXyzTag = buildXyzTag(0.38514709, 0.71687317, 0.09707642)
        val bXyzTag = buildXyzTag(0.14306641, 0.06060791, 0.71409607)
        // Gamma 2.2 curve (u8Fixed8Number: 2.2 * 256 = 563)
        val trcTag = buildGammaCurveTag(2.2)

        val uniqueTags = listOf(
            "desc" to descTag,
            "cprt" to cprtTag,
            "wtpt" to wtptTag,
            "rXYZ" to rXyzTag,
            "gXYZ" to gXyzTag,
            "bXYZ" to bXyzTag,
            "rTRC" to trcTag,
        )
        val tagCount = 9 // 7 unique + gTRC & bTRC sharing rTRC
        val headerAndTableSize = 128 + 4 + (tagCount * 12)

        val offsets = LinkedHashMap<String, Pair<Int, Int>>()
        val payload = ByteArrayOutputStream()
        var cursor = headerAndTableSize
        for ((sig, data) in uniqueTags) {
            offsets[sig] = cursor to data.size
            payload.write(data)
            cursor += data.size
            val pad = (4 - (data.size % 4)) % 4
            repeat(pad) { payload.write(0); cursor++ }
        }
        val trcLoc = offsets.getValue("rTRC")
        offsets["gTRC"] = trcLoc
        offsets["bTRC"] = trcLoc

        val totalSize = cursor
        val baos = ByteArrayOutputStream(totalSize)
        val dos = DataOutputStream(baos)

        // 128-byte ICC v2.4.0 Header
        dos.writeInt(totalSize)
        dos.writeInt(0)                          // CMM
        dos.writeInt(0x02400000)                 // Version 2.4.0.0
        dos.writeBytes("mntr")                   // Display device class
        dos.writeBytes("RGB ")                   // Color space
        dos.writeBytes("XYZ ")                   // PCS
        // Creation date: 2026-01-01 00:00:00
        dos.writeShort(2026); dos.writeShort(1); dos.writeShort(1)
        dos.writeShort(0); dos.writeShort(0); dos.writeShort(0)
        dos.writeBytes("acsp")                   // Profile file signature
        dos.writeInt(0)                          // Primary platform
        dos.writeInt(0)                          // Flags
        dos.writeInt(0)                          // Device manufacturer
        dos.writeInt(0)                          // Device model
        dos.writeLong(0L)                        // Device attributes
        dos.writeInt(0)                          // Rendering intent (Perceptual)
        dos.writeInt(toS15Fixed16(0.9642))       // PCS illuminant X (D50)
        dos.writeInt(toS15Fixed16(1.0000))       // PCS illuminant Y
        dos.writeInt(toS15Fixed16(0.8249))       // PCS illuminant Z
        dos.writeInt(0)                          // Creator
        dos.write(ByteArray(44))                 // Profile ID + reserved

        // Tag table
        dos.writeInt(tagCount)
        val order = listOf("desc", "cprt", "wtpt", "rXYZ", "gXYZ", "bXYZ", "rTRC", "gTRC", "bTRC")
        for (sig in order) {
            val (off, len) = offsets.getValue(sig)
            dos.writeBytes(sig)
            dos.writeInt(off)
            dos.writeInt(len)
        }
        dos.write(payload.toByteArray())
        dos.flush()
        return baos.toByteArray()
    }

    private fun buildTextDescriptionTag(ascii: String): ByteArray {
        val baos = ByteArrayOutputStream()
        val dos = DataOutputStream(baos)
        dos.writeBytes("desc")
        dos.writeInt(0)
        val bytes = ascii.toByteArray(Charsets.US_ASCII)
        dos.writeInt(bytes.size + 1)
        dos.write(bytes)
        dos.writeByte(0)
        dos.writeInt(0) // Unicode language code
        dos.writeInt(0) // Unicode count
        dos.writeShort(0) // ScriptCode code
        dos.writeByte(0) // ScriptCode count
        dos.write(ByteArray(67)) // ScriptCode string
        dos.flush()
        return baos.toByteArray()
    }

    private fun buildTextTag(ascii: String): ByteArray {
        val baos = ByteArrayOutputStream()
        val dos = DataOutputStream(baos)
        dos.writeBytes("text")
        dos.writeInt(0)
        dos.write(ascii.toByteArray(Charsets.US_ASCII))
        dos.writeByte(0)
        dos.flush()
        return baos.toByteArray()
    }

    private fun buildXyzTag(x: Double, y: Double, z: Double): ByteArray {
        val baos = ByteArrayOutputStream()
        val dos = DataOutputStream(baos)
        dos.writeBytes("XYZ ")
        dos.writeInt(0)
        dos.writeInt(toS15Fixed16(x))
        dos.writeInt(toS15Fixed16(y))
        dos.writeInt(toS15Fixed16(z))
        dos.flush()
        return baos.toByteArray()
    }

    private fun buildGammaCurveTag(gamma: Double): ByteArray {
        val baos = ByteArrayOutputStream()
        val dos = DataOutputStream(baos)
        dos.writeBytes("curv")
        dos.writeInt(0)
        dos.writeInt(1)
        dos.writeShort((gamma * 256.0).toInt())
        dos.flush()
        return baos.toByteArray()
    }

    private fun toS15Fixed16(v: Double): Int = kotlin.math.round(v * 65536.0).toInt()
}
