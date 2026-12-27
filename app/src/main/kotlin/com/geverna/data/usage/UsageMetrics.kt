package com.geverna.data.usage

/** Counts provider-reported tokens only. Missing usage is not zero usage. */
internal data class UsageRound(
    val timestampMillis: Long,
    val provider: String,
    val model: String,
    val elapsedMillis: Long,
    val firstOutputMillis: Long?,
    val inputTokens: Int?,
    val outputTokens: Int?,
    val cachedTokens: Int? = null,
    val cacheWriteTokens: Int? = null,
    val reasoningTokens: Int? = null,
    val contextLimit: Int? = null
) {
    val reportedTotal: Long?
        get() = if (inputTokens != null && outputTokens != null) inputTokens.toLong() + outputTokens else null

    // Overall round throughput, not decoder-only speed (includes latency and reasoning).
    val overallTokensPerSecond: Double?
        get() = outputTokens?.takeIf { elapsedMillis > 0 }?.let { it * 1000.0 / elapsedMillis }
}

internal class UsageRoundTracker(private val startedNanos: Long) {
    private var firstOutputMillis: Long? = null
    private var inputTokens: Int? = null
    private var outputTokens: Int? = null
    private var cachedTokens: Int? = null
    private var cacheWriteTokens: Int? = null
    private var reasoningTokens: Int? = null
    private var completed = false
    private var failed = false

    private fun elapsed(nowNanos: Long): Long = ((nowNanos - startedNanos) / 1_000_000).coerceAtLeast(0)

    fun output(nowNanos: Long) {
        if (firstOutputMillis == null) firstOutputMillis = elapsed(nowNanos)
    }

    // Events are cumulative snapshots for a round, not deltas. Keep the last valid pair.
    fun usage(input: Int, output: Int, cached: Int? = null, written: Int? = null, reasoning: Int? = null) {
        if (input >= 0 && output >= 0) {
            inputTokens = input
            outputTokens = output
            cachedTokens = cached?.takeIf { it in 0..input }
            cacheWriteTokens = written?.takeIf { it in 0..(input - (cachedTokens ?: 0)) }
            reasoningTokens = reasoning?.takeIf { it in 0..output }
        }
    }

    fun complete() { completed = true }
    fun fail() { failed = true }

    fun finish(nowNanos: Long, timestampMillis: Long, provider: String, model: String, contextLimit: Int? = null): UsageRound? {
        if (!completed || failed) return null
        val elapsed = elapsed(nowNanos)
        return UsageRound(
            timestampMillis, safeLabel(provider), safeLabel(model), elapsed,
            firstOutputMillis?.coerceAtMost(elapsed), inputTokens, outputTokens, cachedTokens, cacheWriteTokens, reasoningTokens, contextLimit?.takeIf { it > 0 }
        )
    }
}

private fun safeLabel(value: String): String = value.filterNot { it.isISOControl() }.take(160)

internal const val USAGE_ROUND_LIMIT = 1000
internal fun appendUsageRound(existing: List<UsageRound>, round: UsageRound): List<UsageRound> =
    (existing + round).takeLast(USAGE_ROUND_LIMIT)

internal data class UsageSummary(
    val rounds: Int,
    val reportedRounds: Int,
    val reportedInput: Long?,
    val reportedOutput: Long?,
    val reportedTotal: Long?,
    val averageRoundMillis: Long?
)

internal fun summarizeUsage(rounds: List<UsageRound>): UsageSummary {
    val reported = rounds.filter { it.reportedTotal != null }
    val input = reported.takeIf { it.isNotEmpty() }?.sumOf { it.inputTokens!!.toLong() }
    val output = reported.takeIf { it.isNotEmpty() }?.sumOf { it.outputTokens!!.toLong() }
    return UsageSummary(
        rounds.size, reported.size, input, output,
        if (input != null && output != null) input + output else null,
        rounds.takeIf { it.isNotEmpty() }?.map { it.elapsedMillis }?.average()?.toLong()
    )
}

internal val UsageRound.uncachedTokens: Int?
    get() = inputTokens?.let { input -> cachedTokens?.takeIf { it in 0..input }?.let { input - it } }
internal val UsageRound.cacheHitPercent: Double?
    get() = uncachedTokens?.let { if (inputTokens!! > 0) cachedTokens!! * 100.0 / inputTokens else null }
internal val UsageRound.inputContextPercent: Double?
    get() = contextLimit?.takeIf { it > 0 }?.let { limit -> inputTokens?.takeIf { it >= 0 }?.let { it * 100.0 / limit } }

/** User-entered USD per million tokens. No assumed free tier or provider tariff. */
internal data class UsagePricing(val uncached: Double, val cached: Double, val output: Double, val written: Double) {
    fun valid() = listOf(uncached, cached, output, written).all { it.isFinite() && it >= 0 && it <= 1_000_000 }
}
internal data class UsageCost(val usd: Double, val savings: Double)
internal fun estimateUsageCost(round: UsageRound, pricing: UsagePricing): UsageCost? {
    if (!pricing.valid()) return null
    val input = round.inputTokens?.takeIf { it >= 0 } ?: return null
    val output = round.outputTokens?.takeIf { it >= 0 } ?: return null
    // Unknown cache read counts must not be assumed zero unless both rates are equal.
    val cached = round.cachedTokens ?: if (pricing.cached == pricing.uncached && pricing.written == pricing.uncached) 0 else return null
    if (cached !in 0..input) return null
    // A write premium requires an explicit write count. Other requests can use the regular rate.
    val written = round.cacheWriteTokens ?: if (pricing.written == pricing.uncached) 0 else return null
    if (written !in 0..(input - cached)) return null
    val cost = ((input - cached - written) * pricing.uncached + cached * pricing.cached + written * pricing.written + output * pricing.output) / 1_000_000
    return UsageCost(cost, (input * pricing.uncached + output * pricing.output) / 1_000_000 - cost)
}
