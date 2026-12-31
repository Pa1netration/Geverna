package com.geverna.studio.engine.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

// Mirrored from Geverna's Aurora.kt / Color.kt; no dependency on the host app.
internal val AuroraAction = Brush.horizontalGradient(listOf(Color(0xFF087F9C), Color(0xFF4B42C7), Color(0xFFAF277F)))
@Composable internal fun auroraCardBrush(selected: Boolean = false): Brush {
    val c = MaterialTheme.colorScheme
    return Brush.linearGradient(if (selected) listOf(c.surfaceContainerLow, c.primaryContainer.copy(alpha = .95f))
        else if (c.background.luminance() < .35f) listOf(c.surfaceContainerLow, c.surfaceContainer, c.secondaryContainer.copy(alpha = .90f))
        else listOf(c.surfaceContainerLow, c.surfaceContainer))
}
@Composable internal fun auroraBorderBrush(selected: Boolean = false): Brush {
    val c = MaterialTheme.colorScheme
    return Brush.linearGradient(listOf(c.tertiary.copy(alpha = if (selected) .9f else .40f), c.outlineVariant, c.primary.copy(alpha = if (selected) .9f else .35f)))
}

internal fun auroraDarkScheme() = darkColorScheme(
    primary = Color(0xFFB4A4FF),
    onPrimary = Color(0xFF1D1250),
    primaryContainer = Color(0xFF4524A0),
    onPrimaryContainer = Color(0xFFFFFFFF),
    secondary = Color(0xFFA8B4C9),
    onSecondary = Color(0xFF192331),
    secondaryContainer = Color(0xFF222B40),
    onSecondaryContainer = Color(0xFFDCE5F5),
    tertiary = Color(0xFF53D9CB),
    onTertiary = Color(0xFF003731),
    tertiaryContainer = Color(0xFF174842),
    onTertiaryContainer = Color(0xFFA5F5E9),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF0E121B),
    onBackground = Color(0xFFF3F5FC),
    surface = Color(0xFF0E121B),
    onSurface = Color(0xFFF3F5FC),
    surfaceVariant = Color(0xFF263141),
    onSurfaceVariant = Color(0xFFA5AFBF),
    outline = Color(0xFF78849A),
    outlineVariant = Color(0xFF374258),
    scrim = Color(0xFF000000),
    inverseSurface = Color(0xFFDEDDE5),
    inverseOnSurface = Color(0xFF2C2A34),
    inversePrimary = Color(0xFF1F1174),
    surfaceDim = Color(0xFF0B0F17),
    surfaceBright = Color(0xFF2C3849),
    surfaceContainerLowest = Color(0xFF0A0E16),
    surfaceContainerLow = Color(0xFF151D29),
    surfaceContainer = Color(0xFF192332),
    surfaceContainerHigh = Color(0xFF202C3C),
    surfaceContainerHighest = Color(0xFF293549),
)

internal fun auroraLightScheme() = lightColorScheme(
    primary = Color(0xFF5533BA),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE2D8FF),
    onPrimaryContainer = Color(0xFF29135F),
    secondary = Color(0xFF4D4966),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD0CBEC),
    onSecondaryContainer = Color(0xFF0A0623),
    tertiary = Color(0xFF006D66),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFC7F8EC),
    onTertiaryContainer = Color(0xFF05251E),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF5F7FC),
    onBackground = Color(0xFF17161E),
    surface = Color(0xFFF5F7FC),
    onSurface = Color(0xFF17161E),
    surfaceVariant = Color(0xFFDCDAE6),
    onSurfaceVariant = Color(0xFF403E4B),
    outline = Color(0xFF6E6C7D),
    outlineVariant = Color(0xFFCCD5E5),
    scrim = Color(0xFF000000),
    inverseSurface = Color(0xFF2C2A34),
    inverseOnSurface = Color(0xFFECEBF3),
    inversePrimary = Color(0xFF8F82DE),
    surfaceDim = Color(0xFFD6D5DC),
    surfaceBright = Color(0xFFF5F4FC),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFEDF1F9),
    surfaceContainerHigh = Color(0xFFE5E3F2),
    surfaceContainerHighest = Color(0xFFDEDBED),
)
