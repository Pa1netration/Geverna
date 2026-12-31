package com.geverna.presentation.ui.setting

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.geverna.data.memory.MemorySuggestions
import com.geverna.data.memory.MemoryPolicy
import com.geverna.data.memory.SharedMemoryStore
import com.geverna.util.readBoundedBytes
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class SharedMemoryViewModel @Inject constructor(private val store: SharedMemoryStore) : ViewModel() {
    private val _snapshot = MutableStateFlow<SharedMemoryStore.Snapshot?>(null)
    val snapshot = _snapshot.asStateFlow()
    val retrievalStats = store.retrievalStats
    private val _message = MutableStateFlow("")
    val message = _message.asStateFlow()
    private val _busy = MutableStateFlow(false)
    val busy = _busy.asStateFlow()
    init { reload() }
    fun reload() = operation { _snapshot.value = store.load() }
    fun save(notes: String, scope: MemoryPolicy.Scope) = operation {
        store.save(notes, scope)
        _snapshot.value = store.load()
        _message.value = "Memory saved. Changes apply to future requests."
    }
    private fun operation(block: suspend () -> Unit) {
        if (_busy.value) return
        _busy.value = true
        viewModelScope.launch {
            try { _message.value = ""; block() }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { _message.value = "Memory operation failed. Check the size or storage and try again." }
            finally { _busy.value = false }
        }
    }
}

@Composable
fun SharedMemoryPanel(vm: SharedMemoryViewModel = hiltViewModel()) {
    val snapshot by vm.snapshot.collectAsStateWithLifecycle()
    val stats by vm.retrievalStats.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf("") }
    var scope by remember { mutableStateOf(MemoryPolicy.Scope.OFF) }
    var importError by remember { mutableStateOf("") }
    var importing by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    val context = LocalContext.current
    val uiScope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null && editing) {
            importing = true
            uiScope.launch {
                try {
                    val text = withContext(Dispatchers.IO) {
                        val bytes = requireNotNull(context.contentResolver.openInputStream(uri)).use {
                            it.readBoundedBytes(MemoryPolicy.MAX_BYTES)
                        }
                        try { MemoryPolicy.normalize(bytes.decodeToString(throwOnInvalidSequence = true)) }
                        finally { bytes.fill(0) }
                    }
                    if (editing) {
                        val combined = MemoryPolicy.normalize(listOf(draft, text).filter { it.isNotBlank() }.joinToString("\n\n"))
                        draft = combined
                        scope = MemoryPolicy.Scope.OFF
                        importError = "Imported into draft only. Review before saving and enabling access."
                    }
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { importError = "Import failed. Use UTF-8 plain text within the memory size limit." }
                finally { importing = false }
            }
        }
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Shared memory for AI chats. Stored encrypted on this device. Cloud access sends selected notes to your chosen AI provider.")
        stats?.let { result ->
            Text("Last request selection: ${result.status} · ${result.selected}/${result.total} notes · estimated ${result.estimatedTokens}/${result.budget} tokens")
            Text("Selection only; provider delivery or recall is not verified.")
        }
        Text("Status: ${snapshot?.scope?.name ?: "Unavailable"} · ${snapshot?.notes?.length ?: 0} characters")
        Button(enabled = !busy && snapshot != null, onClick = {
            snapshot?.let { draft = it.notes; scope = it.scope; importError = ""; editing = true }
        }) { Text("Manage / import memory") }
        TextButton(enabled = !busy, onClick = vm::reload) { Text("Refresh") }
        if (message.isNotEmpty()) Text(message)
    }
    if (editing) {
        val valid = runCatching { MemoryPolicy.normalize(draft) }.isSuccess
        AlertDialog(
            onDismissRequest = { if (!importing) { editing = false; draft = "" } },
            properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn),
            title = { Text("Shared memory") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Paste your reviewed memory summary from ChatGPT or another app. Remove passwords, API keys, private identifiers and anything you do not want shared.")
                    OutlinedTextField(value = draft, onValueChange = { if (it.length <= MemoryPolicy.MAX_CHARS) { draft = it; importError = "" } else importError = "Text exceeds the memory character limit; no text was added." }, label = { Text("Memory notes") }, modifier = Modifier.fillMaxWidth(), minLines = 4, maxLines = 7)
                    Text("${draft.length}/${MemoryPolicy.MAX_CHARS} characters · ${draft.encodeToByteArray().size}/${MemoryPolicy.MAX_BYTES} UTF-8 bytes")
                    Text("Relevant notes are selected locally within the model context budget. Token counts are estimates.")
                    OutlinedTextField(value = search, onValueChange = { search = it.take(100) }, label = { Text("Search memory notes") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    if (search.isNotBlank()) {
                        val results = MemorySuggestions.search(draft, search)
                        Text("${results.size} matching lines")
                        results.take(10).forEach { Text(it.take(500)) }
                    }
                    TextButton(enabled = !importing, onClick = { picker.launch(arrayOf("text/plain")) }) { Text("Import UTF-8 text file (append)") }
                    if (importing) Text("Reading file…")
                    if (importError.isNotEmpty()) Text(importError)
                    for ((option, label) in listOf(MemoryPolicy.Scope.OFF to "Off", MemoryPolicy.Scope.LOCAL to "On-device models only", MemoryPolicy.Scope.ALL to "All chat models (including cloud)")) {
                        Row {
                            RadioButton(selected = scope == option, onClick = { scope = option })
                            Text(label, Modifier.padding(top = 12.dp))
                        }
                    }
                    if (scope == MemoryPolicy.Scope.ALL) Text("Relevant saved notes may be sent to external providers for each reply. Their retention policies apply. Do not include secrets.")
                    if (!valid) Text("Notes exceed the supported size or contain invalid control characters.")
                    TextButton(onClick = { draft = ""; scope = MemoryPolicy.Scope.OFF }) { Text("Clear notes (save to apply)") }
                }
            },
            confirmButton = { Button(enabled = valid && !busy && !importing, onClick = { vm.save(draft, scope); editing = false; draft = "" }) { Text("Save memory") } },
            dismissButton = { TextButton(enabled = !importing, onClick = { editing = false; draft = "" }) { Text("Cancel") } }
        )
    }
}
