package com.geverna.presentation.ui.setting

import androidx.compose.material3.TopAppBar
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.runtime.saveable.rememberSaveable

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import com.geverna.presentation.common.AuroraScaffold as Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.geverna.R
import com.geverna.data.database.entity.PlatformV2
import com.geverna.data.model.DynamicTheme
import com.geverna.data.model.ThemeMode
import com.geverna.presentation.common.LocalDynamicTheme
import com.geverna.presentation.common.LocalThemeMode
import com.geverna.presentation.common.LocalThemeViewModel
import com.geverna.presentation.common.RadioItem
import com.geverna.presentation.common.SettingItem
import com.geverna.presentation.common.SettingsSection
import com.geverna.util.getClientTypeDisplayName
import com.geverna.util.getDynamicThemeTitle
import com.geverna.util.pinnedExitUntilCollapsedScrollBehavior

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingScreen(
    modifier: Modifier = Modifier,
    settingViewModel: SettingViewModelV2 = hiltViewModel(),
    onNavigationClick: () -> Unit,
    onNavigateToAddPlatform: () -> Unit,
    onNavigateToPlatformSetting: (String) -> Unit,
    onNavigateToLocalModels: () -> Unit,
    onNavigateToToolConnections: () -> Unit,
    onNavigateToAboutPage: () -> Unit
) {
    var showApiIntelligence by remember { mutableStateOf(false) }
    var expandedTool by rememberSaveable { mutableStateOf("") }
    val scrollState = rememberScrollState()
    val scrollBehavior = pinnedExitUntilCollapsedScrollBehavior(
        canScroll = { scrollState.canScrollForward || scrollState.canScrollBackward }
    )
    val platformState by settingViewModel.platformState.collectAsStateWithLifecycle()
    val dialogState by settingViewModel.dialogState.collectAsStateWithLifecycle()

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                settingViewModel.fetchPlatforms()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Scaffold(
        modifier = modifier
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            SettingTopBar(
                scrollBehavior = scrollBehavior,
                navigationOnClick = onNavigationClick
            )
        }
    ) { innerPadding ->
        Column(
            Modifier
                .padding(innerPadding)
                .verticalScroll(scrollState)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SettingsSection(title = stringResource(R.string.appearance)) {
                ThemeSetting { settingViewModel.openThemeDialog() }
            }
            SettingsSection(title = stringResource(R.string.providers)) {
                SettingItem(
                    title = stringResource(R.string.add_platform),
                    description = stringResource(R.string.add_platform_description),
                    onItemClick = onNavigateToAddPlatform,
                    showTrailingIcon = true,
                    showLeadingIcon = true,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                )
                SettingItem(
                    title = stringResource(R.string.local_models),
                    description = stringResource(R.string.local_models_description),
                    onItemClick = onNavigateToLocalModels,
                    showTrailingIcon = true,
                    showLeadingIcon = true,
                    leadingIcon = { Icon(ImageVector.vectorResource(R.drawable.ic_model), null, tint = MaterialTheme.colorScheme.primary) }
                )
                if (platformState.isEmpty()) {
                    Text(
                        text = stringResource(R.string.no_platforms_configured),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp)
                    )
                } else {
                    platformState.forEach { platform ->
                        HorizontalDivider(Modifier.padding(start = 56.dp, end = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        PlatformItem(
                            platform = platform,
                            onItemClick = { onNavigateToPlatformSetting(platform.uid) }
                        )
                    }
                }
            }
            SettingsSection(title = stringResource(R.string.tools)) {
                SettingItem(
                    title = stringResource(R.string.web_tools),
                    description = stringResource(R.string.web_tools_description),
                    onItemClick = onNavigateToToolConnections,
                    showTrailingIcon = true,
                    showLeadingIcon = true,
                    leadingIcon = { Icon(Icons.Outlined.Build, null, tint = MaterialTheme.colorScheme.primary) }
                )
                HorizontalDivider(Modifier.padding(start = 56.dp, end = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                SettingItem(
                    title = "Memory",
                    description = if (expandedTool == "memory") "Tap to collapse" else "Manage shared memory and AI access",
                    onItemClick = { expandedTool = if (expandedTool == "memory") "" else "memory" },
                    showTrailingIcon = true, showLeadingIcon = true,
                    leadingIcon = { Icon(Icons.Outlined.Memory, null, tint = MaterialTheme.colorScheme.primary) }
                )
                if (expandedTool == "memory") SharedMemoryPanel()
                HorizontalDivider(Modifier.padding(start = 56.dp, end = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                SettingItem(
                    title = "Backup & Restore",
                    description = if (expandedTool == "backup") "Tap to collapse" else "Export or restore an encrypted backup",
                    onItemClick = { expandedTool = if (expandedTool == "backup") "" else "backup" },
                    showTrailingIcon = true, showLeadingIcon = true,
                    leadingIcon = { Icon(Icons.Outlined.Backup, null, tint = MaterialTheme.colorScheme.primary) }
                )
                if (expandedTool == "backup") PortableBackupPanel(onRestored = settingViewModel::fetchPlatforms)
            }
            SettingsSection(title = stringResource(R.string.settings_app)) {
                SettingItem(
                    title = stringResource(R.string.api_usage_title),
                    description = stringResource(R.string.api_usage_setting_description),
                    onItemClick = { showApiIntelligence = true },
                    showTrailingIcon = true,
                    showLeadingIcon = true,
                    leadingIcon = { Icon(Icons.Outlined.Info, null, tint = MaterialTheme.colorScheme.primary) }
                )
                AboutPageItem(onItemClick = onNavigateToAboutPage)
            }

            if (showApiIntelligence) {
                ApiIntelligenceDialog(onDismiss = { showApiIntelligence = false })
            }
            if (dialogState.isThemeDialogOpen) {
                ThemeSettingsSheet(settingViewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingTopBar(
    scrollBehavior: TopAppBarScrollBehavior,
    navigationOnClick: () -> Unit
) {
    TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            titleContentColor = MaterialTheme.colorScheme.onBackground
        ),
        title = {
            Text(
                modifier = Modifier.padding(4.dp),
                text = stringResource(R.string.settings),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        navigationIcon = {
            IconButton(
                modifier = Modifier.padding(4.dp),
                onClick = navigationOnClick
            ) {
                Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.go_back))
            }
        },
        scrollBehavior = scrollBehavior
    )
}

@Composable
fun ThemeSetting(
    onItemClick: () -> Unit
) {
    val themeMode = when (LocalThemeMode.current) {
        ThemeMode.SYSTEM -> stringResource(R.string.system_default)
        ThemeMode.DARK -> stringResource(R.string.dark)
        ThemeMode.LIGHT -> stringResource(R.string.light)
    }
    SettingItem(
        title = stringResource(R.string.theme_settings),
        description = stringResource(
            R.string.theme_summary,
            getDynamicThemeTitle(LocalDynamicTheme.current),
            themeMode
        ),
        onItemClick = onItemClick,
        showTrailingIcon = true,
        showLeadingIcon = true,
        leadingIcon = { Icon(Icons.Outlined.Settings, null, tint = MaterialTheme.colorScheme.primary) }
    )
}

@Composable
fun AboutPageItem(
    onItemClick: () -> Unit
) {
    SettingItem(
        title = stringResource(R.string.about),
        description = stringResource(R.string.about_description),
        onItemClick = onItemClick,
        showTrailingIcon = true,
        showLeadingIcon = true,
        leadingIcon = { Icon(Icons.Outlined.Info, null, tint = MaterialTheme.colorScheme.primary) }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ThemeSettingsSheet(
    settingViewModel: SettingViewModelV2 = hiltViewModel()
) {
    val themeViewModel = LocalThemeViewModel.current
    ModalBottomSheet(onDismissRequest = settingViewModel::closeThemeDialog) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            Text(
                text = stringResource(R.string.theme_settings),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier
                    .semantics { heading() }
                    .padding(horizontal = 8.dp, vertical = 12.dp)
            )
            Text(
                text = stringResource(R.string.dynamic_theme),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
            )
            DynamicTheme.entries.forEach { theme ->
                RadioItem(
                    title = getDynamicThemeTitle(theme),
                    description = null,
                    value = theme.name,
                    selected = LocalDynamicTheme.current == theme
                ) {
                    themeViewModel.updateDynamicTheme(theme)
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = stringResource(R.string.theme_mode),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
            )
            ThemeMode.entries.forEach { theme ->
                RadioItem(
                    title = when (theme) {
                        ThemeMode.SYSTEM -> stringResource(R.string.system_default)
                        ThemeMode.DARK -> stringResource(R.string.dark)
                        ThemeMode.LIGHT -> stringResource(R.string.light)
                    },
                    description = null,
                    value = theme.name,
                    selected = LocalThemeMode.current == theme
                ) {
                    themeViewModel.updateThemeMode(theme)
                }
            }
            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
fun PlatformItem(
    platform: PlatformV2,
    onItemClick: () -> Unit
) {
    SettingItem(
        title = platform.name,
        description = getClientTypeDisplayName(platform.compatibleType),
        onItemClick = onItemClick,
        showTrailingIcon = true,
        showLeadingIcon = true,
        statusContent = {
            val colors = MaterialTheme.colorScheme
            Surface(shape = MaterialTheme.shapes.small, color = if (platform.enabled) colors.tertiaryContainer else colors.surfaceContainerHigh) {
                Text(stringResource(if (platform.enabled) R.string.enabled else R.string.disabled), Modifier.padding(horizontal = 7.dp, vertical = 4.dp), color = if (platform.enabled) colors.onTertiaryContainer else colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall, maxLines = 1)
            }
        },
        leadingIcon = { Icon(ImageVector.vectorResource(R.drawable.ic_model), null, tint = MaterialTheme.colorScheme.primary) }
    )
}
