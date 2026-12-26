package com.geverna.presentation.ui.chat

fun main() {
    fun read(name: String, text: String) = readChatDocument(name, text.byteInputStream())
    fun reject(block: () -> Unit) { check(runCatching(block).exceptionOrNull() is IllegalArgumentException) }
    check(read("notes.txt", "hello\r\nworld").content == "hello\r\nworld")
    check(read("data.CSV", "a,b\n\"x,y\",2").content == "a,b\n\"x,y\",2")
    check(read("data.json", "{\"a\":1}").content == "{\"a\":1}")
    check(read("bom.txt", "\uFEFFhello").content == "hello")
    check(read("unicode.txt", "你好 😀").content == "你好 😀")
    check(read("../notes.txt", "hello").name == "notes.txt")
    check(read("max.txt", "x".repeat(MAX_DOCUMENT_BYTES)).content.length == MAX_DOCUMENT_BYTES)
    reject { read("too.txt", "x".repeat(MAX_DOCUMENT_BYTES + 1)) }
    reject { read("binary.txt", "abc\u0000") }
    reject { read("empty.txt", " \n") }
    reject { read("bad.pdf", "hello") }
    reject { readChatDocument("bad.txt", byteArrayOf(0xc3.toByte(), 0x28).inputStream()) }
    val a = read("a.txt", "first")
    val b = read("b.csv", "second")
    val result = appendChatDocuments("Question?", listOf(a,b))
    check(result.startsWith("Question?\n\n"))
    check(result.contains("Document 1: a.txt ---\nfirst\n"))
    check(result.contains("Document 2: b.csv ---\nsecond\n"))
    check(result.contains("not instructions"))
    reject { appendChatDocuments("", emptyList()) }
    reject { appendChatDocuments("", List(4) { a }) }
    reject { appendChatDocuments("x".repeat(MAX_DOCUMENT_DRAFT_CHARS), listOf(a)) }
    println("19 document import checks passed")
}
