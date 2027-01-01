package com.geverna.presentation.ui.setting

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.geverna.data.backup.PortableBackupStore
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal data class PortableBackupUiState(
    val busy: Boolean = false,
    val picking: Boolean = false,
    val message: String? = null,
    val restored: Boolean = false
)

@HiltViewModel
class PortableBackupViewModel @Inject constructor(private val store: PortableBackupStore) : ViewModel() {
    private val _state = MutableStateFlow(PortableBackupUiState())
    internal val state = _state.asStateFlow()

    // Keep only an in-memory char array while the system document picker is open.
    // ViewModel survives rotation; credentials are never written to SavedStateHandle.
    private var pendingPassword: CharArray? = null

    fun preparePicker(password: CharArray) {
        pendingPassword?.fill('\u0000')
        pendingPassword = password
        _state.value = PortableBackupUiState(picking = true)
    }

    fun pickerResult(uri: Uri?, restore: Boolean) {
        val chars = pendingPassword
        pendingPassword = null
        _state.value = PortableBackupUiState()
        if (uri != null && chars != null) run(uri, chars, restore)
        else {
            chars?.fill('\u0000')
            if (uri != null) _state.value = PortableBackupUiState(message = "Backup operation expired. Please try again.")
        }
    }

    override fun onCleared() {
        pendingPassword?.fill('\u0000')
        pendingPassword = null
        super.onCleared()
    }

    private fun run(uri: Uri, password: CharArray, restore: Boolean) {
        if (_state.value.busy) { password.fill('\u0000'); return }
        _state.value = PortableBackupUiState(busy = true)
        viewModelScope.launch {
            try {
                if (restore) store.restore(uri, password) else store.export(uri, password)
                _state.value = PortableBackupUiState(
                    message = if (restore) "Backup restored. Re-enable trusted MCP plugins, reconnect OAuth plugins and download local models again if needed." else "Encrypted backup saved.",
                    restored = restore
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Do not log exceptions, decrypted data, or credentials.
                _state.value = PortableBackupUiState(message = if (restore)
                    "Restore failed. Check the password, file format, size and that the destination has no existing profiles, plugins, chats or saved Studio credentials. No existing database rows were replaced."
                else "Backup failed. Check available storage, backup size and whether all configured credentials are accessible.")
            } finally { password.fill('\u0000') }
        }
    }

    fun clearResult() { if (!_state.value.busy) _state.value = PortableBackupUiState() }
}

@Composable
fun PortableBackupPanel(
    restoreOnly: Boolean = false,
    onRestored: () -> Unit,
    viewModel: PortableBackupViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var mode by remember { mutableStateOf<Boolean?>(null) } // true = restore
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }

    fun resetFields() { password = ""; confirmation = ""; mode = null }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        resetFields()
        viewModel.pickerResult(uri, false)
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        resetFields()
        viewModel.pickerResult(uri, true)
    }

    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!restoreOnly) {
            Button(onClick = { resetFields(); mode = false }, enabled = !state.busy && !state.picking, modifier = Modifier.fillMaxWidth()) { Text("Create encrypted backup") }
        }
        TextButton(onClick = { resetFields(); mode = true }, enabled = !state.busy && !state.picking, modifier = Modifier.fillMaxWidth()) { Text("Restore from backup") }
    }
    val restore = mode
    if (restore != null && !state.picking) {
        AlertDialog(
            onDismissRequest = { resetFields() },
            properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn),
            title = { Text(if (restore) "Restore encrypted backup" else "Create encrypted backup") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (restore) "Only restore a backup you created and trust. Restore requires an empty destination. MCP OAuth sessions, downloaded files and local attachments are not transferred."
                    else "Includes private chat text, model settings, API credentials, saved Studio account IDs and Hugging Face token. Choose a strong password (at least 12 characters) and keep it separately. Lost passwords cannot be recovered. Stop active chats before exporting. MCP OAuth sessions, local attachment files, extra cloud model IDs and custom labels are excluded. The default model is included.")
                    OutlinedTextField(value = password, onValueChange = { if (it.length <= 256) password = it }, label = { Text("Backup password") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), visualTransformation = PasswordVisualTransformation())
                    if (!restore) OutlinedTextField(value = confirmation, onValueChange = { if (it.length <= 256) confirmation = it }, label = { Text("Confirm password") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), visualTransformation = PasswordVisualTransformation())
                }
            },
            confirmButton = {
                TextButton(enabled = password.length in 12..256 && (restore || password == confirmation), onClick = {
                    viewModel.preparePicker(password.toCharArray())
                    resetFields()
                    try {
                        if (restore) restoreLauncher.launch(arrayOf("*/*"))
                        else exportLauncher.launch("Geverna-${System.currentTimeMillis()}.gevbackup")
                    } catch (_: Exception) {
                        viewModel.pickerResult(null, restore)
                    }
                }) { Text(if (restore) "Choose backup" else "Choose save location") }
            },
            dismissButton = { TextButton(onClick = { resetFields() }) { Text("Cancel") } }
        )
    }
    if (state.busy) {
        AlertDialog(onDismissRequest = {}, title = { Text("Processing backup") }, text = { CircularProgressIndicator() }, confirmButton = {})
    }
    val message = state.message
    if (message != null) {
        AlertDialog(onDismissRequest = {}, title = { Text("Backup & Restore") }, text = { Text(message) }, confirmButton = {
            TextButton(onClick = {
                val restored = state.restored
                viewModel.clearResult()
                if (restored) onRestored()
            }) { Text("OK") }
        })
    }
}
