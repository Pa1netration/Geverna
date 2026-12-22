package com.geverna.presentation.ui.chat

import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.BorderStroke

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun ComposerPluginControl(selection: String?, enabled: Boolean, load: suspend () -> List<Pair<String, String>>, select: (String?) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var plugins by remember { mutableStateOf(emptyList<Pair<String, String>>()) }
    val scope = rememberCoroutineScope()
    Box(Modifier.padding(horizontal = 16.dp)) {
        OutlinedButton(enabled = enabled, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), onClick = {
            expanded = true; loading = true; failed = false
            scope.launch {
                try { plugins = load() } catch (e: CancellationException) { throw e } catch (_: Exception) { plugins = emptyList(); failed = true } finally { loading = false }
            }
        }) { Icon(Icons.Outlined.Build, null); Spacer(Modifier.width(6.dp)); Text("Plugins: " + when (selection) { null -> "Auto"; "" -> "Off"; else -> plugins.firstOrNull { it.first == selection }?.second ?: "Manual" }) }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(text = { Text("Automatic") }, onClick = { select(null); expanded = false })
            DropdownMenuItem(text = { Text("Disabled · all tools off") }, onClick = { select(""); expanded = false })
            if (loading || failed || plugins.isEmpty()) DropdownMenuItem(enabled = false, text = { Text(if (loading) "Loading…" else if (failed) "Unable to load plugins" else "Enable a plugin in Plugin Hub first") }, onClick = {})
            if (!loading) plugins.forEach { (uid, name) -> DropdownMenuItem(text = { Text(name) }, onClick = { select(uid); expanded = false }) }
        }
    }
}
