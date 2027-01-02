package com.geverna.data.agent.provider

import com.geverna.data.agent.AgentToolDefinition
import kotlinx.serialization.json.*

internal fun parseLocalPluginPlan(raw: String, tools: List<AgentToolDefinition>): Pair<String, JsonObject>? {
    if (raw.length > 8192) return null
    val obj = runCatching { Json.parseToJsonElement(raw.trim()) as? JsonObject }.getOrNull() ?: return null
    if (obj.keys != setOf("tool", "arguments")) return null
    val name = (obj["tool"] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: return null
    val args = obj["arguments"] as? JsonObject ?: return null
    val tool = tools.firstOrNull { it.name == name && it.readOnly } ?: return null
    val props = tool.inputSchema["properties"] as? JsonObject ?: JsonObject(emptyMap())
    val required = (tool.inputSchema["required"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.content }
    if (!args.keys.containsAll(required) || !props.keys.containsAll(args.keys)) return null
    if (args.any { (key, value) ->
        val schema = props[key] as? JsonObject ?: return@any true
        val type = (schema["type"] as? JsonPrimitive)?.content
        !when (type) {
            "string" -> value is JsonPrimitive && value.isString
            "boolean" -> value is JsonPrimitive && !value.isString && value.booleanOrNull != null
            "integer" -> value is JsonPrimitive && !value.isString && value.longOrNull != null
            "number" -> value is JsonPrimitive && !value.isString && value.doubleOrNull?.isFinite() == true
            "array" -> value is JsonArray
            "object" -> value is JsonObject
            "null" -> value == JsonNull
            else -> true // Complex schema constraints remain the responsibility of the tool.
        }
    }) return null
    return name to args
}
