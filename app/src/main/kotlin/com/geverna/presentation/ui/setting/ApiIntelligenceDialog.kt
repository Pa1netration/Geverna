package com.geverna.presentation.ui.setting

import com.geverna.presentation.common.AuroraButton
import com.geverna.presentation.common.AuroraPanel
import androidx.compose.foundation.layout.padding
import com.geverna.presentation.common.AuroraSectionHeading
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.geverna.R
import com.geverna.data.usage.USAGE_ROUND_LIMIT
import com.geverna.data.usage.UsageRound
import com.geverna.data.usage.UsageRoundStore
import com.geverna.data.usage.summarizeUsage
import com.geverna.data.usage.cacheHitPercent
import com.geverna.data.usage.uncachedTokens
import com.geverna.data.usage.inputContextPercent
import java.text.DateFormat
import java.text.NumberFormat
import java.util.Date
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun ApiIntelligenceDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var rounds by remember { mutableStateOf<List<UsageRound>?>(null) }
    var loadError by remember { mutableStateOf(false) }
    var refreshing by remember { mutableStateOf(true) }
    var refreshKey by remember { mutableStateOf(0) }
    var confirmClear by remember { mutableStateOf(false) }
    var analytics by remember { mutableStateOf(false) }
    var clearing by remember { mutableStateOf(false) }
    val numberFormat = remember { NumberFormat.getIntegerInstance() }
    val decimalFormat = remember {
        NumberFormat.getNumberInstance().apply { maximumFractionDigits = 2 }
    }
    val unavailable = stringResource(R.string.api_usage_unavailable)
    fun count(value: Long?): String = value?.let { numberFormat.format(it) } ?: unavailable
    fun duration(value: Long?): String = value?.let { "${decimalFormat.format(it / 1000.0)} s" } ?: unavailable

    LaunchedEffect(refreshKey) {
        refreshing = true
        loadError = false
        try {
            rounds = withContext(Dispatchers.IO) { UsageRoundStore.read(context) }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            rounds = null
            loadError = true
        } finally {
            refreshing = false
        }
    }

    if (analytics) {
        UsageAnalyticsDialog(rounds.orEmpty(), onDismiss = { analytics = false; refreshKey++ })
        return
    }

    AlertDialog(
        onDismissRequest = { if (!clearing) onDismiss() },
        title = { Text(stringResource(R.string.api_usage_title)) },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    stringResource(R.string.api_usage_scope, USAGE_ROUND_LIMIT),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (loadError) {
                    Text(stringResource(R.string.api_usage_read_error), color = MaterialTheme.colorScheme.error)
                } else if (refreshing && rounds == null) {
                    Text(stringResource(R.string.api_usage_loading))
                } else {
                    val history = rounds.orEmpty()
                    val summary = summarizeUsage(history)
                    AuroraButton(onClick = { analytics = true }, enabled = !refreshing && !clearing) { Text("Open usage analytics") }
                    if (history.isEmpty()) Text(stringResource(R.string.api_usage_empty))
                    AuroraPanel {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            MetricLine(stringResource(R.string.api_usage_rounds), count(summary.rounds.toLong()))
                            MetricLine(stringResource(R.string.api_usage_coverage), "${count(summary.reportedRounds.toLong())} / ${count(summary.rounds.toLong())}")
                            MetricLine(stringResource(R.string.api_usage_input), count(summary.reportedInput))
                            MetricLine(stringResource(R.string.api_usage_output), count(summary.reportedOutput))
                            MetricLine(stringResource(R.string.api_usage_total), count(summary.reportedTotal))
                            MetricLine(stringResource(R.string.api_usage_average), duration(summary.averageRoundMillis))
                        }
                    }
                    history.lastOrNull()?.let { last ->
                        HorizontalDivider()
                        AuroraSectionHeading(stringResource(R.string.api_usage_latest))
                        Text("${last.provider} · ${last.model}", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            DateFormat.getDateTimeInstance().format(Date(last.timestampMillis)),
                            style = MaterialTheme.typography.bodySmall
                        )
                        MetricLine(stringResource(R.string.api_usage_input), count(last.inputTokens?.toLong()))
                        MetricLine(stringResource(R.string.api_usage_output), count(last.outputTokens?.toLong()))
                        MetricLine(stringResource(R.string.api_usage_total), count(last.reportedTotal))
                        HorizontalDivider()
                        MetricLine("Reported cache hit tokens", count(last.cachedTokens?.toLong()))
                        MetricLine("Derived non-hit input tokens", count(last.uncachedTokens?.toLong()))
                        MetricLine("Reported cache write tokens", count(last.cacheWriteTokens?.toLong()))
                        MetricLine("Derived cache hit rate", last.cacheHitPercent?.let { "${decimalFormat.format(it)}%" } ?: unavailable)
                        MetricLine("Reported reasoning tokens (included in output)", count(last.reasoningTokens?.toLong()))
                        MetricLine("Effective context limit", count(last.contextLimit?.toLong()))
                        MetricLine("Input context utilization", last.inputContextPercent?.let { "${decimalFormat.format(it)}%" } ?: unavailable)
                        if ((last.inputContextPercent ?: 0.0) >= 90.0) {
                            Text("Input near or above context limit. Output also requires capacity.", color = MaterialTheme.colorScheme.error)
                        }
                        Text("Context utilization is the last round input only, not a live remaining-token estimate.", style = MaterialTheme.typography.bodySmall)
                        UsagePricingPanel(last, history)
                        HorizontalDivider()
                        MetricLine(stringResource(R.string.api_usage_elapsed), duration(last.elapsedMillis))
                        MetricLine(stringResource(R.string.api_usage_first_output), duration(last.firstOutputMillis))
                        MetricLine(
                            stringResource(R.string.api_usage_throughput),
                            last.overallTokensPerSecond?.let { "${decimalFormat.format(it)} t/s" } ?: unavailable
                        )
                    }
                }
                Text(
                    stringResource(R.string.api_usage_explanation),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { refreshKey++ }, enabled = !refreshing && !clearing) {
                        Text(stringResource(R.string.api_usage_refresh))
                    }
                    TextButton(onClick = { confirmClear = true }, enabled = !refreshing && !clearing) {
                        Text(stringResource(R.string.api_usage_reset))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, enabled = !clearing) { Text(stringResource(R.string.api_usage_close)) }
        }
    )

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(stringResource(R.string.api_usage_reset)) },
            text = { Text(stringResource(R.string.api_usage_reset_description)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    clearing = true
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) { UsageRoundStore.clear(context) }
                            refreshKey++
                        } catch (error: CancellationException) {
                            throw error
                        } catch (_: Exception) {
                            loadError = true
                        } finally {
                            clearing = false
                        }
                    }
                }) { Text(stringResource(R.string.api_usage_reset)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text(stringResource(android.R.string.cancel)) }
            }
        )
    }
}

@Composable
private fun MetricLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}
