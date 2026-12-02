package io.github.syedmsidsm.smscanner.domain.convertfrom

import android.graphics.Bitmap
import io.github.syedmsidsm.smscanner.di.AppContainer
import io.github.syedmsidsm.smscanner.domain.ocr.ReadingOrderFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Block 22.5 PDF to PowerPoint (.pptx) converter written purely on java.util.zip (zero Apache POI):
 * Strictly ECMA-376 compliant OOXML (3-entry theme format scheme, slideMaster txStyles, clrMapOvr,
 * presProps/viewProps/tableStyles, core/app docProps) so it opens cleanly in Microsoft PowerPoint,
 * Google Slides, LibreOffice Impress, and Samsung/WPS Office.
 */
object PdfToPptxConverter {

    enum class SlideAspect(val cxEmu: Long, val cyEmu: Long) {
        WIDESCREEN_16_9(12_192_000L, 6_858_000L), // 13.333 x 7.5 in
        STANDARD_4_3(9_144_000L, 6_858_000L),     // 10.0 x 7.5 in
    }

    data class SlideInput(
        val imageBytes: ByteArray,
        val imageWidthPx: Int,
        val imageHeightPx: Int,
        val textLines: List<String>,
    )

    suspend fun convertToPptx(
        container: AppContainer,
        source: ConvertFromSource,
        pages: List<ExtractedPage>,
        aspect: SlideAspect,
        addTextBoxes: Boolean,
        output: OutputStream,
    ) = withContext(Dispatchers.IO) {
        val slides = ArrayList<SlideInput>(pages.size)
        for (page in pages) {
            val bmp = PdfPageExtractor.renderPageBitmap(container, source, page.pageIndex, maxSidePx = 1920)
            val (bytes, dims) = if (bmp != null) {
                try {
                    val baos = ByteArrayOutputStream()
                    bmp.compress(Bitmap.CompressFormat.JPEG, 86, baos)
                    baos.toByteArray() to (bmp.width to bmp.height)
                } finally {
                    bmp.recycle()
                }
            } else {
                ByteArray(0) to (1920 to 1080)
            }
            val lines = if (addTextBoxes) {
                page.lines.map { it.text }.filter { it.isNotBlank() }.ifEmpty {
                    page.plainText.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
                }
            } else {
                emptyList()
            }
            slides.add(SlideInput(bytes, dims.first, dims.second, lines))
        }
        writePptx(slides, aspect, addTextBoxes, output)
    }

    /** Pure-Kotlin ECMA-376 strict PPTX writer (unit-testable without Android Context). */
    fun writePptx(
        slides: List<SlideInput>,
        aspect: SlideAspect,
        addTextBoxes: Boolean,
        output: OutputStream,
    ) {
        val safeSlides = slides.ifEmpty { listOf(SlideInput(ByteArray(0), 1920, 1080, emptyList())) }
        val hasAnyImage = safeSlides.any { it.imageBytes.isNotEmpty() }

        ZipOutputStream(output).use { zip ->
            addText(zip, "[Content_Types].xml", buildContentTypes(safeSlides.size, hasAnyImage))
            addText(zip, "_rels/.rels", ROOT_RELS)
            addText(zip, "docProps/core.xml", CORE_PROPS_XML)
            addText(zip, "docProps/app.xml", buildAppPropsXml(safeSlides.size))
            addText(zip, "ppt/presentation.xml", buildPresentationXml(safeSlides.size, aspect))
            addText(zip, "ppt/_rels/presentation.xml.rels", buildPresentationRels(safeSlides.size))
            addText(zip, "ppt/presProps.xml", PRES_PROPS_XML)
            addText(zip, "ppt/viewProps.xml", VIEW_PROPS_XML)
            addText(zip, "ppt/tableStyles.xml", TABLE_STYLES_XML)
            addText(zip, "ppt/slideMasters/slideMaster1.xml", SLIDE_MASTER_XML)
            addText(zip, "ppt/slideMasters/_rels/slideMaster1.xml.rels", SLIDE_MASTER_RELS)
            addText(zip, "ppt/slideLayouts/slideLayout1.xml", SLIDE_LAYOUT_XML)
            addText(zip, "ppt/slideLayouts/_rels/slideLayout1.xml.rels", SLIDE_LAYOUT_RELS)
            addText(zip, "ppt/theme/theme1.xml", THEME_XML)

            safeSlides.forEachIndexed { idx, slide ->
                val num = idx + 1
                val hasImg = slide.imageBytes.isNotEmpty()
                addText(zip, "ppt/slides/slide$num.xml", buildSlideXml(slide, aspect, addTextBoxes, hasImg))
                addText(zip, "ppt/slides/_rels/slide$num.xml.rels", buildSlideRels(num, hasImg))
                if (hasImg) {
                    zip.putNextEntry(ZipEntry("ppt/media/image$num.jpeg"))
                    zip.write(slide.imageBytes)
                    zip.closeEntry()
                }
            }
        }
    }

