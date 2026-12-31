package com.geverna.presentation.common

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.Alignment

import androidx.compose.material3.MaterialTheme

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.geverna.R

@Composable
fun SettingItem(
    modifier: Modifier = Modifier,
    title: String,
    description: String? = null,
    enabled: Boolean = true,
    onItemClick: () -> Unit,
    showTrailingIcon: Boolean,
    showLeadingIcon: Boolean,
    statusContent: (@Composable () -> Unit)? = null,
    leadingIcon: @Composable () -> Unit? = {}
) {
    val interactionModifier = if (enabled) {
        Modifier.clickable(
            role = Role.Button,
            onClick = onItemClick
        )
    } else {
        Modifier.semantics {
            disabled()
            role = Role.Button
        }
    }
    val colors = ListItemDefaults.colors()

    ListItem(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { }
            .then(interactionModifier)
            .padding(horizontal = 4.dp),
        headlineContent = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                overflow = TextOverflow.Ellipsis,
                maxLines = 1
            )
        },
        supportingContent = {
            description?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (enabled) MaterialTheme.colorScheme.onSurfaceVariant else colors.disabledHeadlineColor,
                    overflow = TextOverflow.Ellipsis,
                    maxLines = 2
                )
            }
        },
        leadingContent = if (showLeadingIcon) {
            {
                Box(
                    modifier = Modifier.size(40.dp)
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = .48f), RoundedCornerShape(12.dp))
                        .clearAndSetSemantics { },
                    contentAlignment = Alignment.Center
                ) {
                    leadingIcon()
                }
            }
        } else {
            null
        },
        trailingContent = if (showTrailingIcon || statusContent != null) {
            {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    statusContent?.invoke()
                    if (showTrailingIcon) Icon(
                        imageVector = ImageVector.vectorResource(id = R.drawable.ic_round_arrow_right),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            null
        },
        colors = ListItemDefaults.colors(
            containerColor = Color.Transparent,
            headlineColor = if (enabled) colors.headlineColor else colors.disabledHeadlineColor,
            supportingColor = if (enabled) colors.supportingTextColor else colors.disabledHeadlineColor,
            trailingIconColor = if (enabled) colors.trailingIconColor else colors.disabledTrailingIconColor
        )
    )
}
