package com.geverna.presentation.ui.chat

import org.junit.Assert.*
import org.junit.Test

class ChatAdvancedVisualTest {
    private fun data(type: String, rows: String) = "type: $type\ntitle: Test\nunit: units\n$rows"

    @Test fun nativeChartsAndTwoSeries() {
        for (type in listOf("donut", "area", "timeline", "progress")) {
            assertNotNull(parseChatVisual(data(type, "A | 5\nB | 10")))
        }
        assertNotNull(parseChatVisual(data("scatter", "-2 | 4\n3 | -1")))
        assertNotNull(parseChatVisual(data("radar", "A | 1\nB | 2\nC | 3")))
        val multi = parseChatVisual(data("multi-line", "series: 2025 | 2026\nJan | 2 | 8\nFeb | 5 | -1"))
        assertEquals(listOf(8.0, -1.0), multi?.secondary)
        assertEquals(listOf("2025", "2026"), multi?.seriesNames)
    }

    @Test fun invalidValuesFailClosed() {
        assertNull(parseChatVisual(data("progress", "A | 101")))
        assertNull(parseChatVisual(data("scatter", "NaN | 5\n2 | 6")))
        assertNull(parseChatVisual(data("donut", "A | 0")))
        assertNull(parseChatVisual(data("radar", "A | 1\nB | -2\nC | 3")))
        assertNull(parseChatVisual(data("multi-line", "series: A | B\nJan | 1 | Infinity\nFeb | 3 | 4")))
    }

    @Test fun diagramsHaveExactEdgesAndOrder() {
        val flow = parseChatDiagram("flowchart TD\nA[Start] --> B[Left]\nA --> C[Right]\nB --> D[End]\nC --> D") as? ChatDiagram.Flow
        assertEquals(listOf(listOf("A"), listOf("B", "C"), listOf("D")), flow?.layers)
        assertEquals(listOf("A" to "B", "A" to "C", "B" to "D", "C" to "D"), flow?.edges)
        val sequence = parseChatDiagram("sequenceDiagram\nparticipant A as User\nparticipant B as Server\nA->>B: Request\nB-->>A: Reply") as? ChatDiagram.Sequence
        assertEquals("User", sequence?.participants?.get("A"))
        assertEquals(listOf("Request", "Reply"), sequence?.messages?.map { it.text })
        assertEquals(true, sequence?.messages?.last()?.dashed)
    }

    @Test fun unsupportedDiagramSyntaxIsRejected() {
        assertNull(parseChatDiagram("flowchart TD\nA --> B\nB --> A"))
        assertNull(parseChatDiagram("flowchart TD\nA --> B\nclick A \"https://example.org\""))
        assertNull(parseChatDiagram("flowchart TD\nA[<script>] --> B"))
        assertNull(parseChatDiagram("sequenceDiagram\nA->>A: Self"))
    }
}
