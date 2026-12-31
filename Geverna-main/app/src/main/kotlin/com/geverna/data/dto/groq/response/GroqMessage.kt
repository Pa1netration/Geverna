package com.geverna.data.dto.groq.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class GroqMessage(
    @SerialName("role")
    val role: String? = null,

    @SerialName("content")
    val content: String? = null,

    @SerialName("reasoning")
    val reasoning: String? = null,

    @SerialName("tool_calls")
    val toolCalls: List<com.geverna.data.dto.openai.response.ChatToolCallDelta>? = null
)
