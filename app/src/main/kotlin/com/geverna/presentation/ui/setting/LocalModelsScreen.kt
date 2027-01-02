package com.geverna.presentation.ui.setting

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.geverna.presentation.common.AuroraScaffold as Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.geverna.R
import com.geverna.data.catalog.ModelCatalogParser
import com.geverna.presentation.common.AuroraPanel
import com.geverna.presentation.common.EmptyErrorState
import com.geverna.presentation.common.SettingsSection
import com.geverna.presentation.ui.localmodel.LocalModelDownloadDialogHost
import com.geverna.presentation.ui.localmodel.LocalModelDownloadStatus
import com.geverna.presentation.ui.localmodel.LocalModelRequirements
import com.geverna.presentation.ui.localmodel.rememberLocalModelDownloader
import com.geverna.util.pinnedExitUntilCollapsedScrollBehavior

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LocalModelsScreen(
    modifier: Modifier = Modifier,
    viewModel: LocalModelsViewModel = hiltViewModel(),
    onNavigationClick: () -> Unit
) {
    val scrollState = rememberScrollState()
    val scrollBehavior = pinnedExitUntilCollapsedScrollBehavior(
        canScroll = { scrollState.canScrollForward || scrollState.canScrollBackward }
    )
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val requestDownload = rememberLocalModelDownloader(viewModel::onDownloadClick)
    var query by rememberSaveable { mutableStateOf("") }
    var publicOnly by rememberSaveable { mutableStateOf(false) }
    var installedOnly by rememberSaveable { mutableStateOf(false) }
    var recommendedOnly by rememberSaveable { mutableStateOf(false) }
    val device by viewModel.device.collectAsStateWithLifecycle()
    val diagnostics by viewModel.diagnostics.collectAsStateWithLifecycle()
    val benchmark by viewModel.benchmark.collectAsStateWithLifecycle()
    val visibleItems = uiState.items.filter { item ->
        (!publicOnly || !item.entry.isGated) &&
            (!installedOnly || item.status == LocalModelItemStatus.READY) &&
            (!recommendedOnly || device?.let { fitsDevice(item, it) } == true) &&
            (query.isBlank() || item.entry.displayName.contains(query.trim(), ignoreCase = true) ||
                localModelCategory(item.entry.id).contains(query.trim(), ignoreCase = true))
    }

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LocalModelsTopBar(
                scrollBehavior = scrollBehavior,
                onNavigationClick = onNavigationClick
            )
        }
    ) { innerPadding ->
        when {
            uiState.isLoading -> {
                Box(
                    modifier = Modifier
                        .padding(innerPadding)
                        .fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }

            uiState.loadError != null -> {
                EmptyErrorState(
                    title = stringResource(R.string.local_models_load_error),
                    description = uiState.loadError.orEmpty().takeIf { it.isNotBlank() }
                        ?: stringResource(R.string.local_models_load_error_description),
                    modifier = Modifier
                        .padding(innerPadding)
                        .fillMaxSize(),
                    primaryActionLabel = stringResource(R.string.retry),
                    onPrimaryAction = viewModel::retryLoad,
                    isError = true
                )
            }

            else -> {
                Column(
                    modifier = Modifier
                        .padding(innerPadding)
                        .verticalScroll(scrollState)
                        .padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    LocalIntelligencePanel(device, diagnostics, uiState, benchmark, viewModel::refreshDevice, viewModel::releaseIdleModel, viewModel::cancelBenchmark)
                    HuggingFaceAccountSection(
                        hasToken = uiState.hasHuggingFaceToken,
                        onAddToken = viewModel::openAccessTokenDialog,
                        onRemoveToken = viewModel::removeHuggingFaceAccessToken
                    )
                    SettingsSection(title = stringResource(R.string.storage)) {
                        Text(
                            text = stringResource(
                                R.string.local_model_storage_used,
                                ModelCatalogParser.formatDownloadSize(uiState.totalStorageBytes)
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                    OutlinedTextField(
                        shape = RoundedCornerShape(16.dp),
                        value = query,
                        onValueChange = { query = it },
                        label = { Text(stringResource(R.string.local_model_search)) },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
                        FilterChip(selected = publicOnly, onClick = { publicOnly = !publicOnly }, label = { Text(stringResource(R.string.local_model_public_only)) })
                        FilterChip(selected = installedOnly, onClick = { installedOnly = !installedOnly }, label = { Text("Downloaded only") })
                        FilterChip(selected = recommendedOnly, onClick = { recommendedOnly = !recommendedOnly }, enabled = device != null, label = { Text("Fits device (estimate)") })
                    }
                    Text(stringResource(R.string.local_model_catalog_count, visibleItems.size, uiState.items.size), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 20.dp))
                    if (uiState.items.isEmpty()) {
                        EmptyErrorState(
                            title = stringResource(R.string.local_models_empty_title),
                            description = stringResource(R.string.local_models_empty)
                        )
                    } else if (visibleItems.isEmpty()) {
                        Text(stringResource(R.string.local_model_search_empty), modifier = Modifier.padding(horizontal = 20.dp))
                    } else {
                        visibleItems.groupBy { localModelCategory(it.entry.id) }.forEach { (category, models) ->
                            Text(category, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 20.dp))
                            models.forEach { item ->
                                AuroraPanel(Modifier.padding(horizontal = 16.dp)) {
                                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(item.entry.displayName, style = MaterialTheme.typography.titleMedium)
                                        Text(localModelRecommendation(item.entry.id), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            item.entry.supportedAccelerators.forEach { accelerator ->
                                                Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer) {
                                                    Text(accelerator.uppercase(), style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                                                }
                                            }
                                        }
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                        LocalModelItem(
                                            item = item,
                                            isCheckingAccess = uiState.checkingAccessEntryId == item.entry.id,
                                            onDownload = { requestDownload(item.entry) },
                                            onCancel = { viewModel.cancelDownload(item.entry) },
                                            onDelete = { viewModel.onDeleteClick(item.entry) },
                                            onBenchmark = if (item.status == LocalModelItemStatus.READY && item.entry.supportedAccelerators.contains("cpu")) {
                                                { viewModel.runBenchmark(item.entry) }
                                            } else null,
                                            benchmarkEnabled = !benchmark.running && device?.let { fitsDevice(item, it) } == true
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    LocalModelDownloadDialogHost(
        dialog = uiState.dialog,
        onConfirmRamWarning = viewModel::confirmRamWarning,
        onConfirmMeteredDownload = viewModel::confirmMeteredDownload,
        onConfirmDelete = viewModel::confirmDelete,
        onDismissDialog = viewModel::dismissDialog,
        onStartSignIn = viewModel::startHuggingFaceSignIn,
        onAuthActivityResult = viewModel::onAuthActivityResult,
        onLicenseTabClosed = viewModel::onLicenseTabClosed,
        onRetryAfterLicense = viewModel::retryAfterLicense,
        onEnterAccessToken = viewModel::openAccessTokenDialog,
        onSaveAccessToken = viewModel::saveHuggingFaceAccessToken
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LocalModelsTopBar(
    scrollBehavior: TopAppBarScrollBehavior,
    onNavigationClick: () -> Unit
) {
    TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            titleContentColor = MaterialTheme.colorScheme.onBackground
        ),
        title = {
            Text(
                modifier = Modifier.padding(4.dp),
                text = stringResource(R.string.local_models),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        navigationIcon = {
            IconButton(
                modifier = Modifier.padding(4.dp),
                onClick = onNavigationClick
            ) {
                Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.go_back))
            }
        },
        scrollBehavior = scrollBehavior
    )
}

@Composable
private fun HuggingFaceAccountSection(
    hasToken: Boolean,
    onAddToken: () -> Unit,
    onRemoveToken: () -> Unit
) {
    SettingsSection(title = stringResource(R.string.huggingface_account)) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = if (hasToken) {
                    stringResource(R.string.huggingface_token_saved)
                } else {
                    stringResource(R.string.huggingface_no_token_saved)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth()
            )
            if (hasToken) {
                OutlinedButton(onClick = onRemoveToken) {
                    Text(stringResource(R.string.huggingface_remove_token))
                }
            } else {
                OutlinedButton(onClick = onAddToken) {
                    Text(stringResource(R.string.huggingface_add_access_token))
                }
            }
        }
    }
}

@Composable
private fun LocalModelItem(
    item: LocalModelListItem,
    isCheckingAccess: Boolean,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit,
    onBenchmark: (() -> Unit)?,
    benchmarkEnabled: Boolean
) {
    Column(
        modifier = Modifier
            .fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        LocalModelRequirements(item = item)
        LocalModelDownloadStatus(
            item = item,
            isCheckingAccess = isCheckingAccess,
            onDownload = onDownload,
            onCancel = onCancel,
            onDelete = onDelete,
            onBenchmark = onBenchmark,
            benchmarkEnabled = benchmarkEnabled
        )
    }
}
