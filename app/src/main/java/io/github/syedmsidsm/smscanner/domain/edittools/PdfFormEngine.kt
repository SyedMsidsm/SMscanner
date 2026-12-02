package io.github.syedmsidsm.smscanner.domain.edittools

import android.content.Context
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDResources
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDCheckBox
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDChoice
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDRadioButton
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDTerminalField
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDTextField
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 23.4 Forms engine (SPEC Block 23.4, 08 Board 27).
 * Inspects PDF AcroForm fields (text, tick boxes, radio buttons, choices) with normalized page
 * coordinates for interactive overlay tapping, writes updated values, and optionally flattens.
 */
object PdfFormEngine {

    enum class FieldKind {
        TEXT,
        CHECKBOX,
        RADIO,
        CHOICE,
    }

    data class FormFieldItem(
        val name: String,
        val label: String,
        val kind: FieldKind,
        val pageIndex: Int,
        val normLeft: Float,
        val normTop: Float,
        val normRight: Float,
        val normBottom: Float,
        val initialValue: String,
        val options: List<String> = emptyList(),
        val readOnly: Boolean = false,
        val multiline: Boolean = false,
    )

    /** Maps a widget [rect] inside [page] to normalized top-down visual coordinates `(0f..1f)`. */
    fun widgetToNormalizedRect(
        page: PDPage,
        rect: PDRectangle,
    ): FloatArray {
        val box = page.cropBox ?: page.mediaBox ?: PDRectangle.A4
        val w = box.width.coerceAtLeast(1f)
        val h = box.height.coerceAtLeast(1f)
        val pL = ((rect.lowerLeftX - box.lowerLeftX) / w).coerceIn(0f, 1f)
        val pR = ((rect.upperRightX - box.lowerLeftX) / w).coerceIn(0f, 1f)
        val pB = ((rect.lowerLeftY - box.lowerLeftY) / h).coerceIn(0f, 1f)
        val pT = ((rect.upperRightY - box.lowerLeftY) / h).coerceIn(0f, 1f)

        val rot = ((page.rotation % 360) + 360) % 360
        // Upright bottom-up fractions (uL, uB, uR, uT)
        val (uL, uB, uR, uT) = when (rot) {
            90 -> arrayOf(pB, 1f - pR, pT, 1f - pL)
            180 -> arrayOf(1f - pR, 1f - pT, 1f - pL, 1f - pB)
            270 -> arrayOf(1f - pT, pL, 1f - pB, pR)
            else -> arrayOf(pL, pB, pR, pT)
        }
        return floatArrayOf(
            minOf(uL, uR),
            minOf(1f - uT, 1f - uB),
            maxOf(uL, uR),
            maxOf(1f - uT, 1f - uB),
        )
    }

