package com.geverna.presentation.ui.studio

import android.app.Application
import android.content.ContentValues
import android.provider.MediaStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.geverna.data.image.StudioEngine
import com.geverna.data.image.StudioFailure
import com.geverna.data.image.StudioModel
import com.geverna.data.security.SecretVault
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class StudioState(
    val images: List<File> = emptyList(),
    val selected: File? = null,
    val busy: Boolean = false,
    val notice: String? = null,
    val savedKey: Boolean = false
)

@HiltViewModel
internal class StudioViewModel @Inject constructor(
    application: Application,
    private val vault: SecretVault
) : AndroidViewModel(application) {
    private val dir = File(application.filesDir, "image_studio")
    private val mutableState = MutableStateFlow(StudioState())
    val state = mutableState.asStateFlow()
    private var operation: Job? = null
    private var credentialJob: Job? = null

    init { refresh() }

    private fun images(): List<File> = dir.listFiles()?.filter { it.isFile && it.extension in setOf("png", "jpg", "webp") }
        ?.sortedByDescending { it.name }.orEmpty()

    private fun refresh() {
        viewModelScope.launch {
            val files = withContext(Dispatchers.IO) { images() }
            mutableState.value = mutableState.value.copy(images = files, selected = mutableState.value.selected?.takeIf { it in files } ?: files.firstOrNull())
        }
    }

    fun select(file: File) { if (file in state.value.images && !state.value.busy) mutableState.value = state.value.copy(selected = file) }

    fun checkKey(model: StudioModel) {
        credentialJob?.cancel()
        mutableState.value = state.value.copy(savedKey = false)
        credentialJob = viewModelScope.launch {
            try {
                val secret = vault.read(model.secretRef)
                val exists = secret != null && secret.isNotEmpty()
                secret?.fill(0)
                mutableState.value = state.value.copy(savedKey = exists)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { mutableState.value = state.value.copy(notice = "Unable to read saved Studio credentials.") }
        }
    }

    fun forgetKey(model: StudioModel) {
        if (state.value.busy) return
        credentialJob?.cancel()
        credentialJob = viewModelScope.launch {
            try {
                vault.delete(model.secretRef)
                mutableState.value = state.value.copy(savedKey = false, notice = "Saved Studio key removed.")
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { mutableState.value = state.value.copy(notice = "Unable to remove saved key.") }
        }
    }

    fun generate(model: StudioModel, account: String, inputKey: String, rememberKey: Boolean, prompt: String, ratio: String) {
        if (state.value.busy) return
        mutableState.value = state.value.copy(busy = true, notice = null)
        operation = viewModelScope.launch {
            try {
                // Validate configuration before retrieving any credential or starting a request.
                StudioEngine.request(model, account, prompt, ratio)
                withContext(Dispatchers.IO) {
                    val existing = images()
                    if (existing.size >= 50 || existing.sumOf { it.length() } >= 240L * 1024 * 1024) {
                        throw StudioFailure("Studio history is full. Delete an image before generating another.")
                    }
                }
                val secret = if (inputKey.isBlank()) vault.read(model.secretRef) else inputKey.trim().encodeToByteArray()
                if (secret == null || secret.isEmpty()) throw StudioFailure("Enter an API key for this provider.")
                try {
                    val key = secret.decodeToString()
                    if (key.length > 4096 || key.any { it.isISOControl() }) throw StudioFailure("Invalid API key format.")
                    if (rememberKey && inputKey.isNotBlank()) {
                        vault.put(model.secretRef, secret)
                        mutableState.value = state.value.copy(savedKey = true)
                    }
                    val result = StudioEngine.generate(model, account, key, prompt, ratio)
                    val file = withContext(Dispatchers.IO) {
                        check(dir.isDirectory || dir.mkdirs())
                        val name = "${System.currentTimeMillis()}_${UUID.randomUUID()}.${result.extension}"
                        val target = File(dir, name)
                        val temporary = File(dir, "$name.part")
                        try {
                            temporary.writeBytes(result.bytes)
                            ensureActive()
                            check(temporary.renameTo(target))
                            target
                        } finally { temporary.delete() }
                    }
                    val files = withContext(Dispatchers.IO) { images() }
                    mutableState.value = state.value.copy(images = files, selected = file, notice = "Image generated.")
                } finally { secret.fill(0) }
            } catch (e: CancellationException) {
                mutableState.value = state.value.copy(notice = "Request cancelled locally. The provider may still complete or charge for it.")
                throw e
            } catch (e: StudioFailure) {
                mutableState.value = state.value.copy(notice = e.message)
            } catch (_: Exception) {
                mutableState.value = state.value.copy(notice = "Image request or storage failed. Check account ID, connection, provider and storage. No automatic retry.")
            } finally { mutableState.value = state.value.copy(busy = false) }
        }
    }

    fun cancel() { operation?.cancel() }

    fun deleteSelected() {
        val file = state.value.selected ?: return
        if (state.value.busy) return
        mutableState.value = state.value.copy(busy = true)
        operation = viewModelScope.launch {
            try {
                val files = withContext(Dispatchers.IO) {
                    check(file.parentFile == dir && file.delete())
                    images()
                }
                mutableState.value = state.value.copy(images = files, selected = files.firstOrNull(), notice = "Image removed from Studio history.")
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { mutableState.value = state.value.copy(notice = "Unable to delete image.") }
            finally { mutableState.value = state.value.copy(busy = false) }
        }
    }

    fun saveToGallery() {
        val file = state.value.selected ?: return
        if (state.value.busy) return
        mutableState.value = state.value.copy(busy = true)
        operation = viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val resolver = getApplication<Application>().contentResolver
                    val mime = when (file.extension) { "jpg" -> "image/jpeg"; "webp" -> "image/webp"; else -> "image/png" }
                    val values = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, "Geverna_${file.name}")
                        put(MediaStore.Images.Media.MIME_TYPE, mime)
                        put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Geverna")
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: error("Gallery unavailable")
                    try {
                        val out = resolver.openOutputStream(uri) ?: error("Gallery unavailable")
                        out.use { output -> file.inputStream().use { it.copyTo(output) } }
                        ensureActive()
                        check(resolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null) > 0)
                    } catch (e: Exception) { resolver.delete(uri, null, null); throw e }
                }
                mutableState.value = state.value.copy(notice = "Saved to Pictures/Geverna.")
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { mutableState.value = state.value.copy(notice = "Unable to save image to gallery.") }
            finally { mutableState.value = state.value.copy(busy = false) }
        }
    }
}
