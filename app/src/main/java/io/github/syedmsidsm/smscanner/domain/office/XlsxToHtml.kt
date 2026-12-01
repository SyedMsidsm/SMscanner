package io.github.syedmsidsm.smscanner.domain.office

import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.InputStream
import java.util.Locale

data class XlsxResult(
    val html: String,
    val isLandscape: Boolean,
    val sheetNames: List<String>,
)

/**
 * Hardened Excel (.xlsx) to HTML converter (SPEC Block 21.3, S2, S3, S4).
 * Supports multi-sheet selection, automatic landscape for wide sheets (>6 cols),
 * fit-to-width scaling, shared & inline strings, cached formula results, and RTL text.
 */
object XlsxToHtml {

    enum class SheetOrientation { AUTO, PORTRAIT, LANDSCAPE }

    data class SheetInfo(
        val name: String,
        val relId: String,
        var path: String = "",
    )

    private data class CellData(val colIndex: Int, val value: String)
    private data class RowData(val rowIndex: Int, val cells: List<CellData>)

    fun listSheetNames(xlsxInputStream: InputStream): List<String> {
        val entries = SafeOfficeZip.readEntries(xlsxInputStream, listOf("xl/workbook.xml"))
        return parseWorkbook(entries["xl/workbook.xml"]).map { it.name }
    }

    fun convert(
        xlsxInputStream: InputStream,
        selectedSheetNames: Set<String>? = null,
        orientation: SheetOrientation = SheetOrientation.AUTO,
        fitToWidth: Boolean = true,
        pageCssSize: String = "A4",
    ): XlsxResult {
        val zipEntries = SafeOfficeZip.readEntries(
            xlsxInputStream,
            allowedPrefixes = listOf("xl/sharedStrings.xml", "xl/workbook.xml", "xl/_rels/workbook.xml.rels", "xl/worksheets/"),
        )
        val sharedStrings = parseSharedStrings(zipEntries["xl/sharedStrings.xml"])
        val allSheets = parseWorkbook(zipEntries["xl/workbook.xml"])
        val rels = parseWorkbookRels(zipEntries["xl/_rels/workbook.xml.rels"])

        for (sheet in allSheets) {
            val target = rels[sheet.relId] ?: "worksheets/sheet1.xml"
            sheet.path = when {
                target.startsWith("xl/") -> target
                target.startsWith("/") -> target.removePrefix("/")
                else -> "xl/$target"
            }
        }

        val sheets = if (selectedSheetNames.isNullOrEmpty()) {
            allSheets
        } else {
            allSheets.filter { it.name in selectedSheetNames }.ifEmpty { allSheets }
        }

        var maxColsOverall = 0
        val sheetsHtml = StringBuilder()
        for ((idx, sheet) in sheets.withIndex()) {
            val sheetBytes = zipEntries[sheet.path] ?: continue
            val (sheetContent, maxColsInSheet) = parseWorksheet(sheetBytes, sheet.name, sharedStrings)
            if (maxColsInSheet > maxColsOverall) maxColsOverall = maxColsInSheet
            if (idx > 0) sheetsHtml.append("<div style=\"page-break-before: always;\"></div>\n")
            sheetsHtml.append(sheetContent)
        }

        val isLandscape = when (orientation) {
            SheetOrientation.AUTO -> maxColsOverall > 6
            SheetOrientation.PORTRAIT -> false
            SheetOrientation.LANDSCAPE -> true
        }
        val fontSizePt = if (fitToWidth && maxColsOverall > 10) "7.5pt" else if (fitToWidth && maxColsOverall > 6) "8.5pt" else "9.5pt"
        val tableLayout = if (fitToWidth) "table-layout: fixed; word-wrap: break-word;" else ""
        val css = """
            <!DOCTYPE html>
            <html>
            <head>
            <meta charset="utf-8">
            <style>
              @page { size: ${if (isLandscape) "$pageCssSize landscape" else pageCssSize}; margin: 12mm; }
              body { font-family: sans-serif; font-size: 10pt; color: #111; line-height: 1.35; margin: 14px; }
              h2 { font-size: 14pt; margin: 8pt 0 6pt 0; color: #222; }
              table { border-collapse: collapse; width: 100%; margin-bottom: 14pt; $tableLayout }
              td, th { border: 1px solid #aaa; padding: 4pt 5pt; font-size: $fontSizePt; text-align: start; }
              tr:first-child td { background-color: #efefef; font-weight: bold; }
              tr:nth-child(even) { background-color: #fafafa; }
            </style>
            </head>
            <body>
        """.trimIndent()

        return XlsxResult(
            html = "$css\n$sheetsHtml\n</body>\n</html>",
            isLandscape = isLandscape,
            sheetNames = allSheets.map { it.name },
        )
    }