    /** Inspects all fillable AcroForm fields in [pdfFile], sorted in natural reading order. */
    suspend fun inspectForm(
        context: Context?,
        pdfFile: File,
    ): List<FormFieldItem> = withContext(Dispatchers.IO) {
        if (context != null) PDFBoxResourceLoader.init(context.applicationContext)
        val items = ArrayList<FormFieldItem>()
        PDDocument.load(pdfFile).use { doc ->
            val form = doc.documentCatalog.acroForm ?: return@withContext emptyList()
            val pagesList = doc.pages.toList()
            // Build annotation -> pageIndex lookup for widgets whose widget.page is null
            val widgetPageLookup = HashMap<com.tom_roush.pdfbox.cos.COSDictionary, Int>()
            pagesList.forEachIndexed { pIdx, page ->
                for (annot in page.annotations) {
                    widgetPageLookup[annot.cosObject] = pIdx
                }
            }

            for (field in form.fieldTree) {
                coroutineContext.ensureActive()
                if (field !is PDTerminalField) continue
                val kind = when (field) {
                    is PDTextField -> FieldKind.TEXT
                    is PDCheckBox -> FieldKind.CHECKBOX
                    is PDRadioButton -> FieldKind.RADIO
                    is PDChoice -> FieldKind.CHOICE
                    else -> continue
                }
                val widget = field.widgets.firstOrNull()
                val pageIdx = widget?.let { w ->
                    w.page?.let { p -> pagesList.indexOf(p).takeIf { it >= 0 } }
                        ?: widgetPageLookup[w.cosObject]
                } ?: 0
                val page = pagesList.getOrNull(pageIdx) ?: pagesList.firstOrNull() ?: continue
                val norm = widget?.rectangle?.let { widgetToNormalizedRect(page, it) }
                    ?: floatArrayOf(0.08f, 0.08f, 0.92f, 0.14f)

                val fqName = field.fullyQualifiedName ?: continue
                val label = field.alternateFieldName?.trim()?.takeIf { it.isNotEmpty() }
                    ?: field.partialName?.trim()?.takeIf { it.isNotEmpty() }
                    ?: fqName

                val (initVal, opts) = when (field) {
                    is PDTextField -> (field.value.orEmpty()) to emptyList()
                    is PDCheckBox -> (if (field.isChecked) "true" else "false") to emptyList()
                    is PDRadioButton -> (field.value.orEmpty()) to field.exportValues.orEmpty().filter { it.isNotBlank() && it != "Off" }
                    is PDChoice -> {
                        val display = field.optionsDisplayValues.orEmpty()
                        val export = field.optionsExportValues.orEmpty()
                        val list = if (display.isNotEmpty()) display else export
                        val cur = field.value.orEmpty().firstOrNull().orEmpty()
                        cur to list
                    }
                    else -> "" to emptyList()
                }

                items += FormFieldItem(
                    name = fqName,
                    label = label,
                    kind = kind,
                    pageIndex = pageIdx,
                    normLeft = norm[0],
                    normTop = norm[1],
                    normRight = norm[2],
                    normBottom = norm[3],
                    initialValue = initVal,
                    options = opts,
                    readOnly = field.isReadOnly,
                    multiline = (field as? PDTextField)?.isMultiline == true,
                )
            }
        }
        items.sortedWith(
            compareBy<FormFieldItem> { it.pageIndex }
                .thenBy { (it.normTop * 40f).toInt() }
                .thenBy { it.normLeft },
        )
    }

