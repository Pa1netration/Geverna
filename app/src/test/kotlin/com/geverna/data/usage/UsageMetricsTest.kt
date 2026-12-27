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
        repeat(205) { rows = appendUsageRound(rows, round().copy(timestampMillis = it.toLong())) }
        check(rows.size == 200 && rows.first().timestampMillis == 5L && rows.last().timestampMillis == 204L)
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
}
