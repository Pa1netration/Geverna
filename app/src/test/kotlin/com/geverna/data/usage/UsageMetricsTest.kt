package com.geverna.data.usage

import org.junit.Test

class UsageMetricsTest {
    private fun round(input: Int? = 10, output: Int? = 5, elapsed: Long = 1000) =
        UsageRound(1, "Provider", "Model", elapsed, 100, input, output)

    @Test fun totals() { check(round().reportedTotal == 15L) }
    @Test fun missingInput() { check(round(input = null).reportedTotal == null) }
    @Test fun missingOutput() { check(round(output = null).reportedTotal == null) }
    @Test fun zeroUsage() { check(round(0, 0).reportedTotal == 0L) }
    @Test fun largeTotal() { check(round(Int.MAX_VALUE, Int.MAX_VALUE).reportedTotal == 4294967294L) }
    @Test fun throughput() { check(round().overallTokensPerSecond == 5.0) }
    @Test fun zeroDuration() { check(round(elapsed = 0).overallTokensPerSecond == null) }
    @Test fun missingThroughput() { check(round(output = null).overallTokensPerSecond == null) }
    @Test fun incompleteRound() { check(UsageRoundTracker(0).finish(1000000, 1, "p", "m") == null) }
    @Test fun failedRound() {
        val t = UsageRoundTracker(0); t.complete(); t.fail()
        check(t.finish(1000000, 1, "p", "m") == null)
    }
    @Test fun firstOutput() {
        val t = UsageRoundTracker(1000000); t.output(4000000); t.output(6000000); t.complete()
        val r = checkNotNull(t.finish(11000000, 1, "p", "m"))
        check(r.firstOutputMillis == 3L && r.elapsedMillis == 10L)
    }
    @Test fun noOutput() {
        val t = UsageRoundTracker(0); t.complete()
        val r = checkNotNull(t.finish(1000000, 1, "p", "m"))
        check(r.firstOutputMillis == null && r.reportedTotal == null)
    }
    @Test fun cumulativeUsage() {
        val t = UsageRoundTracker(0); t.usage(3, 1); t.usage(3, 5); t.complete()
        check(t.finish(1000000, 1, "p", "m")?.reportedTotal == 8L)
    }
    @Test fun invalidUsageIgnored() {
        val t = UsageRoundTracker(0); t.usage(3, 5); t.usage(-1, 8); t.complete()
        check(t.finish(1000000, 1, "p", "m")?.reportedTotal == 8L)
    }
    @Test fun labelBound() {
        val t = UsageRoundTracker(0); t.complete()
        val r = checkNotNull(t.finish(1000000, 1, "p\n", "m".repeat(200)))
        check(r.provider == "p" && r.model.length == 160)
    }
    @Test fun historyLimit() {
        var rows = emptyList<UsageRound>()
        repeat(USAGE_ROUND_LIMIT + 5) { rows = appendUsageRound(rows, round().copy(timestampMillis = it.toLong())) }
        check(rows.size == USAGE_ROUND_LIMIT && rows.first().timestampMillis == 5L && rows.last().timestampMillis == (USAGE_ROUND_LIMIT + 4).toLong())
    }
    @Test fun emptySummary() {
        val s = summarizeUsage(emptyList())
        check(s.rounds == 0 && s.reportedRounds == 0 && s.reportedTotal == null && s.averageRoundMillis == null)
    }
    @Test fun mixedSummary() {
        val s = summarizeUsage(listOf(round(), round(null, null, 3000)))
        check(s.rounds == 2 && s.reportedRounds == 1 && s.reportedInput == 10L && s.reportedOutput == 5L && s.reportedTotal == 15L && s.averageRoundMillis == 2000L)
    }
    @Test fun unreportedSummary() {
        val s = summarizeUsage(listOf(round(null, null)))
        check(s.reportedRounds == 0 && s.reportedInput == null && s.reportedOutput == null && s.reportedTotal == null)
    }
    @Test fun cacheMetrics() {
        val r = round(100, 20).copy(cachedTokens = 75, contextLimit = 1000, reasoningTokens = 10)
        check(r.uncachedTokens == 25 && r.cacheHitPercent == 75.0 && r.inputContextPercent == 10.0)
        check(r.reportedTotal == 120L)
    }
    @Test fun legacyRecord() { check(round().uncachedTokens == null && round().cacheHitPercent == null && round().inputContextPercent == null) }
    @Test fun zeroInputCache() { check(round(0, 0).copy(cachedTokens = 0).cacheHitPercent == null) }
    @Test fun invalidMetadata() {
        val t = UsageRoundTracker(0); t.usage(10, 5, 11, 12, 6); t.complete()
        val r = checkNotNull(t.finish(1000000, 1, "p", "m", -1))
        check(r.cachedTokens == null && r.cacheWriteTokens == null && r.reasoningTokens == null && r.contextLimit == null)
    }
    @Test fun validMetadata() {
        val t = UsageRoundTracker(0); t.usage(10, 5, 6, 2, 4); t.complete()
        val r = checkNotNull(t.finish(1000000, 1, "p", "m", 20))
        check(r.cachedTokens == 6 && r.cacheWriteTokens == 2 && r.reasoningTokens == 4 && r.contextLimit == 20)
    }
    @Test fun pricingWithCache() {
        val r = round(12800, 2400).copy(cachedTokens = 9600)
        val c = checkNotNull(estimateUsageCost(r, UsagePricing(.27, .03, .60, .27)))
        check(kotlin.math.abs(c.usd - .002592) < 1e-12 && kotlin.math.abs(c.savings - .002304) < 1e-12)
    }
    @Test fun pricingWithWrite() {
        val r = round(100, 20).copy(cachedTokens = 50, cacheWriteTokens = 20)
        val c = checkNotNull(estimateUsageCost(r, UsagePricing(1.0, .1, 2.0, 2.0)))
        check(kotlin.math.abs(c.usd - .000115) < 1e-12)
    }
    @Test fun missingCacheCost() { check(estimateUsageCost(round(), UsagePricing(1.0, .1, 2.0, 1.0)) == null) }
    @Test fun equalRateCost() { check(estimateUsageCost(round(), UsagePricing(1.0, 1.0, 2.0, 1.0)) != null) }
    @Test fun missingWriteCost() { check(estimateUsageCost(round().copy(cachedTokens = 2), UsagePricing(1.0, .1, 2.0, 2.0)) == null) }
    @Test fun invalidPricing() { check(estimateUsageCost(round(), UsagePricing(Double.NaN, 1.0, 2.0, 1.0)) == null) }
    @Test fun zeroRates() { check(estimateUsageCost(round(), UsagePricing(0.0, 0.0, 0.0, 0.0))?.usd == 0.0) }
    @Test fun contextOverflowShown() { check(round(200, 1).copy(contextLimit = 100).inputContextPercent == 200.0) }
    @Test fun unknownOutputCost() { check(estimateUsageCost(round(output = null), UsagePricing(1.0, 1.0, 1.0, 1.0)) == null) }
    @Test fun invalidCacheSplit() { check(estimateUsageCost(round().copy(cachedTokens = 8, cacheWriteTokens = 3), UsagePricing(1.0, .1, 2.0, 2.0)) == null) }
}
