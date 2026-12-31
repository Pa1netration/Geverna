package com.geverna.data.agent.provider

import com.geverna.data.agent.AgentProviderSession
import com.geverna.data.context.ConversationTurn
import com.geverna.data.database.entity.PlatformV2
import com.geverna.data.network.OpenAIAPI
import javax.inject.Inject

class MistralAdapter @Inject constructor(
    private val openAIAPI: OpenAIAPI,
    private val attachmentEncoder: ProviderAttachmentEncoder
) {
    suspend fun openSession(
        turns: List<ConversationTurn>,
        platform: PlatformV2
    ): AgentProviderSession = openChatCompletionsSession(
        openAIAPI,
        attachmentEncoder.openAIChatMessages(turns, platform.systemPrompt),
        platform
    )
}
