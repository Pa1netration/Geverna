package com.geverna.presentation.ui.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.geverna.data.memory.MemorySuggestions
import com.geverna.data.memory.SharedMemoryStore
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class MemorySuggestionViewModel @Inject constructor(private val store: SharedMemoryStore) : ViewModel() {
    data class Result(val busy: Boolean = false, val message: String = "", val done: Boolean = false)
    private val _result = MutableStateFlow(Result())
    val result = _result.asStateFlow()
    fun reset() { if (!_result.value.busy) _result.value = Result() }
    fun approve(text: String, category: MemorySuggestions.Category) {
        if (_result.value.busy) return
        _result.value = Result(busy = true)
        viewModelScope.launch {
            try {
                val added = store.approve(text, category)
                _result.value = Result(message = if (added) "Memory saved." else "Already in memory.", done = true)
            } catch (e: CancellationException) { _result.value = Result(); throw e }
            catch (_: Exception) { _result.value = Result(message = "Could not save. Check for private details, duplicate formatting or the memory size limit.") }
        }
    }
}

@Composable
fun MemorySuggestionDialog(candidate: MemorySuggestions.Candidate, onDismiss: () -> Unit, vm: MemorySuggestionViewModel = hiltViewModel()) {
    val result by vm.result.collectAsStateWithLifecycle()
    var draft by remember(candidate) { mutableStateOf(candidate.text) }
    var category by remember(candidate) { mutableStateOf(candidate.category) }
    AlertDialog(
        onDismissRequest = { if (!result.busy) { vm.reset(); onDismiss() } },
        properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn),
        title = { Text("Review memory suggestion") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Only save information you want AI models to use. Existing memory access settings apply; cloud models may receive saved notes. Remove private details and secrets.")
                OutlinedTextField(value = draft, onValueChange = { if (it.length <= MemorySuggestions.MAX_NOTE) draft = it }, enabled = !result.busy && !result.done, label = { Text("Memory note") }, modifier = Modifier.fillMaxWidth())
                TextButton(enabled = !result.busy && !result.done, onClick = { val options = MemorySuggestions.Category.entries; category = options[(category.ordinal + 1) % options.size] }) { Text("Category: ${category.label} (tap to change)") }
                if (result.message.isNotBlank()) Text(result.message)
            }
        },
        confirmButton = {
            TextButton(enabled = !result.busy && (result.done || draft.isNotBlank()), onClick = {
                if (result.done) { vm.reset(); onDismiss() } else vm.approve(draft, category)
            }) { Text(if (result.done) "Done" else "Save memory") }
        },
        dismissButton = { TextButton(enabled = !result.busy, onClick = { vm.reset(); onDismiss() }) { Text(if (result.done) "Close" else "Discard") } }
    )
}
