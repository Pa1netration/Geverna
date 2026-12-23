package com.geverna.presentation.ui.setting

import android.content.Intent
import android.content.Context
import android.app.ActivityManager
import android.os.Debug
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.TimeoutCancellationException
import com.geverna.data.localruntime.LocalEngineSpec
import com.geverna.data.localruntime.LocalConversationConfig
import com.geverna.data.localruntime.LocalSamplerConfig
import com.geverna.data.localruntime.LocalRuntimeEvent
import com.geverna.data.localruntime.LocalDiagnostics
import com.geverna.data.localruntime.localModelExecutionTargets
import com.geverna.data.localruntime.matches
import com.geverna.data.localruntime.resolvedEngineMaxTokens
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import com.geverna.data.catalog.CatalogEntry
import com.geverna.data.huggingface.HuggingFaceTokenStore
import com.geverna.data.localmodel.GatedDownloadCoordinator
import com.geverna.data.localmodel.LocalModelStatus
import com.geverna.data.localruntime.LocalRuntime
import com.geverna.data.repository.LocalModelRepository
import com.geverna.data.repository.ModelCatalogRepository
import com.geverna.di.DeviceSocModel
import com.geverna.presentation.ui.localmodel.HuggingFaceAuthClient
import com.geverna.presentation.ui.localmodel.LocalDownloadGuards
import com.geverna.presentation.ui.localmodel.LocalModelDownloadActions
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class LocalModelsViewModel @Inject constructor(
    private val modelCatalogRepository: ModelCatalogRepository,
    private val localModelRepository: LocalModelRepository,
    gatedDownloadCoordinator: GatedDownloadCoordinator,
    private val huggingFaceTokenStore: HuggingFaceTokenStore,
    downloadGuards: LocalDownloadGuards,
    huggingFaceAuthClient: HuggingFaceAuthClient,
    @param:DeviceSocModel private val deviceSocModel: String,
    private val localRuntime: LocalRuntime,
    @param:ApplicationContext private val context: Context? = null
) : ViewModel() {

    val diagnostics = localRuntime.diagnostics
    private val _device = MutableStateFlow<DeviceSnapshot?>(null)
    val device = _device.asStateFlow()

    private val _benchmark = MutableStateFlow(LocalBenchmarkState())
    val benchmark = _benchmark.asStateFlow()
    private var benchmarkJob: Job? = null

    fun runBenchmark(entry: CatalogEntry) {
        val appContext = context ?: return
        if (benchmarkJob?.isActive == true) return
        _benchmark.value = LocalBenchmarkState(running = true, model = entry.displayName)
        benchmarkJob = viewModelScope.launch {
            try {
                val result = withTimeout(180_000L) {
                    localRuntime.runExclusive {
                        val record = localModelRepository.getById(entry.id) ?: error("Model is not downloaded")
                        val target = localModelExecutionTargets(entry, "cpu", deviceSocModel, false)
                            .firstOrNull { it.download.matches(record) }
                            ?: error("Downloaded artifact is not compatible with CPU benchmark")
                        val path = localModelRepository.resolveDownloadedPath(entry.id) ?: error("Model file is unavailable")
                        val ram = withContext(Dispatchers.IO) {
                            ActivityManager.MemoryInfo().also { info ->
                                (appContext.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(info)
                            }
                        }
                        check(!ram.lowMemory && ram.totalMem >= entry.minRamGb * 900_000_000L) { "Device memory is below the recommended minimum" }
                        try {
                            unloadEngine()
                            loadEngine(LocalEngineSpec(path, target.accelerator,
                                resolvedEngineMaxTokens(512, target.accelerator, entry, deviceSocModel)))
                            createConversation(LocalConversationConfig(LocalSamplerConfig(20, 0.8f, 0.2f), null, emptyList()))
                            var done = false
                            var failure = false
                            sendMessage("Describe how a garden grows in five short sentences.").collect { event ->
                                when (event) {
                                    LocalRuntimeEvent.Done -> done = true
                                    is LocalRuntimeEvent.Error -> failure = true
                                    else -> Unit
                                }
                            }
                            val measured = this.diagnostics.value
                            val sample = measured.lastSample
                            check(done && !failure && sample != null && sample.completed && sample.characters > 0) { "Benchmark did not complete with visible text" }
                            measured
                        } finally {
                            withContext(NonCancellable) { unloadEngine() }
                        }
                    }
                }
                _benchmark.value = LocalBenchmarkState(model = entry.displayName, result = result)
            } catch (_: TimeoutCancellationException) {
                _benchmark.value = LocalBenchmarkState(model = entry.displayName, message = "Benchmark timed out")
            } catch (error: CancellationException) {
                _benchmark.value = LocalBenchmarkState(model = entry.displayName, message = "Benchmark cancelled")
                throw error
            } catch (_: Exception) {
                _benchmark.value = LocalBenchmarkState(model = entry.displayName, message = "Benchmark failed; check model compatibility and available memory")
            } finally {
                refreshDevice()
            }
        }
    }

    fun cancelBenchmark() { benchmarkJob?.cancel() }

    fun refreshDevice() {
        val appContext = context ?: return
        viewModelScope.launch {
            _device.value = withContext(Dispatchers.IO) {
                try {
                    val manager = appContext.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
                    val info = ActivityManager.MemoryInfo().also { manager.getMemoryInfo(it) }
                    val process = Debug.MemoryInfo().also { Debug.getMemoryInfo(it) }
                    DeviceSnapshot(info.totalMem, info.availMem, appContext.noBackupFilesDir.usableSpace,
                        process.totalPss.toLong() * 1024L, info.lowMemory, localRuntime.isNpuAvailable())
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    null
                }
            }
        }
    }

    fun releaseIdleModel() {
        viewModelScope.launch {
            localRuntime.trimIdleEngine()
            refreshDevice()
        }
    }

    private val downloadActions = LocalModelDownloadActions(
        localModelRepository = localModelRepository,
        gatedDownloadCoordinator = gatedDownloadCoordinator,
        huggingFaceTokenStore = huggingFaceTokenStore,
        downloadGuards = downloadGuards,
        huggingFaceAuthClient = huggingFaceAuthClient,
        scope = viewModelScope,
        deviceSocModel = deviceSocModel,
        isNpuAvailable = { localRuntime.isNpuAvailable() }
    )

    private val _listState = MutableStateFlow(LocalModelsListState())
    private val listState = _listState.asStateFlow()
    private val _deleteDialog = MutableStateFlow<LocalModelsDialog>(LocalModelsDialog.Hidden)
    private val deleteDialog = _deleteDialog.asStateFlow()
    private val hasHuggingFaceToken = MutableStateFlow(false)

    val uiState: StateFlow<LocalModelsUiState> = combine(
        _listState,
        downloadActions.uiState,
        _deleteDialog,
        hasHuggingFaceToken
    ) { list, download, delete, hasToken ->
        LocalModelsUiState(
            items = list.items,
            isLoading = list.isLoading,
            loadError = list.loadError,
            totalStorageBytes = list.totalStorageBytes,
            checkingAccessEntryId = download.checkingAccessEntryId,
            dialog = if (delete !is LocalModelsDialog.Hidden) delete else download.dialog,
            hasHuggingFaceToken = hasToken
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, LocalModelsUiState())

    private var loadJob: Job? = null

    init {
        viewModelScope.launch {
            hasHuggingFaceToken.value = huggingFaceTokenStore.readAccessToken() != null
        }
        retryLoad()
        refreshDevice()
    }

    fun retryLoad() {
        loadJob?.cancel()
        _listState.update { it.copy(isLoading = true, loadError = null) }
        loadJob = viewModelScope.launch {
            try {
                localModelRepository.reconcile()
                val catalogEntries = modelCatalogRepository.getVisibleEntries()
                combine(
                    localModelRepository.observeAll(),
                    localModelRepository.observeWorkInfos()
                ) { localModels, workInfos ->
                    val items = catalogLocalModelItems(
                        catalogEntries,
                        localModels,
                        workInfos,
                        localModels.associate { it.catalogEntryId to localModelRepository.diskPartialBytes(it) },
                        deviceSocModel = deviceSocModel,
                        isNpuAvailable = localRuntime.isNpuAvailable()
                    )
                    val storage = localModels
                        .filter { it.status == LocalModelStatus.READY }
                        .sumOf { it.totalBytes }
                    items to storage
                }.collect { (items, storage) ->
                    _listState.update {
                        it.copy(
                            items = items,
                            isLoading = false,
                            loadError = null,
                            totalStorageBytes = storage
                        )
                    }
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (throwable: Throwable) {
                _listState.update {
                    it.copy(
                        isLoading = false,
                        loadError = throwable.message.orEmpty()
                    )
                }
            }
        }
    }

    fun onDownloadClick(entry: CatalogEntry) {
        downloadActions.requestDownload(entry, currentStatus(entry.id))
    }

    fun confirmRamWarning() {
        downloadActions.confirmRamWarning()
    }

    fun confirmMeteredDownload() {
        downloadActions.confirmMeteredDownload()
    }

    fun onDeleteClick(entry: CatalogEntry) {
        _deleteDialog.value = LocalModelsDialog.DeleteConfirm(entry)
    }

    fun confirmDelete() {
        val entry = (_deleteDialog.value as? LocalModelsDialog.DeleteConfirm)?.entry ?: return
        _deleteDialog.value = LocalModelsDialog.Hidden
        viewModelScope.launch { localModelRepository.deleteModel(entry.id) }
    }

    fun cancelDownload(entry: CatalogEntry) {
        viewModelScope.launch { localModelRepository.cancelDownload(entry.id) }
    }

    fun dismissDialog() {
        if (_deleteDialog.value !is LocalModelsDialog.Hidden) {
            _deleteDialog.value = LocalModelsDialog.Hidden
        } else {
            downloadActions.dismissDialog()
        }
    }

    fun startHuggingFaceSignIn(): Intent? = downloadActions.startHuggingFaceSignIn()

    fun onAuthActivityResult(data: Intent?) {
        downloadActions.onAuthActivityResult(data)
    }

    fun onLicenseTabClosed() {
        downloadActions.onLicenseTabClosed()
    }

    fun retryAfterLicense() {
        downloadActions.retryAfterLicense()
    }

    fun openAccessTokenDialog() {
        downloadActions.openAccessTokenDialog()
    }

    fun saveHuggingFaceAccessToken(token: String) {
        val trimmed = token.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            huggingFaceTokenStore.saveAccessToken(trimmed)
            hasHuggingFaceToken.value = true
            downloadActions.retryAfterAccessToken()
        }
    }

    fun removeHuggingFaceAccessToken() {
        viewModelScope.launch {
            huggingFaceTokenStore.clear()
            hasHuggingFaceToken.value = false
        }
    }

    override fun onCleared() {
        downloadActions.release()
        super.onCleared()
    }

    private fun currentStatus(catalogEntryId: String): LocalModelItemStatus? = _listState.value.items.firstOrNull { it.entry.id == catalogEntryId }?.status
}

private data class LocalModelsListState(
    val items: List<LocalModelListItem> = emptyList(),
    val isLoading: Boolean = true,
    val loadError: String? = null,
    val totalStorageBytes: Long = 0L
)


data class DeviceSnapshot(val totalRam: Long, val availableRam: Long, val freeStorage: Long,
    val processPss: Long, val lowMemory: Boolean, val npuAvailable: Boolean)


data class LocalBenchmarkState(val running: Boolean = false, val model: String? = null,
    val result: LocalDiagnostics? = null, val message: String? = null)
