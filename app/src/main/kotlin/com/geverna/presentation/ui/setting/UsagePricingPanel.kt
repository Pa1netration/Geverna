package com.geverna.presentation.ui.setting

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.geverna.data.usage.UsageRound
import com.geverna.data.usage.UsagePricing
import com.geverna.data.usage.estimateUsageCost
import java.security.MessageDigest
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun UsagePricingPanel(last: UsageRound, history: List<UsageRound>) {
    val context = LocalContext.current.applicationContext
    // JSON array provides an unambiguous encoding of provider and model labels.
    val key = remember(last.provider, last.model) {
        usagePricingKey(last.provider, last.model)
    }
    val prefs = remember { context.getSharedPreferences("api_usage_pricing_v1", android.content.Context.MODE_PRIVATE) }
    val saved = remember(key) { prefs.getString(key, "")?.split("|").orEmpty() }
    var uncached by remember(key) { mutableStateOf(saved.getOrNull(0).orEmpty()) }
    var cached by remember(key) { mutableStateOf(saved.getOrNull(1).orEmpty()) }
    var output by remember(key) { mutableStateOf(saved.getOrNull(2).orEmpty()) }
    var written by remember(key) { mutableStateOf(saved.getOrNull(3).orEmpty()) }
    var expanded by remember(key) { mutableStateOf(false) }
    var applied by remember(key) { mutableStateOf(parsePricing(saved.getOrNull(0).orEmpty(), saved.getOrNull(1).orEmpty(), saved.getOrNull(2).orEmpty(), saved.getOrNull(3).orEmpty())) }
    val candidate = parsePricing(uncached, cached, output, written)
    val cost = applied?.let { estimateUsageCost(last, it) }
    val matching = history.filter { it.provider == last.provider && it.model == last.model }
    val estimates = applied?.let { pricing -> matching.mapNotNull { estimateUsageCost(it, pricing) } }.orEmpty()
    fun dollars(value: Double?) = value?.let { String.format(Locale.US, "USD %.8f", it) } ?: "Unavailable"
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text("Estimated API cost", style = MaterialTheme.typography.titleSmall)
        Text("Latest round: ${dollars(cost?.usd)}")
        Text("Cache savings vs standard input: ${dollars(cost?.savings)}")
        Text("Stored rounds for this model: ${dollars(estimates.takeIf { it.isNotEmpty() }?.sumOf { it.usd })} (${estimates.size}/${matching.size} priced)")
        Text("Manual USD rates per million tokens; current rates are applied retrospectively. Not an invoice. Extra fees, tiers and taxes excluded.", style = MaterialTheme.typography.bodySmall)
        TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Hide pricing" else "Configure model pricing") }
        if (expanded) {
            OutlinedTextField(uncached, { uncached = it.take(32) }, label = { Text("Uncached input") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(cached, { cached = it.take(32) }, label = { Text("Cached input") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(output, { output = it.take(32) }, label = { Text("Output (includes reasoning)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(written, { written = it.take(32) }, label = { Text("Cache write (blank = regular input)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(enabled = candidate != null, onClick = {
                    prefs.edit().putString(key, listOf(uncached, cached, output, written).joinToString("|")).apply()
                    applied = candidate
                    expanded = false
                }) { Text("Save rates") }
                TextButton(onClick = {
                    prefs.edit().remove(key).apply()
                    uncached = ""; cached = ""; output = ""; written = ""; applied = null
                }) { Text("Clear rates") }
            }
        }
    }
}

internal fun parsePricing(input: String, cached: String, output: String, written: String): UsagePricing? {
    val i = input.toDoubleOrNull() ?: return null
    val c = cached.toDoubleOrNull() ?: return null
    val o = output.toDoubleOrNull() ?: return null
    val w = if (written.isBlank()) i else written.toDoubleOrNull() ?: return null
    return UsagePricing(i, c, o, w).takeIf { it.valid() }
}

internal fun usagePricingKey(provider: String, model: String): String {
    val labels = org.json.JSONArray().put(provider).put(model).toString()
    return MessageDigest.getInstance("SHA-256").digest(labels.toByteArray()).joinToString("") { "%02x".format(it.toInt() and 255) }
}
