package com.geverna.presentation.ui.chat

import org.junit.Assert.*
import org.junit.Test

class ChatDocumentExportTest {
    private fun doc(name: String, text: String) = parseDocumentExport("filename: $name\n$text")

    @Test fun unicodeTextAndStrictJson() {
        assertEquals("Hello 世界 😀", generateDocumentExport(doc("report.txt", "Hello 世界 😀")).toString(Charsets.UTF_8))
        val json = """{"value":1,"items":[true,null,"世界"]}"""
        assertEquals(json, generateDocumentExport(doc("report.json", json)).toString(Charsets.UTF_8))
        listOf("{x:1}", "[1,]", "[01]", "[NaN]", "[".repeat(34) + "0" + "]".repeat(34)).forEach {
            assertTrue(runCatching { doc("bad.json", it) }.isFailure)
        }
    }

    @Test fun csvQuotesAndFormulaGuard() {
        val source = "Name,Value\n\"A, B\",-2.5\n\"two\nlines\",4"
        val document = doc("report.csv", source)
        assertEquals(listOf("A, B", "-2.5"), document.rows[1])
        assertEquals(document.rows, parseExportCsv(generateDocumentExport(document).toString(Charsets.UTF_8).replace("\r\n", "\n")))
        assertTrue(runCatching { doc("bad.csv", "A,B\n=1+1,2") }.isFailure)
        assertTrue(runCatching { doc("bad.csv", "A,B\nC") }.isFailure)
    }

    @Test fun officeRoundTrip() {
        val word = generateDocumentExport(doc("report.docx", "Geverna & 世界\nSecond paragraph"))
        assertTrue(readOfficeText(word.inputStream(), "docx").contains("Geverna & 世界"))
        val workbook = generateDocumentExport(doc("report.xlsx", "Name,Count,Code\nGeverna,42,001\n=1+1,-2.5,ABC"))
        val text = readOfficeText(workbook.inputStream(), "xlsx")
        assertTrue(text.contains("B2: 42"))
        assertTrue(text.contains("C2: 001"))
        assertTrue(text.contains("A3: =1+1"))
        assertFalse(text.contains("cached formula value"))
    }

    @Test fun rejectUnsafeNamesAndSize() {
        listOf("../report.txt", "CON.txt", "x.exe", "a..b.txt").forEach {
            assertTrue(runCatching { doc(it, "content") }.isFailure)
        }
        assertTrue(runCatching { doc("big.txt", "x".repeat(MAX_EXPORT_CHARS + 1)) }.isFailure)
    }

    @Test fun documentFenceRequiresCompletionAndDoesNotChangeOtherCode() {
        val complete = "```geverna-document\nfilename: report.txt\nHello\n```\n"
        assertEquals("document", answerSlices(complete).single().artifact?.kind)
        assertEquals("Hello", parseDocumentExport(parseArtifactFence(complete)!!.source).body)
        assertNull(parseArtifactFence(complete.substringBeforeLast("```")))
        assertNull(parseArtifactFence("```csv\nA,B\n1,2\n```"))
        assertEquals("svg", answerSlices("```svg\n<svg/>\n```").single().artifact?.kind)
    }
}
