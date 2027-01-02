package com.geverna.presentation.ui.chat

import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.BorderStroke

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.CancellationException

@Composable
internal fun ComposerPluginControl(selection: String?, enabled: Boolean, load: suspend () -> List<Pair<String, String>>, select: (String?) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var plugins by remember { mutableStateOf(emptyList<Pair<String, String>>()) }
    val loadPlugins by rememberUpdatedState(load)
    var resumeRevision by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { resumeRevision++ }
    LaunchedEffect(selection, expanded, resumeRevision) {
        if (expanded || !selection.isNullOrEmpty()) {
            loading = true; failed = false
            try { plugins = loadPlugins() } catch (e: CancellationException) { throw e } catch (_: Exception) { plugins = emptyList(); failed = true } finally { loading = false }
        }
    }
    Box(Modifier.fillMaxWidth()) {
        OutlinedButton(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, enabled = enabled, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), onClick = {
            loading = true; failed = false; expanded = true
        }) {
            Text("Plugins: " + when (selection) { null -> "Auto"; "" -> "Off"; else -> plugins.firstOrNull { it.first == selection }?.second ?: if (loading) "Loading…" else "Unavailable" }, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Choose plugin")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(text = { Text("Automatic") }, onClick = { select(null); expanded = false })
            DropdownMenuItem(text = { Text("Disabled · all tools off") }, onClick = { select(""); expanded = false })
            if (loading || failed || plugins.isEmpty()) DropdownMenuItem(enabled = false, text = { Text(if (loading) "Loading…" else if (failed) "Unable to load plugins" else "Enable a plugin in Plugin Hub first") }, onClick = {})
            if (!loading) plugins.forEach { (uid, name) -> DropdownMenuItem(text = { Text(name) }, onClick = { select(uid); expanded = false }) }
        }
    }
}
