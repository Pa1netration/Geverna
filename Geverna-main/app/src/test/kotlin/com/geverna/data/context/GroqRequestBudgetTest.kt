package com.geverna.data.context

import com.geverna.data.database.entity.PlatformV2
import com.geverna.data.model.ClientType
import org.junit.Assert.assertEquals
import org.junit.Test

class GroqRequestBudgetTest {
    private val platform = PlatformV2(name = "Groq", compatibleType = ClientType.GROQ,
        apiUrl = "https://api.groq.com/openai/v1", model = "openai/gpt-oss-120b", reasoning = true)

    @Test fun `gpt oss reserves fewer output tokens than the observed rate limit`() {
        assertEquals(1536, resolvedOutputTokenCap(platform))
        assertEquals(1536, outputReserveTokens(platform, true))
        assertEquals(512, resolvedOutputTokenCap(platform.copy(maxTokens = 512)))
        assertEquals(1536, resolvedOutputTokenCap(platform.copy(maxTokens = 8192)))
        assertEquals(1536, resolvedOutputTokenCap(platform.copy(reasoning = false)))
    }

    @Test fun `other Groq reasoning model retains original budget`() {
        assertEquals(8192, resolvedOutputTokenCap(platform.copy(model = "qwen/qwen3-32b")))
    }
}
