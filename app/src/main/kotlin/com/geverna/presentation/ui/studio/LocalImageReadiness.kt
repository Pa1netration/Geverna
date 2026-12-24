package com.geverna.presentation.ui.studio

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.geverna.presentation.common.AuroraPanel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

internal data class LocalImageDeviceSnapshot(
    val totalRam: Long,
    val availableRam: Long,
    val freeStorage: Long,
    val arm64: Boolean,
    val lowMemory: Boolean,
    val thermalStatus: Int?,
)

private fun readDevice(context: Context): LocalImageDeviceSnapshot {
    val memory = ActivityManager.MemoryInfo()
    val manager = context.getSystemService(ActivityManager::class.java)
    manager.getMemoryInfo(memory)
    return LocalImageDeviceSnapshot(
        totalRam = memory.totalMem,
        availableRam = memory.availMem,
        freeStorage = context.filesDir.usableSpace,
        arm64 = Build.SUPPORTED_ABIS.contains("arm64-v8a"),
        lowMemory = memory.lowMemory,
        thermalStatus = context.getSystemService(PowerManager::class.java)?.currentThermalStatus,
    )
}

private fun gib(bytes: Long) = String.format(Locale.ROOT, "%.2f GiB", bytes / 1073741824.0)

private fun thermalLabel(status: Int?) = when (status) {
    PowerManager.THERMAL_STATUS_NONE -> "None"
    PowerManager.THERMAL_STATUS_LIGHT -> "Light"
    PowerManager.THERMAL_STATUS_MODERATE -> "Moderate"
    PowerManager.THERMAL_STATUS_SEVERE -> "Severe"
    PowerManager.THERMAL_STATUS_CRITICAL -> "Critical"
    PowerManager.THERMAL_STATUS_EMERGENCY -> "Emergency"
    PowerManager.THERMAL_STATUS_SHUTDOWN -> "Shutdown"
    else -> "Unavailable"
}

@Composable
internal fun LocalImageReadinessPanel() {
    val context = LocalContext.current.applicationContext
    var snapshot by remember { mutableStateOf<LocalImageDeviceSnapshot?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(refresh) {
        loading = true
        failed = false
        try {
            snapshot = withContext(Dispatchers.IO) { readDevice(context) }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            snapshot = null
            failed = true
        } finally {
            loading = false
        }
    }
    AuroraPanel {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Local Image Studio", style = MaterialTheme.typography.headlineSmall)
            Text("Experimental readiness preview")
            Text("Offline generation is not available in this build. No diffusion runtime, model weights or validated content safety pipeline are installed.", style = MaterialTheme.typography.bodyMedium)
            HorizontalDivider()
            Text("Device snapshot", style = MaterialTheme.typography.titleMedium)
            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (failed) Text("Device information unavailable. Try refreshing.")
            snapshot?.let { data ->
                Text("Total RAM: ${gib(data.totalRam)}")
                Text("Available RAM: ${gib(data.availableRam)}")
                Text("Free app storage: ${gib(data.freeStorage)}")
                Text("ARM64 ABI: ${if (data.arm64) "Available" else "Not detected"}")
                Text("System low-memory signal: ${if (data.lowMemory) "Active" else "Inactive"}")
                Text("Thermal status: ${thermalLabel(data.thermalStatus)}")
                if (data.lowMemory || (data.thermalStatus ?: 0) >= PowerManager.THERMAL_STATUS_SEVERE) {
                    Text("Device resource pressure detected.", color = MaterialTheme.colorScheme.error)
                }
            }
            Text("Snapshots are informational, not a guarantee of model compatibility. GPU/NPU support and inference memory requirements have not been validated.", style = MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick = { refresh++ }, enabled = !loading) { Text("Refresh device snapshot") }
            HorizontalDivider()
            Text("Runtime: Not integrated")
            Text("Image models: Not available")
            Button(onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth()) { Text("Generate locally — unavailable") }
            Text("No network request is made by this panel. Switch to Cloud to use the existing image providers.", style = MaterialTheme.typography.bodySmall)
        }
    }
}
