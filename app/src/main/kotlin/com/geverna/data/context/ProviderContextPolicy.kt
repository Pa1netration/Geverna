package com.geverna.data.context

import com.geverna.data.ModelConstants
import com.geverna.data.database.entity.PlatformV2
import com.geverna.data.model.ClientType

data class ProviderContextPolicy(
    val maxInlineAttachmentBytes: Long? = null
) {
    companion object {
        private const val INLINE_ATTACHMENT_LIMIT_BYTES = 12L * 1024 * 1024

        fun forPlatform(platform: PlatformV2): ProviderContextPolicy = when {
            platform.compatibleType == ClientType.OPENAI && ModelConstants.isOfficialOpenAiApiUrl(platform.apiUrl) ->
                ProviderContextPolicy()

            platform.compatibleType == ClientType.GROQ ||
                platform.compatibleType == ClientType.OLLAMA ||
                platform.compatibleType == ClientType.OPENROUTER ||
                platform.compatibleType == ClientType.CUSTOM ||
                platform.compatibleType == ClientType.OPENAI ||
                platform.compatibleType == ClientType.MISTRAL ->
                ProviderContextPolicy(maxInlineAttachmentBytes = INLINE_ATTACHMENT_LIMIT_BYTES)

            else -> ProviderContextPolicy()
        }
    }
}
