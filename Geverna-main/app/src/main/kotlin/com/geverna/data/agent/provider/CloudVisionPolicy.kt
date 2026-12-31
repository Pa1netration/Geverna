package com.geverna.data.agent.provider

import com.geverna.data.database.entity.PlatformV2
import com.geverna.data.model.ClientType
import java.util.Locale

/** Static declarations, not live model discovery. Unknown endpoints retain their existing behaviour. */
internal enum class CloudVisionCapability { TEXT_ONLY, VISION, UNKNOWN }

internal fun cloudVisionCapability(platform: PlatformV2): CloudVisionCapability {
    val model = platform.model.trim().lowercase(Locale.ROOT)
    com.geverna.data.model.DeepSeekCapabilities.vision(platform.apiUrl, platform.model)?.let {
        return if (it) CloudVisionCapability.VISION else CloudVisionCapability.TEXT_ONLY
    }
    if (platform.compatibleType == ClientType.GROQ) return when (model) {
        "openai/gpt-oss-20b", "openai/gpt-oss-120b", "llama-3.3-70b-versatile", "llama-3.1-8b-instant" -> CloudVisionCapability.TEXT_ONLY
        "qwen/qwen3.6-27b", "meta-llama/llama-4-scout-17b-16e-instruct", "meta-llama/llama-4-maverick-17b-128e-instruct" -> CloudVisionCapability.VISION
        else -> CloudVisionCapability.UNKNOWN
    }
    if (isCloudflareWorkersAi(platform.apiUrl)) return when (model) {
        "@cf/meta/llama-3.2-11b-vision-instruct" -> CloudVisionCapability.VISION
        "@cf/meta/llama-3.3-70b-instruct-fp8-fast", "@cf/meta/llama-3.1-70b-instruct", "@cf/meta/llama-3.1-8b-instruct", "@cf/meta/llama-3.2-3b-instruct", "@cf/meta/llama-3.2-1b-instruct", "@cf/openai/gpt-oss-20b", "@cf/openai/gpt-oss-120b" -> CloudVisionCapability.TEXT_ONLY
        else -> if (model.endsWith("70b-instruct-sd") && model.startsWith("@cf/meta/llama-")) CloudVisionCapability.TEXT_ONLY else CloudVisionCapability.UNKNOWN
    }
    return CloudVisionCapability.UNKNOWN
}

internal fun cloudVisionBlockReason(platform: PlatformV2, hasAttachments: Boolean): String? =
    if (hasAttachments && cloudVisionCapability(platform) == CloudVisionCapability.TEXT_ONLY)
        "Image support unavailable for ${platform.name} (${platform.model}). Select a vision model, remove images, or start a text-only chat if earlier messages contain images."
    else null
