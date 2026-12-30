package com.geverna.data.network

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.contentOrNull

/** Normalize complete image parts from compatible Chat Completions, retaining tool/usage fields. */
internal fun normalizeChatImageResponse(payload: String, acceptImage: (String) -> String?): String {
    val root = runCatching { NetworkClient.openAIJson.parseToJsonElement(payload) as? JsonObject }.getOrNull() ?: return payload
    val choices = root["choices"] as? JsonArray ?: return payload
    var changed = false
    fun JsonObject.string(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull
    fun imageValue(element: JsonElement): String? {
        val part = element as? JsonObject ?: return null
        val type = part.string("type")
        if (type != null && type !in setOf("image_url", "image", "output_image")) return null
        val url = when (val item = part["image_url"]) {
            is JsonObject -> item.string("url")
            is JsonPrimitive -> item.contentOrNull
            else -> null
        } ?: part.string("url") ?: part.string("b64_json")?.let { "data:image/png;base64,$it" }
        return url
    }
    val normalized = choices.map { choice ->
        val obj = choice as? JsonObject ?: return@map choice
        val filtered = obj.string("finish_reason") in setOf("content_filter", "safety", "blocked")
        val map = obj.toMutableMap()
        for (key in listOf("message", "delta")) {
            val item = obj[key] as? JsonObject ?: continue
            val array = item["content"] as? JsonArray
            val images = item["images"] as? JsonArray
            if (array == null && images == null) continue
            val text = StringBuilder()
            if (array == null) item.string("content")?.let(text::append)
            var count = 0
            val seen = mutableSetOf<String>()
            fun appendImage(part: JsonElement) {
                if (filtered || count >= 4) return
                val raw = imageValue(part) ?: return
                if (!seen.add(raw)) return
                val ref = acceptImage(raw)
                if (ref != null) { text.append("\n\n![Image]($ref)\n\n"); count++ }
                else { text.append("\n[Image unavailable: unsupported format or size.]\n"); count++ }
            }
            array?.forEach { part ->
                val p = part as? JsonObject ?: return@forEach
                if (p.string("type") in setOf("text", "output_text")) p.string("text")?.let(text::append)
                else appendImage(p)
            }
            images?.forEach(::appendImage)
            map[key] = JsonObject(item.toMutableMap().apply { remove("images"); put("content", JsonPrimitive(text.toString())) })
            changed = true
        }
        JsonObject(map)
    }
    return if (changed) JsonObject(root.toMutableMap().apply { put("choices", JsonArray(normalized)) }).toString() else payload
}
