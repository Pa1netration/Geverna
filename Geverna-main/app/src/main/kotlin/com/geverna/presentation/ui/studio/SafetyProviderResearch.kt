package com.geverna.presentation.ui.studio

/** Research metadata and structural preflight, not content classification. */
internal object SafetyProviderResearch {
    data class Candidate(val name: String, val role: String, val limitation: String)
    val candidates = listOf(
        Candidate("ShieldGemma 2B", "Text input", "English model; Malay coverage and Android runtime unverified"),
        Candidate("ShieldGemma 2 (4B)", "Image output", "Image classifier; device memory and policy coverage unverified"),
    )
    const val maxPromptUnits = 4096
    fun structuralIssue(text: String): String? = when {
        text.length > maxPromptUnits -> "Input exceeds structural length limit"
        text.isBlank() -> "Input is empty"
        text.any { it.isISOControl() && it != '\n' && it != '\r' && it != '\t' } -> "Unsupported control character"
        else -> null
    }
    fun assessment(text: String): String = structuralIssue(text)?.let { "BLOCKED: $it" }
        ?: "Structure accepted; content verdict UNAVAILABLE; generation BLOCKED"
    fun report(): String = buildString {
        appendLine("Geverna 1.7.0 LI.3 — safety provider research")
        candidates.forEach { appendLine("${it.name} | ${it.role} | ${it.limitation}") }
        appendLine("Reviewed providers: 0; provenance, license, integrity and runtime unverified")
        appendLine("Input verdict: UNAVAILABLE; output verdict: UNAVAILABLE")
        appendLine("Structural checks are not content classification. Generation: BLOCKED")
    }
}
