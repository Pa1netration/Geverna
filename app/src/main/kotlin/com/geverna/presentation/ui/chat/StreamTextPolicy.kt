package com.geverna.presentation.ui.chat

import java.util.regex.Pattern
import kotlin.math.ceil

internal const val STREAM_PRESENTATION_CATCH_UP_MS = 100L
private val GRAPHEME_PATTERN = Pattern.compile("\\X")

internal fun nextPresentedText(
    received: String,
    currentlyVisible: String,
    frameDeltaMillis: Long,
    catchUpMillis: Long = STREAM_PRESENTATION_CATCH_UP_MS,
    flush: Boolean = false
): String {
    if (flush || received == currentlyVisible) return received
    if (!received.startsWith(currentlyVisible)) return received
    if (frameDeltaMillis <= 0L) return currentlyVisible
    if (frameDeltaMillis >= catchUpMillis) return received

    val pending = received.length - currentlyVisible.length
    if (pending <= 0) return received

    val fraction = frameDeltaMillis.toDouble() / catchUpMillis.coerceAtLeast(1L)
    val graphemeBudget = ceil(pending * fraction).toInt().coerceAtLeast(1)
    val end = graphemeEnd(received, currentlyVisible.length, graphemeBudget)
    return received.substring(0, end)
}

internal fun takeGraphemes(text: String, maxGraphemes: Int): String =
    text.substring(0, graphemeEnd(text, 0, maxGraphemes))

// Match the remaining suffix directly, without allocating the suffix and concatenating
// it with the visible prefix on every frame. Keep opaque region bounds as before.
private fun graphemeEnd(text: String, start: Int, maxGraphemes: Int): Int {
    if (maxGraphemes <= 0 || start == text.length) return start
    val matcher = GRAPHEME_PATTERN.matcher(text).region(start, text.length)
    var end = start
    repeat(maxGraphemes) {
        if (!matcher.find()) return text.length
        end = matcher.end()
    }
    return end
}
