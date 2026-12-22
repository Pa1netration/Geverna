package dev.chungjungsoo.gptmobile.data.agent.tool

import android.content.Context
import dev.chungjungsoo.gptmobile.data.database.entity.ToolConnection
import dev.chungjungsoo.gptmobile.data.database.entity.ToolConnectionType
import dev.chungjungsoo.gptmobile.data.database.entity.ToolConnectionAuthType
import dev.chungjungsoo.gptmobile.util.requiresLocalNetworkAccess

/** Explicit, device-local consent; changing the endpoint or auth type invalidates consent. */
object GlobalPluginAccess {
    fun eligible(connection: ToolConnection): Boolean {
        val url = connection.endpointUrl ?: return false
        return connection.type == ToolConnectionType.MCP && url.startsWith("https://", ignoreCase = true) &&
            !connection.allowCleartext && !requiresLocalNetworkAccess(url) &&
            (connection.authType == ToolConnectionAuthType.NONE || connection.secretRef != null)
    }

    private fun key(connection: ToolConnection) = "${connection.connectionUid}:${connection.endpointUrl}:${connection.authType}"
    fun enabled(context: Context, connection: ToolConnection): Boolean = eligible(connection) &&
        context.getSharedPreferences("global_plugin_access", Context.MODE_PRIVATE).getBoolean(key(connection), false)

    fun setEnabled(context: Context, connection: ToolConnection, enabled: Boolean) {
        require(!enabled || eligible(connection))
        context.getSharedPreferences("global_plugin_access", Context.MODE_PRIVATE).edit()
            .putBoolean(key(connection), enabled).apply()
    }
}
