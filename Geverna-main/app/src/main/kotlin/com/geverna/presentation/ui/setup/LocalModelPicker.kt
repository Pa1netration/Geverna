package com.geverna.presentation.ui.setup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.geverna.R
import com.geverna.presentation.common.AuroraPanel
import com.geverna.presentation.common.RadioItem
import com.geverna.presentation.ui.localmodel.LocalModelDownloadStatus
import com.geverna.presentation.ui.localmodel.LocalModelRequirements
import com.geverna.presentation.ui.setting.LocalModelListItem
import com.geverna.presentation.ui.setting.localModelCategory
import com.geverna.presentation.ui.setting.localModelRecommendation

@Composable
fun LocalModelPicker(
    models: List<DownloadedLocalModelOption>,
    selectedCatalogEntryId: String,
    onModelSelected: (String) -> Unit,
    onNavigateToLocalModels: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.local_platform_select_model),
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.local_platform_select_model_description),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(16.dp))
        if (models.isEmpty()) {
            Text(
                text = stringResource(R.string.local_platform_no_downloaded_models),
                style = MaterialTheme.typography.bodyLarge
            )
            TextButton(onClick = onNavigateToLocalModels) {
                Text(text = stringResource(R.string.local_platform_go_to_local_models))
            }
        } else {
            models.forEach { option ->
                RadioItem(
                    value = option.catalogEntryId,
                    selected = option.catalogEntryId == selectedCatalogEntryId,
                    title = option.displayName,
                    description = localModelCategory(option.catalogEntryId) + " · " + localModelRecommendation(option.catalogEntryId),
                    onSelected = onModelSelected,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
fun LocalModelCatalogPicker(
    items: List<LocalModelListItem>,
    selectedCatalogEntryId: String,
    checkingAccessEntryId: String?,
    onModelSelected: (String) -> Unit,
    onDownload: (String) -> Unit,
    modifier: Modifier = Modifier,
    showPendingActivationHint: Boolean = false,
    onNavigateToLocalModels: (() -> Unit)? = null
) {
    var query by rememberSaveable { mutableStateOf("") }
    var publicOnly by rememberSaveable { mutableStateOf(false) }
    val visibleItems = items.filter { item ->
        (!publicOnly || !item.entry.isGated) &&
            (item.entry.displayName.contains(query.trim(), ignoreCase = true) ||
                localModelCategory(item.entry.id).contains(query.trim(), ignoreCase = true))
    }
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.local_platform_select_model),
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.local_platform_catalog_select_description),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (showPendingActivationHint) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.local_platform_pending_activation_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        OutlinedTextField(
            value = query, onValueChange = { query = it },
            label = { Text(stringResource(R.string.local_model_search)) },
            singleLine = true, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = publicOnly, onClick = { publicOnly = !publicOnly },
                label = { Text(stringResource(R.string.local_model_public_only)) })
        }
        Text(stringResource(R.string.local_model_catalog_count, visibleItems.size, items.size),
            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(12.dp))
        if (items.isEmpty()) {
            Text(
                text = stringResource(R.string.local_models_empty),
                style = MaterialTheme.typography.bodyLarge
            )
        } else if (visibleItems.isEmpty()) {
            Text(stringResource(R.string.local_model_search_empty))
        } else {
            visibleItems.forEach { item ->
                AuroraPanel(modifier = Modifier.padding(bottom = 12.dp), selected = item.entry.id == selectedCatalogEntryId) {
                    RadioItem(
                        value = item.entry.id,
                        selected = item.entry.id == selectedCatalogEntryId,
                        title = item.entry.displayName,
                        description = localModelCategory(item.entry.id) + " · " + localModelRecommendation(item.entry.id),
                        embedded = true,
                        onSelected = onModelSelected
                    )
                    LocalModelRequirements(
                        item = item,
                        modifier = Modifier.padding(horizontal = 20.dp),
                        isCapabilitiesVisible = false
                    )
                    LocalModelDownloadStatus(
                        item = item,
                        isCheckingAccess = checkingAccessEntryId == item.entry.id,
                        onDownload = { onDownload(item.entry.id) },
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp)
                    )
                }
            }
        }
        if (onNavigateToLocalModels != null) {
            TextButton(onClick = onNavigateToLocalModels) {
                Text(text = stringResource(R.string.local_platform_go_to_local_models))
            }
        }
    }
}
