package com.geverna.presentation.ui.chat

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.StringReader
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element
import org.xml.sax.InputSource

internal const val MAX_BINARY_DOCUMENT_BYTES = 8 * 1024 * 1024
private const val MAX_XML_BYTES = 2 * 1024 * 1024
private const val MAX_ARCHIVE_BYTES = 16 * 1024 * 1024

internal fun readBoundedDocument(input: InputStream, limit: Int): ByteArray {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (true) {
        val n = input.read(buffer)
        if (n < 0) break
        require(n > 0 && n <= limit - out.size()) { "Document exceeds processing limit." }
        out.write(buffer, 0, n)
    }
    return out.toByteArray()
}

internal class DocumentText {
    private val text = StringBuilder()
    fun append(value: String) {
        require(value.length <= MAX_DOCUMENT_BYTES - text.length) { "Extracted text exceeds 16 Ki characters. Choose a shorter document." }
        text.append(value)
    }
    override fun toString(): String = text.toString()
}

private fun xml(bytes: ByteArray): Element {
    val value = Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
        .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString().removePrefix("\uFEFF")
    // No DTD, entity declarations or other markup declarations; comments are discarded.
    val clean = value.replace(Regex("<!--(?s:.*?)-->"), "")
    require(!clean.contains("<!") && !clean.contains('\u0000')) { "Unsupported XML declaration." }
    val factory = DocumentBuilderFactory.newInstance().apply {
        isNamespaceAware = true
        isExpandEntityReferences = false
    }
    val builder = factory.newDocumentBuilder()
    builder.setEntityResolver { _, _ -> throw IllegalArgumentException("External XML entities are forbidden.") }
    return builder.parse(InputSource(StringReader(clean))).documentElement
}

private fun Element.elements(ns: String, tag: String): List<Element> {
    val nodes = getElementsByTagNameNS(ns, tag)
    require(nodes.length <= 20000) { "Too many document elements." }
    return List(nodes.length) { nodes.item(it) as Element }
}
private const val W = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"
private const val S = "http://schemas.openxmlformats.org/spreadsheetml/2006/main"
private const val R = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
private const val P = "http://schemas.openxmlformats.org/package/2006/relationships"

internal fun readOfficeText(input: InputStream, extension: String): String {
    val bytes = readBoundedDocument(input, MAX_BINARY_DOCUMENT_BYTES)
    require(bytes.size >= 4 && bytes[0] == 80.toByte() && bytes[1] == 75.toByte()) { "Not an Office ZIP document." }
    val parts = mutableMapOf<String, ByteArray>()
    val seen = mutableSetOf<String>()
    var expanded = 0
    ZipInputStream(bytes.inputStream()).use { zip ->
        while (true) {
            val entry = zip.nextEntry ?: break
            val name = entry.name
            require(seen.add(name) && seen.size <= 256 && !name.startsWith('/') && !name.contains('\\') && name.split('/').none { it == ".." }) { "Invalid or oversized Office archive." }
            val part = readBoundedDocument(zip, minOf(MAX_XML_BYTES, MAX_ARCHIVE_BYTES - expanded))
            expanded += part.size
            if (!entry.isDirectory && (name.endsWith(".xml") || name.endsWith(".rels"))) parts[name] = part
            zip.closeEntry()
        }
    }
    fun part(name: String): Element = xml(requireNotNull(parts[name]) { "Missing Office document part." })
    require("[Content_Types].xml" in parts) { "Not an Office document." }
    require(seen.none { it.endsWith("vbaProject.bin", ignoreCase = true) }) { "Macro-enabled documents are not supported." }
    val out = DocumentText()
    when (extension) {
        "docx" -> {
            val root = part("word/document.xml")
            require(root.namespaceURI == W && root.localName == "document") { "Unsupported Word document." }
            root.elements(W, "p").forEach { p ->
                p.elements(W, "t").forEach { out.append(it.textContent) }
                out.append("\n")
            }
        }
        "xlsx" -> {
            val book = part("xl/workbook.xml")
            require(book.namespaceURI == S && book.localName == "workbook") { "Unsupported Excel workbook." }
            val rels = part("xl/_rels/workbook.xml.rels").elements(P, "Relationship").associateBy { it.getAttribute("Id") }
            val shared = parts["xl/sharedStrings.xml"]?.let { xml(it).elements(S, "si").map { si -> si.elements(S, "t").joinToString("") { it.textContent } } }.orEmpty()
            val sheets = book.elements(S, "sheet")
            require(sheets.size in 1..16) { "Workbook must have 1–16 sheets." }
            sheets.forEach { sheet ->
                val rel = requireNotNull(rels[sheet.getAttributeNS(R, "id")]) { "Missing worksheet relationship." }
                require(rel.getAttribute("TargetMode").isEmpty() || rel.getAttribute("TargetMode") == "Internal") { "External worksheet is unsupported." }
                require(rel.getAttribute("Type") == "$R/worksheet") { "Unsupported worksheet type." }
                val target = rel.getAttribute("Target")
                val path = if (target.startsWith('/')) target.drop(1) else "xl/$target"
                require(Regex("xl/worksheets/[A-Za-z0-9_.-]+\\.xml").matches(path)) { "Unsupported worksheet path." }
                val root = part(path)
                require(root.namespaceURI == S && root.localName == "worksheet") { "Invalid worksheet." }
                out.append("\nSheet: ${sheet.getAttribute("name")}\n")
                root.elements(S, "row").forEach { row ->
                    row.elements(S, "c").forEach { c ->
                        val ref = c.getAttribute("r")
                        require(Regex("[A-Z]{1,3}[1-9][0-9]{0,6}").matches(ref)) { "Unsupported cell reference." }
                        val raw = c.elements(S, "v").firstOrNull()?.textContent.orEmpty()
                        val v = when (c.getAttribute("t")) {
                            "s" -> requireNotNull(raw.toIntOrNull()?.let { shared.getOrNull(it) }) { "Invalid shared string." }
                            "inlineStr" -> c.elements(S, "t").joinToString("") { it.textContent }
                            else -> raw
                        }
                        val formula = if (c.elements(S, "f").isNotEmpty()) " [cached formula value]" else ""
                        out.append("$ref$formula: $v\n")
                    }
                }
            }
        }
        else -> throw IllegalArgumentException("Unsupported Office format.")
    }
    return out.toString().also { require(it.isNotBlank()) { "No extractable document text." } }
}
