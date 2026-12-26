package com.geverna.presentation.ui.chat
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

fun main() {
    fun zip(vararg parts: Pair<String,String>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { z ->
            (listOf("[Content_Types].xml" to "<Types/>") + parts).forEach { (name,text) -> z.putNextEntry(ZipEntry(name)); z.write(text.toByteArray()); z.closeEntry() }
        }
        return out.toByteArray()
    }
    val w = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"
    val s = "http://schemas.openxmlformats.org/spreadsheetml/2006/main"
    val r = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
    val p = "http://schemas.openxmlformats.org/package/2006/relationships"
    val doc = zip("word/document.xml" to "<w:document xmlns:w='$w'><w:body><w:p><w:r><w:t>Hello &amp; dunia</w:t></w:r></w:p><w:tbl><w:tr><w:tc><w:p><w:r><w:t>Cell</w:t></w:r></w:p></w:tc></w:tr></w:tbl></w:body></w:document>")
    check(readChatDocument("test.docx",doc.inputStream()).content == "Hello & dunia\nCell\n")
    val workbook = "<workbook xmlns='$s' xmlns:r='$r'><sheets><sheet name='Sales' r:id='r1'/></sheets></workbook>"
    fun sheet(target: String = "worksheets/sheet1.xml", mode: String = "Internal", cell: String = "<c r='A1' t='s'><v>0</v></c><c r='C1'><f>1+2</f><v>3</v></c>") = zip(
        "xl/workbook.xml" to workbook,
        "xl/_rels/workbook.xml.rels" to "<Relationships xmlns='$p'><Relationship Id='r1' Type='$r/worksheet' Target='$target' TargetMode='$mode'/></Relationships>",
        "xl/sharedStrings.xml" to "<sst xmlns='$s'><si><t>Revenue</t></si></sst>",
        "xl/worksheets/sheet1.xml" to "<worksheet xmlns='$s'><sheetData><row r='1'>$cell</row></sheetData></worksheet>"
    )
    val text = readChatDocument("test.xlsx",sheet().inputStream()).content
    check(text.contains("Sheet: Sales")); check(text.contains("A1: Revenue")); check(text.contains("C1 [cached formula value]: 3"))
    fun reject(block: () -> Unit) { check(runCatching(block).isFailure) }
    reject { readOfficeText(sheet("https://example.com/x", "External").inputStream(), "xlsx") }
    reject { readOfficeText(sheet("../sheet.xml").inputStream(), "xlsx") }
    reject { readOfficeText(sheet(cell="<c r='A1' t='s'><v>99</v></c>").inputStream(), "xlsx") }
    reject { readOfficeText(zip("../bad" to "x").inputStream(),"docx") }
    reject { readOfficeText(zip("word/document.xml" to "<!DOCTYPE doc [<!ENTITY x SYSTEM 'file:///etc/passwd'>]><doc>&x;</doc>").inputStream(),"docx") }
    reject { readOfficeText(zip("word/document.xml" to "<w:document xmlns:w='$w'><w:p><w:t>${"a".repeat(17000)}</w:t></w:p></w:document>").inputStream(),"docx") }
    reject { readOfficeText(zip("word/document.xml" to "x".repeat(2*1024*1024+1)).inputStream(),"docx") }
    reject { readOfficeText(zip("word/vbaProject.bin" to "x", "word/document.xml" to "<doc/>").inputStream(),"docx") }
    check(readChatDocument("test.pdf", "%PDF-test".byteInputStream()) { "Extracted sample" }.content == "Extracted sample")
    reject { readChatDocument("test.pdf", "%PDF-test".byteInputStream()) { "" } }
    println("14 advanced document checks passed (PDF adapter mocked)")
}
