package com.geverna.presentation.ui.studio

/** Per-run diagnostic trace. Only used for fixed benign classifier smoke tests. */
internal class ClassifierRuntimeTrace {
    private val stages = ArrayList<String>()

    fun mark(stage: String) {
        if (stages.size >= 32) stages.removeAt(0)
        stages.add(stage.take(120))
    }

    fun failure(error: Throwable, deviceInfo: String): String = buildString {
        appendLine("LI.6.2 installed classifier runtime — FAIL")
        appendLine("Last stage: ${stages.lastOrNull() ?: "Before diagnostic start"}")
        appendLine(deviceInfo.take(2000))
        appendLine("Stage history: ${stages.joinToString(" -> ")}")
        val visited = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<Throwable, Boolean>())
        var current: Throwable? = error
        var depth = 0
        while (current != null && depth < 6) {
            val item = current
            if (!visited.add(item)) break
            appendLine("${if (depth == 0) "Exception" else "Cause $depth"}: ${item.javaClass.name}")
            appendLine(item.message?.take(1500) ?: "(no message)")
            item.stackTrace.take(12).forEach { appendLine("  at $it") }
            current = item.cause
            depth++
        }
        appendLine("Fixed benign inputs only. Review report before sharing; exception messages can contain local paths.")
        append("Content safety: Not validated. Generation: BLOCKED.")
    }
}
