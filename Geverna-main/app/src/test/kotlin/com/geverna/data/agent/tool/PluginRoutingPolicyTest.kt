package com.geverna.data.agent.tool

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PluginRoutingPolicyTest {
    private fun requested(query: String, selection: String? = null, uid: String = "daash-id") =
        PluginRoutingPolicy.connectionRequested(query, selection, uid, "Daash", "daash")

    @Test fun `general greeting does not expose tools`() {
        assertTrue(PluginRoutingPolicy.isGreeting("Hello."))
        assertTrue(PluginRoutingPolicy.isGreeting("Hai!"))
        assertFalse(PluginRoutingPolicy.dateRequested("hello"))
        assertFalse(requested("Hello."))
        assertFalse(requested("Explain Python"))
    }

    @Test fun `off overrides explicit names and slash commands`() {
        assertFalse(requested("@daash", ""))
        assertFalse(requested("/plugin daash", ""))
    }

    @Test fun `manual selection overrides automatic matching`() {
        assertTrue(requested("Give a summary", "daash-id"))
        assertFalse(requested("Daash", "other-id"))
        assertTrue(requested("@daash buat analisis"))
        assertFalse(requested("daashmore"))
        assertTrue(requested("/plugin get summary"))
    }

    @Test fun `built in tools only for relevant requests`() {
        assertTrue(PluginRoutingPolicy.dateRequested("Apakah tarikh hari ini?"))
        assertTrue(PluginRoutingPolicy.dateRequested("What is the current date?"))
        assertTrue(PluginRoutingPolicy.webSearchRequested("Cari maklumat terkini"))
        assertFalse(PluginRoutingPolicy.webSearchRequested("Write Python"))
        assertTrue(PluginRoutingPolicy.urlRequested("Read https://example.com"))
        assertFalse(PluginRoutingPolicy.urlRequested("Hello"))
    }
}
