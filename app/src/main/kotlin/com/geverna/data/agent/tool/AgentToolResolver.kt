package com.geverna.data.agent.tool

import com.geverna.data.agent.AgentTool
import com.geverna.data.agent.AgentToolDefinition
import com.geverna.data.agent.AgentToolResult
import com.geverna.data.agent.ToolResultContent
import com.geverna.data.database.dao.AgentToolBindingWithConnection
import com.geverna.data.database.entity.BuiltInAgentTool
import com.geverna.data.database.entity.ToolConnection
import com.geverna.data.database.entity.ToolConnectionAuthType
import com.geverna.data.database.entity.ToolConnectionType
import com.geverna.data.network.NetworkClient
import com.geverna.data.repository.ToolConnectionRepository
import com.geverna.data.security.SecretVault
import io.modelcontextprotocol.kotlin.sdk.client.StreamableHttpError
import io.modelcontextprotocol.kotlin.sdk.types.Tool
import java.nio.charset.StandardCharsets
import javax.inject.Inject
import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonObject

data class ResolvedAgentTool(
    val tool: AgentTool,
    val connectionUid: String?,
    val connectionName: String?,
    val realToolName: String,
    val modelToolName: String
)

class AgentToolResolver @Inject constructor(
    private val toolConnectionRepository: ToolConnectionRepository,
    private val secretVault: SecretVault,
    private val networkClient: NetworkClient,
    private val mcpClientManager: McpClientManager,
    private val mcpOAuthCoordinator: McpOAuthCoordinator,
    @ApplicationContext private val context: Context? = null
) {
    suspend fun discoverMcpTools(connection: ToolConnection): List<Tool> {
        val config = try {
            mcpConfig(connection)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            throw McpDiagnosticException("Authentication preparation", error)
        }
        return try {
            mcpClientManager.listTools(config)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            if (connection.authType != ToolConnectionAuthType.OAUTH || !error.isUnauthorized()) throw error
            val refreshed = try {
                mcpConfig(connection, forceOAuthRefresh = true, rejectedAuthorizationHeader = config.authorizationHeader)
            } catch (refreshError: CancellationException) {
                throw refreshError
            } catch (refreshError: Exception) {
                throw McpDiagnosticException("OAuth refresh after HTTP 401", refreshError)
            }
            mcpClientManager.listTools(refreshed)
        }
    }

    /** Explicit application-level execution, independent of profile bindings. */
    suspend fun executeDirectMcp(connection: ToolConnection, toolName: String, arguments: JsonObject): AgentToolResult {
        require(connection.type == ToolConnectionType.MCP)
        val remote = discoverMcpTools(connection).firstOrNull { it.name == toolName }
            ?: throw IllegalArgumentException("Tool is no longer available.")
        return McpAgentTool(
            definition = mcpToolDefinition(connection.alias, remote),
            authType = connection.authType,
            config = { forceRefresh, rejectedHeader -> mcpConfig(connection, forceRefresh, rejectedHeader) },
            remoteToolName = remote.name,
            clientManager = mcpClientManager
        ).execute(java.util.UUID.randomUUID().toString(), arguments)
    }

    suspend fun resolve(profileUid: String, pluginSelection: String? = null, query: String? = null): List<ResolvedAgentTool> {
        if (pluginSelection == "" || (pluginSelection == null && query != null && PluginRoutingPolicy.isGreeting(query))) return emptyList()
        val resolved = mutableListOf<ResolvedAgentTool>()
        if (pluginSelection == null && PluginRoutingPolicy.dateRequested(query)) {
            resolved += CurrentDateTool().resolved(null, null, BuiltInAgentTool.CURRENT_DATE)
        }
        fun allowed(connection: ToolConnection): Boolean {
            val explicit = PluginRoutingPolicy.connectionRequested(query, pluginSelection, connection.connectionUid, connection.name, connection.alias)
            val search = pluginSelection == null && connection.type != ToolConnectionType.MCP && PluginRoutingPolicy.webSearchRequested(query)
            if (!explicit && !search) return false
            // Global consent is authoritative for MCP in the Android application, including profile bindings.
            return connection.type != ToolConnectionType.MCP || context == null || GlobalPluginAccess.enabled(context, connection)
        }
        val bindings = toolConnectionRepository.listBindingsWithConnections(profileUid)
            .filter { binding -> binding.connection?.let(::allowed) ?: (pluginSelection == null && PluginRoutingPolicy.urlRequested(query)) }
            .sortedWith(compareBy<AgentToolBindingWithConnection> { it.binding.toolName }.thenBy { it.binding.connectionUid ?: "" }.thenBy { it.binding.bindingUid })
        bindings
            .filterNot { it.connection?.type == ToolConnectionType.MCP }
            .forEach { binding ->
                resolveBinding(binding)?.let { resolved += it }
            }
        // Android global connections are handled once below. The binding path remains for non-Android callers.
        bindings.filter { it.connection?.type == ToolConnectionType.MCP && context == null }
            .groupBy { requireNotNull(it.connection).connectionUid }
            .toSortedMap()
            .values
            .forEach { mcpBindings ->
                try {
                    resolved += resolveMcpTools(requireNotNull(mcpBindings.first().connection), mcpBindings)
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                }
            }
        context?.let { appContext ->
            toolConnectionRepository.listConnections()
                .filter { GlobalPluginAccess.enabled(appContext, it) && allowed(it) }
                .forEach { connection ->
                    try {
                        if (GlobalPluginAccess.isWebSearch(connection)) {
                            // Profile bindings retain priority in Auto. A manual selection only
                            // resolves the explicitly selected connection via allowed().
                            if (resolved.none { it.modelToolName == WEB_SEARCH_TOOL }) {
                                resolveWebSearch(connection)?.let { resolved += it }
                            }
                        } else {
                            resolved += resolveMcpTools(connection, emptyList(), allTools = true)
                        }
                    } catch (error: CancellationException) {
                        throw error
                    } catch (_: Exception) {
                        // An unavailable optional plugin must not prevent ordinary chat.
                    }
                }
        }
        return resolved.distinctBy { it.modelToolName }
            .sortedBy { it.modelToolName }
    }

    private suspend fun resolveBinding(binding: AgentToolBindingWithConnection): ResolvedAgentTool? = when (binding.binding.toolName) {
        WEB_SEARCH_TOOL -> resolveWebSearch(binding.connection)

        BuiltInAgentTool.READ_URL -> if (binding.binding.connectionUid == null) {
            ReadUrlTool().resolved(null, null, BuiltInAgentTool.READ_URL)
        } else {
            null
        }

        else -> null
    }

    private suspend fun resolveWebSearch(connection: ToolConnection?): ResolvedAgentTool? {
        val actualConnection = connection ?: return null
        val provider = SEARCH_PROVIDERS[actualConnection.type] ?: return null
        val endpointUrl = provider.defaultEndpointUrl
        val definition = WebSearchTool(
            config = WebSearchProviderConfig(provider.provider, "", endpointUrl),
            networkClient = networkClient
        ).definition
        val credential = actualConnection.secretRef?.let { secretRef ->
            secretVault.read(secretRef)
        }
        val tool = credential?.let { bytes ->
            try {
                val token = String(bytes, StandardCharsets.UTF_8)
                if (token.isBlank()) {
                    MissingCredentialTool(definition)
                } else {
                    WebSearchTool(
                        config = WebSearchProviderConfig(
                            provider = provider.provider,
                            bearerToken = token,
                            endpointUrl = endpointUrl
                        ),
                        networkClient = networkClient
                    )
                }
            } finally {
                bytes.fill(0)
            }
        } ?: MissingCredentialTool(definition)
        return tool.resolved(actualConnection.connectionUid, actualConnection.name, WEB_SEARCH_TOOL)
    }

    private suspend fun resolveMcpTools(
        connection: ToolConnection,
        bindings: List<AgentToolBindingWithConnection>,
        allTools: Boolean = false
    ): List<ResolvedAgentTool> {
        val selectedNames = bindings.map { it.binding.toolName }.toSet()
        val remoteTools = discoverMcpTools(connection)
        return remoteTools
            .filter { allTools || it.name in selectedNames }
            .map { remoteTool ->
                val tool = McpAgentTool(
                    definition = mcpToolDefinition(connection.alias, remoteTool),
                    authType = connection.authType,
                    config = { forceRefresh, rejectedHeader -> mcpConfig(connection, forceRefresh, rejectedHeader) },
                    remoteToolName = remoteTool.name,
                    clientManager = mcpClientManager
                )
                ResolvedAgentTool(
                    tool = tool,
                    connectionUid = connection.connectionUid,
                    connectionName = connection.name,
                    realToolName = remoteTool.name,
                    modelToolName = tool.definition.name
                )
            }
    }

    private suspend fun mcpConfig(
        connection: ToolConnection,
        forceOAuthRefresh: Boolean = false,
        rejectedAuthorizationHeader: String? = null
    ): McpConnectionConfig {
        val authorization = when (connection.authType) {
            ToolConnectionAuthType.NONE -> null

            ToolConnectionAuthType.BEARER -> readBearerHeader(connection)

            ToolConnectionAuthType.OAUTH -> mcpOAuthCoordinator.authorizationHeader(
                connection,
                forceOAuthRefresh,
                rejectedAuthorizationHeader
            )

            else -> throw IllegalArgumentException("Unsupported MCP authentication type.")
        }
        return McpConnectionConfig(
            connectionUid = connection.connectionUid,
            endpointUrl = connection.endpointUrl ?: throw IllegalArgumentException("MCP endpoint is required."),
            allowCleartext = connection.allowCleartext,
            authorizationHeader = authorization
        )
    }

    private suspend fun readBearerHeader(connection: ToolConnection): String {
        val secretRef = connection.secretRef ?: throw IllegalArgumentException("MCP bearer credential is missing.")
        val bytes = secretVault.read(secretRef) ?: throw IllegalArgumentException("MCP bearer credential is missing.")
        return try {
            val token = bytes.decodeToString().trim()
            require(token.isNotEmpty()) { "MCP bearer credential is missing." }
            require('\r' !in token && '\n' !in token) { "MCP bearer credential is invalid." }
            "Bearer $token"
        } finally {
            bytes.fill(0)
        }
    }

    private fun AgentTool.resolved(
        connectionUid: String?,
        connectionName: String?,
        realToolName: String
    ) = ResolvedAgentTool(
        tool = this,
        connectionUid = connectionUid,
        connectionName = connectionName,
        realToolName = realToolName,
        modelToolName = definition.name
    )

    private companion object {
        const val WEB_SEARCH_TOOL = "web_search"
        val SEARCH_PROVIDERS = mapOf(
            ToolConnectionType.FIRECRAWL to SearchProvider(WebSearchProvider.FIRECRAWL, "https://api.firecrawl.dev/v2/search"),
            ToolConnectionType.PERPLEXITY to SearchProvider(WebSearchProvider.PERPLEXITY, "https://api.perplexity.ai/search"),
            ToolConnectionType.EXA to SearchProvider(WebSearchProvider.EXA, "https://api.exa.ai/search")
        )
    }
}

