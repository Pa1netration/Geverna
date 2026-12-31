package com.geverna.presentation.ui.studio

import java.util.concurrent.atomic.AtomicBoolean

/** Fixed diagnostic orchestration only; never authorizes model loading or generation. */
internal object SequentialRuntimeDiagnostic {
    data class Sample(val ram: Long, val heap: Long, val thermal: Int?, val safe: Boolean)
    data class Step(val name: String, val status: String, val elapsedMs: Double?, val before: Sample?, val after: Sample?)
    data class Report(val status: String, val steps: List<Step>) {
        fun text(): String = buildString {
            appendLine("Geverna LI.6 — sequential fixed runtime diagnostics")
            appendLine("Status: $status; completed ${steps.count { it.status == "PASS" }}/4")
            for (step in steps) {
                appendLine("${step.name}: ${step.status}; elapsed ms: ${step.elapsedMs ?: "N/A"}")
                appendLine("RAM bytes: ${step.before?.ram} -> ${step.after?.ram}; thermal: ${step.before?.thermal} -> ${step.after?.thermal}")
                appendLine("Native heap delta bytes: ${if (step.before != null && step.after != null) step.after.heap - step.before.heap else "N/A"}")
            }
            appendLine("Boundary samples only; not peak memory. Fixed graphs only; no diffusion or classifier inference.")
            appendLine("Generation: BLOCKED. Content safety: Not validated.")
        }
    }
    private val running = AtomicBoolean(false)
    fun run(sample: () -> Sample, clock: () -> Long, cancelled: () -> Boolean,
            checkpoint: () -> Unit, mnn: () -> String, ort: () -> String): Report {
        if (!running.compareAndSet(false, true)) return Report("BUSY", emptyList())
        val steps = mutableListOf<Step>()
        try {
            for ((name, action) in listOf("MNN 1" to mnn, "ONNX 1" to ort, "MNN 2" to mnn, "ONNX 2" to ort)) {
                checkpoint()
                if (cancelled()) return Report("CANCELLED", steps.toList())
                val before = sample()
                if (!before.safe) {
                    steps += Step(name, "STOPPED", null, before, null)
                    return Report("STOPPED", steps.toList())
                }
                val start = clock()
                val success = try { action().startsWith("PASS:") }
                catch (e: java.util.concurrent.CancellationException) { throw e }
                catch (_: LinkageError) { false }
                catch (_: Exception) { false }
                val elapsed = (clock() - start) / 1_000_000.0
                val after = sample()
                val status = if (!after.safe) "STOPPED" else if (success) "PASS" else "FAIL"
                steps += Step(name, status, elapsed, before, after)
                checkpoint()
                if (status != "PASS") return Report(status, steps.toList())
                if (cancelled()) return Report("CANCELLED", steps.toList())
            }
            return Report("PASS", steps.toList())
        } finally { running.set(false) }
    }
}
