package com.geverna.presentation.ui.setting

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.geverna.data.model.CloudModelOption
import com.geverna.data.model.CloudModelPolicy

@Composable
internal fun CloudModelsDialog(
    initial: List<CloudModelOption>,
    onDismiss: () -> Unit,
    onSave: (List<CloudModelOption>, (Boolean) -> Unit) -> Unit
) {
    var rows by remember { mutableStateOf(initial.ifEmpty { listOf(CloudModelOption("")) }) }
    var saving by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val valid = CloudModelPolicy.validate(rows)
    fun change(index: Int, row: CloudModelOption) { rows = rows.toMutableList().apply { set(index, row) } }
    fun move(index: Int, destination: Int) {
        rows = rows.toMutableList().apply { add(destination, removeAt(index)) }
    }
    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text("API models") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("The first model is the default for new chats. Labels are optional and never sent to the API.")
                rows.forEachIndexed { index, row ->
                    if (index > 0) HorizontalDivider()
                    Text(if (index == 0) "Model 1 · Default" else "Model ${index + 1}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    OutlinedTextField(
                        value = row.id, onValueChange = { change(index, row.copy(id = it)) },
                        label = { Text("API model ID") }, singleLine = true,
                        enabled = !saving, modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = row.label, onValueChange = { change(index, row.copy(label = it)) },
                        label = { Text("Custom name (optional)") }, singleLine = true,
                        enabled = !saving, modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        TextButton(enabled = !saving && index > 0, onClick = { move(index, index - 1) }) { Text("Up") }
                        TextButton(enabled = !saving && index < rows.lastIndex, onClick = { move(index, index + 1) }) { Text("Down") }
                        TextButton(enabled = !saving && rows.size > 1, onClick = { rows = rows.toMutableList().apply { removeAt(index) } }) { Text("Remove") }
                    }
                }
                TextButton(enabled = !saving && rows.size < CloudModelPolicy.MAX_MODELS, onClick = { rows = rows + CloudModelOption("") }) { Text("+ Add model") }
                if (valid == null) Text("Use unique, non-empty model IDs (max 512 characters) and labels up to 120 characters.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                if (failed) Text("Could not save models. Please retry.", color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(enabled = valid != null && !saving, onClick = {
                saving = true
                failed = false
                onSave(checkNotNull(valid)) { success -> saving = false; failed = !success }
            }) { Text(if (saving) "Saving…" else "Save") }
        },
        dismissButton = { TextButton(enabled = !saving, onClick = onDismiss) { Text("Cancel") } }
    )
}
