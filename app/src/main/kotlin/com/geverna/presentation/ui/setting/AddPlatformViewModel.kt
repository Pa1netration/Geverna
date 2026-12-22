package com.geverna.presentation.ui.setting

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import com.geverna.data.catalog.CatalogEntry
import com.geverna.data.huggingface.HuggingFaceTokenStore
import com.geverna.data.localmodel.GatedDownloadCoordinator
import com.geverna.data.localruntime.LocalRuntime
import com.geverna.data.localruntime.LocalSamplingDefaults
import com.geverna.data.localruntime.localSamplingDefaults
import com.geverna.data.repository.LocalModelRepository
import com.geverna.data.repository.ModelCatalogRepository
import com.geverna.di.DeviceSocModel
import com.geverna.presentation.ui.localmodel.HuggingFaceAuthClient
import com.geverna.presentation.ui.localmodel.LocalDownloadGuards
import com.geverna.presentation.ui.localmodel.LocalModelDownloadActions
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class AddPlatformViewModel @Inject constructor(
    private val localModelRepository: LocalModelRepository,
    private val modelCatalogRepository: ModelCatalogRepository,
    gatedDownloadCoordinator: GatedDownloadCoordinator,
    huggingFaceTokenStore: HuggingFaceTokenStore,
    downloadGuards: LocalDownloadGuards,
    huggingFaceAuthClient: HuggingFaceAuthClient,
    private val localRuntime: LocalRuntime,
    @param:DeviceSocModel private val deviceSocModel: String
) : ViewModel() {
    private val _catalogEntries = MutableStateFlow<List<CatalogEntry>>(emptyList())
    val catalogEntries = _catalogEntries.asStateFlow()
    private val _selectedCatalogEntryId = MutableStateFlow("")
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

    val selectedCatalogEntryId: StateFlow<String> = _selectedCatalogEntryId.asStateFlow()

    val catalogLocalModels: StateFlow<List<LocalModelListItem>> = combine(
        _catalogEntries,
        localModelRepository.observeAll(),
        localModelRepository.observeWorkInfos()
    ) { catalog, models, workInfos ->
        catalogLocalModelItems(
            catalog,
            models,
            workInfos,
            models.associate { it.catalogEntryId to localModelRepository.diskPartialBytes(it) },
            deviceSocModel = deviceSocModel,
            isNpuAvailable = localRuntime.isNpuAvailable()
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val canSave: StateFlow<Boolean> = _selectedCatalogEntryId
        .combine(catalogLocalModels) { catalogEntryId, _ -> catalogEntryId.isNotBlank() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val isWaitingForDownload: StateFlow<Boolean> = combine(
        _selectedCatalogEntryId,
        catalogLocalModels
    ) { catalogEntryId, items ->
        isWaitingForModelDownload(catalogEntryId, items)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val localModelDownloadState: StateFlow<LocalModelDownloadUiState> = downloadActions.uiState

    init {
        viewModelScope.launch {
            _catalogEntries.value = modelCatalogRepository.getVisibleEntries()
        }
    }

    fun chooseLocalModel(catalogEntryId: String) {
        _selectedCatalogEntryId.value = catalogEntryId
    }

    fun selectLocalModel(catalogEntryId: String) {
        _selectedCatalogEntryId.value = catalogEntryId
        val item = catalogLocalModels.value.firstOrNull { it.entry.id == catalogEntryId } ?: return
        downloadActions.requestDownload(item.entry, item.status)
    }

    fun confirmRamWarning() {
        downloadActions.confirmRamWarning()
    }

    fun confirmMeteredDownload() {
        downloadActions.confirmMeteredDownload()
    }

    fun dismissDownloadDialog() {
        downloadActions.dismissDialog()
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

    fun canSaveLocalModel(): Boolean = canSave.value

    fun shouldEnableLocalPlatform(): Boolean = selectedLocalModelStatus(_selectedCatalogEntryId.value, catalogLocalModels.value) == LocalModelItemStatus.READY

    fun saveHuggingFaceAccessToken(token: String) {
        downloadActions.saveAccessTokenAndRetry(token)
    }

    fun openAccessTokenDialog() {
        downloadActions.openAccessTokenDialog()
    }

    fun isWaitingForModelDownload(): Boolean = isWaitingForDownload.value

    fun defaultsFor(catalogEntryId: String): LocalSamplingDefaults? = _catalogEntries.value
        .firstOrNull { it.id == catalogEntryId }
        ?.let { localSamplingDefaults(it, deviceSocModel, localRuntime.isNpuAvailable()) }

    override fun onCleared() {
        downloadActions.release()
        super.onCleared()
    }

    private fun isWaitingForModelDownload(
        catalogEntryId: String,
        items: List<LocalModelListItem>
    ): Boolean {
        if (catalogEntryId.isBlank()) return false
        return selectedLocalModelStatus(catalogEntryId, items)?.let { it != LocalModelItemStatus.READY } == true
    }

    private fun selectedLocalModelStatus(
        catalogEntryId: String,
        items: List<LocalModelListItem>
    ): LocalModelItemStatus? {
        if (catalogEntryId.isBlank()) return null
        return items.firstOrNull { it.entry.id == catalogEntryId }?.status
    }
}
