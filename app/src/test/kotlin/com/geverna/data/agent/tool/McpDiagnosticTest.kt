package com.geverna.data.agent.tool

import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Test

class McpDiagnosticTest {
    @Test fun `reports DNS failure without raw error message`() {
        val result = safeMcpDiagnostic(McpDiagnosticException("MCP initialization", java.net.UnknownHostException("secret-token")))
        assertTrue(result.contains("MCP initialization"))
        assertTrue(result.contains("DNS lookup failed"))
        assertFalse(result.contains("secret-token"))
    }
    @Test fun `reports OAuth failure without credentials`() {
        val result = safeMcpDiagnostic(McpDiagnosticException("Authentication preparation", McpOAuthException("secret-token")))
        assertTrue(result.contains("Authentication preparation"))
        assertTrue(result.contains("OAuth credentials"))
        assertFalse(result.contains("secret-token"))
    }
}
