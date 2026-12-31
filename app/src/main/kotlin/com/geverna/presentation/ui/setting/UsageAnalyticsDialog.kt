package com.geverna.presentation.ui.setting

import com.geverna.presentation.common.AuroraPanel
import com.geverna.presentation.theme.ProviderChip
import androidx.compose.foundation.shape.CircleShape
import com.geverna.presentation.common.AuroraSectionHeading
import android.content.ClipData
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.geverna.data.usage.*
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject

private fun usageJson(rows: List<PricedRound>): String = JSONObject().apply {
    put("schema_version", 1)
    put("cost_note", "Estimates use current manual USD rates; not invoices. Missing values are null.")
    put("rounds", JSONArray().apply { rows.forEach { row ->
        put(JSONObject().apply { usageReportFields.zip(usageReportValues(row)).forEach { (key, value) -> put(key, value ?: JSONObject.NULL) } })
    } })
}.toString(2)

@Composable
internal fun UsageAnalyticsDialog(history: List<UsageRound>, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val zone = remember { ZoneId.systemDefault() }
    val today = remember(zone) { LocalDate.now(zone) }
    var days by remember { mutableStateOf<Int?>(7) }
    var provider by remember { mutableStateOf<String?>(null) }
    var model by remember { mutableStateOf<UsageModelKey?>(null) }
    var page by remember { mutableStateOf(0) }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<ByteArray?>(null) }
    val prices = remember(history) {
        val prefs = context.getSharedPreferences("api_usage_pricing_v1", android.content.Context.MODE_PRIVATE)
        history.map { it.modelKey }.distinct().mapNotNull { key ->
            val parts = prefs.getString(usagePricingKey(key.provider, key.model), "")?.split("|").orEmpty()
            parsePricing(parts.getOrNull(0).orEmpty(), parts.getOrNull(1).orEmpty(), parts.getOrNull(2).orEmpty(), parts.getOrNull(3).orEmpty())?.let { key to it }
        }.toMap()
    }
    val filtered = remember(history, provider, model, days, today, zone) { priceUsage(filterUsage(history, provider, model, days, today, zone), prices) }
    val summary = remember(filtered) { analyzeUsage(filtered) }
    val daily = remember(filtered, zone) { dailyUsage(filtered, zone).entries.toList().takeLast(30) }
    val groups = remember(filtered) { filtered.groupBy { it.round.modelKey }.mapValues { analyzeUsage(it.value) }.entries.sortedByDescending { it.value.usage.rounds } }
    fun money(v: Double?) = v?.let { String.format(Locale.US, "USD %.8f", it) } ?: "Unavailable"
    fun number(v: Long?) = v?.toString() ?: "Unavailable"
    fun decimal(v: Double?) = v?.let { String.format(Locale.US, "%.2f", it) } ?: "Unavailable"
    val saveResult: (android.net.Uri?) -> Unit = { uri ->
        val bytes = pending
        pending = null
        if (uri == null || bytes == null) { busy = false; status = "Save cancelled or report unavailable." }
        else scope.launch {
            try {
                withContext(Dispatchers.IO) { context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(bytes) } ?: error("No output stream") }
                status = "Report saved."
            } catch (e: CancellationException) { throw e } catch (_: Exception) { status = "Save failed; destination may be incomplete." } finally { busy = false }
        }
    }
    val csvSaver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv"), saveResult)
    val jsonSaver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json"), saveResult)
    fun export(json: Boolean, share: Boolean) {
        if (busy || filtered.isEmpty()) return
        busy = true
        val snapshot = filtered
        val name = "geverna-usage-${today}.${if (json) "json" else "csv"}"
        val mime = if (json) "application/json" else "text/csv"
        scope.launch {
            try {
                val bytes = withContext(Dispatchers.Default) { (if (json) usageJson(snapshot) else usageCsv(snapshot)).toByteArray(Charsets.UTF_8) }
                if (!share) {
                    pending = bytes
                    if (json) jsonSaver.launch(name) else csvSaver.launch(name)
                } else {
                    val file = withContext(Dispatchers.IO) {
                        val root = File(context.cacheDir, "document_exports")
                        require(root.isDirectory || root.mkdirs())
                        val cutoff = System.currentTimeMillis() - 86_400_000L
                        root.listFiles().orEmpty().filter { it.isDirectory && it.lastModified() < cutoff }.forEach { it.deleteRecursively() }
                        require(root.listFiles().orEmpty().size < 32)
                        val folder = File(root, UUID.randomUUID().toString())
                        require(folder.mkdir())
                        try { File(folder, name).apply { writeBytes(bytes) } } catch (e: Exception) { folder.deleteRecursively(); throw e }
                    }
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = mime; putExtra(Intent.EXTRA_STREAM, uri)
                        clipData = ClipData.newRawUri("Usage report", uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(intent, "Share usage report"))
                    status = "Report prepared."
                    busy = false
                }
            } catch (e: CancellationException) { throw e } catch (_: Exception) { pending = null; busy = false; status = "Could not export report." }
        }
    }
    Dialog(onDismissRequest = { if (!busy) onDismiss() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("API Analytics", style = MaterialTheme.typography.headlineSmall)
                        TextButton(onClick = onDismiss, enabled = !busy) { Text("Close") }
                    }
                    Text("Last $USAGE_ROUND_LIMIT completed rounds at most. Dates use device time zone. Estimates use current manual rates, not invoices.", style = MaterialTheme.typography.bodySmall)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(1, 7, 30, null).forEach { value ->
                            FilterChip(selected = days == value, onClick = { days = value; page = 0 }, enabled = !busy,
                                shape = CircleShape, label = { Text(if (value == null) "All" else "${value}d") })
                        }
                    }
                    AnalyticsChoice("Provider", provider ?: "All providers", listOf("All providers" to null) + history.map { it.provider }.distinct().sorted().map { it to it }, !busy) { provider = it; model = null; page = 0 }
                    val models = history.filter { provider == null || it.provider == provider }.map { it.modelKey }.distinct().sortedBy { "${it.provider}/${it.model}" }
                    AnalyticsChoice("Model", model?.let { "${it.provider} / ${it.model}" } ?: "All models", listOf("All models" to null) + models.map { "${it.provider} / ${it.model}" to it }, !busy) { model = it; page = 0 }
                }
                item {
                    AuroraPanel {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Completed rounds: ${summary.usage.rounds}")
                    Text("Reported coverage: ${summary.usage.reportedRounds}/${summary.usage.rounds}")
                    Text("Input: ${number(summary.usage.reportedInput)} · Output: ${number(summary.usage.reportedOutput)}")
                    Text("Reported total: ${number(summary.usage.reportedTotal)}", style = MaterialTheme.typography.titleLarge)
                    Text("Estimated cost: ${money(summary.estimatedUsd)} (${summary.priced}/${summary.usage.rounds} priced)")
                    Text("Cache hit rate: ${summary.cachePercent?.let { decimal(it) + "%" } ?: "Unavailable"} (${summary.cacheRounds} rounds with cache data)")
                    Text("Overall throughput: ${summary.throughput?.let { decimal(it) + " t/s" } ?: "Unavailable"}")
                    }
                    }
                    AuroraSectionHeading("Daily token usage and estimated cost (latest 30 recorded dates)")
                    if (daily.isEmpty()) Text("No matching records.")
                }
                items(daily) { entry ->
                    val u = entry.value.usage
                    AuroraPanel {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("${entry.key} · ${number(u.reportedTotal)} tokens (${u.reportedRounds}/${u.rounds} reported)")
                            val max = daily.maxOfOrNull { it.value.usage.reportedTotal ?: 0L } ?: 0L
                            if (max > 0 && u.reportedTotal != null) {
                                LinearProgressIndicator(progress = { (u.reportedTotal.toDouble() / max).toFloat().coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                            }
                            Text("Input ${number(u.reportedInput)} / Output ${number(u.reportedOutput)} · ${money(entry.value.estimatedUsd)} (${entry.value.priced}/${u.rounds} priced)", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                item { AuroraSectionHeading("Provider / model comparison (top 30 by rounds)") }
                items(groups.take(30)) { entry ->
                    val a = entry.value
                    AuroraPanel {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(entry.key.model, style = MaterialTheme.typography.titleSmall)
                            ProviderChip(entry.key.provider, provider = entry.key.provider)
                            Text("${a.usage.rounds} rounds · ${number(a.usage.reportedTotal)} tokens · ${money(a.estimatedUsd)} (${a.priced} priced)")
                            Text("Throughput ${decimal(a.throughput)} t/s · Cache ${decimal(a.cachePercent)}%", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                item {
                    AuroraSectionHeading("Round history")
                    Row {
                        TextButton(onClick = { page-- }, enabled = page > 0) { Text("Previous") }
                        TextButton(onClick = { page++ }, enabled = (page + 1) * 20 < filtered.size) { Text("Next") }
                        Text("Page ${page + 1}", modifier = Modifier.padding(12.dp))
                    }
                }
                items(filtered.drop(page * 20).take(20)) { item ->
                    val r = item.round
                    AuroraPanel {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("${java.time.Instant.ofEpochMilli(r.timestampMillis).atZone(zone).toLocalDateTime()}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            ProviderChip(r.provider, provider = r.provider)
                            Text(r.model, style = MaterialTheme.typography.titleSmall)
                            Text("Input ${r.inputTokens ?: "Unavailable"} · Output ${r.outputTokens ?: "Unavailable"} · ${r.elapsedMillis} ms · ${money(item.cost?.usd)}")
                            Text("Cached ${r.cachedTokens ?: "Unavailable"} · Reasoning ${r.reasoningTokens ?: "Unavailable"}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                item {
                    AuroraSectionHeading("Export ${filtered.size} filtered rounds")
                    AuroraPanel {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Reports include model names, timestamps, usage and estimated costs. Review before sharing.", style = MaterialTheme.typography.bodySmall)
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { OutlinedButton(onClick = { export(false, false) }, enabled = !busy && filtered.isNotEmpty()) { Text("Save CSV") }; OutlinedButton(onClick = { export(true, false) }, enabled = !busy && filtered.isNotEmpty()) { Text("Save JSON") } }
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { OutlinedButton(onClick = { export(false, true) }, enabled = !busy && filtered.isNotEmpty()) { Text("Share CSV") }; OutlinedButton(onClick = { export(true, true) }, enabled = !busy && filtered.isNotEmpty()) { Text("Share JSON") } }
                            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                            if (status.isNotBlank()) Text(status)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun <T> AnalyticsChoice(label: String, selected: String, choices: List<Pair<String, T?>>, enabled: Boolean, select: (T?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { open = true }, enabled = enabled, shape = CircleShape) { Text("$label: $selected") }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            choices.forEach { (name, value) -> DropdownMenuItem(text = { Text(name) }, onClick = { select(value); open = false }) }
        }
    }
}
