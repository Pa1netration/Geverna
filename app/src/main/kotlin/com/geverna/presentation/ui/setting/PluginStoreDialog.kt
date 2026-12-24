package com.geverna.presentation.ui.setting

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.geverna.data.database.entity.ToolConnectionType
import com.geverna.presentation.common.AuroraButton
import com.geverna.presentation.common.AuroraPanel
import com.geverna.presentation.theme.ProviderChip
import com.geverna.util.readBoundedBytes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PluginStoreDialog(viewModel: ToolConnectionsViewModel, onDismiss: () -> Unit, onCustom: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by viewModel.uiState.collectAsState()
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("All") }
    var pending by remember { mutableStateOf<PluginManifest?>(null) }
    var export by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf("") }
    var diagnosing by remember { mutableStateOf<String?>(null) }
    val diagnostics = remember { mutableStateMapOf<String, String>() }
    var credential by remember(pending) { mutableStateOf("") }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { stream ->
                        stream.readBoundedBytes(PluginManifest.MAX_BYTES)
                    } ?: error("Cannot read file")
                    PluginManifest.decode(bytes.decodeToString(throwOnInvalidSequence = true))
                }
            }
            result.onSuccess { pending = it; message = "" }.onFailure { message = "Invalid or unsupported manifest" }
        }
    }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val content = export
        export = null
        if (uri != null && content != null) scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(content.encodeToByteArray()) }
                        ?: error("Cannot write file")
                }
            }
            result.onSuccess { message = "Manifest exported" }.onFailure { message = "Export failed" }
        }
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.padding(horizontal = 16.dp).widthIn(max = 680.dp).fillMaxWidth().fillMaxHeight(0.90f),
            shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Plugin Store", style = MaterialTheme.typography.headlineSmall)
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Discover. Connect. Extend.", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    OutlinedTextField(query, { query = it }, label = { Text("Search plugins") }, singleLine = true, shape = RoundedCornerShape(16.dp), leadingIcon = { Icon(Icons.Filled.Search, null) }, modifier = Modifier.fillMaxWidth())
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("All", "Sports", "Developer", "Installed").forEach { FilterChip(selected = category == it, onClick = { category = it }, label = { Text(it) }) }
                    }
                    val visible = PluginPreset.catalog.filter { preset ->
                        val installed = state.connections.any { preset.matches(it.alias, it.endpointUrl) }
                        preset.matchesQuery(query) && (category == "All" || category == preset.category || (category == "Installed" && installed))
                    }
                    if (visible.isEmpty()) Text("No matching presets", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    visible.forEach { preset ->
                        val installed = state.connections.any { preset.matches(it.alias, it.endpointUrl) }
                        AuroraPanel { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(preset.name, style = MaterialTheme.typography.titleLarge)
                            Text(preset.description, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(preset.category + " · " + preset.authenticationLabel, style = MaterialTheme.typography.bodySmall)
                            Text(preset.endpoint, style = MaterialTheme.typography.bodySmall)
                            if (installed) ProviderChip("Installed", provider = "local")
                            else AuroraButton(onClick = { pending = PluginManifest(preset.id, preset.name, preset.endpoint, preset.auth) }, enabled = !state.isSaving && !state.isLoading) { Text("Set up") }
                        } }
                    }
                    if (category in listOf("All", "Developer") && "Custom MCP Developer".contains(query.trim(), true)) AuroraPanel { Column(Modifier.padding(16.dp)) { Text("Custom MCP", style = MaterialTheme.typography.titleMedium); TextButton(onClick = { onDismiss(); onCustom() }) { Text("Add custom MCP") } } }
                    HorizontalDivider()
                    TextButton(onClick = { importer.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }) { Text("Import plugin manifest") }
                    Text("Export installed plugins", style = MaterialTheme.typography.titleSmall)
                    state.connections.filter { it.type == ToolConnectionType.MCP }.forEach { connection ->
                        val manifest = runCatching { PluginManifest.from(connection) }.getOrNull()
                        AuroraPanel { Column(Modifier.padding(12.dp)) {
                        Text("${connection.name} · AI Chat: " + if (com.geverna.data.agent.tool.GlobalPluginAccess.enabled(context, connection)) "Enabled" else "Disabled")
                        TextButton(enabled = diagnosing == null, onClick = { diagnosing = connection.connectionUid; diagnostics[connection.connectionUid] = "Testing connection..."; viewModel.diagnosePlugin(connection) { diagnostics[connection.connectionUid] = it; diagnosing = null } }) { Text("Test connection") }
                        diagnostics[connection.connectionUid]?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        if (manifest != null) TextButton(onClick = { export = manifest.encode(); exporter.launch("${manifest.id}.geverna.json") }) { Text("Export ${connection.name}") }
                        } }
                    }
                    if (message.isNotEmpty()) Text(message)
                    state.errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
                HorizontalDivider()
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text("Close") }
            }
        }
    }
    pending?.let { manifest ->
        AlertDialog(onDismissRequest = { pending = null }, title = { Text("Install ${manifest.name}?") }, text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Endpoint: ${manifest.endpoint}\nAuthentication: ${manifest.auth}\nAI Chat access remains disabled until you enable it.")
            if (manifest.auth == "OAUTH") Text("Connect OAuth separately in Plugin Hub.")
            if (manifest.auth == "BEARER") OutlinedTextField(credential, { credential = it }, label = { Text("API key / bearer token") }, singleLine = true, visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation())
        } }, confirmButton = {
            Button(enabled = !state.isSaving && !state.isLoading && (manifest.auth != "BEARER" || credential.isNotBlank()), onClick = {
                viewModel.installManifest(manifest, credential) { credential = ""; message = "Plugin installed. Configure authentication in Plugin Hub."; pending = null }
            }) { Text("Install") }
        }, dismissButton = { TextButton(onClick = { pending = null }) { Text("Cancel") } })
    }
}