    private fun buildContentTypes(slideCount: Int, hasAnyImage: Boolean): String = buildString {
        append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
        append("<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">")
        append("<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>")
        append("<Default Extension=\"xml\" ContentType=\"application/xml\"/>")
        if (hasAnyImage) append("<Default Extension=\"jpeg\" ContentType=\"image/jpeg\"/>")
        append("<Override PartName=\"/docProps/core.xml\" ContentType=\"application/vnd.openxmlformats-package.core-properties+xml\"/>")
        append("<Override PartName=\"/docProps/app.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.extended-properties+xml\"/>")
        append("<Override PartName=\"/ppt/presentation.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.presentationml.presentation.main+xml\"/>")
        append("<Override PartName=\"/ppt/presProps.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.presentationml.presProps+xml\"/>")
        append("<Override PartName=\"/ppt/viewProps.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.presentationml.viewProps+xml\"/>")
        append("<Override PartName=\"/ppt/tableStyles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.presentationml.tableStyles+xml\"/>")
        append("<Override PartName=\"/ppt/slideMasters/slideMaster1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.presentationml.slideMaster+xml\"/>")
        append("<Override PartName=\"/ppt/slideLayouts/slideLayout1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.presentationml.slideLayout+xml\"/>")
        append("<Override PartName=\"/ppt/theme/theme1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.theme+xml\"/>")
        for (i in 1..slideCount) {
            append("<Override PartName=\"/ppt/slides/slide$i.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.presentationml.slide+xml\"/>")
        }
        append("</Types>")
    }

    private fun buildAppPropsXml(slideCount: Int): String =
        "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<Properties xmlns=\"http://schemas.openxmlformats.org/officeDocument/2006/extended-properties\" " +
            "xmlns:vt=\"http://schemas.openxmlformats.org/officeDocument/2006/docPropsVTypes\">" +
            "<Application>SMscanner</Application>" +
            "<Slides>$slideCount</Slides>" +
            "<Notes>0</Notes><HiddenSlides>0</HiddenSlides><MMClips>0</MMClips>" +
            "<ScaleCrop>false</ScaleCrop><LinksUpToDate>false</LinksUpToDate><SharedDoc>false</SharedDoc>" +
            "<HyperlinksChanged>false</HyperlinksChanged><AppVersion>16.0000</AppVersion></Properties>"

    private fun buildPresentationXml(slideCount: Int, aspect: SlideAspect): String = buildString {
        append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
        append("<p:presentation xmlns:a=\"http://schemas.openxmlformats.org/drawingml/2006/main\" ")
        append("xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\" ")
        append("xmlns:p=\"http://schemas.openxmlformats.org/presentationml/2006/main\" saveSubsetFonts=\"1\">")
        append("<p:sldMasterIdLst><p:sldMasterId id=\"2147483648\" r:id=\"rId1\"/></p:sldMasterIdLst>")
        append("<p:sldIdLst>")
        for (i in 1..slideCount) {
            append("<p:sldId id=\"${255 + i}\" r:id=\"rId${4 + i}\"/>")
        }
        append("</p:sldIdLst>")
        if (aspect == SlideAspect.STANDARD_4_3) {
            append("<p:sldSz cx=\"${aspect.cxEmu}\" cy=\"${aspect.cyEmu}\" type=\"screen4x3\"/>")
        } else {
            append("<p:sldSz cx=\"${aspect.cxEmu}\" cy=\"${aspect.cyEmu}\"/>")
        }
        append("<p:notesSz cx=\"6858000\" cy=\"9144000\"/>")
        append("<p:defaultTextStyle>")
        append("<a:defPPr><a:defRPr lang=\"en-US\"/></a:defPPr>")
        append("<a:lvl1pPr marL=\"0\" algn=\"l\" defTabSz=\"914400\" rtl=\"0\" eaLnBrk=\"1\" latinLnBrk=\"0\" hangingPunct=\"1\">")
        append("<a:defRPr sz=\"1800\" kern=\"1200\"><a:solidFill><a:schemeClr val=\"tx1\"/></a:solidFill>")
        append("<a:latin typeface=\"+mn-lt\"/><a:ea typeface=\"+mn-ea\"/><a:cs typeface=\"+mn-cs\"/></a:defRPr></a:lvl1pPr>")
        append("</p:defaultTextStyle>")
        append("</p:presentation>")
    }

    private fun buildPresentationRels(slideCount: Int): String = buildString {
        append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
        append("<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">")
        append("<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideMaster\" Target=\"slideMasters/slideMaster1.xml\"/>")
        append("<Relationship Id=\"rId2\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/presProps\" Target=\"presProps.xml\"/>")
        append("<Relationship Id=\"rId3\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/viewProps\" Target=\"viewProps.xml\"/>")
        append("<Relationship Id=\"rId4\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/tableStyles\" Target=\"tableStyles.xml\"/>")
        for (i in 1..slideCount) {
            append("<Relationship Id=\"rId${4 + i}\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/slide\" Target=\"slides/slide$i.xml\"/>")
        }
        append("</Relationships>")
    }

    private fun buildSlideRels(slideNum: Int, hasImg: Boolean): String = buildString {
        append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
        append("<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">")
        append("<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideLayout\" Target=\"../slideLayouts/slideLayout1.xml\"/>")
        if (hasImg) {
            append("<Relationship Id=\"rId2\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/image\" Target=\"../media/image$slideNum.jpeg\"/>")
        }
        append("</Relationships>")
    }

    private fun buildSlideXml(
        slide: SlideInput,
        aspect: SlideAspect,
        addTextBoxes: Boolean,
        hasImg: Boolean,
    ): String = buildString {
        append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
        append("<p:sld xmlns:a=\"http://schemas.openxmlformats.org/drawingml/2006/main\" ")
        append("xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\" ")
        append("xmlns:p=\"http://schemas.openxmlformats.org/presentationml/2006/main\">")
        append("<p:cSld><p:spTree>")
        append("<p:nvGrpSpPr><p:cNvPr id=\"1\" name=\"\"/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr>")
        append("<p:grpSpPr><a:xfrm><a:off x=\"0\" y=\"0\"/><a:ext cx=\"0\" cy=\"0\"/><a:chOff x=\"0\" y=\"0\"/><a:chExt cx=\"0\" cy=\"0\"/></a:xfrm></p:grpSpPr>")

        if (hasImg) {
            val scale = minOf(
                aspect.cxEmu.toDouble() / slide.imageWidthPx.coerceAtLeast(1),
                aspect.cyEmu.toDouble() / slide.imageHeightPx.coerceAtLeast(1),
            )
            val cx = (slide.imageWidthPx * scale).toLong().coerceAtLeast(1L)
            val cy = (slide.imageHeightPx * scale).toLong().coerceAtLeast(1L)
            val offX = ((aspect.cxEmu - cx) / 2L).coerceAtLeast(0L)
            val offY = ((aspect.cyEmu - cy) / 2L).coerceAtLeast(0L)
            append("<p:pic>")
            append("<p:nvPicPr><p:cNvPr id=\"2\" name=\"Picture 1\"/><p:cNvPicPr><a:picLocks noChangeAspect=\"1\"/></p:cNvPicPr><p:nvPr/></p:nvPicPr>")
            append("<p:blipFill><a:blip r:embed=\"rId2\"/><a:stretch><a:fillRect/></a:stretch></p:blipFill>")
            append("<p:spPr><a:xfrm><a:off x=\"$offX\" y=\"$offY\"/><a:ext cx=\"$cx\" cy=\"$cy\"/></a:xfrm>")
            append("<a:prstGeom prst=\"rect\"><a:avLst/></a:prstGeom></p:spPr>")
            append("</p:pic>")
        }

        if (addTextBoxes && slide.textLines.isNotEmpty()) {
            val padX = 457_200L
            val padY = 457_200L
            val boxW = (aspect.cxEmu - padX * 2).coerceAtLeast(914_400L)
            val boxH = (aspect.cyEmu - padY * 2).coerceAtLeast(914_400L)
            append("<p:sp>")
            append("<p:nvSpPr><p:cNvPr id=\"3\" name=\"TextBox 1\"/><p:cNvSpPr txBox=\"1\"/><p:nvPr/></p:nvSpPr>")
            append("<p:spPr><a:xfrm><a:off x=\"$padX\" y=\"$padY\"/><a:ext cx=\"$boxW\" cy=\"$boxH\"/></a:xfrm>")
            append("<a:prstGeom prst=\"rect\"><a:avLst/></a:prstGeom><a:noFill/></p:spPr>")
            append("<p:txBody><a:bodyPr wrap=\"square\" rtlCol=\"0\"/><a:lstStyle/>")
            for (line in slide.textLines.take(40)) {
                val rtl = ReadingOrderFormatter.isRtlText(line)
                append("<a:p>")
                if (rtl) append("<a:pPr rtl=\"1\" algn=\"r\"/>")
                append("<a:r><a:rPr lang=\"en-US\" sz=\"1400\" dirty=\"0\"><a:noFill/></a:rPr>")
                append("<a:t>${PdfPageExtractor.escapeXml(line)}</a:t></a:r><a:endParaRPr lang=\"en-US\" sz=\"1400\"/></a:p>")
            }
            append("</p:txBody></p:sp>")
        }

        append("</p:spTree></p:cSld><p:clrMapOvr><a:masterClrMapping/></p:clrMapOvr></p:sld>")
    }

    private fun addText(zip: ZipOutputStream, name: String, content: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private const val ROOT_RELS =
        "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
            "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"ppt/presentation.xml\"/>" +
            "<Relationship Id=\"rId2\" Type=\"http://schemas.openxmlformats.org/package/2006/relationships/metadata/core-properties\" Target=\"docProps/core.xml\"/>" +
            "<Relationship Id=\"rId3\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/extended-properties\" Target=\"docProps/app.xml\"/>" +
            "</Relationships>"

    private const val CORE_PROPS_XML =
        "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<cp:coreProperties xmlns:cp=\"http://schemas.openxmlformats.org/package/2006/metadata/core-properties\" " +
            "xmlns:dc=\"http://purl.org/dc/elements/1.1/\" xmlns:dcterms=\"http://purl.org/dc/terms/\" " +
            "xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\">" +
            "<dc:creator>SMscanner</dc:creator><cp:lastModifiedBy>SMscanner</cp:lastModifiedBy></cp:coreProperties>"

    private const val PRES_PROPS_XML =
        "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<p:presentationPr xmlns:a=\"http://schemas.openxmlformats.org/drawingml/2006/main\" " +
            "xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\" " +
            "xmlns:p=\"http://schemas.openxmlformats.org/presentationml/2006/main\"/>"

    private const val VIEW_PROPS_XML =
        "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<p:viewPr xmlns:a=\"http://schemas.openxmlformats.org/drawingml/2006/main\" " +
            "xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\" " +
            "xmlns:p=\"http://schemas.openxmlformats.org/presentationml/2006/main\">" +
            "<p:normalViewPr><p:restoredLeft sz=\"15620\"/><p:restoredTop sz=\"94660\"/></p:normalViewPr>" +
            "<p:slideViewPr><p:cSldViewPr><p:cViewPr varScale=\"1\"><p:scale><a:sx n=\"100\" d=\"100\"/><a:sy n=\"100\" d=\"100\"/></p:scale><p:origin x=\"0\" y=\"0\"/></p:cViewPr></p:cSldViewPr></p:slideViewPr>" +
            "</p:viewPr>"

    private const val TABLE_STYLES_XML =
        "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<a:tblStyleLst xmlns:a=\"http://schemas.openxmlformats.org/drawingml/2006/main\" def=\"{5C22544A-7EE6-4342-B048-85BDC9FD1C3A}\"/>"

    private const val SLIDE_MASTER_XML =
        "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<p:sldMaster xmlns:a=\"http://schemas.openxmlformats.org/drawingml/2006/main\" " +
            "xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\" " +
            "xmlns:p=\"http://schemas.openxmlformats.org/presentationml/2006/main\">" +
            "<p:cSld><p:bg><p:bgPr><a:solidFill><a:srgbClr val=\"FFFFFF\"/></a:solidFill><a:effectLst/></p:bgPr></p:bg>" +
            "<p:spTree><p:nvGrpSpPr><p:cNvPr id=\"1\" name=\"\"/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr>" +
            "<p:grpSpPr><a:xfrm><a:off x=\"0\" y=\"0\"/><a:ext cx=\"0\" cy=\"0\"/><a:chOff x=\"0\" y=\"0\"/><a:chExt cx=\"0\" cy=\"0\"/></a:xfrm></p:grpSpPr></p:spTree></p:cSld>" +
            "<p:clrMap bg1=\"lt1\" tx1=\"dk1\" bg2=\"lt2\" tx2=\"dk2\" accent1=\"accent1\" accent2=\"accent2\" accent3=\"accent3\" accent4=\"accent4\" accent5=\"accent5\" accent6=\"accent6\" hlink=\"hlink\" folHlink=\"folHlink\"/>" +
            "<p:sldLayoutIdLst><p:sldLayoutId id=\"2147483649\" r:id=\"rId1\"/></p:sldLayoutIdLst>" +
            "<p:txStyles>" +
            "<p:titleStyle><a:lvl1pPr algn=\"l\"><a:defRPr sz=\"4400\" kern=\"1200\"><a:solidFill><a:schemeClr val=\"tx1\"/></a:solidFill><a:latin typeface=\"+mj-lt\"/></a:defRPr></a:lvl1pPr></p:titleStyle>" +
            "<p:bodyStyle><a:lvl1pPr marL=\"342900\" indent=\"-342900\"><a:defRPr sz=\"2800\" kern=\"1200\"><a:solidFill><a:schemeClr val=\"tx1\"/></a:solidFill><a:latin typeface=\"+mn-lt\"/></a:defRPr></a:lvl1pPr></p:bodyStyle>" +
            "<p:otherStyle><a:defPPr><a:defRPr lang=\"en-US\"/></a:defPPr><a:lvl1pPr marL=\"0\" algn=\"l\"><a:defRPr sz=\"1800\" kern=\"1200\"><a:solidFill><a:schemeClr val=\"tx1\"/></a:solidFill><a:latin typeface=\"+mn-lt\"/></a:defRPr></a:lvl1pPr></p:otherStyle>" +
            "</p:txStyles></p:sldMaster>"

    private const val SLIDE_MASTER_RELS =
        "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
            "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideLayout\" Target=\"../slideLayouts/slideLayout1.xml\"/>" +
            "<Relationship Id=\"rId2\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/theme\" Target=\"../theme/theme1.xml\"/>" +
            "</Relationships>"

    private const val SLIDE_LAYOUT_XML =
        "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<p:sldLayout xmlns:a=\"http://schemas.openxmlformats.org/drawingml/2006/main\" " +
            "xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\" " +
            "xmlns:p=\"http://schemas.openxmlformats.org/presentationml/2006/main\" type=\"blank\" preserve=\"1\">" +
            "<p:cSld name=\"Blank\"><p:spTree><p:nvGrpSpPr><p:cNvPr id=\"1\" name=\"\"/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr>" +
            "<p:grpSpPr><a:xfrm><a:off x=\"0\" y=\"0\"/><a:ext cx=\"0\" cy=\"0\"/><a:chOff x=\"0\" y=\"0\"/><a:chExt cx=\"0\" cy=\"0\"/></a:xfrm></p:grpSpPr></p:spTree></p:cSld>" +
            "<p:clrMapOvr><a:masterClrMapping/></p:clrMapOvr></p:sldLayout>"

    private const val SLIDE_LAYOUT_RELS =
        "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
            "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideMaster\" Target=\"../slideMasters/slideMaster1.xml\"/>" +
            "</Relationships>"

    // Strict ECMA-376 theme with 3-item fillStyleLst, lnStyleLst, effectStyleLst, bgFillStyleLst
    private const val THEME_XML =
        "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<a:theme xmlns:a=\"http://schemas.openxmlformats.org/drawingml/2006/main\" name=\"Office Theme\">" +
            "<a:themeElements>" +
            "<a:clrScheme name=\"Office\">" +
            "<a:dk1><a:sysClr val=\"windowText\" lastClr=\"000000\"/></a:dk1>" +
            "<a:lt1><a:sysClr val=\"window\" lastClr=\"FFFFFF\"/></a:lt1>" +
            "<a:dk2><a:srgbClr val=\"44546A\"/></a:dk2><a:lt2><a:srgbClr val=\"E7E6E6\"/></a:lt2>" +
            "<a:accent1><a:srgbClr val=\"33D69B\"/></a:accent1><a:accent2><a:srgbClr val=\"1DB97F\"/></a:accent2>" +
            "<a:accent3><a:srgbClr val=\"A5A5A5\"/></a:accent3><a:accent4><a:srgbClr val=\"FFC000\"/></a:accent4>" +
            "<a:accent5><a:srgbClr val=\"5B9BD5\"/></a:accent5><a:accent6><a:srgbClr val=\"70AD47\"/></a:accent6>" +
            "<a:hlink><a:srgbClr val=\"0563C1\"/></a:hlink><a:folHlink><a:srgbClr val=\"954F72\"/></a:folHlink>" +
            "</a:clrScheme>" +
            "<a:fontScheme name=\"Office\">" +
            "<a:majorFont><a:latin typeface=\"Calibri Light\"/><a:ea typeface=\"\"/><a:cs typeface=\"\"/></a:majorFont>" +
            "<a:minorFont><a:latin typeface=\"Calibri\"/><a:ea typeface=\"\"/><a:cs typeface=\"\"/></a:minorFont>" +
            "</a:fontScheme>" +
            "<a:fmtScheme name=\"Office\">" +
            "<a:fillStyleLst>" +
            "<a:solidFill><a:schemeClr val=\"phClr\"/></a:solidFill>" +
            "<a:solidFill><a:schemeClr val=\"phClr\"/></a:solidFill>" +
            "<a:solidFill><a:schemeClr val=\"phClr\"/></a:solidFill>" +
            "</a:fillStyleLst>" +
            "<a:lnStyleLst>" +
            "<a:ln w=\"6350\" cap=\"flat\" cmpd=\"sng\" algn=\"ctr\"><a:solidFill><a:schemeClr val=\"phClr\"/></a:solidFill><a:prstDash val=\"solid\"/></a:ln>" +
            "<a:ln w=\"12700\" cap=\"flat\" cmpd=\"sng\" algn=\"ctr\"><a:solidFill><a:schemeClr val=\"phClr\"/></a:solidFill><a:prstDash val=\"solid\"/></a:ln>" +
            "<a:ln w=\"19050\" cap=\"flat\" cmpd=\"sng\" algn=\"ctr\"><a:solidFill><a:schemeClr val=\"phClr\"/></a:solidFill><a:prstDash val=\"solid\"/></a:ln>" +
            "</a:lnStyleLst>" +
            "<a:effectStyleLst>" +
            "<a:effectStyle><a:effectLst/></a:effectStyle>" +
            "<a:effectStyle><a:effectLst/></a:effectStyle>" +
            "<a:effectStyle><a:effectLst/></a:effectStyle>" +
            "</a:effectStyleLst>" +
            "<a:bgFillStyleLst>" +
            "<a:solidFill><a:schemeClr val=\"phClr\"/></a:solidFill>" +
            "<a:solidFill><a:schemeClr val=\"phClr\"/></a:solidFill>" +
            "<a:solidFill><a:schemeClr val=\"phClr\"/></a:solidFill>" +
            "</a:bgFillStyleLst>" +
            "</a:fmtScheme>" +
            "</a:themeElements><a:objectDefaults/><a:extraClrSchemeLst/></a:theme>"
}
