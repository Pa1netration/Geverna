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
            Text(if (BuildConfig.BUILT_IN_STUDIO) "Create images, videos and music with models running on your device." else "Studio is unavailable in this core-only build. Install the Geverna Studio build.")
        }
    }
    AuroraPanel {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Local media", style = MaterialTheme.typography.titleMedium)
            Text("Choose your workspace. Download a compatible model and the required content filter before generating.")
            listOf("Image" to "image", "Image Editor" to "image-editor", "Video" to "video", "Music" to "music", "All workflows" to "all").forEach { (label, section) ->
                AuroraButton(onClick = {
                    try {
                        context.startActivity(Intent().setClassName(context.packageName, "com.geverna.studio.engine.MainActivity").putExtra("com.geverna.studio.SECTION", section))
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
            Text("Local Generation shares installed image models and results with Studio. Use this workspace for full workflows, video and music. Third-party notices are included.")
        }
    }
}
