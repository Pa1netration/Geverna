package com.geverna.presentation.ui.setting

import org.json.JSONObject
import java.net.URI
import com.geverna.data.database.entity.ToolConnection

internal data class PluginManifest(val id: String, val name: String, val endpoint: String, val auth: String) {
    fun encode(): String = JSONObject().apply {
        put("manifestVersion", 1); put("id", id); put("name", name)
        put("connection", JSONObject().apply {
            put("transport", "streamable-http"); put("url", endpoint); put("authentication", auth.lowercase())
        })
        put("permissions", JSONObject().put("aiChatDefault", false).put("confirmWriteActions", true))
    }.toString(2)

    companion object {
        const val MAX_BYTES = 32 * 1024
        val daash = PluginManifest("daash", "Daash", "https://mcp.garmin.daash.run/mcp", "OAUTH")
        fun decode(raw: String): PluginManifest {
            require(raw.encodeToByteArray().size <= MAX_BYTES) { "Manifest too large" }
            val obj = JSONObject(raw)
            require(obj.getInt("manifestVersion") == 1) { "Unsupported manifest version" }
            val connection = obj.getJSONObject("connection")
            require(connection.getString("transport") == "streamable-http") { "Unsupported transport" }
            val id = obj.getString("id"); val name = obj.getString("name").trim()
            require(ToolConnectionsViewModel.isValidAlias(id) && name.isNotBlank() && name.length <= 100) { "Invalid plugin identity" }
            val endpoint = connection.getString("url")
            val uri = URI(endpoint)
            require(uri.scheme == "https" && uri.host != null && uri.userInfo == null && uri.fragment == null && uri.rawQuery == null) { "Use an HTTPS endpoint without credentials or query parameters" }
            val auth = connection.getString("authentication").uppercase(java.util.Locale.ROOT)
            require(auth in setOf("NONE", "OAUTH")) { "Only OAuth and unauthenticated manifests are supported" }
            return PluginManifest(id, name, endpoint, auth)
        }
        fun from(connection: ToolConnection): PluginManifest = decode(PluginManifest(connection.alias, connection.name, connection.endpointUrl.orEmpty(), connection.authType).encode())
    }
}
