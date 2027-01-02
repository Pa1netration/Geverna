package com.geverna.data.agent.provider

import com.geverna.data.agent.AgentToolDefinition
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Test
import org.junit.Assert.*

class LocalPluginPlanTest {
    private val tool = AgentToolDefinition("mcp__demo__read", "Read", Json.parseToJsonElement("""{"properties":{"id":{"type":"string"}},"required":["id"]}""") as JsonObject, true)
    @Test fun acceptsKnownReadTool() {
        assertNotNull(parseLocalPluginPlan("""{"tool":"mcp__demo__read","arguments":{"id":"1"}}""", listOf(tool)))
    }
    @Test fun rejectsUnknownOrMissingArguments() {
        assertNull(parseLocalPluginPlan("""{"tool":"unknown","arguments":{"id":"1"}}""", listOf(tool)))
        assertNull(parseLocalPluginPlan("""{"tool":"mcp__demo__read","arguments":{}}""", listOf(tool)))
        assertNull(parseLocalPluginPlan("""{"tool":"mcp__demo__read","arguments":{"id":"1"}}""", listOf(tool.copy(readOnly = false))))
    }
    @Test fun rejectsWrongTypesAndExtraKeys() {
        assertNull(parseLocalPluginPlan("""{"tool":"mcp__demo__read","arguments":{"id":1}}""", listOf(tool)))
        assertNull(parseLocalPluginPlan("""{"tool":"mcp__demo__read","arguments":{"id":"1","extra":true}}""", listOf(tool)))
        assertNull(parseLocalPluginPlan("""{"tool":"mcp__demo__read","arguments":{"id":null}}""", listOf(tool)))
    }
}
