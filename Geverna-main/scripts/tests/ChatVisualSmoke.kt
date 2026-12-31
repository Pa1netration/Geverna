package com.geverna.presentation.ui.chat

fun main() {
    fun chart(type: String, values: String) = "type: $type\ntitle: Test\nunit: count\n$values"
    check(parseChatVisual(chart("bar", "A | -2\nB | 4"))?.points?.size == 2)
    check(parseChatVisual(chart("pie", "A | 1\nB | 2")) != null)
    check(parseChatVisual(chart("line", "A | 1\nB | 2")) != null)
    check(parseChatVisual(chart("stats", "A | 12")) != null)
    check(parseChatVisual(chart("pie", "A | -1\nB | 2")) == null)
    check(parseChatVisual(chart("pie", "A | 0")) == null)
    check(parseChatVisual(chart("line", "A | 1")) == null)
    check(parseChatVisual(chart("bar", "A | NaN")) == null)
    check(parseChatVisual(chart("bar", "A | Infinity")) == null)
    check(parseChatVisual(chart("bar", "A | 1\nA | 2")) == null)
    check(parseChatVisual(chart("html", "A | 1")) == null)
    check(parseChatVisual(chart("bar", (1..13).joinToString("\n") { "A$it | $it" })) == null)
    check(parseChatVisual(chart("bar", "A | 1000000000001")) == null)
    val fence = "```geverna-chart\n${chart("bar", "A | 1\nB | 2")}\n```\n"
    val text = "**Paragraph** with words.\n\n".repeat(250) + fence + "\n" + "x".repeat(160) + "😀".repeat(4000) + "\nEND"
    val parts = answerSlices(text)
    check(parts.joinToString("") { it.text } == text)
    check(parts.any { it.markdown && it.text == fence })
    check(parts.all { if (it.markdown) fitsDirectTextField(it.text) else fitsTextChunk(it.text) })
    check(parts.none { it.text.lastOrNull()?.let(Character::isHighSurrogate) == true })
    check(answerSlices("short").single().markdown)
    val giant = "```text\n" + "x".repeat(10000) + "\n```\n"
    check(answerSlices(giant).joinToString("") { it.text } == giant)
    check(answerSlices(giant).all { !it.markdown })
    println("20 checks passed")
}
