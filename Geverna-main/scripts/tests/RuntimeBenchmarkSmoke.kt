package com.geverna.presentation.ui.studio

fun main() {
    var count = 0
    fun test(condition: Boolean) { check(condition) { "Check ${count+1} failed" }; count++ }
    val s = RuntimeBenchmark.Sample(100, 2_000_000_000, 0, true)
    var ticks = 0L
    var calls = 0
    fun run(sample: () -> RuntimeBenchmark.Sample = { s }, cancelled: () -> Boolean = { false }, action: () -> String = { calls++; "PASS: arithmetic" }, clock: () -> Long = { ticks += 1_000_000; ticks }): RuntimeBenchmark.Result = RuntimeBenchmark.run(sample, clock, cancelled, {}, action, {})
    val full = run()
    test(full.runs.size == 10 && calls == 10)
    test(full.status.startsWith("Completed"))
    test(full.samples.size == 20)
    test(full.firstMs == 1.0)
    test(full.warm?.mean == 1.0)
    test(full.warm?.median == 1.0)
    test(full.sampledPeakHeap == 100L)
    test(full.heapDelta == 0L)
    test(full.minAvailableRam == s.ram)
    test(RuntimeBenchmark.summarize(emptyList()) == null)
    val stats = checkNotNull(RuntimeBenchmark.summarize(listOf(4.0,1.0,3.0,2.0)))
    test(stats.mean == 2.5 && stats.median == 2.5)
    test(stats.min == 1.0 && stats.max == 4.0 && stats.p95 == 4.0)
    test(RuntimeBenchmark.summarize((1..20).map { it.toDouble() })?.p95 == 19.0)
    test(runCatching { RuntimeBenchmark.summarize(listOf(Double.NaN)) }.isFailure)
    test(runCatching { RuntimeBenchmark.summarize(listOf(-1.0)) }.isFailure)
    val blocked = run(sample = { s.copy(safe=false) })
    test(blocked.runs.isEmpty() && blocked.status.contains("resource guard"))
    var samples = 0
    val stopped = run(sample = { if (++samples == 2) s.copy(safe=false) else s })
    test(stopped.runs.size == 1 && stopped.status.contains("resource guard"))
    test(run(cancelled = { true }).status == "Cancelled")
    calls = 0
    val cancelled = run(cancelled = { calls >= 3 })
    test(cancelled.runs.size == 3 && cancelled.status == "Cancelled")
    test(run(action = { "FAIL: wrong output" }).runs.isEmpty())
    test(run(action = { throw UnsatisfiedLinkError() }).status.contains("native library"))
    test(run(action = { error("failed") }).status.contains("runtime"))
    var time = 0L
    test(run(clock = { time += 6_000_000_000; time }).status.contains("time budget"))
    test(RuntimeBenchmark.report(full).contains("not true peak"))
    test(RuntimeBenchmark.report(full).contains("Generation disabled"))
    test(RuntimeBenchmark.report(full).contains("Run 10:"))
    println("$count/$count runtime benchmark checks passed")
}
