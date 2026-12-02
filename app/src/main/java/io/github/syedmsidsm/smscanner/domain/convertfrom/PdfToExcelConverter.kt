package io.github.syedmsidsm.smscanner.domain.convertfrom

import io.github.syedmsidsm.smscanner.domain.ocr.ReadingOrderFormatter
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.abs

/**
 * Block 22.4 PDF to Excel converter:
 * Detects tables from word X/Y positions (text PDFs & OCR word boxes) or multi-space/tab rows,
 * preserves numeric cells as real Excel numbers, keeps RTL sheet direction for Arabic/Urdu,
 * and writes valid OOXML (.xlsx) with one table per sheet (zero Apache POI).
 */
object PdfToExcelConverter {

    data class DetectedTable(
        val sheetName: String,
        val pageIndex: Int,
        val rows: List<List<String>>,
    ) {
        val columnCount: Int get() = rows.maxOfOrNull { it.size } ?: 0
        val rowCount: Int get() = rows.size
    }

    /**
     * Finds structured multi-column tables across [pages].
     * Returns an empty list when no tables are found (per SPEC 17.14).
     */
    fun detectTables(pages: List<ExtractedPage>): List<DetectedTable> {
        val tables = ArrayList<DetectedTable>()
        var tableCounter = 1

        for (page in pages) {
            val pageTables = detectTablesOnPage(page)
            for (rows in pageTables) {
                val sheetName = "Table $tableCounter (P${page.pageIndex + 1})".take(31)
                tables.add(DetectedTable(sheetName = sheetName, pageIndex = page.pageIndex, rows = rows))
                tableCounter++
            }
        }
        return tables
    }

    private fun detectTablesOnPage(page: ExtractedPage): List<List<List<String>>> {
        val lineCells = mutableListOf<Pair<Float, List<Pair<Float, String>>>>()
        val avgCharW = estimateMedianCharWidth(page)

        for (line in page.lines) {
            val cells = splitLineIntoPositionedCells(line, avgCharW)
            lineCells.add(line.y0 to cells)
        }

        // Group consecutive multi-column lines (>= 2 cells) into candidate table blocks
        val result = ArrayList<List<List<String>>>()
        var currentBlock = ArrayList<List<Pair<Float, String>>>()

        fun flushBlock() {
            if (currentBlock.size >= 2) {
                val aligned = alignBlockToColumns(currentBlock, avgCharW)
                val maxCols = aligned.maxOfOrNull { it.size } ?: 0
                if (aligned.size >= 2 && maxCols >= 2) {
                    result.add(aligned)
                }
            }
            currentBlock = ArrayList()
        }

        for ((_, cells) in lineCells) {
            if (cells.size >= 2) {
                currentBlock.add(cells)
            } else {
                flushBlock()
            }
        }
        flushBlock()
        return result
    }

    private fun estimateMedianCharWidth(page: ExtractedPage): Float {
        val widths = page.lines.flatMap { it.words }
            .filter { it.text.isNotEmpty() && it.x1 > it.x0 }
            .map { (it.x1 - it.x0) / it.text.length.coerceAtLeast(1) }
            .sorted()
        return if (widths.isEmpty()) 6.5f else widths[widths.size / 2].coerceIn(3f, 30f)
    }

    private fun splitLineIntoPositionedCells(
        line: ExtractedLine,
        avgCharW: Float,
    ): List<Pair<Float, String>> {
        if (line.words.size >= 2) {
            val ordered = line.words.sortedBy { it.x0 }
            val gapThreshold = maxOf(avgCharW * 2.1f, line.fontSize * 0.9f)
            val cells = ArrayList<Pair<Float, String>>()
            var curText = StringBuilder(ordered[0].text)
            var curX = ordered[0].x0
            var prevEnd = ordered[0].x1

            for (i in 1 until ordered.size) {
                val w = ordered[i]
                val gap = w.x0 - prevEnd
                if (gap >= gapThreshold) {
                    cells.add(curX to curText.toString().trim())
                    curText = StringBuilder(w.text)
                    curX = w.x0
                } else {
                    curText.append(' ').append(w.text)
                }
                if (w.x1 > prevEnd) prevEnd = w.x1
            }
            cells.add(curX to curText.toString().trim())
            return cells.filter { it.second.isNotEmpty() }
        }

        // Fallback for plain text without word boxes: split on tabs, pipes, or 2+ spaces
        val parts = when {
            line.text.contains('\t') -> line.text.split('\t')
            line.text.contains('|') -> line.text.trim('|').split('|')
            else -> line.text.split(Regex("\\s{2,}"))
        }.map { it.trim() }.filter { it.isNotEmpty() }
        return parts.mapIndexed { idx, s -> (idx * 100f) to s }
    }

