package com.geverna.presentation.ui.studio

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.geverna.BuildConfig
import com.geverna.presentation.common.AuroraButton
import com.geverna.presentation.common.AuroraPanel

@Composable
internal fun GevernaStudioPanel() {
    val context = LocalContext.current
    var notice by remember { mutableStateOf<String?>(null) }
    AuroraPanel {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("ON-DEVICE MEDIA", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
            Text("Geverna Studio", style = MaterialTheme.typography.headlineMedium)
            Text("On-device image, video and music", style = MaterialTheme.typography.titleMedium)
            Text(if (BuildConfig.BUILT_IN_STUDIO) "Explore the integrated image, video and music workspaces. Media execution is disabled in this preview until safety validation is complete." else "Studio is unavailable in this core-only build. Install the Geverna Studio build.")
        }
    }
    AuroraPanel {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Local media preview", style = MaterialTheme.typography.titleMedium)
            Text("Choose a workspace to inspect its editor and settings. Media generation is not available in this preview.")
            listOf("Image" to "image", "Video" to "video", "Music" to "music", "All workflows" to "all").forEach { (label, section) ->
                AuroraButton(onClick = {
                    try {
                        context.startActivity(Intent().setClassName(context.packageName, "com.abrah.nightmare.MainActivity").putExtra("com.geverna.studio.SECTION", section))
                        notice = null
                    } catch (_: ActivityNotFoundException) { notice = "Built-in Studio activity is unavailable in this build." }
                    catch (_: SecurityException) { notice = "Android blocked the Studio activity." }
                }, modifier = Modifier.fillMaxWidth(), enabled = BuildConfig.BUILT_IN_STUDIO) { Text(label) }
            }
            notice?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }
    AuroraPanel {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Independent workspace", style = MaterialTheme.typography.titleMedium)
            Text("Models, workflows and results are managed separately from Local preview. Third-party notices are included.")
        }
    }
}
