package io.github.syedmsidsm.smscanner

import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.cos.COSString
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.PDResources
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationWidget
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDAcroForm
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDCheckBox
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDComboBox
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDTextField
import com.tom_roush.pdfbox.text.PDFTextStripper
import io.github.syedmsidsm.smscanner.domain.edittools.CropPagesEngine
import io.github.syedmsidsm.smscanner.domain.edittools.PageNumbersEngine
import io.github.syedmsidsm.smscanner.domain.edittools.PdfFormEngine
import io.github.syedmsidsm.smscanner.domain.edittools.WatermarkToolEngine
import io.github.syedmsidsm.smscanner.domain.tools.ToolCatalog
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * Unit & PdfBox round-trip tests for Block 23 — Edit tools (23.1–23.4):
 * - 23.1 Page numbers (9-page doc from page 2, Arabic-Indic digits, formats)
 * - 23.2 Watermark (batch two PDFs with "COPY", chosen pages)
 * - 23.3 Crop pages (lossless CropBox with rotation support, all vs per-page)
 * - 23.4 Forms (inspect, fill text/checkbox/choice, optional flatten)
 * - ToolCatalog registration & synonym search on GitHub and F-Droid
 */
class Block23EditToolsTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun loadTestFont(doc: PDDocument): com.tom_roush.pdfbox.pdmodel.font.PDFont {
        val f = listOf(File("src/main/res/font/roboto_regular.ttf"), File("app/src/main/res/font/roboto_regular.ttf"))
            .first { it.exists() }
        return com.tom_roush.pdfbox.pdmodel.font.PDTrueTypeFont.load(
            doc,
            f,
            com.tom_roush.pdfbox.pdmodel.font.encoding.WinAnsiEncoding.INSTANCE,
        )
    }

    private fun createPlainPdf(file: File, pageCount: Int, bodyPrefix: String = "Body"): File {
        PDDocument().use { doc ->
            val font = loadTestFont(doc)
            for (i in 0 until pageCount) {
                val page = PDPage(PDRectangle.A4)
                doc.addPage(page)
                PDPageContentStream(doc, page).use { cs ->
                    cs.beginText()
                    cs.setFont(font, 12f)
                    cs.newLineAtOffset(72f, 720f)
                    cs.showText("$bodyPrefix page ${i + 1}")
                    cs.endText()
                }
            }
            doc.save(file)
        }
        return file
    }

    private fun createSampleGovernmentFormPdf(file: File): File {
        PDDocument().use { doc ->
            val font = loadTestFont(doc)
            val page = PDPage(PDRectangle.A4)
            doc.addPage(page)
            PDPageContentStream(doc, page).use { cs ->
                cs.beginText()
                cs.setFont(font, 16f)
                cs.newLineAtOffset(60f, 770f)
                cs.showText("Government Service Application Form")
                cs.endText()
            }

            val form = PDAcroForm(doc)
            val dr = PDResources()
            dr.put(COSName.getPDFName("Helv"), font)
            form.defaultResources = dr
            form.defaultAppearance = "/Helv 11 Tf 0 g"
            doc.documentCatalog.acroForm = form

            fun addTextField(name: String, alt: String, y: Float, init: String = "") {
                val tf = PDTextField(form)
                tf.partialName = name
                tf.alternateFieldName = alt
                tf.defaultAppearance = "/Helv 11 Tf 0 g"
                val w = tf.widgets[0]
                w.rectangle = PDRectangle(60f, y, 260f, 24f)
                w.page = page
                page.annotations.add(w)
                form.fields.add(tf)
                if (init.isNotEmpty()) tf.setValue(init)
            }

            addTextField("full_name", "Full name", 700f)
            addTextField("dob", "Date of birth", 650f)
            addTextField("phone", "Phone number", 600f)

            val cb = PDCheckBox(form)
            cb.partialName = "agree_rules"
            cb.alternateFieldName = "I confirm the details are true"
            val cbWidget: PDAnnotationWidget = cb.widgets[0]
            cbWidget.rectangle = PDRectangle(60f, 550f, 18f, 18f)
            cbWidget.page = page
            page.annotations.add(cbWidget)
            form.fields.add(cb)

            val combo = PDComboBox(form)
            combo.partialName = "country"
            combo.alternateFieldName = "Country"
            combo.defaultAppearance = "/Helv 11 Tf 0 g"
            val opts = COSArray().apply {
                add(COSString("India"))
                add(COSString("UAE"))
                add(COSString("UK"))
            }
            combo.cosObject.setItem(COSName.OPT, opts)
            val comboWidget = combo.widgets[0]
            comboWidget.rectangle = PDRectangle(60f, 500f, 200f, 24f)
            comboWidget.page = page
            page.annotations.add(comboWidget)
            form.fields.add(combo)

            doc.save(file)
        }
        return file
    }

    @Test
    fun pageNumbersFormatAndStampNinePageDocFromPageTwo() = runBlocking {
        val cfg = PageNumbersEngine.Config(
            position = PageNumbersEngine.Position.BOTTOM_CENTER,
            format = PageNumbersEngine.NumberFormat.PAGE_X_OF_N,
            startNumber = 1,
            skipFirstPage = true,
            arabicIndicDigits = false,
            fontSizePt = 11,
        )
        assertNull(PageNumbersEngine.formatLabel(0, 9, cfg))
        assertEquals("Page 1 of 9", PageNumbersEngine.formatLabel(1, 9, cfg))
        assertEquals("Page 8 of 9", PageNumbersEngine.formatLabel(8, 9, cfg))
        assertEquals("١ / ٩", PageNumbersEngine.formatLabel(1, 9, cfg.copy(format = PageNumbersEngine.NumberFormat.X_SLASH_N, arabicIndicDigits = true)))

        val input = createPlainPdf(tmp.newFile("nine.pdf"), 9)
        val output = File(tmp.root, "nine_numbered.pdf")
        val stamped = PageNumbersEngine.applyToPdfFile(null, input, output, cfg)
        assertEquals(8, stamped)

        PDDocument.load(output).use { doc ->
            assertEquals(9, doc.numberOfPages)
            val s1 = PDFTextStripper().apply { startPage = 1; endPage = 1 }.getText(doc)
            val s2 = PDFTextStripper().apply { startPage = 2; endPage = 2 }.getText(doc)
            val s9 = PDFTextStripper().apply { startPage = 9; endPage = 9 }.getText(doc)
            assertFalse("First page must be skipped", s1.contains("Page 1 of 9"))
            assertTrue("Page 2 must contain Page 1 of 9", s2.contains("Page 1 of 9"))
            assertTrue("Page 9 must contain Page 8 of 9", s9.contains("Page 8 of 9"))
        }
    }

    @Test
    fun watermarkToolStampsTwoPdfsWithCopyAndRespectsChosenPages() = runBlocking {
        val pdfA = createPlainPdf(tmp.newFile("docA.pdf"), 2, "DocA")
        val pdfB = createPlainPdf(tmp.newFile("docB.pdf"), 2, "DocB")
        val outA = File(tmp.root, "docA_wm.pdf")
        val outB = File(tmp.root, "docB_wm.pdf")

        val cfgAll = WatermarkToolEngine.Config(
            kind = WatermarkToolEngine.Kind.TEXT,
            text = "COPY",
            strengthPercent = 15,
            diagonal = true,
        )
        assertEquals(2, WatermarkToolEngine.applyToPdfFile(null, pdfA, outA, cfgAll))
        assertEquals(1, WatermarkToolEngine.applyToPdfFile(null, pdfB, outB, cfgAll.copy(selectedPages = setOf(0))))

        PDDocument.load(outA).use { doc ->
            val p1 = PDFTextStripper().apply { startPage = 1; endPage = 1 }.getText(doc)
            val p2 = PDFTextStripper().apply { startPage = 2; endPage = 2 }.getText(doc)
            assertTrue(p1.contains("COPY"))
            assertTrue(p2.contains("COPY"))
        }
        PDDocument.load(outB).use { doc ->
            val p1 = PDFTextStripper().apply { startPage = 1; endPage = 1 }.getText(doc)
            val p2 = PDFTextStripper().apply { startPage = 2; endPage = 2 }.getText(doc)
            assertTrue(p1.contains("COPY"))
            assertFalse("Unselected page 2 must not be watermarked", p2.contains("COPY"))
        }
    }

    @Test
    fun cropPagesSetsLosslessCropBoxWithoutAlteringMediaBox() = runBlocking {
        val a4 = PDRectangle.A4
        val norm = CropPagesEngine.NormalizedCropBox(left = 0.15f, top = 0.10f, right = 0.85f, bottom = 0.90f)
        val rect0 = CropPagesEngine.computePdfCropBox(a4, norm, rotationDeg = 0)
        assertEquals(a4.width * 0.70f, rect0.width, 0.5f)
        assertEquals(a4.height * 0.80f, rect0.height, 0.5f)

        // Rotated 90 deg swaps visual width/height cleanly
        val rect90 = CropPagesEngine.computePdfCropBox(a4, norm, rotationDeg = 90)
        assertEquals(a4.width * 0.80f, rect90.width, 0.5f)
        assertEquals(a4.height * 0.70f, rect90.height, 0.5f)

        val input = createPlainPdf(tmp.newFile("wide.pdf"), 3)
        val outputAll = File(tmp.root, "wide_cropped_all.pdf")
        assertEquals(3, CropPagesEngine.cropPdfFile(null, input, outputAll, applyToAll = true, allPagesBox = norm))

        PDDocument.load(outputAll).use { doc ->
            for (i in 0 until 3) {
                val p = doc.getPage(i)
                assertEquals(a4.width, p.mediaBox.width, 0.5f) // MediaBox untouched (lossless)
                assertEquals(a4.width * 0.70f, p.cropBox.width, 0.5f)
                assertEquals(a4.height * 0.80f, p.cropBox.height, 0.5f)
            }
        }

        // THIS PAGE mode only crops page index 1
        val outputSingle = File(tmp.root, "wide_cropped_p2.pdf")
        assertEquals(
            1,
            CropPagesEngine.cropPdfFile(
                null,
                input,
                outputSingle,
                applyToAll = false,
                allPagesBox = CropPagesEngine.NormalizedCropBox(),
                perPageBoxes = mapOf(1 to norm),
            ),
        )
        PDDocument.load(outputSingle).use { doc ->
            assertEquals(a4.width, doc.getPage(0).cropBox.width, 0.5f)
            assertEquals(a4.width * 0.70f, doc.getPage(1).cropBox.width, 0.5f)
            assertEquals(a4.width, doc.getPage(2).cropBox.width, 0.5f)
        }
    }

    @Test
    fun pdfFormEngineInspectsFillsAndFlattensGovernmentStyleForm() = runBlocking {
        val plain = createPlainPdf(tmp.newFile("no_form.pdf"), 1)
        assertTrue(PdfFormEngine.inspectForm(null, plain).isEmpty())

        val formPdf = createSampleGovernmentFormPdf(tmp.newFile("gov_form.pdf"))
        val fields = PdfFormEngine.inspectForm(null, formPdf)
        assertEquals(5, fields.size)
        assertEquals("Full name", fields[0].label)
        assertEquals(PdfFormEngine.FieldKind.TEXT, fields[0].kind)
        assertTrue(fields.any { it.kind == PdfFormEngine.FieldKind.CHECKBOX && it.name == "agree_rules" })
        assertTrue(fields.any { it.kind == PdfFormEngine.FieldKind.CHOICE && it.options.contains("India") })

        val answers = mapOf(
            "full_name" to "Ahmed Ali",
            "dob" to "12/03/1990",
            "phone" to "+91 9876543210",
            "agree_rules" to "true",
            "country" to "India",
        )

        // Editable save (flatten = false)
        val editableOut = File(tmp.root, "gov_filled.pdf")
        val updated = PdfFormEngine.fillAndSaveForm(null, formPdf, editableOut, answers, flatten = false)
        assertEquals(5, updated)
        val reloadedFields = PdfFormEngine.inspectForm(null, editableOut).associateBy { it.name }
        assertEquals("Ahmed Ali", reloadedFields["full_name"]?.initialValue)
        assertEquals("12/03/1990", reloadedFields["dob"]?.initialValue)
        assertEquals("true", reloadedFields["agree_rules"]?.initialValue)
        assertEquals("India", reloadedFields["country"]?.initialValue)

        // Flattened save (flatten = true)
        val flattenedOut = File(tmp.root, "gov_flattened.pdf")
        PdfFormEngine.fillAndSaveForm(null, formPdf, flattenedOut, answers, flatten = true)
        assertTrue("Flattened PDF should have no editable form fields left", PdfFormEngine.inspectForm(null, flattenedOut).isEmpty())
        PDDocument.load(flattenedOut).use { doc ->
            val txt = PDFTextStripper().getText(doc)
            assertTrue("Flattened page text should contain filled name, got: [$txt]", txt.contains("Ahmed Ali"))
        }
    }

    @Test
    fun toolCatalogExposesAllFourEditToolsOnBothGithubAndFdroid() {
        val fdIds = ToolCatalog.visibleSections(includeTranslate = false, includeWebToPdf = false)
            .flatMap { it.second }.map { it.id }
        assertTrue(ToolCatalog.ToolId.PAGE_NUMBERS in fdIds)
        assertTrue(ToolCatalog.ToolId.WATERMARK in fdIds)
        assertTrue(ToolCatalog.ToolId.CROP_PAGES in fdIds)
        assertTrue(ToolCatalog.ToolId.FORMS in fdIds)

        assertTrue(ToolCatalog.search("footer").any { it.id == ToolCatalog.ToolId.PAGE_NUMBERS })
        assertTrue(ToolCatalog.search("stamp").any { it.id == ToolCatalog.ToolId.WATERMARK })
        assertTrue(ToolCatalog.search("margins").any { it.id == ToolCatalog.ToolId.CROP_PAGES })
        assertTrue(ToolCatalog.search("acroform").any { it.id == ToolCatalog.ToolId.FORMS })
    }
}
