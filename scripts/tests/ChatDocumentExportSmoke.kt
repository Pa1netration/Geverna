package com.geverna.presentation.ui.chat

import java.io.File
import java.util.zip.ZipInputStream

fun main(args: Array<String>) {
    var n = 0
    fun expect(ok: Boolean) { check(ok) { "Check ${n + 1} failed" }; n++ }
    fun reject(source: String) = expect(runCatching { parseDocumentExport(source) }.isFailure)
    fun doc(name: String, body: String) = parseDocumentExport("filename: $name\n$body")
    fun zipParts(bytes: ByteArray): Map<String, String> = buildMap {
        ZipInputStream(bytes.inputStream()).use { z ->
            while (true) {
                val entry = z.nextEntry ?: break
                put(entry.name, z.readBytes().toString(Charsets.UTF_8))
            }
        }
    }
    val text = "Geverna & dunia 😀\n  Malay: Bahasa Melayu\n你好\n"
    val txt = generateDocumentExport(doc("Report.txt", text))
    expect(txt.toString(Charsets.UTF_8) == text)
    val json = """{"items":[1,-2.5e+3,true,false,null,{"name":"Geverna & 世界"}],"empty":{}}"""
    expect(generateDocumentExport(doc("data.json", json)).toString(Charsets.UTF_8) == json)
    listOf("{bad:1}", "{\"a\":}", "[1,]", "[01]", "[1.]", "[1e]", "true false", "\"bad\\q\"", "\"bad\\uXYZ1\"", "[NaN]", "[Infinity]", "[+1]", "[--1]", "[1 2]", "{\"a\":1,}", "[".repeat(34) + "0" + "]".repeat(34)).forEach { reject("filename: data.json\n$it") }
    val csvSource = "Name,Sales,Note\n\"A, B\",-12.5,\"Hello \"\"world\"\"\"\nC,30,\"two\nlines\""
    val csv = doc("sales.csv", csvSource)
    expect(csv.rows[1] == listOf("A, B", "-12.5", "Hello \"world\""))
    expect(csv.rows[2][2] == "two\nlines")
    val csvBytes = generateDocumentExport(csv)
    expect(csvBytes.toString(Charsets.UTF_8).contains("\r\n"))
    expect(parseExportCsv(csvBytes.toString(Charsets.UTF_8).replace("\r\n", "\n")) == csv.rows)
    listOf("A,B\nC", "A,\"unclosed", "A,\"x\"oops", "A,x\"", "A,B\n=1+1,2", "A,B\n+SUM(1),2", "A,B\n-evil,2", "A,B\n\t@cmd,2", "A,B\n＝1,2", "A,B\n\"  =1\",2", "A," + "a".repeat(2049), (1..33).joinToString(","), (1..201).joinToString("\n")).forEach { reject("filename: bad.csv\n$it") }
    listOf("../x.txt", "/x.txt", "x\\y.txt", "a.exe", ".x.txt", "a..b.txt", "a.TXT", "CON.txt", "NUL.pdf", "a".repeat(80) + ".txt").forEach { reject("filename: $it\ntext") }
    reject("name: report.txt\ncontent")
    reject("filename: report.txt\n  ")
    reject("filename: report.txt\n" + "a".repeat(MAX_EXPORT_CHARS + 1))
    reject("filename: report.txt\n\u0000")
    reject("filename: report.docx\n\uD800")
    reject("filename: report.docx\n\uFFFF")
    expect(doc("Report.txt", "a".repeat(MAX_EXPORT_CHARS)).body.length == MAX_EXPORT_CHARS)
    val word = generateDocumentExport(doc("report.docx", text))
    val wp = zipParts(word)
    expect(wp.keys == setOf("[Content_Types].xml", "_rels/.rels", "word/document.xml"))
    expect(wp.getValue("word/document.xml").contains("Geverna &amp; dunia"))
    expect(readOfficeText(word.inputStream(), "docx").contains("Geverna & dunia 😀"))
    expect(readOfficeText(word.inputStream(), "docx").contains("你好"))
    val bookSource = "Name,Count,Code,Formula\nGeverna,42,00123,=1+1\n\"B & <C>\",-12.5,\"0123\",\"text, with comma\""
    val book = generateDocumentExport(doc("data.xlsx", bookSource))
    val sp = zipParts(book)
    expect(sp.keys.size == 5)
    val sheet = sp.getValue("xl/worksheets/sheet1.xml")
    expect(sheet.contains("<c r=\"B2\"><v>42</v></c>"))
    expect(sheet.contains("<c r=\"C2\" t=\"inlineStr\">"))
    expect(sheet.contains("=1+1") && !sheet.contains("<f>"))
    expect(sheet.contains("B &amp; &lt;C&gt;"))
    expect(sp.values.none { it.contains("TargetMode=\"External\"") })
    val extracted = readOfficeText(book.inputStream(), "xlsx")
    expect(extracted.contains("B2: 42") && extracted.contains("C2: 00123") && extracted.contains("D2: =1+1"))
    val wide = generateDocumentExport(doc("wide.xlsx", (1..32).joinToString(",")))
    expect(zipParts(wide).getValue("xl/worksheets/sheet1.xml").contains("r=\"AF1\""))
    val pdf = doc("report.pdf", text)
    expect(pdf.format.mime == "application/pdf")
    expect(generateDocumentExport(pdf) { "%PDF-mock".toByteArray() }.toString(Charsets.UTF_8) == "%PDF-mock")
    expect(runCatching { generateDocumentExport(pdf) }.isFailure)
    expect(runCatching { generateDocumentExport(pdf) { ByteArray(MAX_EXPORT_BYTES + 1) } }.isFailure)
    val fence = "```geverna-document\nfilename: report.txt\n$text\n```\n"
    val answer = "Intro\n\n$fence\nAfter"
    expect(hasArtifactFence(answer))
    expect(answerSlices(answer).joinToString("") { it.text } == answer)
    expect(answerSlices(answer).single { it.artifact != null }.artifact?.kind == "document")
    expect(parseDocumentExport(parseArtifactFence(fence)!!.source).body == text)
    expect(answerSlices("```geverna-document\nfilename: report.txt\nDraft").none { it.artifact != null })
    expect(answerSlices("````text\n$fence````").none { it.artifact != null })
    expect(answerSlices("```csv\nA,B\n1,2\n```").none { it.artifact != null })
    expect(answerSlices("```geverna-document\nfilename: bad.exe\ncontent\n```\n").single().artifact?.kind == "document")
    val longFence = "```geverna-document\nfilename: report.txt\n" + "x".repeat(16000) + "\n```"
    expect(answerSlices(longFence).single().artifact?.kind == "document")
    val multi = fence + "\n" + longFence + "\n```svg\n<svg/>\n```"
    expect(answerSlices(multi).mapNotNull { it.artifact?.kind } == listOf("document", "document", "svg"))
    if (args.isNotEmpty()) {
        val dir = File(args[0]).apply { mkdirs() }
        File(dir, "report.docx").writeBytes(word)
        File(dir, "data.xlsx").writeBytes(book)
        File(dir, "sales.csv").writeBytes(csvBytes)
        File(dir, "data.json").writeText(json)
        File(dir, "report.txt").writeBytes(txt)
    }
    println("$n document export checks passed (PDF adapter mocked)")
}
