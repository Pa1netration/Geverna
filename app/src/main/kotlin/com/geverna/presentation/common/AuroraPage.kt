package com.geverna.presentation.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.geverna.presentation.theme.auroraBorderBrush
import com.geverna.presentation.theme.auroraCardBrush

@Composable
fun auroraPageBrush(): Brush {
    val c = MaterialTheme.colorScheme
    return Brush.verticalGradient(listOf(c.background, c.secondaryContainer.copy(alpha = .12f), c.background))
}

@Composable
fun AuroraScaffold(
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit
) {
    Scaffold(modifier = modifier.background(auroraPageBrush()), topBar = topBar,
        bottomBar = bottomBar, containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface, content = content)
}

@Composable
fun AuroraSectionHeading(title: String) {
    Row(Modifier.fillMaxWidth().background(auroraCardBrush(), RoundedCornerShape(12.dp))
        .border(1.dp, auroraBorderBrush(), RoundedCornerShape(12.dp)).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.width(4.dp).height(24.dp).background(MaterialTheme.colorScheme.primary, RoundedCornerShape(4.dp)))
        Text(title, modifier = Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
fun AuroraDiagnosticAction(onClick: () -> Unit, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) {
    OutlinedButton(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        shape = MaterialTheme.shapes.medium, content = content)
}

@Composable
fun AuroraReport(text: String) {
    Surface(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHighest) {
        Text(text, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface)
    }
}
