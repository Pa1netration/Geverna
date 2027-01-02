package com.geverna.studio.engine.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.geverna.studio.engine.HarnessViewModel

private val StudioDestination.title: String get() = when (this) {
    StudioDestination.HOME -> "Home"
    StudioDestination.CREATE -> "Create"
    StudioDestination.EDIT -> "Edit"
    StudioDestination.LIBRARY -> "Library"
    StudioDestination.MODELS -> "Models"
    StudioDestination.VIDEO -> "Video"
    StudioDestination.MUSIC -> "Music"
    StudioDestination.WORKFLOWS -> "Workflows"
}
private val StudioDestination.icon: ImageVector get() = when (this) {
    StudioDestination.HOME -> Icons.Filled.Home
    StudioDestination.CREATE -> Icons.Filled.Create
    StudioDestination.EDIT -> Icons.Filled.Edit
    StudioDestination.LIBRARY -> ResultsIcon
    StudioDestination.MODELS -> ModelsIcon
    StudioDestination.MUSIC -> MusicIcon
    StudioDestination.VIDEO -> FrameIcon
    StudioDestination.WORKFLOWS -> GraphIcon
}

@Composable
internal fun StudioBottomNavigation(selected: StudioDestination?, enabled: Boolean, navigate: (StudioDestination) -> Unit) {
    // Compact on short landscape windows; the drawer remains accessible there.
    if (shortWindow()) return
    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface, windowInsets = WindowInsets(0, 0, 0, 0)) {
        StudioDestination.primary.forEach { destination ->
            NavigationBarItem(selected = selected == destination, onClick = { navigate(destination) }, enabled = enabled,
                icon = { Icon(destination.icon, contentDescription = destination.title) },
                label = { Text(destination.title, maxLines = 2, style = MaterialTheme.typography.labelSmall) },
                alwaysShowLabel = true)
        }
    }
}

@Composable
internal fun StudioHomeScreen(vm: HarnessViewModel, enabled: Boolean, navigate: (StudioDestination) -> Unit,
    onSettings: () -> Unit, onMenu: () -> Unit) {
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onMenu) { Icon(Icons.Filled.Menu, contentDescription = "Studio menu") }
            BrandMark(Modifier.weight(1f))
            IconButton(onClick = onSettings) { Icon(Icons.Filled.Settings, contentDescription = "Studio settings") }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            StudioCard {
                Text("Local Creative Intelligence", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text("Imagine. Create.", style = MaterialTheme.typography.headlineMedium)
                Text("Create with models running on your device. Download compatible models first.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Full Local AI", color = MaterialTheme.colorScheme.tertiary, style = MaterialTheme.typography.labelMedium)
                val colors = MaterialTheme.colorScheme
                Canvas(Modifier.fillMaxWidth().height(76.dp).clip(RoundedCornerShape(12.dp)).background(colors.surfaceContainerHigh)) {
                    // Decorative Aurora ribbon, drawn locally. No sample media or remote imagery.
                    val w = size.width; val h = size.height
                    val ribbon = Path().apply {
                        moveTo(0f, h * .56f)
                        cubicTo(w * .25f, -h * .25f, w * .43f, h * 1.1f, w * .67f, h * .40f)
                        cubicTo(w * .8f, h * .10f, w * .9f, h * .12f, w, h * .38f)
                        lineTo(w, h * .77f)
                        cubicTo(w * .86f, h * .50f, w * .78f, h * .62f, w * .65f, h * .84f)
                        cubicTo(w * .38f, h * 1.3f, w * .20f, h * .2f, 0f, h * .95f)
                        close()
                    }
                    drawPath(ribbon, brush = Brush.horizontalGradient(listOf(colors.primary, colors.tertiary, colors.primary)))
                }
                Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(4.dp)).background(AuroraAction))
                StudioButton(onClick = { navigate(StudioDestination.CREATE) }, enabled = enabled, modifier = Modifier.fillMaxWidth()) { Text("Start creating") }
            }
            Text("What would you like to do?", style = MaterialTheme.typography.titleLarge)
            val tasks = listOf(
                Triple(StudioDestination.CREATE, "Create image", "Text to image"),
                Triple(StudioDestination.EDIT, "Edit image", "Enhance and modify"),
                Triple(StudioDestination.LIBRARY, "Library", "Your saved results"),
                Triple(StudioDestination.MODELS, "Models", "Manage local models"),
                Triple(StudioDestination.MUSIC, "Music", "Local audio workflows"),
                Triple(StudioDestination.VIDEO, "Video", "Compatible local workflows"),
                Triple(StudioDestination.WORKFLOWS, "Workflows", "Built-in and saved flows")
            )
            BoxWithConstraints {
                val columns = if (maxWidth < 280.dp || LocalDensity.current.fontScale > 1.3f) 1 else 2
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    tasks.chunked(columns).forEach { line ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            line.forEach { (route, title, description) ->
                                StudioCard(modifier = Modifier.weight(1f), onClick = if (enabled) ({ navigate(route) }) else null) {
                                    Icon(route.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
                                    Text(title, style = MaterialTheme.typography.titleMedium)
                                    Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            repeat(columns - line.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Recent creations", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = { navigate(StudioDestination.LIBRARY) }, enabled = enabled) { Text("View all") }
            }
            val recent = vm.kept.sortedByDescending { it.savedAt }.take(3)
            if (recent.isEmpty()) StudioCard {
                Text(if (vm.resultsRead) "Your saved creations will appear here." else "Loading saved creations…", color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                recent.forEach { result ->
                    Surface(onClick = { navigate(StudioDestination.LIBRARY) }, enabled = enabled,
                        modifier = Modifier.weight(1f).aspectRatio(1f), shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                        Box(contentAlignment = Alignment.Center) {
                            val thumbnail = vm.thumbnailFor(result.id)
                            if (thumbnail != null) Image(thumbnail, contentDescription = "Saved creation", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            else Icon(ResultsIcon, contentDescription = "Saved creation", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                repeat(3 - recent.size) { Spacer(Modifier.weight(1f)) }
            }
            Text("Full local AI • No cloud generation API", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
        StudioBottomNavigation(StudioDestination.HOME, enabled, navigate)
    }
}