    private fun alignBlockToColumns(
        block: List<List<Pair<Float, String>>>,
        avgCharW: Float,
    ): List<List<String>> {
        // Cluster cell X-starts across the block into canonical column anchors
        val allXs = block.flatten().map { it.first }.sorted()
        val tol = maxOf(avgCharW * 3.5f, 18f)
        val anchors = ArrayList<Float>()
        for (x in allXs) {
            val idx = anchors.indexOfFirst { abs(it - x) <= tol }
            if (idx < 0) {
                anchors.add(x)
            } else {
                anchors[idx] = (anchors[idx] + x) * 0.5f
            }
        }
        anchors.sort()
        val colCount = anchors.size.coerceAtLeast(2)

        return block.map { rowCells ->
            val row = MutableList(colCount) { "" }
            for ((cx, txt) in rowCells) {
                var bestCol = 0
                var bestDist = Float.MAX_VALUE
                for (c in anchors.indices) {
                    val d = abs(anchors[c] - cx)
                    if (d < bestDist) {
                        bestDist = d
                        bestCol = c
                    }
                }
                row[bestCol] = if (row[bestCol].isEmpty()) txt else "${row[bestCol]} $txt"
            }
            row
        }
    }

    /** Parses clean numeric strings (integers, decimals, comma-grouped numbers) into Double, else null. */
    fun parseNumericOrNull(raw: String): Double? {
        val t = raw.trim()
        if (t.isEmpty()) return null
        // Allow optional leading minus and comma thousands separators, e.g. "2.600", "1,234.50", "-45"
        if (!Regex("^-?\\d{1,3}(,\\d{3})*(\\.\\d+)?$|^-?\\d+(\\.\\d+)?$").matches(t)) return null
        return t.replace(",", "").toDoubleOrNull()
    }

    /** Writes all [tables] into a valid OOXML `.xlsx` workbook (one table per worksheet). */
    fun writeXlsx(tables: List<DetectedTable>, output: OutputStream) {
        val safeTables = if (tables.isEmpty()) {
            listOf(DetectedTable("Sheet1", 0, listOf(listOf(""))))
        } else {
            tables
        }

        ZipOutputStream(output).use { zip ->
            addEntry(zip, "[Content_Types].xml", buildContentTypes(safeTables.size))
            addEntry(zip, "_rels/.rels", ROOT_RELS_XML)
            addEntry(zip, "xl/workbook.xml", buildWorkbookXml(safeTables))
            addEntry(zip, "xl/_rels/workbook.xml.rels", buildWorkbookRels(safeTables.size))
            addEntry(zip, "xl/styles.xml", STYLES_XML)
            safeTables.forEachIndexed { idx, table ->
                addEntry(zip, "xl/worksheets/sheet${idx + 1}.xml", buildSheetXml(table))
            }
        }
    }