    private fun parseSharedStrings(bytes: ByteArray?): List<String> {
        if (bytes == null) return emptyList()
        val strings = mutableListOf<String>()
        val doc = SafeOfficeZip.parseXmlSafely(bytes)
        val siList = doc.getElementsByTagName("si")
        for (i in 0 until siList.length) {
            val si = siList.item(i) as? Element ?: continue
            val tList = si.getElementsByTagName("t")
            val sb = StringBuilder()
            for (j in 0 until tList.length) sb.append(tList.item(j).textContent)
            strings.add(sb.toString())
        }
        return strings
    }

    private fun parseWorkbook(bytes: ByteArray?): List<SheetInfo> {
        if (bytes == null) return emptyList()
        val list = mutableListOf<SheetInfo>()
        val doc = SafeOfficeZip.parseXmlSafely(bytes)
        val sheetList = doc.getElementsByTagName("sheet")
        for (i in 0 until sheetList.length) {
            val sheet = sheetList.item(i) as? Element ?: continue
            val name = sheet.getAttribute("name").ifEmpty { "Sheet ${i + 1}" }
            val relId = sheet.getAttributeNS("http://schemas.openxmlformats.org/officeDocument/2006/relationships", "id")
                .ifEmpty { sheet.getAttribute("r:id") }
                .ifEmpty { sheet.getAttribute("id") }
            list.add(SheetInfo(name = name, relId = relId))
        }
        return list
    }

    private fun parseWorkbookRels(bytes: ByteArray?): Map<String, String> {
        if (bytes == null) return emptyMap()
        val map = mutableMapOf<String, String>()
        val doc = SafeOfficeZip.parseXmlSafely(bytes)
        val relList = doc.getElementsByTagName("Relationship")
        for (i in 0 until relList.length) {
            val rel = relList.item(i) as? Element ?: continue
            val id = rel.getAttribute("Id")
            val target = rel.getAttribute("Target")
            if (id.isNotEmpty() && target.isNotEmpty()) map[id] = target
        }
        return map
    }

    private fun parseWorksheet(bytes: ByteArray, sheetName: String, sharedStrings: List<String>): Pair<String, Int> {
        val rows = mutableListOf<RowData>()
        var maxColIndex = 0
        val doc = SafeOfficeZip.parseXmlSafely(bytes)
        val rowList = doc.getElementsByTagName("row")

        for (i in 0 until rowList.length) {
            val rowElem = rowList.item(i) as? Element ?: continue
            val rowIdx = rowElem.getAttribute("r").toIntOrNull() ?: (i + 1)
            val currentCells = mutableListOf<CellData>()

            var cChild = rowElem.firstChild
            while (cChild != null) {
                if (cChild.nodeType == Node.ELEMENT_NODE) {
                    val cElem = cChild as Element
                    if ((cElem.localName ?: cElem.nodeName.substringAfterLast(':')) == "c") {
                        val ref = cElem.getAttribute("r")
                        val type = cElem.getAttribute("t")
                        val vList = cElem.getElementsByTagName("v")
                        val rawValue = if (vList.length > 0) {
                            vList.item(0).textContent
                        } else {
                            val isList = cElem.getElementsByTagName("is")
                            if (isList.length > 0) isList.item(0).textContent else ""
                        }
                        val colIdx = getColIndexFromRef(ref)
                        if (colIdx > maxColIndex) maxColIndex = colIdx
                        currentCells.add(CellData(colIdx, formatCellValue(rawValue, type, sharedStrings)))
                    }
                }
                cChild = cChild.nextSibling
            }
            if (currentCells.isNotEmpty()) rows.add(RowData(rowIdx, currentCells))
        }

        val totalCols = maxColIndex + 1
        val sb = StringBuilder()
        sb.append("<h2 dir=\"auto\">").append(SafeOfficeZip.escapeHtml(sheetName)).append("</h2>\n")
        sb.append("<table>\n")
        for (row in rows) {
            sb.append("<tr>")
            val cellsByCol = row.cells.associateBy { it.colIndex }
            for (col in 0 until totalCols) {
                val value = cellsByCol[col]?.value.orEmpty()
                sb.append("<td dir=\"auto\">").append(SafeOfficeZip.escapeHtml(value)).append("</td>")
            }
            sb.append("</tr>\n")
        }
        sb.append("</table>\n")
        return sb.toString() to totalCols
    }

    private fun formatCellValue(raw: String, type: String, sharedStrings: List<String>): String = when (type) {
        "s" -> raw.toIntOrNull()?.let { sharedStrings.getOrElse(it) { raw } } ?: raw
        "b" -> if (raw == "1") "TRUE" else "FALSE"
        "str", "inlineStr" -> raw
        else -> if (raw.endsWith(".0")) raw.removeSuffix(".0") else raw
    }

    private fun getColIndexFromRef(ref: String): Int {
        val colLetters = ref.takeWhile { it.isLetter() }.uppercase(Locale.US)
        if (colLetters.isEmpty()) return 0
        var idx = 0
        for (ch in colLetters) idx = idx * 26 + (ch - 'A' + 1)
        return (idx - 1).coerceAtLeast(0)
    }
}
