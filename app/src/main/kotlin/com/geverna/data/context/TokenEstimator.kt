package com.geverna.data.context

import com.geverna.data.model.ChatAttachment
import java.nio.charset.StandardCharsets

object TokenEstimator {
    fun estimateText(text: String?): Int {
        if (text.isNullOrEmpty()) return 0
        return ((text.toByteArray(StandardCharsets.UTF_8).size.toLong() + 3) / 4).toInt()
    }

    fun estimateTurn(turn: ConversationTurn): Int {
        val user = UnifiedTokenBudget.sum(estimateText(turn.userMessage.content),
            sumEstimates(turn.userMessage.attachments, ::estimateAttachment), 8)
        val assistant = turn.assistantMessage?.let {
            UnifiedTokenBudget.sum(estimateText(it.content), sumEstimates(it.attachments, ::estimateAttachment), 8)
        } ?: 0
        return UnifiedTokenBudget.sum(user, assistant)
    }

    private fun <T> sumEstimates(items: List<T>, estimate: (T) -> Int): Int =
        items.fold(0) { total, item -> UnifiedTokenBudget.sum(total, estimate(item)) }

    private fun estimateAttachment(attachment: ChatAttachment): Int {
        // ponytail: image costs vary by model; use a conservative patch estimate until
        // provider usage calibrates the request. This is never presented as a token count.
        val width = attachment.width?.takeIf { it > 0 } ?: 1024
        val height = attachment.height?.takeIf { it > 0 } ?: 1024
        val patches = ((width.toLong() + 31) / 32) * ((height.toLong() + 31) / 32)
        return (patches * 3 + estimateText(attachment.displayName) + 16).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    }

    fun estimateTurns(turns: List<ConversationTurn>): Int = sumEstimates(turns, ::estimateTurn)

    fun estimateEvidence(evidence: List<ToolEvidence>): Int = sumEstimates(evidence) {
        UnifiedTokenBudget.sum(estimateText(it.toolName), estimateText(it.result))
    }

    fun estimateToolDefinition(name: String, description: String, schemaJson: String): Int = UnifiedTokenBudget.sum(estimateText(name), estimateText(description), estimateText(schemaJson), TOOL_DEFINITION_ENVELOPE_TOKENS)

    private const val TOOL_DEFINITION_ENVELOPE_TOKENS = 24
}
