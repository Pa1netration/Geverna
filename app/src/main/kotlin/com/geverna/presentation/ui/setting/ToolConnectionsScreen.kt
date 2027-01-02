package com.geverna.presentation.ui.setting

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.geverna.presentation.common.AuroraScaffold as Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.geverna.R
import com.geverna.data.database.entity.ToolConnection
import com.geverna.data.database.entity.ToolConnectionAuthType
import com.geverna.data.database.entity.ToolConnectionType
import com.geverna.presentation.common.AuroraButton
import com.geverna.presentation.common.AuroraPanel
import com.geverna.presentation.common.DestinationCard
import com.geverna.presentation.common.EmptyErrorState
import com.geverna.presentation.common.PrimaryLongButton
import com.geverna.presentation.common.RadioItem
import com.geverna.presentation.common.SettingsSection
import com.geverna.presentation.theme.ProviderChip
import com.geverna.util.pinnedExitUntilCollapsedScrollBehavior
import com.geverna.util.requiresLocalNetworkAccess

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolConnectionsScreen(
    modifier: Modifier = Modifier,
    viewModel: ToolConnectionsViewModel = hiltViewModel(),
    onLaunchOAuth: (String) -> Unit = {},
    onAddConnectionClick: () -> Unit,
    onEditConnectionClick: (String) -> Unit,
    onNavigationClick: () -> Unit
) {
    val scrollState = rememberScrollState()
    val scrollBehavior = pinnedExitUntilCollapsedScrollBehavior(
        canScroll = { scrollState.canScrollForward || scrollState.canScrollBackward }
    )
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    var showStore by remember { mutableStateOf(false) }
    if (showStore) PluginStoreDialog(viewModel, { showStore = false }, onAddConnectionClick)
    var favoritesOnly by remember { mutableStateOf(false) }
    var deletingConnection by remember { mutableStateOf<ToolConnection?>(null) }
    var pendingOAuthConnection by remember { mutableStateOf<ToolConnection?>(null) }
    val lifecycleOwner = LocalLifecycleOwner.current
    val context = LocalContext.current
    val favoritePrefs = remember(context) { context.getSharedPreferences("plugin_favorites", 0) }
    var favorites by remember { mutableStateOf(favoritePrefs.getStringSet("ids", emptySet()).orEmpty().toSet()) }
    val localNetworkPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val pending = pendingOAuthConnection
        pendingOAuthConnection = null
        if (granted && pending != null) {
            viewModel.startOAuth(pending.connectionUid)
        } else if (!granted) {
            Toast.makeText(context, R.string.local_network_permission_required, Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.oauthLaunches.collect(onLaunchOAuth)
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refresh()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            ToolConnectionsTopBar(
                scrollBehavior = scrollBehavior,
                onNavigationClick = onNavigationClick,
                onAddClick = onAddConnectionClick,
                showAddAction = uiState.connections.isNotEmpty(),
                onStoreClick = { showStore = true }
            )
        }
    ) { innerPadding ->
        when {
            uiState.isLoading && uiState.connections.isEmpty() -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(modifier = Modifier.weight(1f))
                    CircularProgressIndicator()
                    Text(
                        text = stringResource(R.string.loading_tool_connections),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(top = 16.dp)
                    )
                    Spacer(modifier = Modifier.weight(1f))
                }
            }

            uiState.errorMessage != null && uiState.connections.isEmpty() -> {
                EmptyErrorState(
                    title = stringResource(R.string.tool_connections_load_error),
                    description = uiState.errorMessage.orEmpty(),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    primaryActionLabel = stringResource(R.string.retry),
                    onPrimaryAction = viewModel::refresh,
                    isError = true
                )
            }

            uiState.connections.isEmpty() -> {
                EmptyErrorState(
                    title = "Your plugin hub is ready",
                    description = "Add a custom MCP plugin or web search connection. MCP plugins can run without an AI profile.",
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    primaryActionLabel = stringResource(R.string.add_tool_connection),
                    onPrimaryAction = onAddConnectionClick
                )
            }

            else -> {
                Column(
                    modifier = Modifier
                        .padding(innerPadding)
                        .verticalScroll(scrollState)
                        .padding(bottom = 24.dp)
                ) {
                    PluginHubHeader(uiState.connections.count { it.type == ToolConnectionType.MCP }, query, { query = it }, onAddConnectionClick, viewModel::refresh)
                    Text("${uiState.connections.count { it.type == ToolConnectionType.MCP && (it.authType == ToolConnectionAuthType.NONE || it.secretRef != null) }} MCP connections configured for access", modifier = Modifier.padding(horizontal = 16.dp))
                    FilterChip(selected = favoritesOnly, onClick = { favoritesOnly = !favoritesOnly }, modifier = Modifier.padding(horizontal = 16.dp), label = { Text(if (favoritesOnly) "Favorites only" else "Show favorites only") })
                    val visible = uiState.connections.filter { (!favoritesOnly || it.connectionUid in favorites) && (it.name.contains(query, ignoreCase = true) || it.alias.contains(query, ignoreCase = true)) }.sortedByDescending { it.connectionUid in favorites }
                    val toggleFavorite: (ToolConnection) -> Unit = { connection ->
                        favorites = if (connection.connectionUid in favorites) favorites - connection.connectionUid else favorites + connection.connectionUid
                        favoritePrefs.edit().putStringSet("ids", favorites).apply()
                    }
                    val webSearchConnections = visible.filter { it.type != ToolConnectionType.MCP }
                    val mcpConnections = visible.filter { it.type == ToolConnectionType.MCP }
                    if (visible.isEmpty()) Text("No matching connections", modifier = Modifier.padding(24.dp))
                    if (webSearchConnections.isNotEmpty()) {
                        ConnectionSection(
                            title = stringResource(R.string.web_search),
                            connections = webSearchConnections,
                            uiState = uiState,
                            favorites = favorites,
                            onToggleFavorite = toggleFavorite,
                            onEditConnectionClick = onEditConnectionClick,
                            onOAuthClick = {},
                            onDeleteClick = { deletingConnection = it },
                            onClearRowError = viewModel::clearRowError
                        )
                    }
                    if (mcpConnections.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(24.dp))
                        ConnectionSection(
                            title = "Custom plugins",
                            connections = mcpConnections,
                            uiState = uiState,
                            favorites = favorites,
                            onToggleFavorite = toggleFavorite,
                            onEditConnectionClick = onEditConnectionClick,
                            onOAuthClick = { connection ->
                                val needsPermission = connection.endpointUrl?.let(::requiresLocalNetworkAccess) == true
                                if (needsPermission &&
                                    Build.VERSION.SDK_INT >= 37 &&
                                    ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.ACCESS_LOCAL_NETWORK
                                    ) != PackageManager.PERMISSION_GRANTED
                                ) {
                                    pendingOAuthConnection = connection
                                    localNetworkPermissionLauncher.launch(Manifest.permission.ACCESS_LOCAL_NETWORK)
                                } else {
                                    viewModel.startOAuth(connection.connectionUid)
                                }
                            },
                            onDeleteClick = { deletingConnection = it },
                            onClearRowError = viewModel::clearRowError
                        )
                    }
                }
            }
        }
    }

    deletingConnection?.let { connection ->
        val deleteDescription = stringResource(R.string.delete_named_connection, connection.name)
        AlertDialog(
            title = { Text(stringResource(R.string.delete_tool_connection)) },
            text = { Text(stringResource(R.string.delete_tool_connection_confirmation, connection.name)) },
            onDismissRequest = { deletingConnection = null },
            confirmButton = {
                TextButton(
                    modifier = Modifier.semantics { contentDescription = deleteDescription },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        viewModel.deleteConnection(connection.connectionUid)
                        deletingConnection = null
                    }
                ) {
                    Text(stringResource(R.string.delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingConnection = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    uiState.errorMessage?.takeIf { uiState.connections.isNotEmpty() }?.let { message ->
        AlertDialog(
            title = { Text(stringResource(R.string.error)) },
            text = { Text(message) },
            onDismissRequest = viewModel::clearError,
            confirmButton = {
                TextButton(onClick = viewModel::refresh) {
                    Text(stringResource(R.string.retry))
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::clearError) {
                    Text(stringResource(R.string.close))
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolConnectionEditorScreen(
    modifier: Modifier = Modifier,
    connectionUid: String? = null,
    viewModel: ToolConnectionsViewModel = hiltViewModel(),
    onNavigationClick: () -> Unit,
    onSaveComplete: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val connection = connectionUid?.let { uid -> uiState.connections.firstOrNull { it.connectionUid == uid } }
    val isEditing = connectionUid != null
    val scrollState = rememberScrollState()
    val scrollBehavior = pinnedExitUntilCollapsedScrollBehavior(
        canScroll = { scrollState.canScrollForward || scrollState.canScrollBackward }
    )

    val editingFlow = connection?.let(ToolConnectionSetupFlow::editing)

    if (isEditing && uiState.isLoading) {
        ToolConnectionEditorStatusScreen(
            modifier = modifier,
            title = stringResource(R.string.edit_tool_connection),
            description = stringResource(R.string.loading_tool_connection),
            scrollBehavior = scrollBehavior,
            onNavigationClick = onNavigationClick,
            isLoading = true
        )
        return
    }
    if (isEditing && uiState.errorMessage != null && editingFlow == null) {
        ToolConnectionEditorStatusScreen(
            modifier = modifier,
            title = stringResource(R.string.tool_connections_load_error),
            description = uiState.errorMessage.orEmpty(),
            scrollBehavior = scrollBehavior,
            onNavigationClick = onNavigationClick,
            onRetry = viewModel::refresh,
            isError = true
        )
        return
    }
    if (isEditing && editingFlow == null) {
        ToolConnectionEditorStatusScreen(
            modifier = modifier,
            title = stringResource(R.string.tool_connection_not_found),
            description = stringResource(R.string.tool_connection_not_found_description),
            scrollBehavior = scrollBehavior,
            onNavigationClick = onNavigationClick,
            onRetry = viewModel::refresh
        )
        return
    }

    var setupFlow by remember(connection?.connectionUid) {
        mutableStateOf(editingFlow ?: ToolConnectionSetupFlow())
    }
    val title = stringResource(
        when {
            isEditing -> R.string.edit_tool_connection
            setupFlow.step == ToolConnectionSetupStep.CONNECTION_TYPE -> R.string.choose_connection_type
            setupFlow.step == ToolConnectionSetupStep.WEB_SEARCH_PROVIDER -> R.string.choose_search_provider
            setupFlow.step == ToolConnectionSetupStep.AUTHENTICATION -> R.string.authentication
            else -> R.string.connection_details
        }
    )
    var name by remember(connection?.connectionUid) { mutableStateOf(connection?.name.orEmpty()) }
    var alias by remember(connection?.connectionUid) { mutableStateOf(connection?.alias.orEmpty()) }
    var endpoint by remember(connection?.connectionUid) { mutableStateOf(connection?.endpointUrl.orEmpty()) }
    var authType by remember(connection?.connectionUid) { mutableStateOf(connection?.authType ?: ToolConnectionAuthType.NONE) }
    var credential by remember(connection?.connectionUid) { mutableStateOf("") }
    var oauthClientId by remember(connection?.connectionUid) { mutableStateOf(connection?.oauthClientId.orEmpty()) }
    var allowCleartext by remember(connection?.connectionUid) { mutableStateOf(connection?.allowCleartext == true) }
    var clearCredential by remember(connection?.connectionUid) { mutableStateOf(false) }
    val provider = setupFlow.provider
    val normalizedAlias = ToolConnectionsViewModel.normalizeAlias(alias)
    val isMcp = setupFlow.path == ToolConnectionSetupPath.MCP_SERVER
    val actualEndpoint = if (isMcp) endpoint else provider?.endpointUrl.orEmpty()
    val isEndpointValid = !isMcp || ToolConnectionsViewModel.isValidMcpEndpoint(actualEndpoint, allowCleartext)
    val detailsValid =
        name.isNotBlank() &&
            ToolConnectionsViewModel.isValidAlias(normalizedAlias) &&
            isEndpointValid
    val hasExistingCredential = connection?.secretRef != null
    val canPreserveCredential = connection?.let {
        hasExistingCredential &&
            it.type == provider?.type &&
            it.endpointUrl == actualEndpoint &&
            it.authType == authType
    } == true
    val credentialState = credentialEditState(
        hasExistingCredential = hasExistingCredential,
        canPreserveCredential = canPreserveCredential,
        credential = credential,
        clearCredential = clearCredential
    )
    val credentialValid = when {
        provider == null -> false
        !isMcp -> credentialState != CredentialEditState.MISSING
        authType == ToolConnectionAuthType.BEARER -> credentialState != CredentialEditState.MISSING
        else -> true
    }
    val isActionEnabled = !uiState.isSaving &&
        when (setupFlow.step) {
            ToolConnectionSetupStep.CONNECTION_TYPE -> setupFlow.canContinue
            ToolConnectionSetupStep.WEB_SEARCH_PROVIDER -> setupFlow.canContinue
            ToolConnectionSetupStep.DETAILS -> detailsValid && (!setupFlow.isSaveStep || credentialValid)
            ToolConnectionSetupStep.AUTHENTICATION -> detailsValid && credentialValid
        }
    val actionLabel = when {
        setupFlow.isSaveStep && isMcp && authType == ToolConnectionAuthType.OAUTH -> "Save OAuth plugin"
        setupFlow.isSaveStep -> stringResource(R.string.save)
        else -> stringResource(R.string.next)
    }
    val hasPreviousStep = setupFlow.step == ToolConnectionSetupStep.AUTHENTICATION ||
        (!isEditing && setupFlow.step != ToolConnectionSetupStep.CONNECTION_TYPE)
    val navigateBack = {
        if (!uiState.isSaving) {
            if (hasPreviousStep) {
                setupFlow = setupFlow.back()
            } else {
                onNavigationClick()
            }
        }
    }
    BackHandler(enabled = hasPreviousStep || uiState.isSaving) {
        if (!uiState.isSaving) setupFlow = setupFlow.back()
    }
    val save = {
        provider?.let { selectedProvider ->
            viewModel.saveConnection(
                connection,
                selectedProvider,
                name,
                alias,
                actualEndpoint,
                authType,
                credential,
                oauthClientId,
                allowCleartext,
                clearCredential,
                onSaveComplete
            )
        }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            ToolConnectionEditorTopBar(
                title = title,
                scrollBehavior = scrollBehavior,
                onNavigationClick = navigateBack,
                navigationEnabled = !uiState.isSaving
            )
        },
        bottomBar = {
            ToolConnectionEditorBottomBar(
                label = actionLabel,
                isEnabled = isActionEnabled,
                isSaving = uiState.isSaving,
                errorMessage = uiState.errorMessage,
                onClick = {
                    if (setupFlow.isSaveStep) {
                        save()
                    } else {
                        setupFlow = setupFlow.next()
                    }
                }
            )
        }
    ) { innerPadding ->
        ToolConnectionStepContent(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(scrollState)
                .padding(bottom = 24.dp),
            setupFlow = setupFlow,
            connection = connection,
            provider = provider,
            name = name,
            alias = alias,
            endpoint = actualEndpoint,
            authType = authType,
            credential = credential,
            oauthClientId = oauthClientId,
            allowCleartext = allowCleartext,
            clearCredential = clearCredential,
            isMcp = isMcp,
            isEndpointValid = isEndpointValid,
            onPathSelected = { path ->
                val previousPath = setupFlow.path
                setupFlow = setupFlow.selectPath(path)
                if (previousPath != null && previousPath != path) {
                    name = ""
                    alias = ""
                    endpoint = ""
                    credential = ""
                    oauthClientId = ""
                    allowCleartext = false
                    clearCredential = false
                }
                if (path == ToolConnectionSetupPath.MCP_SERVER) {
                    if (name.isBlank()) name = "MCP Server"
                    if (alias.isBlank()) alias = "mcp_" + java.util.UUID.randomUUID().toString().replace("-", "").take(12)
                    if (previousPath != path) {
                        authType = connection?.authType ?: ToolConnectionAuthType.OAUTH
                    }
                }
            },
            onProviderSelected = { option ->
                val previousProvider = setupFlow.provider
                setupFlow = setupFlow.selectWebProvider(option)
                if (name.isBlank() || name == previousProvider?.label) name = option.label
                if (alias.isBlank() ||
                    alias == previousProvider?.label?.let(ToolConnectionsViewModel::normalizeAlias)
                ) {
                    alias = ToolConnectionsViewModel.normalizeAlias(option.label)
                }
                if (previousProvider != null && previousProvider.type != option.type) {
                    credential = ""
                    clearCredential = false
                }
                endpoint = option.endpointUrl
                authType = option.authType
            },
            onNameChange = { name = it },
            onAliasChange = { alias = it },
            onEndpointChange = { endpoint = it },
            onAuthTypeChange = { authType = it },
            onCredentialChange = {
                credential = it
                if (it.isNotBlank()) clearCredential = false
            },
            onOAuthClientIdChange = { oauthClientId = it },
            onAllowCleartextChange = { allowCleartext = it },
            onClearCredentialChange = {
                clearCredential = it
                if (it) credential = ""
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ToolConnectionEditorStatusScreen(
    modifier: Modifier,
    title: String,
    description: String,
    scrollBehavior: TopAppBarScrollBehavior,
    onNavigationClick: () -> Unit,
    onRetry: (() -> Unit)? = null,
    isLoading: Boolean = false,
    isError: Boolean = false
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            ToolConnectionEditorTopBar(
                title = title,
                scrollBehavior = scrollBehavior,
                onNavigationClick = onNavigationClick,
                navigationEnabled = true
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.Center
        ) {
            if (isLoading) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(top = 16.dp)
                    )
                }
            } else {
                EmptyErrorState(
                    title = title,
                    description = description,
                    primaryActionLabel = onRetry?.let { stringResource(R.string.retry) },
                    onPrimaryAction = onRetry,
                    secondaryActionLabel = stringResource(R.string.go_back),
                    onSecondaryAction = onNavigationClick,
                    isError = isError
                )
            }
        }
    }
}

@Composable
private fun ToolConnectionEditorBottomBar(
    label: String,
    isEnabled: Boolean,
    isSaving: Boolean,
    errorMessage: String?,
    onClick: () -> Unit
) {
    Surface(shadowElevation = 3.dp) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                errorMessage?.let { message ->
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics {
                                error(message)
                                liveRegion = LiveRegionMode.Assertive
                            }
                            .padding(bottom = 8.dp)
                    )
                }
                PrimaryLongButton(
                    enabled = isEnabled,
                    onClick = onClick,
                    text = if (isSaving) stringResource(R.string.saving) else label
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ToolConnectionsTopBar(
    scrollBehavior: TopAppBarScrollBehavior,
    onNavigationClick: () -> Unit,
    onAddClick: () -> Unit,
    showAddAction: Boolean,
    onStoreClick: () -> Unit
) {
    TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            titleContentColor = MaterialTheme.colorScheme.onBackground
        ),
        title = {
            Text(
                modifier = Modifier.padding(4.dp),
                text = "Plugin Hub",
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
        actions = {
            TextButton(onClick = onStoreClick) { Text("Store") }
            if (showAddAction) {
                IconButton(onClick = onAddClick) {
                    Icon(imageVector = Icons.Filled.Add, contentDescription = stringResource(R.string.add_tool_connection))
                }
            }
        },
        scrollBehavior = scrollBehavior
    )
}

internal enum class CredentialEditState {
    KEEP,
    REPLACE,
    CLEAR,
    MISSING
}

internal fun credentialEditState(
    hasExistingCredential: Boolean,
    canPreserveCredential: Boolean,
    credential: String,
    clearCredential: Boolean
): CredentialEditState = when {
    clearCredential && hasExistingCredential -> CredentialEditState.CLEAR
    credential.isNotBlank() -> CredentialEditState.REPLACE
    hasExistingCredential && canPreserveCredential -> CredentialEditState.KEEP
    else -> CredentialEditState.MISSING
}

@Composable
private fun ConnectionSection(
    title: String,
    connections: List<ToolConnection>,
    uiState: ToolConnectionsViewModel.ToolConnectionsUiState,
    favorites: Set<String>,
    onToggleFavorite: (ToolConnection) -> Unit,
    onEditConnectionClick: (String) -> Unit,
    onOAuthClick: (ToolConnection) -> Unit,
    onDeleteClick: (ToolConnection) -> Unit,
    onClearRowError: (String) -> Unit
) {
    SettingsSection(title = title, framed = false) {
        connections.forEach { connection ->
            key(connection.connectionUid) {
            ToolConnectionItem(
                connection = connection,
                isFavorite = connection.connectionUid in favorites,
                onToggleFavorite = { onToggleFavorite(connection) },
                isBusy = uiState.busyConnectionUid == connection.connectionUid,
                actionsEnabled = uiState.busyConnectionUid == null,
                errorMessage = uiState.rowErrorMessage.takeIf {
                    uiState.rowErrorConnectionUid == connection.connectionUid
                },
                onEditClick = { onEditConnectionClick(connection.connectionUid) },
                onOAuthClick = { onOAuthClick(connection) },
                onDeleteClick = { onDeleteClick(connection) },
                onClearError = { onClearRowError(connection.connectionUid) }
            )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ToolConnectionItem(
    connection: ToolConnection,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    isBusy: Boolean,
    actionsEnabled: Boolean,
    errorMessage: String?,
    onEditClick: () -> Unit,
    onOAuthClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onClearError: () -> Unit
) {
    val editDescription = stringResource(R.string.edit_named_connection, connection.name)
    val deleteDescription = stringResource(R.string.delete_named_connection, connection.name)
    val connectDescription = stringResource(R.string.connect_with_oauth, connection.name)
    val progressDescription = stringResource(R.string.connection_action_in_progress)
    val credentialStatus = when {
        connection.authType == ToolConnectionAuthType.NONE -> stringResource(R.string.public_access)
        connection.authType == ToolConnectionAuthType.OAUTH && connection.secretRef == null -> stringResource(R.string.oauth_not_connected)
        connection.authType == ToolConnectionAuthType.OAUTH -> stringResource(R.string.oauth_connected)
        connection.secretRef == null -> stringResource(R.string.credential_not_set)
        else -> stringResource(R.string.credential_set)
    }
    AuroraPanel(modifier = Modifier.padding(vertical = 6.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer) {
                    Text(connection.name.take(1).uppercase(), modifier = Modifier.padding(14.dp), style = MaterialTheme.typography.titleMedium)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(connection.name, style = MaterialTheme.typography.titleMedium)
                    Text("${providerLabel(connection.type)} · ${connection.alias}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    val ready = connection.authType == ToolConnectionAuthType.NONE || connection.secretRef != null
                    Surface(shape = MaterialTheme.shapes.small,
                        color = if (ready) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = if (ready) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSecondaryContainer) {
                        Text(credentialStatus, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium)
                    }
                }
                IconButton(onClick = onToggleFavorite, enabled = actionsEnabled) {
                    Text(if (isFavorite) "★" else "☆", modifier = Modifier.semantics { contentDescription = if (isFavorite) "Remove ${connection.name} from favorites" else "Add ${connection.name} to favorites" }, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            GlobalChatPluginConsent(connection, actionsEnabled)
            if (isBusy) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp).semantics { contentDescription = progressDescription }, strokeWidth = 2.dp)
            } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (connection.type == ToolConnectionType.MCP && connection.authType == ToolConnectionAuthType.OAUTH) {
                        Button(modifier = Modifier.semantics { contentDescription = connectDescription }, enabled = actionsEnabled, onClick = onOAuthClick) {
                            Text(stringResource(if (connection.secretRef == null) R.string.connect else R.string.reconnect))
                        }
                    }
                    OutlinedButton(modifier = Modifier.semantics { contentDescription = editDescription }, enabled = actionsEnabled, onClick = onEditClick) {
                        Icon(Icons.Filled.Edit, null, modifier = Modifier.size(18.dp)); Text("Edit", modifier = Modifier.padding(start = 6.dp))
                    }
                    OutlinedButton(modifier = Modifier.semantics { contentDescription = deleteDescription }, enabled = actionsEnabled, onClick = onDeleteClick,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                        Icon(Icons.Filled.Delete, null, modifier = Modifier.size(18.dp)); Text(stringResource(R.string.delete), modifier = Modifier.padding(start = 6.dp))
                    }
                }
            }
            if (connection.type == ToolConnectionType.MCP) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text("Independent MCP · Confirm each remote action", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                DirectPluginPanel(connection, actionsEnabled && (connection.authType == ToolConnectionAuthType.NONE || connection.secretRef != null), modifier = Modifier.fillMaxWidth())
                OutlinedButton(enabled = actionsEnabled, onClick = onEditClick, modifier = Modifier.fillMaxWidth()) { Text("Connection details / credentials") }
            }
        }
        errorMessage?.let { message ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics {
                        error(message)
                        liveRegion = LiveRegionMode.Assertive
                    }
                    .padding(start = 24.dp, end = 12.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onClearError) {
                    Text(stringResource(R.string.dismiss))
                }
            }
        }
    }
}

@Composable
private fun ToolConnectionStepContent(
    modifier: Modifier = Modifier,
    setupFlow: ToolConnectionSetupFlow,
    connection: ToolConnection?,
    provider: ToolConnectionProvider?,
    name: String,
    alias: String,
    endpoint: String,
    authType: String,
    credential: String,
    oauthClientId: String,
    allowCleartext: Boolean,
    clearCredential: Boolean,
    isMcp: Boolean,
    isEndpointValid: Boolean,
    onPathSelected: (ToolConnectionSetupPath) -> Unit,
    onProviderSelected: (ToolConnectionProvider) -> Unit,
    onNameChange: (String) -> Unit,
    onAliasChange: (String) -> Unit,
    onEndpointChange: (String) -> Unit,
    onAuthTypeChange: (String) -> Unit,
    onCredentialChange: (String) -> Unit,
    onOAuthClientIdChange: (String) -> Unit,
    onAllowCleartextChange: (Boolean) -> Unit,
    onClearCredentialChange: (Boolean) -> Unit
) {
    Column(modifier) {
        Spacer(modifier = Modifier.height(16.dp))
        when (setupFlow.step) {
            ToolConnectionSetupStep.CONNECTION_TYPE -> {
                CenteredEditorStep {
                    Text(
                        text = stringResource(R.string.choose_connection_type_description),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                    )
                    DestinationCard(
                        title = stringResource(R.string.web_search),
                        description = stringResource(R.string.web_search_connection_description),
                        selected = setupFlow.path == ToolConnectionSetupPath.WEB_SEARCH,
                        onClick = { onPathSelected(ToolConnectionSetupPath.WEB_SEARCH) }
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    DestinationCard(
                        title = stringResource(R.string.mcp_server),
                        description = stringResource(R.string.mcp_server_connection_description),
                        selected = setupFlow.path == ToolConnectionSetupPath.MCP_SERVER,
                        onClick = { onPathSelected(ToolConnectionSetupPath.MCP_SERVER) }
                    )
                }
            }

            ToolConnectionSetupStep.WEB_SEARCH_PROVIDER -> {
                CenteredEditorStep {
                    Text(
                        text = stringResource(R.string.choose_search_provider_description),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                    )
                    ToolConnectionsViewModel.providers
                        .filterNot { it.type == ToolConnectionType.MCP }
                        .forEach { option ->
                            RadioItem(
                                title = option.label,
                                description = option.endpointUrl,
                                value = option.type,
                                selected = provider?.type == option.type
                            ) {
                                onProviderSelected(option)
                            }
                        }
                }
            }

            ToolConnectionSetupStep.DETAILS -> ConnectionDetailsStep(
                connection = connection,
                provider = provider,
                name = name,
                alias = alias,
                endpoint = endpoint,
                credential = credential,
                allowCleartext = allowCleartext,
                clearCredential = clearCredential,
                isMcp = isMcp,
                isEndpointValid = isEndpointValid,
                onNameChange = onNameChange,
                onAliasChange = onAliasChange,
                onEndpointChange = onEndpointChange,
                onCredentialChange = onCredentialChange,
                onAllowCleartextChange = onAllowCleartextChange,
                onClearCredentialChange = onClearCredentialChange
            )

            ToolConnectionSetupStep.AUTHENTICATION -> AuthenticationStep(
                connection = connection,
                authType = authType,
                credential = credential,
                oauthClientId = oauthClientId,
                clearCredential = clearCredential,
                onAuthTypeChange = onAuthTypeChange,
                onCredentialChange = onCredentialChange,
                onOAuthClientIdChange = onOAuthClientIdChange,
                onClearCredentialChange = onClearCredentialChange
            )
        }
        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun CenteredEditorStep(content: @Composable ColumnScope.() -> Unit) {
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            content = content
        )
    }
}

@Composable
private fun ConnectionDetailsStep(
    connection: ToolConnection?,
    provider: ToolConnectionProvider?,
    name: String,
    alias: String,
    endpoint: String,
    credential: String,
    allowCleartext: Boolean,
    clearCredential: Boolean,
    isMcp: Boolean,
    isEndpointValid: Boolean,
    onNameChange: (String) -> Unit,
    onAliasChange: (String) -> Unit,
    onEndpointChange: (String) -> Unit,
    onCredentialChange: (String) -> Unit,
    onAllowCleartextChange: (Boolean) -> Unit,
    onClearCredentialChange: (Boolean) -> Unit
) {
    val normalizedAlias = ToolConnectionsViewModel.normalizeAlias(alias)
    val isAliasInvalid = !ToolConnectionsViewModel.isValidAlias(normalizedAlias)
    val aliasError = stringResource(if (alias.isBlank()) R.string.field_required else R.string.stable_alias_error)
    SettingsSection(title = stringResource(R.string.identity)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(
                    if (isMcp) R.string.mcp_details_description else R.string.web_search_details_description,
                    provider?.label.orEmpty()
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 12.dp)
            )
            OutlinedTextField(
                modifier = Modifier.fillMaxWidth(),
                value = name,
                onValueChange = onNameChange,
                label = { Text(stringResource(R.string.name)) },
                isError = name.isBlank(),
                supportingText = if (name.isBlank()) {
                    { Text(stringResource(R.string.field_required)) }
                } else {
                    null
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
            )
            OutlinedTextField(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
                    .semantics {
                        if (isAliasInvalid) error(aliasError)
                    },
                value = alias,
                onValueChange = onAliasChange,
                label = { Text(stringResource(R.string.stable_alias)) },
                isError = isAliasInvalid,
                supportingText = {
                    Text(if (isAliasInvalid) aliasError else stringResource(R.string.stable_alias_description))
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
            )
        }
    }
    Spacer(modifier = Modifier.height(24.dp))
    SettingsSection(title = stringResource(R.string.connection)) {
        Column(modifier = Modifier.padding(16.dp)) {
            if (isMcp) {
                OutlinedTextField(
                    modifier = Modifier.fillMaxWidth(),
                    value = endpoint,
                    onValueChange = onEndpointChange,
                    label = { Text(stringResource(R.string.api_url)) },
                    isError = !isEndpointValid,
                    supportingText = if (!isEndpointValid) {
                        {
                            Text(
                                stringResource(
                                    if (endpoint.isBlank()) {
                                        R.string.field_required
                                    } else {
                                        R.string.mcp_endpoint_error
                                    }
                                )
                            )
                        }
                    } else {
                        null
                    },
                    singleLine = true
                )
                if (endpoint.startsWith("http://", ignoreCase = true)) {
                    LabeledCheckbox(
                        checked = allowCleartext,
                        label = stringResource(R.string.cleartext_mcp_warning),
                        contentDescription = stringResource(R.string.allow_cleartext_mcp_endpoint),
                        onCheckedChange = onAllowCleartextChange
                    )
                }
            } else {
                Text(
                    text = provider?.endpointUrl.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(8.dp)
                )
            }
        }
    }
    if (!isMcp) {
        Spacer(modifier = Modifier.height(24.dp))
        SettingsSection(title = stringResource(R.string.authentication)) {
            Column(modifier = Modifier.padding(16.dp)) {
                CredentialField(
                    connection = connection,
                    credential = credential,
                    label = stringResource(R.string.api_key),
                    clearCredential = clearCredential,
                    onCredentialChange = onCredentialChange,
                    onClearCredentialChange = onClearCredentialChange
                )
            }
        }
    }
}

@Composable
private fun AuthenticationStep(
    connection: ToolConnection?,
    authType: String,
    credential: String,
    oauthClientId: String,
    clearCredential: Boolean,
    onAuthTypeChange: (String) -> Unit,
    onCredentialChange: (String) -> Unit,
    onOAuthClientIdChange: (String) -> Unit,
    onClearCredentialChange: (Boolean) -> Unit
) {
    val bearerToken = stringResource(R.string.bearer_token)
    SettingsSection(title = stringResource(R.string.authentication)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.mcp_authentication_description),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 12.dp)
            )
            listOf(
                ToolConnectionAuthType.NONE to stringResource(R.string.public_access),
                ToolConnectionAuthType.BEARER to bearerToken,
                ToolConnectionAuthType.OAUTH to stringResource(R.string.oauth_pkce)
            ).forEach { (value, label) ->
                RadioItem(
                    title = label,
                    description = null,
                    value = value,
                    selected = authType == value
                ) {
                    onAuthTypeChange(value)
                }
            }
            if (authType == ToolConnectionAuthType.BEARER) {
                CredentialField(
                    connection = connection,
                    credential = credential,
                    label = bearerToken,
                    clearCredential = clearCredential,
                    onCredentialChange = onCredentialChange,
                    onClearCredentialChange = onClearCredentialChange
                )
            }
            if (authType == ToolConnectionAuthType.OAUTH) {
                var advanced by remember(connection?.connectionUid) { mutableStateOf(false) }
                Text(
                    text = "Automatic OAuth: no client ID or secret is needed when the server supports dynamic registration. Save, then tap Connect in Plugin Hub to authorize in your browser.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 12.dp)
                )
                TextButton(onClick = { advanced = !advanced }) {
                    Text(if (advanced) "Hide advanced settings" else "Advanced settings (optional)")
                }
                if (advanced) {
                    OutlinedTextField(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        value = oauthClientId,
                        onValueChange = onOAuthClientIdChange,
                        label = { Text(stringResource(R.string.preregistered_client_id_optional)) },
                        supportingText = { Text(stringResource(R.string.dynamic_client_registration_hint)) },
                        singleLine = true
                    )
                }
                if (connection?.secretRef != null) {
                    LabeledCheckbox(
                        checked = clearCredential,
                        label = stringResource(R.string.clear_saved_credential),
                        contentDescription = stringResource(R.string.clear_saved_credential),
                        onCheckedChange = onClearCredentialChange
                    )
                }
            }
        }
    }
}

@Composable
private fun CredentialField(
    connection: ToolConnection?,
    credential: String,
    label: String,
    clearCredential: Boolean,
    onCredentialChange: (String) -> Unit,
    onClearCredentialChange: (Boolean) -> Unit
) {
    OutlinedTextField(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        value = credential,
        onValueChange = onCredentialChange,
        label = { Text(label) },
        supportingText = {
            Text(
                if (connection?.secretRef == null) {
                    stringResource(R.string.credential_not_set)
                } else {
                    stringResource(R.string.blank_key_preserves_credential)
                }
            )
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
        visualTransformation = PasswordVisualTransformation()
    )
    if (connection?.secretRef != null) {
        LabeledCheckbox(
            checked = clearCredential,
            label = stringResource(R.string.clear_saved_credential),
            contentDescription = stringResource(R.string.clear_saved_credential),
            onCheckedChange = onClearCredentialChange
        )
    }
}

@Composable
private fun LabeledCheckbox(
    checked: Boolean,
    label: String,
    contentDescription: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { this.contentDescription = contentDescription }
            .toggleable(
                value = checked,
                role = Role.Checkbox,
                onValueChange = onCheckedChange
            )
            .padding(top = 8.dp)
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Text(
            modifier = Modifier.padding(top = 12.dp),
            text = label
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ToolConnectionEditorTopBar(
    title: String,
    scrollBehavior: TopAppBarScrollBehavior,
    onNavigationClick: () -> Unit,
    navigationEnabled: Boolean
) {
    LargeTopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            titleContentColor = MaterialTheme.colorScheme.onBackground
        ),
        title = {
            Text(
                modifier = Modifier.padding(4.dp),
                text = title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        navigationIcon = {
            IconButton(
                modifier = Modifier.padding(4.dp),
                enabled = navigationEnabled,
                onClick = onNavigationClick
            ) {
                Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.go_back))
            }
        },
        scrollBehavior = scrollBehavior
    )
}

private fun providerLabel(type: String): String = ToolConnectionsViewModel.providers.firstOrNull { it.type == type }?.label ?: type

@Composable
private fun PluginHubHeader(count: Int, query: String, onQuery: (String) -> Unit, onAdd: () -> Unit, onRefresh: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AuroraPanel {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ProviderChip("$count custom plugins", provider = "local")
                Text("Extend your AI", style = MaterialTheme.typography.headlineSmall)
                Text("Run MCP tools independently of your AI model.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                AuroraButton(onClick = onAdd, modifier = Modifier.fillMaxWidth()) { Text("Add connection / custom plugin") }
            }
        }
        OutlinedTextField(value = query, onValueChange = onQuery, singleLine = true,
            label = { Text("Search plugins") }, shape = RoundedCornerShape(16.dp),
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) }, modifier = Modifier.fillMaxWidth())
        TextButton(onClick = onRefresh) {
            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Text("Refresh connections", modifier = Modifier.padding(start = 8.dp))
        }
    }
}


@Composable
private fun GlobalChatPluginConsent(connection: ToolConnection, actionsEnabled: Boolean) {
    val context = LocalContext.current
    val eligible = com.geverna.data.agent.tool.GlobalPluginAccess.eligible(connection)
    var enabled by remember(connection) { mutableStateOf(com.geverna.data.agent.tool.GlobalPluginAccess.enabled(context, connection)) }
    var confirm by remember(connection) { mutableStateOf(false) }
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Enable in AI Chat", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = enabled, enabled = eligible && actionsEnabled, modifier = Modifier.semantics { contentDescription = "Enable in AI Chat" }, onCheckedChange = { checked ->
            if (checked) confirm = true else {
                com.geverna.data.agent.tool.GlobalPluginAccess.setEnabled(context, connection, false)
                enabled = false
            }
        })
    }
    if (confirm) {
        AlertDialog(onDismissRequest = { confirm = false }, title = { Text("Allow plugin in AI Chat?") },
            text = { Text(if (com.geverna.data.agent.tool.GlobalPluginAccess.isWebSearch(connection))
                "Allow your AI model to send search queries to ${connection.name}. Search results may be sent to your AI provider and saved in chat history. Disable global access here; any existing model-specific web search binding is managed in that model's settings."
            else "All available tools from ${connection.name} may be called by your selected AI model in any chat. Tool results may be sent to your AI provider and saved in chat history. Tools may perform remote actions without individual confirmation. Enable only if you trust this service. You can disable this access here.") },
            confirmButton = { TextButton(onClick = {
                com.geverna.data.agent.tool.GlobalPluginAccess.setEnabled(context, connection, true)
                enabled = true
                confirm = false
            }) { Text("Allow") } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } })
    }
}
