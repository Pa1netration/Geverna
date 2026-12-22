package dev.chungjungsoo.gptmobile.presentation.ui.setting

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
import dev.chungjungsoo.gptmobile.data.agent.ToolResultContent
import dev.chungjungsoo.gptmobile.data.agent.tool.AgentToolResolver
import dev.chungjungsoo.gptmobile.data.database.entity.ToolConnection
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
internal fun DirectPluginPanel(connection: ToolConnection, enabled: Boolean) {
    var open by remember(connection.connectionUid) { mutableStateOf(false) }
    TextButton(enabled = enabled, onClick = { open = true }, modifier = Modifier.padding(start = 16.dp)) {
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
                tools.forEach { tool ->
                    TextButton(enabled = !busy, onClick = { selected = tool; arguments = "{}"; output = "" }) { Text(tool.name) }
                }
                selected?.let { tool ->
                    Text(tool.name)
                    Text(tool.description.orEmpty().take(2000))
                    Text("Required: ${tool.inputSchema.required.orEmpty().joinToString()}")
                    Text(tool.inputSchema.properties?.toString()?.take(12000).orEmpty())
                    OutlinedTextField(value = arguments, onValueChange = { arguments = it }, enabled = !busy,
                        label = { Text("JSON arguments") }, modifier = Modifier.fillMaxWidth())
                    TextButton(enabled = !busy, onClick = { confirm = true }) { Text("Run selected tool") }
                }
                if (busy) Text("Contacting plugin…")
                if (output.isNotEmpty()) Text(output)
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
                else runOperation { output = viewModel.execute(connection, name, parsed) }
            }) { Text("Confirm run") } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } })
    }
}
