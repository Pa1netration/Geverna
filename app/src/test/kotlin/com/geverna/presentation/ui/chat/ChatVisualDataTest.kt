package com.geverna.presentation.ui.chat

import org.junit.Assert.*
import org.junit.Test

class ChatVisualDataTest {
    private fun data(type: String, rows: String) = "type: $type\ntitle: Example\nunit: items\n$rows"

    @Test fun supportedTypes() {
        listOf("bar", "pie", "line", "stats").forEach { type ->
            assertNotNull(parseChatVisual(data(type, "A | 1\nB | 2")))
        }
    }

    @Test fun malformedValuesFallBackToSource() {
        listOf("NaN", "Infinity", "1e999", "<script>", "1,000").forEach { value ->
            assertNull(parseChatVisual(data("bar", "A | $value")))
        }
        assertNull(parseChatVisual(data("pie", "A | -1\nB | 2")))
        assertNull(parseChatVisual(data("pie", "A | 0")))
        assertNull(parseChatVisual(data("line", "A | 1")))
        assertNull(parseChatVisual(data("bar", "A | 1\nA | 2")))
    }

    @Test fun longAnswerKeepsAllTextAndCompleteChartFence() {
        val chart = "```geverna-chart\n${data("bar", "A | 1\nB | 2")}\n```\n"
        val answer = "**Paragraph**\n\n".repeat(500) + chart + "😀".repeat(3000) + "\nEnd"
        val slices = answerSlices(answer)
        assertEquals(answer, slices.joinToString("") { it.text })
        assertTrue(slices.any { it.markdown && it.text == chart })
        assertTrue(slices.all { if (it.markdown) fitsDirectTextField(it.text) else fitsTextChunk(it.text) })
        assertTrue(slices.none { it.text.lastOrNull()?.let(Character::isHighSurrogate) == true })
    }
}
