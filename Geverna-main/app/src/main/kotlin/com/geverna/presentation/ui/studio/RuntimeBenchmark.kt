package com.geverna.presentation.ui.studio

import java.util.Locale
import kotlin.math.ceil
import kotlinx.coroutines.CancellationException

/** Bounded benchmark of the existing fixed arithmetic probe, never an external model. */
internal object RuntimeBenchmark {
    const val RUNS = 10
    const val BUDGET_NS = 5_000_000_000L
    data class Sample(val heap: Long, val ram: Long, val thermal: Int?, val safe: Boolean)
    data class Iteration(val elapsedMs: Double, val before: Sample, val after: Sample)
    data class Stats(val mean: Double, val median: Double, val min: Double, val max: Double, val p95: Double)
    data class Result(val status: String, val runs: List<Iteration>, val samples: List<Sample>) {
        val firstMs get() = runs.firstOrNull()?.elapsedMs
        val warm get() = summarize(runs.drop(1).map { it.elapsedMs })
        val sampledPeakHeap get() = samples.maxOfOrNull { it.heap }
        val heapDelta get() = if (samples.isEmpty()) null else samples.last().heap - samples.first().heap
        val minAvailableRam get() = samples.minOfOrNull { it.ram }
    }
    fun summarize(values: List<Double>): Stats? {
        if (values.isEmpty()) return null
        require(values.all { it.isFinite() && it >= 0 })
        val sorted = values.sorted()
        val n = sorted.size
        return Stats(sorted.average(), if (n % 2 == 1) sorted[n / 2] else (sorted[n / 2 - 1] + sorted[n / 2]) / 2,
            sorted.first(), sorted.last(), sorted[ceil(n * .95).toInt() - 1])
    }
    fun run(sample: () -> Sample, clock: () -> Long, cancelled: () -> Boolean,
            checkpoint: () -> Unit, action: () -> String, progress: (Int) -> Unit): Result {
        val iterations = mutableListOf<Iteration>()
        val samples = mutableListOf<Sample>()
        val start = clock()
        fun result(status: String) = Result(status, iterations.toList(), samples.toList())
        try {
            repeat(RUNS) {
                checkpoint()
                if (cancelled()) return result("Cancelled")
                if (clock() - start >= BUDGET_NS) return result("Stopped — time budget")
                val before = sample().also { samples.add(it) }
                if (!before.safe) return result("Stopped — resource guard")
                val t = clock()
                val response = action()
                val elapsed = (clock() - t) / 1_000_000.0
                val after = sample().also { samples.add(it) }
                if (!response.startsWith("PASS:") || !elapsed.isFinite() || elapsed < 0) return result("Failed — probe")
                iterations.add(Iteration(elapsed, before, after))
                progress(iterations.size)
                checkpoint()
                if (!after.safe) return result("Stopped — resource guard")
                if (cancelled()) return result("Cancelled")
                if (clock() - start >= BUDGET_NS) return result("Stopped — time budget")
            }
            return result("Completed — synthetic CPU benchmark")
        } catch (e: CancellationException) { throw e }
        catch (_: LinkageError) { return result("Failed — native library unavailable") }
        catch (_: Exception) { return result("Failed — runtime or sampling error") }
    }
    fun report(r: Result): String = buildString {
        appendLine("Geverna v1.6.3 Phase C — Runtime benchmark")
        appendLine("${r.status}; ${r.runs.size}/$RUNS completed")
        appendLine("Fixed serialized CPU inference probe; two arithmetic cases per run; session recreated and released each run.")
        appendLine("First observed run (not guaranteed cold): ${ms(r.firstMs)}")
        r.warm?.let { appendLine("Subsequent runs: mean ${ms(it.mean)}, median ${ms(it.median)}, min ${ms(it.min)}, max ${ms(it.max)}, P95 ${ms(it.p95)} (nearest rank)") }
        appendLine("Sampled native heap maximum: ${r.sampledPeakHeap ?: "Unavailable"} bytes (boundary samples, not true peak)")
        appendLine("Native heap delta: ${r.heapDelta ?: "Unavailable"} bytes; minimum sampled available RAM: ${r.minAvailableRam ?: "Unavailable"} bytes")
        r.runs.forEachIndexed { i, v -> appendLine("Run ${i+1}: ${ms(v.elapsedMs)}; heap ${v.before.heap} -> ${v.after.heap} B; RAM ${v.before.ram} -> ${v.after.ram} B; thermal ${v.before.thermal} -> ${v.after.thermal}") }
        appendLine("CPU arithmetic only. GPU/NPU not tested. No external model or image inference. Generation disabled.")
    }
    fun ms(value: Double?) = value?.let { String.format(Locale.ROOT, "%.3f ms", it) } ?: "Unavailable"
}
