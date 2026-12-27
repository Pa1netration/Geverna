package com.geverna.data.usage

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

internal data class UsageModelKey(val provider: String, val model: String)
internal val UsageRound.modelKey get() = UsageModelKey(provider, model)
internal data class PricedRound(val round: UsageRound, val cost: UsageCost?)
internal data class AnalyticsSummary(
    val usage: UsageSummary, val priced: Int, val estimatedUsd: Double?,
    val cacheRounds: Int, val cachePercent: Double?, val throughput: Double?
)
internal fun filterUsage(history: List<UsageRound>, provider: String?, model: UsageModelKey?, days: Int?, today: LocalDate, zone: ZoneId): List<UsageRound> {
    val start = days?.let { today.minusDays((it - 1).coerceAtLeast(0).toLong()).atStartOfDay(zone).toInstant().toEpochMilli() }
    val end = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
    return history.filter { (provider == null || it.provider == provider) && (model == null || it.modelKey == model) && (start == null || it.timestampMillis >= start && it.timestampMillis < end) }.sortedByDescending { it.timestampMillis }
}
internal fun priceUsage(rows: List<UsageRound>, prices: Map<UsageModelKey, UsagePricing>): List<PricedRound> = rows.map { PricedRound(it, prices[it.modelKey]?.let { rate -> estimateUsageCost(it, rate) }) }
internal fun analyzeUsage(rows: List<PricedRound>): AnalyticsSummary {
    val rounds = rows.map { it.round }
    val costs = rows.mapNotNull { it.cost }
    val cache = rounds.filter { it.uncachedTokens != null }
    val cacheInput = cache.sumOf { it.inputTokens!!.toLong() }
    val timed = rounds.filter { it.outputTokens != null && it.elapsedMillis > 0 }
    return AnalyticsSummary(summarizeUsage(rounds), costs.size, costs.takeIf { it.isNotEmpty() }?.sumOf { it.usd }, cache.size,
        if (cacheInput > 0) cache.sumOf { it.cachedTokens!!.toLong() } * 100.0 / cacheInput else null,
        timed.takeIf { it.isNotEmpty() }?.let { it.sumOf { r -> r.outputTokens!!.toLong() } * 1000.0 / it.sumOf { r -> r.elapsedMillis.toDouble() } })
}
internal fun dailyUsage(rows: List<PricedRound>, zone: ZoneId): Map<LocalDate, AnalyticsSummary> = rows.groupBy { Instant.ofEpochMilli(it.round.timestampMillis).atZone(zone).toLocalDate() }.toSortedMap().mapValues { analyzeUsage(it.value) }
internal val usageReportFields = listOf("timestamp_utc", "provider", "model", "input_tokens", "output_tokens", "total_tokens", "cached_tokens", "non_hit_tokens", "cache_write_tokens", "reasoning_tokens", "context_limit", "elapsed_ms", "first_output_ms", "estimated_usd", "estimated_cache_savings_usd")
internal fun usageReportValues(item: PricedRound): List<Any?> = with(item.round) {
    listOf(Instant.ofEpochMilli(timestampMillis).toString(), provider, model, inputTokens, outputTokens, reportedTotal, cachedTokens, uncachedTokens, cacheWriteTokens, reasoningTokens, contextLimit, elapsedMillis, firstOutputMillis, item.cost?.usd, item.cost?.savings)
}
// Protect text fields when opened in spreadsheet applications; unknown values remain empty.
private fun csvField(value: Any?): String {
    if (value == null) return ""
    if (value !is String) return value.toString()
    val safe = if (value.trimStart().firstOrNull() in listOf('=', '+', '-', '@') || value.firstOrNull() in listOf('\t', '\r', '\n')) "'$value" else value
    return "\"${safe.replace("\"", "\"\"")}\""
}
internal fun usageCsv(rows: List<PricedRound>): String = buildString {
    append(usageReportFields.joinToString(",")); append("\r\n")
    rows.forEach { append(usageReportValues(it).joinToString(",") { value -> csvField(value) }); append("\r\n") }
}
