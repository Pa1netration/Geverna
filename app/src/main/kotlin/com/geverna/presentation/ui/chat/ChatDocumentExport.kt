package com.geverna.presentation.ui.chat

import java.io.ByteArrayOutputStream
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

internal const val MAX_EXPORT_CHARS = 16_384
internal const val MAX_EXPORT_BYTES = 2 * 1024 * 1024

internal enum class DocumentExportFormat(val extension: String, val mime: String) {
    TXT("txt", "text/plain"), CSV("csv", "text/csv"), JSON("json", "application/json"),
    PDF("pdf", "application/pdf"),
    DOCX("docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document"),
    XLSX("xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
}

internal data class ChatDocumentExport(val name: String, val format: DocumentExportFormat, val body: String, val rows: List<List<String>> = emptyList())

/** Explicit data-only document envelope. No arbitrary paths, executable code or external resources. */
internal fun parseDocumentExport(source: String): ChatDocumentExport {
    require(source.length <= MAX_EXPORT_CHARS + 100) { "Document exceeds the export limit." }
    val header = source.substringBefore('\n').removeSuffix("\r")
    require(header.startsWith("filename: ") && '\n' in source) { "Expected filename: report.ext followed by document content." }
    val name = header.removePrefix("filename: ")
    require(Regex("[A-Za-z0-9][A-Za-z0-9 _.-]{0,70}\\.(txt|csv|json|pdf|docx|xlsx)").matches(name) && ".." !in name) { "Invalid filename or unsupported extension." }
    val stem = name.substringBeforeLast('.').trimEnd(' ', '.').uppercase(Locale.ROOT)
    require(!Regex("(CON|PRN|AUX|NUL|COM[1-9]|LPT[1-9])(?:\\..*)?").matches(stem)) { "Reserved filename." }
    val format = DocumentExportFormat.entries.first { it.extension == name.substringAfterLast('.') }
    val body = source.substringAfter('\n').replace("\r\n", "\n").replace('\r', '\n')
    require(body.isNotBlank() && body.length <= MAX_EXPORT_CHARS) { "Document is empty or exceeds 16,384 characters." }
    require(body.none { it.isISOControl() && it !in "\n\t" }) { "Unsupported control characters." }
    var i = 0
    while (i < body.length) {
        val c = body[i++]
        require(c != '\uFFFE' && c != '\uFFFF' && !Character.isLowSurrogate(c)) { "Invalid Unicode text." }
        if (Character.isHighSurrogate(c)) require(i < body.length && Character.isLowSurrogate(body[i++])) { "Invalid Unicode text." }
    }
    val rows = if (format == DocumentExportFormat.CSV || format == DocumentExportFormat.XLSX) parseExportCsv(body) else emptyList()
    if (format == DocumentExportFormat.CSV) require(rows.flatten().none(::unsafeCsvCell)) { "CSV contains a possible spreadsheet formula. Use XLSX (literal text) instead." }
    if (format == DocumentExportFormat.JSON) StrictExportJson(body).validate()
    return ChatDocumentExport(name, format, body, rows)
}

/** RFC-style comma-separated values, including quotes, embedded line breaks and doubled quotes. */
internal fun parseExportCsv(text: String): List<List<String>> {
    val rows = mutableListOf<List<String>>()
    val row = mutableListOf<String>()
    val cell = StringBuilder()
    var quoted = false
    var closed = false
    var started = false
    fun finishCell() {
        require(row.size < 32 && cell.length <= 2048) { "Maximum 32 columns and 2,048 characters per cell." }
        row += cell.toString()
        cell.clear()
        closed = false
        started = false
    }
    fun finishRow() {
        finishCell()
        require(rows.size < 200 && (rows.isEmpty() || row.size == rows.first().size)) { "Maximum 200 rows; all rows must have the same number of columns." }
        rows += row.toList()
        row.clear()
    }
    var i = 0
    while (i < text.length) {
        val c = text[i++]
        if (quoted) {
            if (c == '"') {
                if (i < text.length && text[i] == '"') { cell.append('"'); i++ }
                else { quoted = false; closed = true }
            } else cell.append(c)
        } else when (c) {
            ',' -> finishCell()
            '\n' -> finishRow()
            '"' -> { require(!started && !closed) { "Invalid CSV quote." }; quoted = true; started = true }
            else -> { require(!closed) { "Unexpected character after CSV quote." }; cell.append(c); started = true }
        }
    }
    require(!quoted) { "Unclosed CSV quote." }
    if (row.isNotEmpty() || started || closed || text.endsWith(',')) finishRow()
    require(rows.isNotEmpty()) { "No spreadsheet rows." }
    return rows
}

private val canonicalNumber = Regex("-?(0|[1-9][0-9]*)(\\.[0-9]+)?")
private fun numericCell(value: String): Boolean = canonicalNumber.matches(value) && value.count(Char::isDigit) <= 15 && value.toDoubleOrNull()?.isFinite() == true
private fun unsafeCsvCell(value: String): Boolean {
    val trimmed = value.trimStart { it.isWhitespace() || Character.isSpaceChar(it) || it == '\uFEFF' }
    return trimmed.firstOrNull() in listOf('=', '+', '-', '@', '＝', '＋', '－', '＠') && !numericCell(trimmed)
}

/** Strict JSON grammar, bounded nesting, no code evaluation or permissive unquoted values. */
private class StrictExportJson(private val text: String) {
    private var pos = 0
    private fun fail(): Nothing = throw IllegalArgumentException("Invalid JSON or nesting exceeds 32 levels.")
    private fun ws() { while (pos < text.length && text[pos] in " \t\n\r") pos++ }
    private fun take(c: Char): Boolean { ws(); if (text.getOrNull(pos) != c) return false; pos++; return true }
    private fun need(c: Char) { if (!take(c)) fail() }
    fun validate() { value(0); ws(); if (pos != text.length) fail() }
    private fun value(depth: Int) {
        if (depth > 32) fail()
        ws()
        when (text.getOrNull(pos)) {
            '{' -> { pos++; if (!take('}')) { do { ws(); string(); need(':'); value(depth + 1) } while (take(',')); need('}') } }
            '[' -> { pos++; if (!take(']')) { do { value(depth + 1) } while (take(',')); need(']') } }
            '"' -> string()
            't' -> literal("true")
            'f' -> literal("false")
            'n' -> literal("null")
            '-', in '0'..'9' -> number()
            else -> fail()
        }
    }
    private fun literal(value: String) { if (!text.startsWith(value, pos)) fail(); pos += value.length }
    private fun string() {
        if (text.getOrNull(pos++) != '"') fail()
        while (pos < text.length) {
            when (val c = text[pos++]) {
                '"' -> return
                '\\' -> when (text.getOrNull(pos++)) {
                    '"', '\\', '/', 'b', 'f', 'n', 'r', 't' -> Unit
                    'u' -> repeat(4) { if (text.getOrNull(pos++)?.let { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' } != true) fail() }
                    else -> fail()
                }
                else -> if (c < ' ') fail()
            }
        }
        fail()
    }
    private fun digits() { val start = pos; while (text.getOrNull(pos)?.let { it in '0'..'9' } == true) pos++; if (start == pos) fail() }
    private fun number() {
        if (text.getOrNull(pos) == '-') pos++
        if (text.getOrNull(pos) == '0') pos++ else digits()
        if (text.getOrNull(pos) == '.') { pos++; digits() }
        if (text.getOrNull(pos) in listOf('e', 'E')) { pos++; if (text.getOrNull(pos) in listOf('+', '-')) pos++; digits() }
    }
}

private const val CT = "http://schemas.openxmlformats.org/package/2006/content-types"
private const val PR = "http://schemas.openxmlformats.org/package/2006/relationships"
private const val OR = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
private const val WORD = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"
private const val SHEET = "http://schemas.openxmlformats.org/spreadsheetml/2006/main"
private const val XML_HEADER = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
private fun xmlText(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&apos;")
private fun zipDocument(parts: Map<String, String>): ByteArray {
    val bytes = ByteArrayOutputStream()
    ZipOutputStream(bytes).use { zip ->
        parts.forEach { (name, xml) ->
            zip.putNextEntry(ZipEntry(name)); zip.write((XML_HEADER + xml).toByteArray(Charsets.UTF_8)); zip.closeEntry()
        }
    }
    return bytes.toByteArray()
}
private fun contentTypes(overrides: String) = "<Types xmlns=\"$CT\"><Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/><Default Extension=\"xml\" ContentType=\"application/xml\"/>$overrides</Types>"
private fun rel(target: String, type: String) = "<Relationships xmlns=\"$PR\"><Relationship Id=\"rId1\" Type=\"$OR/$type\" Target=\"$target\"/></Relationships>"

private fun wordDocument(body: String): ByteArray {
    val paragraphs = body.split('\n').joinToString("") { line ->
        val runs = line.split('\t').joinToString("<w:tab/>") { "<w:t xml:space=\"preserve\">${xmlText(it)}</w:t>" }
        "<w:p><w:r>$runs</w:r></w:p>"
    }
    return zipDocument(linkedMapOf(
        "[Content_Types].xml" to contentTypes("<Override PartName=\"/word/document.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml\"/>"),
        "_rels/.rels" to rel("word/document.xml", "officeDocument"),
        "word/document.xml" to "<w:document xmlns:w=\"$WORD\"><w:body>$paragraphs<w:sectPr><w:pgSz w:w=\"11906\" w:h=\"16838\"/><w:pgMar w:top=\"1440\" w:right=\"1440\" w:bottom=\"1440\" w:left=\"1440\" w:header=\"720\" w:footer=\"720\" w:gutter=\"0\"/></w:sectPr></w:body></w:document>"
    ))
}
private fun columnName(index: Int): String {
    var n = index + 1
    var name = ""
    while (n > 0) { n--; name = ('A' + n % 26) + name; n /= 26 }
    return name
}
private fun spreadsheet(rows: List<List<String>>): ByteArray {
    val data = rows.mapIndexed { i, row ->
        val cells = row.mapIndexed { j, value ->
            val ref = "${columnName(j)}${i + 1}"
            // Literal strings (including formulas) are never executable cells.
            if (numericCell(value)) "<c r=\"$ref\"><v>$value</v></c>"
            else "<c r=\"$ref\" t=\"inlineStr\"><is><t xml:space=\"preserve\">${xmlText(value)}</t></is></c>"
        }.joinToString("")
        "<row r=\"${i + 1}\">$cells</row>"
    }.joinToString("")
    return zipDocument(linkedMapOf(
        "[Content_Types].xml" to contentTypes("<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/><Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>"),
        "_rels/.rels" to rel("xl/workbook.xml", "officeDocument"),
        "xl/workbook.xml" to "<workbook xmlns=\"$SHEET\" xmlns:r=\"$OR\"><sheets><sheet name=\"Data\" sheetId=\"1\" r:id=\"rId1\"/></sheets></workbook>",
        "xl/_rels/workbook.xml.rels" to rel("worksheets/sheet1.xml", "worksheet"),
        "xl/worksheets/sheet1.xml" to "<worksheet xmlns=\"$SHEET\"><sheetData>$data</sheetData></worksheet>"
    ))
}

internal fun generateDocumentExport(document: ChatDocumentExport, pdf: ((String) -> ByteArray)? = null): ByteArray {
    val bytes = when (document.format) {
        DocumentExportFormat.TXT, DocumentExportFormat.JSON -> document.body.toByteArray(Charsets.UTF_8)
        DocumentExportFormat.CSV -> document.rows.joinToString("\r\n", postfix = "\r\n") { row ->
            row.joinToString(",") { "\"${it.replace("\"", "\"\"")}\"" }
        }.toByteArray(Charsets.UTF_8)
        DocumentExportFormat.DOCX -> wordDocument(document.body)
        DocumentExportFormat.XLSX -> spreadsheet(document.rows)
        DocumentExportFormat.PDF -> requireNotNull(pdf) { "PDF generator unavailable." }(document.body)
    }
    require(bytes.isNotEmpty() && bytes.size <= MAX_EXPORT_BYTES) { "Generated document exceeds 2 MiB or is empty." }
    return bytes
}
