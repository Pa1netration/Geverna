package com.geverna.data.model

import java.net.URI
import java.util.Locale

/** Static capability declarations for the official HTTPS Chat Completions endpoint only. */
internal object DeepSeekCapabilities {
    private val flashModels = setOf("deepseek-flash", "deepseek-v4-flash", "deepseek-v4-flash-vision-exp")
    private val supportedModels = flashModels + "deepseek-v4-pro"

    fun officialEndpoint(url: String): Boolean = runCatching {
        val uri = URI(url.trim())
        uri.scheme.equals("https", true) && uri.host.equals("api.deepseek.com", true) &&
            uri.rawUserInfo == null && uri.rawQuery == null && uri.rawFragment == null &&
            uri.port in listOf(-1, 443) && uri.path.trimEnd('/') in listOf("", "/v1")
    }.getOrDefault(false)

    private fun normalized(model: String) = model.trim().lowercase(Locale.ROOT)
    fun supported(url: String, model: String) = officialEndpoint(url) && normalized(model) in supportedModels
    fun vision(url: String, model: String): Boolean? = if (!supported(url, model)) null else normalized(model) in flashModels
    fun contextTokens(url: String, model: String): Int? = if (supported(url, model)) 1_000_000 else null
    const val MAX_OUTPUT_TOKENS = 393_216
    fun outputCap(requested: Int?): Int? = requested?.takeIf { it > 0 }?.coerceAtMost(MAX_OUTPUT_TOKENS)
    fun defaultOutputReserve(thinking: Boolean, effort: String?): Int = when {
        !thinking -> 8_192
        effort == "max" -> 131_072
        else -> 65_536
    }
    val efforts = listOf(ThinkingEffort.LOW, ThinkingEffort.HIGH, ThinkingEffort.MAX)
    fun effort(value: ThinkingEffort): String = when (value) {
        ThinkingEffort.MINIMAL, ThinkingEffort.LOW -> "low"
        ThinkingEffort.MEDIUM, ThinkingEffort.HIGH -> "high"
        ThinkingEffort.MAX -> "max"
    }
    // The existing conversation store does not preserve exact reasoning replay for every tool round.
    fun thinkingEnabled(requested: Boolean, hasTools: Boolean) = requested && !hasTools
}
