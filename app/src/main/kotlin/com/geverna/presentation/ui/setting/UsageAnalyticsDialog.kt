package com.geverna.presentation.ui.setting

import com.geverna.presentation.common.AuroraPanel
import com.geverna.presentation.common.RefinementMetric
import com.geverna.presentation.common.RefinementMetricPair
import androidx.compose.ui.Alignment
import java.text.NumberFormat
import java.time.format.DateTimeFormatter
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun UsageAnalyticsDialog(history: List<UsageRound>, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val zone = remember { ZoneId.systemDefault() }
    val today = remember(zone) { LocalDate.now(zone) }
    val timestampFormat = remember { DateTimeFormatter.ofPattern("dd MMM yyyy · HH:mm:ss", Locale.getDefault()) }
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
    val numberFormat = remember { NumberFormat.getIntegerInstance() }
    fun number(v: Long?) = v?.let { numberFormat.format(it) } ?: "Unavailable"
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
        Surface(modifier = Modifier.fillMaxSize().systemBarsPadding(), color = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground) {
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("API Analytics", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                        TextButton(onClick = onDismiss, enabled = !busy) { Text("Close") }
                    }
                    Text("Last $USAGE_ROUND_LIMIT completed rounds at most. Dates use device time zone. Estimates use current manual rates, not invoices.", style = MaterialTheme.typography.bodySmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Reported total", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(summary.usage.reportedTotal?.let { "${number(it)} tokens" } ?: "Unavailable", style = MaterialTheme.typography.headlineMedium)
                            val total = summary.usage.reportedTotal
                            val input = summary.usage.reportedInput
                            if (total != null && total > 0 && input != null) {
                                LinearProgressIndicator(progress = { (input.toDouble() / total).toFloat().coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth(), trackColor = MaterialTheme.colorScheme.tertiaryContainer)
                            }
                            RefinementMetricPair("Input tokens", number(summary.usage.reportedInput), "Output tokens", number(summary.usage.reportedOutput))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            RefinementMetricPair("Completed rounds", number(summary.usage.rounds.toLong()), "Reported coverage", "${summary.usage.reportedRounds} / ${summary.usage.rounds}")
                            RefinementMetricPair("Overall throughput", summary.throughput?.let { decimal(it) + " t/s" } ?: "Unavailable", "Cache hit rate", summary.cachePercent?.let { decimal(it) + "%" } ?: "Unavailable")
                            Text("${summary.cacheRounds} rounds with cache data", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            RefinementMetric("Estimated cost · ${summary.priced}/${summary.usage.rounds} priced", money(summary.estimatedUsd))
                        }
                    }
                    AuroraSectionHeading("Daily token usage and estimated cost (latest 30 recorded dates)")
                    if (daily.isEmpty()) Text("No matching records.")
                }
                items(daily) { entry ->
                    val u = entry.value.usage
                    AuroraPanel {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(entry.key.toString(), style = MaterialTheme.typography.titleSmall)
                            Text(u.reportedTotal?.let { "${number(it)} tokens" } ?: "Usage unavailable", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                            Text("${u.reportedRounds}/${u.rounds} reported", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            val max = daily.maxOfOrNull { it.value.usage.reportedTotal ?: 0L } ?: 0L
                            if (max > 0 && u.reportedTotal != null) {
                                LinearProgressIndicator(progress = { (u.reportedTotal.toDouble() / max).toFloat().coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                            }
                            RefinementMetricPair("Input", number(u.reportedInput), "Output", number(u.reportedOutput))
                            RefinementMetric("Estimated cost · ${entry.value.priced}/${u.rounds} priced", money(entry.value.estimatedUsd))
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
                            RefinementMetricPair("Rounds", number(a.usage.rounds.toLong()), "Reported tokens", number(a.usage.reportedTotal))
                            RefinementMetricPair("Throughput", a.throughput?.let { decimal(it) + " t/s" } ?: "Unavailable", "Cache hit rate", a.cachePercent?.let { decimal(it) + "%" } ?: "Unavailable")
                            RefinementMetric("Estimated cost · ${a.priced}/${a.usage.rounds} priced", money(a.estimatedUsd))
                        }
                    }
                }
                item {
                    AuroraSectionHeading("Round history")
                    Text("Page ${page + 1} of ${((filtered.size + 19) / 20).coerceAtLeast(1)}", style = MaterialTheme.typography.labelLarge)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { page-- }, enabled = page > 0 && !busy, modifier = Modifier.weight(1f)) { Text("Previous") }
                        OutlinedButton(onClick = { page++ }, enabled = (page + 1) * 20 < filtered.size && !busy, modifier = Modifier.weight(1f)) { Text("Next") }
                    }
                }
                items(filtered.drop(page * 20).take(20)) { item ->
                    val r = item.round
                    AuroraPanel {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(timestampFormat.format(java.time.Instant.ofEpochMilli(r.timestampMillis).atZone(zone)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            ProviderChip(r.provider, provider = r.provider)
                            Text(r.model, style = MaterialTheme.typography.titleSmall)
                            RefinementMetricPair("Input tokens", number(r.inputTokens?.toLong()), "Output tokens", number(r.outputTokens?.toLong()))
                            RefinementMetricPair("Cached tokens", number(r.cachedTokens?.toLong()), "Reasoning tokens", number(r.reasoningTokens?.toLong()))
                            RefinementMetricPair("Elapsed", "${number(r.elapsedMillis)} ms", "Estimated cost", money(item.cost?.usd))
                        }
                    }
                }
                item {
                    AuroraSectionHeading("Export ${filtered.size} filtered rounds")
                    AuroraPanel {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Reports include model names, timestamps, usage and estimated costs. Review before sharing.", style = MaterialTheme.typography.bodySmall)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                OutlinedButton(onClick = { export(false, false) }, enabled = !busy && filtered.isNotEmpty()) { Text("Save CSV") }
                                OutlinedButton(onClick = { export(true, false) }, enabled = !busy && filtered.isNotEmpty()) { Text("Save JSON") }
                                OutlinedButton(onClick = { export(false, true) }, enabled = !busy && filtered.isNotEmpty()) { Text("Share CSV") }
                                OutlinedButton(onClick = { export(true, true) }, enabled = !busy && filtered.isNotEmpty()) { Text("Share JSON") }
                            }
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
    Box(Modifier.fillMaxWidth()) {
        OutlinedButton(onClick = { open = true }, enabled = enabled, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) { Text("$label: $selected") }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            choices.forEach { (name, value) -> DropdownMenuItem(text = { Text(name) }, onClick = { select(value); open = false }) }
        }
    }
}