    private fun buildContentTypes(sheetCount: Int): String = buildString {
        append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
        append("<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">")
        append("<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>")
        append("<Default Extension=\"xml\" ContentType=\"application/xml\"/>")
        append("<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>")
        append("<Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>")
        for (i in 1..sheetCount) {
            append("<Override PartName=\"/xl/worksheets/sheet$i.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>")
        }
        append("</Types>")
    }

    private fun buildWorkbookXml(tables: List<DetectedTable>): String = buildString {
        append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
        append("<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" ")
        append("xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\"><sheets>")
        tables.forEachIndexed { idx, t ->
            val safeName = t.sheetName.replace(Regex("[\\\\/*?:\\[\\]]"), " ").trim().ifEmpty { "Sheet${idx + 1}" }.take(31)
            append("<sheet name=\"${PdfPageExtractor.escapeXml(safeName)}\" sheetId=\"${idx + 1}\" r:id=\"rId${idx + 1}\"/>")
        }
        append("</sheets></workbook>")
    }

    private fun buildWorkbookRels(sheetCount: Int): String = buildString {
        append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
        append("<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">")
        for (i in 1..sheetCount) {
            append("<Relationship Id=\"rId$i\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet$i.xml\"/>")
        }
        append("<Relationship Id=\"rId${sheetCount + 1}\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/>")
        append("</Relationships>")
    }

    private fun buildSheetXml(table: DetectedTable): String = buildString {
        val allText = table.rows.flatten().joinToString(" ")
        val isRtl = ReadingOrderFormatter.isRtlText(allText)
        append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
        append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">")
        append("<sheetViews><sheetView workbookViewId=\"0\"${if (isRtl) " rightToLeft=\"1\"" else ""}/></sheetViews>")

        // Auto column widths
        val colCount = table.columnCount.coerceAtLeast(1)
        append("<cols>")
        for (c in 0 until colCount) {
            val maxLen = table.rows.maxOfOrNull { it.getOrNull(c)?.length ?: 0 } ?: 10
            val width = (maxLen + 4).coerceIn(10, 48)
            append("<col min=\"${c + 1}\" max=\"${c + 1}\" width=\"$width\" customWidth=\"1\"/>")
        }
        append("</cols>")

        append("<sheetData>")
        table.rows.forEachIndexed { rIdx, row ->
            val rNum = rIdx + 1
            append("<row r=\"$rNum\">")
            row.forEachIndexed { cIdx, cellVal ->
                val ref = "${colLetter(cIdx)}$rNum"
                val styleAttr = if (rIdx == 0) " s=\"1\"" else ""
                val num = if (rIdx > 0) parseNumericOrNull(cellVal) else null
                if (num != null) {
                    append("<c r=\"$ref\"$styleAttr t=\"n\"><v>$num</v></c>")
                } else {
                    append("<c r=\"$ref\"$styleAttr t=\"inlineStr\"><is><t xml:space=\"preserve\">${PdfPageExtractor.escapeXml(cellVal)}</t></is></c>")
                }
            }
            append("</row>")
        }
        append("</sheetData></worksheet>")
    }

    private fun colLetter(index: Int): String {
        var n = index
        val sb = StringBuilder()
        while (true) {
            sb.insert(0, ('A'.code + (n % 26)).toChar())
            n = n / 26 - 1
            if (n < 0) break
        }
        return sb.toString()
    }

    private fun addEntry(zip: ZipOutputStream, name: String, content: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private const val ROOT_RELS_XML =
        "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
            "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/>" +
            "</Relationships>"

    // Style 0 = normal, Style 1 = bold header with subtle light-blue fill
    private const val STYLES_XML =
        "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<styleSheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">" +
            "<fonts count=\"2\">" +
            "<font><sz val=\"11\"/><name val=\"Calibri\"/></font>" +
            "<font><b/><sz val=\"11\"/><name val=\"Calibri\"/></font>" +
            "</fonts>" +
            "<fills count=\"3\">" +
            "<fill><patternFill patternType=\"none\"/></fill>" +
            "<fill><patternFill patternType=\"gray125\"/></fill>" +
            "<fill><patternFill patternType=\"solid\"><fgColor rgb=\"FFE6EEF8\"/><bgColor indexed=\"64\"/></patternFill></fill>" +
            "</fills>" +
            "<borders count=\"2\">" +
            "<border><left/><right/><top/><bottom/><diagonal/></border>" +
            "<border><left style=\"thin\"/><right style=\"thin\"/><top style=\"thin\"/><bottom style=\"thin\"/><diagonal/></border>" +
            "</borders>" +
            "<cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs>" +
            "<cellXfs count=\"2\">" +
            "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"1\" xfId=\"0\"/>" +
            "<xf numFmtId=\"0\" fontId=\"1\" fillId=\"2\" borderId=\"1\" xfId=\"0\" applyFont=\"1\" applyFill=\"1\" applyBorder=\"1\"/>" +
            "</cellXfs>" +
            "</styleSheet>"
}
