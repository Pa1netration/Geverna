package com.geverna.presentation.ui.studio

import android.app.Application
import android.util.AtomicFile
import org.json.JSONObject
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
    val savedKey: Boolean = false,
    val credentialsLoading: Boolean = true,
    val savedAccount: String = "",
    val metadata: Map<String, StudioMetadata> = emptyMap()
)

internal data class StudioMetadata(val prompt: String, val model: String, val ratio: String, val width: Int, val height: Int) {
    fun json() = JSONObject().put("prompt", prompt).put("model", model).put("ratio", ratio).put("width", width).put("height", height)
    companion object {
        fun read(file: File): StudioMetadata? = runCatching {
            val data = AtomicFile(File(file.parentFile, "${file.name}.json")).openRead().use { input ->
                val bytes = ByteArray(32768)
                var count = 0
                while (count < bytes.size) {
                    val n = input.read(bytes, count, bytes.size - count)
                    if (n <= 0) break
                    count += n
                }
                require(count < bytes.size)
                JSONObject(String(bytes, 0, count, Charsets.UTF_8))
            }
            StudioMetadata(data.getString("prompt").take(4000), data.getString("model"), data.getString("ratio"), data.getInt("width"), data.getInt("height"))
        }.getOrNull()
    }
}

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
    private val accountRef = "image_studio_cloudflare_account"
    private fun metadata(files: List<File>) = files.mapNotNull { f -> StudioMetadata.read(f)?.let { f.name to it } }.toMap()

    init { refresh() }

    private fun images(): List<File> = dir.listFiles()?.filter { it.isFile && it.extension in setOf("png", "jpg", "webp") }
        ?.sortedByDescending { it.name }.orEmpty()

    private fun refresh() {
        viewModelScope.launch {
            val (files, details) = withContext(Dispatchers.IO) { images().let { it to metadata(it) } }
            mutableState.value = mutableState.value.copy(images = files, metadata = details, selected = mutableState.value.selected?.takeIf { it in files } ?: files.firstOrNull())
        }
    }

    fun select(file: File) { if (file in state.value.images && !state.value.busy) mutableState.value = state.value.copy(selected = file) }

    fun checkKey(model: StudioModel) {
        credentialJob?.cancel()
        mutableState.value = state.value.copy(savedKey = false, credentialsLoading = true, savedAccount = "")
        credentialJob = viewModelScope.launch {
            try {
                val secret = vault.read(model.secretRef)
                val exists = secret != null && secret.isNotEmpty()
                secret?.fill(0)
                val account = if (model.provider == "Cloudflare") vault.read(accountRef)?.let { bytes ->
                    try { bytes.decodeToString().takeIf { it.matches(Regex("[a-fA-F0-9]{32}")) }.orEmpty() } finally { bytes.fill(0) }
                }.orEmpty() else ""
                mutableState.value = state.value.copy(savedKey = exists, savedAccount = account, credentialsLoading = false)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { mutableState.value = state.value.copy(notice = "Unable to read saved Studio credentials.", credentialsLoading = false) }
        }
    }

    fun forgetKey(model: StudioModel) {
        if (state.value.busy || state.value.credentialsLoading) return
        credentialJob?.cancel()
        mutableState.value = state.value.copy(credentialsLoading = true)
        credentialJob = viewModelScope.launch {
            try {
                vault.delete(model.secretRef)
                if (model.provider == "Cloudflare") vault.delete(accountRef)
                mutableState.value = state.value.copy(savedKey = false, savedAccount = "", credentialsLoading = false, notice = "Saved Studio configuration removed.")
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { mutableState.value = state.value.copy(credentialsLoading = false, notice = "Unable to remove saved key.") }
        }
    }

    fun generate(model: StudioModel, account: String, inputKey: String, rememberKey: Boolean, prompt: String, ratio: String) {
        if (state.value.busy || state.value.credentialsLoading) return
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
                    if (rememberKey) {
                        if (inputKey.isNotBlank()) vault.put(model.secretRef, secret)
                        if (model.provider == "Cloudflare") {
                            val bytes = account.encodeToByteArray()
                            try { vault.put(accountRef, bytes) } finally { bytes.fill(0) }
                        }
                        mutableState.value = state.value.copy(savedKey = true, savedAccount = if (model.provider == "Cloudflare") account else "")
                    }
                    val result = StudioEngine.generate(model, account, key, prompt, ratio)
                    val details = StudioMetadata(prompt, model.name, if (model == StudioModel.FLUX) "Provider default" else ratio, result.width, result.height)
                    val file = withContext(Dispatchers.IO) {
                        check(dir.isDirectory || dir.mkdirs())
                        val name = "${System.currentTimeMillis()}_${UUID.randomUUID()}.${result.extension}"
                        val target = File(dir, name)
                        val temporary = File(dir, "$name.part")
                        try {
                            temporary.writeBytes(result.bytes)
                            ensureActive()
                            check(temporary.renameTo(target))
                            val sidecar = AtomicFile(File(dir, "$name.json"))
                            try {
                                val output = sidecar.startWrite()
                                try { output.write(details.json().toString().encodeToByteArray()); sidecar.finishWrite(output) }
                                catch (e: Exception) { sidecar.failWrite(output); throw e }
                            } catch (e: Exception) { target.delete(); sidecar.delete(); throw e }
                            target
                        } finally { temporary.delete() }
                    }
                    val files = withContext(Dispatchers.IO) { images() }
                    mutableState.value = state.value.copy(images = files, selected = file, metadata = state.value.metadata + (file.name to details), notice = "Image generated.")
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
                    AtomicFile(File(dir, "${file.name}.json")).delete()
                    images()
                }
                mutableState.value = state.value.copy(images = files, selected = files.firstOrNull(), metadata = state.value.metadata - file.name, notice = "Image removed from Studio history.")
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
