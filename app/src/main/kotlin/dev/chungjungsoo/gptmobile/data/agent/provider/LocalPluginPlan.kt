package dev.chungjungsoo.gptmobile.data.agent.provider

import dev.chungjungsoo.gptmobile.data.agent.AgentToolDefinition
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
    return name to args
}