private class McpAgentTool(
    override val definition: AgentToolDefinition,
    private val authType: String,
    private val config: suspend (Boolean, String?) -> McpConnectionConfig,
    private val remoteToolName: String,
    private val clientManager: McpClientManager
) : AgentTool {
    override suspend fun execute(callId: String, arguments: JsonObject): AgentToolResult {
        val initialConfig = config(false, null)
        val result = try {
            clientManager.callTool(initialConfig, remoteToolName, arguments)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            if (authType != ToolConnectionAuthType.OAUTH || !error.isUnauthorized()) throw error
            clientManager.callTool(
                config(true, initialConfig.authorizationHeader),
                remoteToolName,
                arguments
            )
        }
        return mapMcpToolResult(callId, result)
    }
}

private fun Throwable.isUnauthorized(): Boolean = generateSequence(this) { it.cause }
    .any { error -> error is StreamableHttpError && error.code == 401 }

private data class SearchProvider(
    val provider: WebSearchProvider,
    val defaultEndpointUrl: String
)

private class MissingCredentialTool(
    override val definition: AgentToolDefinition
) : AgentTool {

    override suspend fun execute(callId: String, arguments: JsonObject): AgentToolResult = AgentToolResult(
        callId = callId,
        content = ToolResultContent.Text("Tool web_search is unavailable: missing credential."),
        isError = true
    )
}
