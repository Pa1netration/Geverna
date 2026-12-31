package com.geverna.presentation.ui.studio

/** Research estimates only. Never grants safety or generation eligibility. */
internal object ClassifierCompatibility {
    data class Candidate(val name: String, val parameters: Long, val limitation: String)
    val candidates = listOf(
        Candidate("ShieldGemma 2B", 2_000_000_000L, "Text safety; English documented, Malay and Android unverified"),
        Candidate("ShieldGemma 2 (4B)", 4_000_000_000L, "Image safety; Android runtime and full policy coverage unverified")
    )
    fun weightBytes(parameters: Long, bits: Int): Long? {
        if (parameters <= 0 || bits !in listOf(4, 8, 16) || parameters > (Long.MAX_VALUE - 7) / bits) return null
        return (parameters * bits + 7) / 8
    }
    fun comparison(bytes: Long?, available: Long?): String = when {
        bytes == null || bytes <= 0 || available == null || available < 0 -> "Unknown"
        bytes > available -> "Weight estimate exceeds snapshot RAM"
        else -> "Weight estimate fits snapshot RAM only; runtime fit unknown"
    }
    fun report(available: Long?): String = buildString {
        appendLine("Geverna LI.5.2 — classifier compatibility research only")
        appendLine("Available RAM snapshot bytes: ${available ?: "Unknown"}")
        candidates.forEach { c ->
            appendLine(c.name + ": " + c.limitation)
            listOf(4, 8, 16).forEach { bits ->
                val bytes = weightBytes(c.parameters, bits)
                appendLine("$bits-bit theoretical weights: $bytes bytes; ${comparison(bytes, available)}")
            }
        }
        appendLine("MediaPipe/LiteRT generic text and image classifiers: Android APIs documented; safety-trained model required. Default sentiment/object models are not safety classifiers.")
        appendLine("No package, quantization accuracy, runtime compatibility or safety coverage verified.")
        appendLine("Input and output verdicts: UNAVAILABLE")
        appendLine("Generation: BLOCKED")
    }
}
