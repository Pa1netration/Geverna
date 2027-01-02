package com.geverna.presentation.ui.setting

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.Alignment
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.buildJsonObject
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import com.geverna.data.agent.ToolResultContent
import com.geverna.data.agent.tool.AgentToolResolver
import com.geverna.data.database.entity.ToolConnection
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import io.modelcontextprotocol.kotlin.sdk.types.Tool

@HiltViewModel
class DirectPluginViewModel @Inject constructor(private val resolver: AgentToolResolver) : ViewModel() {
    suspend fun discover(connection: ToolConnection): List<Tool> = resolver.discoverMcpTools(connection)

    suspend fun execute(connection: ToolConnection, name: String, arguments: JsonObject): String {
        val result = resolver.executeDirectMcp(connection, name, arguments)
        val output = when (val content = result.traceContent ?: result.content) {
            is ToolResultContent.Text -> content.text
            is ToolResultContent.Json -> content.value.toString()
            is ToolResultContent.ResourceLinks -> content.links.joinToString("\n") { it.uri }
        }
        return (if (result.isError) "Tool reported an error:\n" else "Result:\n") + output
    }
}

@Composable
internal fun DirectPluginPanel(connection: ToolConnection, enabled: Boolean, modifier: Modifier = Modifier) {
    var open by remember(connection.connectionUid) { mutableStateOf(false) }
    OutlinedButton(enabled = enabled, onClick = { open = true }, modifier = modifier) {
        Text("Open plugin / test connection")
    }
    if (open) DirectPluginDialog(connection, onClose = { open = false })
}

