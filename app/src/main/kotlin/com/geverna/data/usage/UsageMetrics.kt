package com.geverna.data.usage

/** Counts provider-reported tokens only. Missing usage is not zero usage. */
internal data class UsageRound(
    val timestampMillis: Long,
    val provider: String,
    val model: String,
    val elapsedMillis: Long,
    val firstOutputMillis: Long?,
    val inputTokens: Int?,
    val outputTokens: Int?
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
    private var completed = false
    private var failed = false

    private fun elapsed(nowNanos: Long): Long = ((nowNanos - startedNanos) / 1_000_000).coerceAtLeast(0)

    fun output(nowNanos: Long) {
        if (firstOutputMillis == null) firstOutputMillis = elapsed(nowNanos)
    }

    // Events are cumulative snapshots for a round, not deltas. Keep the last valid pair.
    fun usage(input: Int, output: Int) {
        if (input >= 0 && output >= 0) {
            inputTokens = input
            outputTokens = output
        }
    }

    fun complete() { completed = true }
    fun fail() { failed = true }

    fun finish(nowNanos: Long, timestampMillis: Long, provider: String, model: String): UsageRound? {
        if (!completed || failed) return null
        val elapsed = elapsed(nowNanos)
        return UsageRound(
            timestampMillis, safeLabel(provider), safeLabel(model), elapsed,
            firstOutputMillis?.coerceAtMost(elapsed), inputTokens, outputTokens
        )
    }
}

private fun safeLabel(value: String): String = value.filterNot { it.isISOControl() }.take(160)

internal const val USAGE_ROUND_LIMIT = 200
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
