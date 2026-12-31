package com.geverna.presentation.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

val AuroraAction = Brush.horizontalGradient(listOf(Color(0xFF087F9C), Color(0xFF4B42C7), Color(0xFFAF277F)))
val AuroraSend = Brush.linearGradient(listOf(Color(0xFF5546D9), Color(0xFFB52D91)))

@Composable
fun auroraCardBrush(): Brush {
    val colors = MaterialTheme.colorScheme
    return if (colors.background.luminance() < 0.35f) Brush.linearGradient(listOf(
        colors.surfaceContainerLow, colors.surfaceContainer, colors.secondaryContainer.copy(alpha = 0.85f)
    )) else Brush.linearGradient(listOf(colors.surfaceContainerLow, colors.surfaceContainer))
}

@Composable
fun auroraBorderBrush(): Brush {
    val colors = MaterialTheme.colorScheme
    return Brush.linearGradient(listOf(colors.tertiary.copy(alpha = .40f), colors.outlineVariant, colors.primary.copy(alpha = .35f)))
}

@Composable
fun ProviderChip(label: String, modifier: Modifier = Modifier, provider: String = label) {
    val dark = MaterialTheme.colorScheme.background.luminance() < .35f
    val accent = when {
        provider.contains("local", true) -> if (dark) Color(0xFF64DBCA) else Color(0xFF00685E)
        provider.contains("google", true) -> if (dark) Color(0xFF8DB9FF) else Color(0xFF2454A5)
        provider.contains("cloudflare", true) -> if (dark) Color(0xFFFFB77B) else Color(0xFF985000)
        provider.contains("groq", true) -> if (dark) Color(0xFFF2A1DD) else Color(0xFF963477)
        else -> MaterialTheme.colorScheme.primary
    }
    Row(modifier = modifier.background(accent.copy(alpha = .12f), CircleShape)
        .border(1.dp, accent.copy(alpha = .30f), CircleShape).padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(7.dp).background(accent, CircleShape))
        Text(label, color = accent, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
