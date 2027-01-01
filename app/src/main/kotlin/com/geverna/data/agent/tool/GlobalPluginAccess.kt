package com.geverna.data.agent.tool

import android.content.Context
import com.geverna.data.database.entity.ToolConnection
import com.geverna.data.database.entity.ToolConnectionType
import com.geverna.data.database.entity.ToolConnectionAuthType
import com.geverna.util.requiresLocalNetworkAccess

/** Explicit, device-local consent; changing the endpoint or auth type invalidates consent. */
object GlobalPluginAccess {
    private val searchEndpoints = mapOf(
        ToolConnectionType.FIRECRAWL to "https://api.firecrawl.dev/v2/search",
        ToolConnectionType.PERPLEXITY to "https://api.perplexity.ai/search",
        ToolConnectionType.EXA to "https://api.exa.ai/search"
    )

    fun isWebSearch(connection: ToolConnection): Boolean = connection.type in searchEndpoints

    fun eligible(connection: ToolConnection): Boolean {
        val url = connection.endpointUrl ?: return false
        if (!url.startsWith("https://", ignoreCase = true) || connection.allowCleartext || requiresLocalNetworkAccess(url)) return false
        if (isWebSearch(connection)) return url == searchEndpoints[connection.type] &&
            connection.authType == (if (connection.type == ToolConnectionType.EXA) ToolConnectionAuthType.API_KEY else ToolConnectionAuthType.BEARER) && connection.secretRef != null
        return connection.type == ToolConnectionType.MCP &&
            (connection.authType == ToolConnectionAuthType.NONE || connection.secretRef != null)
    }

    private fun key(connection: ToolConnection): String {
        val base = "${connection.connectionUid}:${connection.endpointUrl}:${connection.authType}"
        // Search consent cannot be reused for a different connection type, including MCP.
        return if (isWebSearch(connection)) "web-search:${connection.type}:$base" else base
    }
    fun enabled(context: Context, connection: ToolConnection): Boolean = eligible(connection) &&
        context.getSharedPreferences("global_plugin_access", Context.MODE_PRIVATE).getBoolean(key(connection), false)

    fun setEnabled(context: Context, connection: ToolConnection, enabled: Boolean) {
        require(!enabled || eligible(connection))
        context.getSharedPreferences("global_plugin_access", Context.MODE_PRIVATE).edit()
            .putBoolean(key(connection), enabled).apply()
    }
}
