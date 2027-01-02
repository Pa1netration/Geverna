package com.geverna.presentation.ui.setting

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import com.geverna.presentation.common.RefinementMetric
import com.geverna.presentation.common.RefinementMetricPair
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.geverna.data.catalog.ModelCatalogParser
import com.geverna.data.localruntime.LocalDiagnostics
import com.geverna.presentation.common.AuroraPanel
import java.util.Locale

internal fun fitsDevice(item: LocalModelListItem, device: DeviceSnapshot): Boolean {
    // Advertised RAM often exceeds OS-visible RAM; use decimal GB and require free storage + margin.
    val needed = item.downloadSizeBytes.takeIf { it > 0 } ?: item.entry.sizeInBytes
    return !device.lowMemory && device.totalRam >= item.entry.minRamGb * 900_000_000L &&
        (item.status == LocalModelItemStatus.READY || (needed > 0 && device.freeStorage >= needed + 256_000_000L))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LocalIntelligencePanel(device: DeviceSnapshot?, diagnostics: LocalDiagnostics,
    state: LocalModelsUiState, benchmark: LocalBenchmarkState, refresh: () -> Unit, release: () -> Unit, cancel: () -> Unit) {
    fun size(bytes: Long) = ModelCatalogParser.formatDownloadSize(bytes)
    AuroraPanel(Modifier.padding(horizontal = 16.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Local Intelligence", style = MaterialTheme.typography.titleLarge)
            Text("On-device resources & last inference", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            if (device == null) Text("Device statistics unavailable. Tap Refresh.")
            device?.let {
                RefinementMetricPair("Device RAM", size(it.totalRam), "Available RAM", size(it.availableRam))
                if (it.totalRam > 0) LinearProgressIndicator(progress = { (it.availableRam.toDouble() / it.totalRam).toFloat().coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                RefinementMetricPair("Process PSS", size(it.processPss), "Free storage", size(it.freeStorage))
                RefinementMetric("NPU runtime", if (it.npuAvailable) "Detected; model compatibility still required" else "Not detected")
                if (it.lowMemory) Text("Android reports low memory", color = MaterialTheme.colorScheme.error)
                Text("Device-fit recommendations are estimates, not a compatibility guarantee.", style = MaterialTheme.typography.bodySmall)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            val downloaded = state.items.count { it.status == LocalModelItemStatus.READY }
            RefinementMetricPair("Downloaded models", "$downloaded / ${state.items.size}", "Model storage", size(state.totalStorageBytes))
            if (state.items.isNotEmpty()) LinearProgressIndicator(progress = { downloaded.toFloat() / state.items.size }, modifier = Modifier.fillMaxWidth())
            Text(diagnostics.modelFile?.let { "Loaded: $it · ${diagnostics.backend?.uppercase()}" } ?: "No model currently loaded")
            diagnostics.loadMs?.let { Text("Last engine load: $it ms") }
            diagnostics.contextLimit?.let { limit ->
                Text("Configured context: $limit tokens")
                diagnostics.approximateContextTokens?.let { used ->
                    Text("Approx. text context: $used / $limit tokens (rough 4 characters/token)")
                    if (used >= limit * 0.8) Text("Text estimate near context limit", color = MaterialTheme.colorScheme.error)
                }
            }
            diagnostics.lastSample?.let { sample ->
                Text(if (sample.completed) "Last generation" else "Last generation (incomplete)", style = MaterialTheme.typography.titleMedium)
                diagnostics.lastSampleModel?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                Text("First visible text: ${sample.firstTextMs?.let { "$it ms" } ?: "—"} · Total: ${sample.durationMs} ms")
                sample.charactersPerSecond?.let { Text(String.format(Locale.US, "Visible text: %.1f chars/s", it)) }
                Text("Timing includes prefill; characters/s is not tokens/s. Native tool, image and separate thinking contexts are not estimated.", style = MaterialTheme.typography.bodySmall)
            } ?: Text("Run a Local AI chat to collect timing data.", style = MaterialTheme.typography.bodySmall)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text("CPU benchmark", style = MaterialTheme.typography.titleMedium)
            Text("Run from a downloaded model card. Uses a fixed prompt, 512-token context, no plugins or chat history. Releases the current engine; subsequent chat reloads it.", style = MaterialTheme.typography.bodySmall)
            benchmark.model?.let { Text(it) }
            if (benchmark.running) {
                Text("Waiting for engine / running benchmark…")
                TextButton(onClick = cancel) { Text("Cancel benchmark") }
            }
            benchmark.message?.let { Text(it) }
            benchmark.result?.let { result ->
                Text("Load: ${result.loadMs ?: 0} ms")
                result.lastSample?.let { sample ->
                    Text("First visible text: ${sample.firstTextMs ?: 0} ms · Total: ${sample.durationMs} ms")
                    sample.charactersPerSecond?.let { Text(String.format(Locale.US, "Visible text: %.1f chars/s", it)) }
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = refresh) { Text("Refresh") }
                OutlinedButton(onClick = release, enabled = !benchmark.running) { Text("Release idle model") }
            }
        }
    }
}
