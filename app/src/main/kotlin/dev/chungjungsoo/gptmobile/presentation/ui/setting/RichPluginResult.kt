package dev.chungjungsoo.gptmobile.presentation.ui.setting

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import kotlinx.serialization.json.*

@Composable
internal fun RichPluginResult(output: String) {
    val parsed = remember(output) { if (output.startsWith("Result:\n") && output.length <= 100000) runCatching { Json.parseToJsonElement(output.removePrefix("Result:\n")) }.getOrNull() else null }
    var raw by remember(output) { mutableStateOf(false) }
    Column {
        when (parsed) {
            is JsonObject -> parsed.entries.take(30).forEach { (key, value) ->
                Text(key, style = MaterialTheme.typography.labelMedium)
                SelectionContainer { Text((if (value is JsonPrimitive) value.content else value.toString()).take(2000)) }
            }
            is JsonArray -> parsed.take(30).forEachIndexed { index, value ->
                Text("Item ${index + 1}", style = MaterialTheme.typography.labelMedium)
                SelectionContainer { Text((if (value is JsonPrimitive) value.content else value.toString()).take(2000)) }
            }
            else -> SelectionContainer { Text(output) }
        }
        if (parsed is JsonObject || parsed is JsonArray) {
            Text("Preview · open raw result for complete content", style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = { raw = !raw }) { Text(if (raw) "Hide raw result" else "Show raw result") }
            if (raw) SelectionContainer { Text(output) }
        }
    }
}
