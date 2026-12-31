package com.geverna.presentation.ui.setting

/** Bundled presets are configuration only: no network calls or consent on discovery. */
internal data class PluginPreset(
    val id: String,
    val name: String,
    val endpoint: String,
    val auth: String,
    val category: String,
    val description: String,
    val authenticationLabel: String,
) {
    fun matches(alias: String, url: String?): Boolean =
        alias == id || url?.trimEnd('/') == endpoint.trimEnd('/')

    fun matchesQuery(query: String): Boolean = query.trim().split(Regex("\\s+")).all { term ->
        listOf(id, name, description, category, authenticationLabel, endpoint).any { it.contains(term, ignoreCase = true) }
    }

    companion object {
        val catalog = listOf(
            PluginPreset("daash", "Daash", "https://mcp.garmin.daash.run/mcp", "OAUTH", "Sports", "Garmin MCP integration", "OAuth"),
            PluginPreset("microsoft_learn", "Microsoft Learn", "https://learn.microsoft.com/api/mcp", "NONE", "Developer", "Search official Microsoft documentation and code samples", "No login required"),
            PluginPreset("context7_key", "Context7 (API key)", "https://mcp.context7.com/mcp", "BEARER", "Developer", "Alternative connection using a Context7 API key", "Bearer API key"),
            PluginPreset("context7", "Context7", "https://mcp.context7.com/mcp/oauth", "OAUTH", "Developer", "Library documentation and code examples", "OAuth"),
        )
    }
}
