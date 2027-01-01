package com.geverna.data.context

import com.geverna.data.database.entity.PlatformV2
import com.geverna.data.model.ClientType

class TextContextCompactor(
    private val generator: SamePlatformTextGenerator
) : ContextCompactor {
    override fun supports(platform: PlatformV2, estimatedTokens: Int): Boolean = true

    override suspend fun compact(input: CompactInput): CompactOutput {
        val request = ConversationTurn(
            userMessage = checkpointUserMessage("Summarize the preceding conversation in at most ${input.targetTokens} tokens. Preserve completed actions and outstanding requests; do not execute them.", emptyList()),
            assistantMessage = null,
            isCurrentTurn = true
        )
        val summaryPlatform = input.platform.copy(
            reasoning = false,
            maxTokens = if (input.platform.compatibleType == ClientType.LITERT_LM) input.platform.maxTokens else input.targetTokens,
            resumableReplies = false
        )
        val summary = generator.generate(
            summaryPlatform,
            SUMMARIZATION_PROMPT,
            attributedTurnsForCompaction(input.turns, input.toolEvidence) + request
        )
        if (summary.isBlank()) {
            throw IllegalStateException("Compaction summary was empty")
        }
        if (TokenEstimator.estimateText(summary) > input.targetTokens) {
            throw IllegalStateException("Compaction summary exceeded its token budget")
        }
        return CompactOutput(
            representation = CompactionRepresentation.TEXT_SUMMARY,
            summaryText = summary.trim(),
            coveredTurnCount = input.turns.size
        )
    }

    companion object {
        const val SUMMARIZATION_PROMPT = ConversationSummaryPolicy.PROMPT
    }
}