@Composable
private fun DirectPluginDialog(connection: ToolConnection, onClose: () -> Unit, viewModel: DirectPluginViewModel = hiltViewModel()) {
    val scope = rememberCoroutineScope()
    var tools by remember { mutableStateOf(emptyList<Tool>()) }
    var selected by remember { mutableStateOf<Tool?>(null) }
    var arguments by remember { mutableStateOf("{}") }
    var output by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    var rawMode by remember { mutableStateOf(false) }
    var fields by remember { mutableStateOf(emptyMap<String, String>()) }
    var history by remember { mutableStateOf(emptyList<String>()) }
    fun buildArguments(tool: Tool): JsonObject {
        val properties = tool.inputSchema.properties ?: JsonObject(emptyMap())
        return buildJsonObject {
            for ((name, value) in fields) {
                if (value.isBlank() && name !in tool.inputSchema.required.orEmpty()) continue
                val schema = properties[name] as? JsonObject
                val type = (schema?.get("type") as? JsonPrimitive)?.contentOrNull
                val element = if (type == "string") JsonPrimitive(value) else Json.parseToJsonElement(value)
                require(when (type) {
                    "boolean" -> element is JsonPrimitive && !element.isString && element.content in listOf("true", "false")
                    "integer" -> element is JsonPrimitive && !element.isString && element.content.toLongOrNull() != null
                    "number" -> element is JsonPrimitive && !element.isString && element.content.toDoubleOrNull()?.isFinite() == true
                    "object" -> element is JsonObject
                    "array" -> element is kotlinx.serialization.json.JsonArray
                    else -> true
                }) { "Invalid value for $name" }
                put(name, element)
            }
        }
    }
    fun runOperation(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        output = ""
        scope.launch {
            try {
                if (withTimeoutOrNull(60_000L) { block(); true } == null) output = "Request timed out."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                output = "Plugin request failed (${e.javaClass.simpleName}). Check endpoint and authentication."
            } finally {
                busy = false
            }
        }
    }
    AlertDialog(
        onDismissRequest = { if (!busy) onClose() },
        title = { Text(connection.name + " · Custom plugin") },
        text = {
            Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState())) {
                Text("Run remote tools without an AI profile. Results stay in this dialog and are not sent to an AI provider.")
                TextButton(enabled = !busy, onClick = {
                    selected = null
                    tools = emptyList()
                    runOperation {
                        tools = viewModel.discover(connection)
                        output = "Discovered ${tools.size} tools."
                    }
                }) { Text("Discover / refresh tools") }
                if (tools.isNotEmpty()) OutlinedTextField(value = search, onValueChange = { search = it }, label = { Text("Search tools") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                tools.filter { it.name.contains(search, true) || it.description.orEmpty().contains(search, true) }.forEach { tool ->
                    TextButton(enabled = !busy, onClick = { selected = tool; arguments = "{}"; fields = emptyMap(); rawMode = false; output = "" }) { Text(tool.name) }
                }
                selected?.let { tool ->
                    Text(tool.name)
                    Text(tool.description.orEmpty().take(2000))
                    Text("Required: ${tool.inputSchema.required.orEmpty().joinToString()}")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Advanced JSON", modifier = Modifier.weight(1f))
                        Switch(checked = rawMode, enabled = !busy, onCheckedChange = { next ->
                            if (next) arguments = runCatching { buildArguments(tool).toString() }.getOrDefault("{}")
                            rawMode = next
                        })
                    }
                    if (rawMode) {
                        Text(tool.inputSchema.properties?.toString()?.take(12000).orEmpty())
                        OutlinedTextField(value = arguments, onValueChange = { arguments = it }, enabled = !busy,
                            label = { Text("JSON arguments") }, modifier = Modifier.fillMaxWidth())
                    } else {
                        tool.inputSchema.properties.orEmpty().forEach { (name, definition) ->
                            val schema = definition as? JsonObject
                            val type = (schema?.get("type") as? JsonPrimitive)?.contentOrNull ?: "JSON"
                            val required = name in tool.inputSchema.required.orEmpty()
                            OutlinedTextField(value = fields[name].orEmpty(), onValueChange = { fields = fields + (name to it) },
                                enabled = !busy, label = { Text(name + if (required) " *" else "") },
                                supportingText = { Text(type + " · " + ((schema?.get("description") as? JsonPrimitive)?.contentOrNull.orEmpty())) },
                                modifier = Modifier.fillMaxWidth())
                        }
                    }
                    TextButton(enabled = !busy, onClick = {
                        val parsed = runCatching { if (rawMode) Json.parseToJsonElement(arguments) as JsonObject else buildArguments(tool) }.getOrNull()
                        if (parsed == null || parsed.toString().length > 65536 || !parsed.keys.containsAll(tool.inputSchema.required.orEmpty())) {
                            output = "Check required fields and JSON values."
                        } else { arguments = parsed.toString(); confirm = true }
                    }) { Text("Run selected tool") }
                }
                if (busy) Text("Contacting plugin…")
                if (output.isNotEmpty()) {
                    Text("Latest result", style = MaterialTheme.typography.titleMedium)
                    RichPluginResult(output)
                }
                if (history.isNotEmpty()) {
                    Text("Session activity", style = MaterialTheme.typography.titleMedium)
                    history.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
                    TextButton(onClick = { history = emptyList() }) { Text("Clear activity") }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text(if (busy) "Cancel / close" else "Close") } }
    )
    if (confirm) {
        AlertDialog(onDismissRequest = { confirm = false }, title = { Text("Confirm remote action") },
            text = { Text("Run ${selected?.name} on ${connection.name}? This sends the entered arguments to the server and may change remote data. Closing the dialog cannot undo an action already sent.") },
            confirmButton = { TextButton(onClick = {
                confirm = false
                val name = selected?.name
                val parsed = if (arguments.length <= 65536) runCatching { Json.parseToJsonElement(arguments) as? JsonObject }.getOrNull() else null
                if (name == null || parsed == null) output = "Enter a valid JSON object (maximum 65536 characters)."
                else runOperation {
                    val started = android.os.SystemClock.elapsedRealtime()
                    try {
                        output = viewModel.execute(connection, name, parsed)
                        val status = if (output.startsWith("Result:")) "Completed" else "Tool error"
                        history = (listOf("$name · $status · ${android.os.SystemClock.elapsedRealtime() - started} ms") + history).take(20)
                    } catch (error: CancellationException) {
                        history = (listOf("$name · Interrupted (remote outcome unknown)") + history).take(20)
                        throw error
                    } catch (error: Exception) {
                        history = (listOf("$name · Request failed (remote outcome unknown)") + history).take(20)
                        throw error
                    }
                }
            }) { Text("Confirm run") } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } })
    }
}