    /**
     * Writes [valuesByFieldName] back into the AcroForm of [inputPdf] and saves to [outputPdf].
     * When [flatten] is true, flattens all fields into permanent page content.
     */
    suspend fun fillAndSaveForm(
        context: Context?,
        inputPdf: File,
        outputPdf: File,
        valuesByFieldName: Map<String, String>,
        flatten: Boolean,
    ): Int = withContext(Dispatchers.IO) {
        if (context != null) PDFBoxResourceLoader.init(context.applicationContext)
        outputPdf.parentFile?.mkdirs()
        var updatedCount = 0
        PDDocument.load(inputPdf).use { doc ->
            val form = doc.documentCatalog.acroForm
                ?: error("This PDF has no form fields.")

            // Ensure default resources contain standard Helvetica so appearance generation succeeds on reloaded PDFs
            val dr = form.defaultResources ?: PDResources().also { form.defaultResources = it }
            if (dr.getFont(COSName.getPDFName("Helv")) == null || dr.getFont(COSName.getPDFName("Helv")) !is PDType1Font) {
                dr.put(COSName.getPDFName("Helv"), PDType1Font.HELVETICA)
            }
            if (form.defaultAppearance.isNullOrBlank()) {
                form.defaultAppearance = "/Helv 11 Tf 0 g"
            }
            form.needAppearances = false

            val pagesList = doc.pages.toList()
            val widgetPageLookup = HashMap<com.tom_roush.pdfbox.cos.COSDictionary, PDPage>()
            for (p in pagesList) {
                for (annot in p.annotations) {
                    widgetPageLookup[annot.cosObject] = p
                }
            }
            val flattenStamps = ArrayList<Triple<PDPage, PDRectangle, String>>()

            for (field in form.fieldTree) {
                coroutineContext.ensureActive()
                if (field !is PDTerminalField || field.isReadOnly) continue
                val key = field.fullyQualifiedName ?: continue
                val newVal = valuesByFieldName[key] ?: continue
                var ok = false
                runCatching {
                    when (field) {
                        is PDTextField -> {
                            field.setValue(newVal)
                            ok = true
                        }
                        is PDCheckBox -> {
                            if (newVal == "true") field.check() else field.unCheck()
                            ok = true
                        }
                        is PDRadioButton -> {
                            if (newVal.isBlank() || newVal == "Off") {
                                field.setValue("Off")
                            } else {
                                field.setValue(newVal)
                            }
                            ok = true
                        }
                        is PDChoice -> {
                            if (newVal.isNotEmpty()) {
                                field.setValue(newVal)
                                ok = true
                            }
                        }
                    }
                }
                if (ok) updatedCount++
                if (flatten) {
                    val widget = field.widgets.firstOrNull()
                    val rect = widget?.rectangle
                    val page = widget?.page ?: widget?.let { widgetPageLookup[it.cosObject] } ?: pagesList.firstOrNull()
                    val drawText = when (field) {
                        is PDCheckBox -> if (newVal == "true") "X" else ""
                        is PDRadioButton -> if (newVal.isBlank() || newVal == "Off") "" else newVal
                        else -> newVal.trim()
                    }
                    if (widget != null && rect != null && page != null && drawText.isNotEmpty()) {
                        flattenStamps.add(Triple(page, rect, drawText))
                        // Clear widget appearance before flatten so answers are stamped cleanly once with no double-draw
                        widget.appearance = null
                    }
                }
            }

            if (flatten) {
                val stampFont = loadFormFont(context, doc) ?: PDType1Font.HELVETICA
                for ((page, rect, txt) in flattenStamps) {
                    runCatching {
                        com.tom_roush.pdfbox.pdmodel.PDPageContentStream(
                            doc,
                            page,
                            com.tom_roush.pdfbox.pdmodel.PDPageContentStream.AppendMode.APPEND,
                            true,
                            true,
                        ).use { cs ->
                            val fs = (rect.height * 0.58f).coerceIn(8f, 13f)
                            cs.setNonStrokingColor(0f, 0f, 0f)
                            cs.beginText()
                            cs.setFont(stampFont, fs)
                            cs.newLineAtOffset(rect.lowerLeftX + 3f, rect.lowerLeftY + (rect.height - fs) / 2f + 1f)
                            cs.showText(txt)
                            cs.endText()
                        }
                    }
                }
                form.flatten()
            } else {
                runCatching { form.refreshAppearances() }
            }
            doc.save(outputPdf)
        }
        updatedCount
    }

    @android.annotation.SuppressLint("ResourceType")
    private fun loadFormFont(context: Context?, doc: PDDocument): com.tom_roush.pdfbox.pdmodel.font.PDFont? {
        if (context != null) {
            return runCatching {
                context.resources.openRawResource(io.github.syedmsidsm.smscanner.R.font.roboto_regular).use {
                    com.tom_roush.pdfbox.pdmodel.font.PDType0Font.load(doc, it, true)
                }
            }.getOrNull()
        }
        val f = listOf(File("src/main/res/font/roboto_regular.ttf"), File("app/src/main/res/font/roboto_regular.ttf"))
            .firstOrNull { it.exists() } ?: return null
        return runCatching {
            com.tom_roush.pdfbox.pdmodel.font.PDTrueTypeFont.load(
                doc,
                f,
                com.tom_roush.pdfbox.pdmodel.font.encoding.WinAnsiEncoding.INSTANCE,
            )
        }.getOrNull()
    }
}
