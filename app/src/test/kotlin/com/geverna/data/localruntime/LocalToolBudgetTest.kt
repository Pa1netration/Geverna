package com.geverna.data.localruntime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalToolBudgetTest {
    @Test
    fun smallResultsAreUnchanged() {
        assertEquals("small result", boundedLocalToolResult("small result", 1024))
    }

    @Test
    fun longResultsStayWithinBudgetWithoutBreakingUtf8() {
        val result = boundedLocalToolResult("😀数据".repeat(2000), 1024)
        assertTrue(result.toByteArray(Charsets.UTF_8).size <= 2048)
        assertTrue(result.contains("Tool result truncated"))
        assertFalse(result.contains('\uFFFD'))
    }
}
