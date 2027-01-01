package com.geverna.presentation.ui.chat

import java.util.regex.Pattern
import kotlin.math.ceil

fun main() {
    val pattern = Pattern.compile("\\X")
    fun reference(received: String, visible: String, delta: Long, limit: Long, flush: Boolean): String {
        if (flush || received == visible || !received.startsWith(visible)) return received
        if (delta <= 0L) return visible
        if (delta >= limit) return received
        val suffix = received.substring(visible.length)
        if (suffix.isEmpty()) return received
        val budget = ceil(suffix.length * (delta.toDouble() / limit.coerceAtLeast(1L))).toInt().coerceAtLeast(1)
        val matcher = pattern.matcher(suffix)
        var end = 0
        repeat(budget) {
            if (!matcher.find()) return received
            end = matcher.end()
        }
        return visible + suffix.substring(0, end)
    }
    val samples = listOf("", "abc", "e\u0301abc", "👨‍👩‍👧‍👦e\u0301🇲🇾日本語", "🇲🇾🇸🇬🇮🇩", "\r\nhello", "한글क्‍ष", "a\u0301b", "Geverna ".repeat(4096) + "👨‍👩‍👧‍👦e\u0301🇲🇾日本語")
    var count = 0
    for (text in samples) {
        val boundaries = mutableListOf(0)
        val matcher = pattern.matcher(text)
        while (matcher.find()) boundaries += matcher.end()
        // Include arbitrary short offsets as well, including a provider chunk splitting Unicode.
        val offsets = if (text.length < 100) (0..text.length).toList() else listOf(0, 100, boundaries[boundaries.size - 5], text.length)
        for (offset in offsets) {
            for (delta in listOf(0L, 1L, 16L, 99L, 100L, 200L)) {
                val visible = text.substring(0, offset)
                for (flush in listOf(false, true)) {
                    check(nextPresentedText(text, visible, delta, 100L, flush) == reference(text, visible, delta, 100L, flush)) {
                        "Regression at offset $offset, delta $delta, length ${text.length}"
                    }
                    count++
                }
            }
        }
    }
    check(takeGraphemes("👨‍👩‍👧‍👦x", 1) == "👨‍👩‍👧‍👦"); count++
    check(takeGraphemes("abc", 0).isEmpty()); count++
    check(nextPresentedText("replacement", "old", 16) == "replacement"); count++
    val text = "x".repeat(10000)
    var visible = ""
    var remaining = 100L
    repeat(7) { visible = nextPresentedText(text, visible, 16L, remaining); remaining = (remaining - 16L).coerceAtLeast(1L) }
    check(visible == text); count++
    println("PASS: $count stream text checks")
}
