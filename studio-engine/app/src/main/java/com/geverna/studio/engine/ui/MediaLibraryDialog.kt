package com.geverna.studio.engine.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.util.UUID

/** Filters are staged until Apply. Collection edits are explicit, independent and saved immediately. */
@Composable
internal fun MediaLibraryDialog(
    filter: LibraryFilter,
    catalog: CollectionCatalog?,
    liveIds: Set<String>,
    visibleSelection: Set<String>,
    storage: String,
    busy: Boolean,
    error: String?,
    onChange: (CollectionCatalog) -> Unit,
    onApply: (LibraryFilter) -> Unit,
    onDismiss: () -> Unit,
) {
    var draft by remember { mutableStateOf(filter) }
    var manage by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var renameId by remember { mutableStateOf<String?>(null) }
    var deleteId by remember { mutableStateOf<String?>(null) }
    var validation by remember { mutableStateOf<String?>(null) }
    fun submit(action: () -> CollectionCatalog) {
        validation = null
        try { onChange(action()) } catch (_: IllegalArgumentException) {
            validation = "Use a unique collection name (1–80 characters) and stay within the collection limits."
        }
    }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Local Media Library") },
        text = {
            Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(storage, style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudioOutlinedButton(onClick = { manage = false }, modifier = Modifier.weight(1f)) { Text("Browse") }
                    StudioOutlinedButton(onClick = { manage = true }, modifier = Modifier.weight(1f)) { Text("Collections") }
                }
                if (!manage) {
                    OutlinedTextField(value = draft.query, onValueChange = { draft = draft.copy(query = it.take(200)) },
                        label = { Text("Search prompt, model, seed or size") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Text("Media type", style = MaterialTheme.typography.titleSmall)
                    for (kind in LibraryKind.entries) {
                        StudioTextButton(onClick = { draft = draft.copy(kind = kind) }, modifier = Modifier.fillMaxWidth()) {
                            Text((if (draft.kind == kind) "✓ " else "") + when (kind) {
                                LibraryKind.ALL -> "All media"; LibraryKind.IMAGES -> "Images"
                                LibraryKind.VIDEOS -> "Videos"; LibraryKind.AUDIO -> "Audio / songs"
                            })
                        }
                    }
                    Text("Sort by", style = MaterialTheme.typography.titleSmall)
                    for (sort in LibrarySort.entries) {
                        StudioTextButton(onClick = { draft = draft.copy(sort = sort) }, modifier = Modifier.fillMaxWidth()) {
                            Text((if (draft.sort == sort) "✓ " else "") + when (sort) {
                                LibrarySort.ORIGINAL -> "Original gallery order"; LibrarySort.NEWEST -> "Newest first"; LibrarySort.OLDEST -> "Oldest first"; LibrarySort.MODEL -> "Model name"
                            })
                        }
                    }
                    Text("Collection", style = MaterialTheme.typography.titleSmall)
                    StudioTextButton(onClick = { draft = draft.copy(collection = null) }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (draft.collection == null) "✓ All collections" else "All collections")
                    }
                    catalog?.collections.orEmpty().forEach { c ->
                        StudioTextButton(onClick = { draft = draft.copy(collection = c.id) }, modifier = Modifier.fillMaxWidth()) {
                            Text((if (draft.collection == c.id) "✓ " else "") + c.name + " (${c.members.count { it in liveIds }})")
                        }
                    }
                    StudioTextButton(onClick = { draft = LibraryFilter() }, modifier = Modifier.fillMaxWidth()) { Text("Reset library filters") }
                } else {
                    Text("Collections reference saved results; they do not copy or delete media. Changes save immediately.", style = MaterialTheme.typography.bodySmall)
                    Text("${visibleSelection.size} selected · Long-press thumbnails to select media.", style = MaterialTheme.typography.bodySmall)
                    if (catalog == null) {
                        Text(error ?: "Loading collections…")
                    } else {
                        OutlinedTextField(value = name, onValueChange = { name = it.take(CollectionCatalog.MAX_NAME) },
                            label = { Text(if (renameId == null) "New collection name" else "Rename collection") },
                            singleLine = true, enabled = !busy, modifier = Modifier.fillMaxWidth())
                        StudioOutlinedButton(onClick = {
                            val editing = renameId
                            submit { if (editing == null) catalog.create(UUID.randomUUID().toString(), name) else catalog.rename(editing, name) }
                        }, enabled = !busy && name.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
                            Text(if (renameId == null) "Create collection" else "Save name")
                        }
                        if (renameId != null) StudioTextButton(onClick = { renameId = null; name = "" }) { Text("New collection") }
                        catalog.collections.forEach { c ->
                            StudioCard {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(c.name, style = MaterialTheme.typography.titleSmall)
                                    Text("${c.members.count { it in liveIds }} saved results", style = MaterialTheme.typography.bodySmall)
                                    StudioTextButton(onClick = { onApply(draft.copy(collection = c.id)) }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Browse collection") }
                                    if (visibleSelection.isNotEmpty()) {
                                        StudioTextButton(onClick = { submit { catalog.add(c.id, visibleSelection, liveIds) } }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Add selected") }
                                        StudioTextButton(onClick = { submit { catalog.remove(c.id, visibleSelection, liveIds) } }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Remove selected from collection") }
                                    }
                                    StudioTextButton(onClick = { renameId = c.id; name = c.name }, enabled = !busy) { Text("Rename") }
                                    if (deleteId == c.id) {
                                        Text("Delete this collection? Saved results will remain.")
                                        StudioTextButton(onClick = {
                                            submit { catalog.delete(c.id) }
                                            if (draft.collection == c.id) draft = draft.copy(collection = null)
                                            if (renameId == c.id) { renameId = null; name = "" }
                                            deleteId = null
                                        }, enabled = !busy) { Text("Confirm delete collection", color = MaterialTheme.colorScheme.error) }
                                        StudioTextButton(onClick = { deleteId = null }, enabled = !busy) { Text("Cancel deletion") }
                                    } else StudioTextButton(onClick = { deleteId = c.id }, enabled = !busy) { Text("Delete collection", color = MaterialTheme.colorScheme.error) }
                                }
                            }
                        }
                    }
                }
                validation?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (error != null && catalog != null) Text(error, color = MaterialTheme.colorScheme.error)
                if (busy) Text("Saving collections…")
            }
        },
        confirmButton = { StudioButton(onClick = { onApply(draft) }, enabled = !busy) { Text("Apply") } },
        dismissButton = { StudioTextButton(onClick = onDismiss, enabled = !busy) { Text("Close") } },
    )
}
