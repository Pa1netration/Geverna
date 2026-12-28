package com.geverna.presentation.ui.studio

/** Research metadata only. Never grants model loading or generation permission. */
internal data class DiffusionCandidate(
    val name: String,
    val priority: String,
    val evidence: String,
    val license: String = "Package license not verified",
    val ram: String = "Unknown — measurement required",
    val storage: String = "Unknown — package not verified",
)

internal object DiffusionCandidateResearch {
    val candidates = listOf(
        DiffusionCandidate("Stable Diffusion 1.5", "Primary research", "Architecture documented by upstream MNN diffusion guide; pinned runtime and package not verified"),
        DiffusionCandidate("Taiyi Stable Diffusion", "Secondary research", "Architecture documented by upstream MNN diffusion guide; pinned runtime and package not verified"),
        DiffusionCandidate("Sana Diffusion", "Experimental", "Listed by current upstream MNN documentation; pinned runtime support unverified"),
    )
    const val generationEnabled = false
    const val reviewedPackages = 0
    const val provenance = "Architecture reference only; binary publisher and revision not verified"
    const val safety = "Not validated — input and output classifiers required"
    fun report(): String = buildString {
        appendLine("Geverna 1.7.0 LI.1 — research candidates only")
        candidates.forEach { c ->
            appendLine(c.name + " | " + c.priority)
            appendLine(c.evidence)
            appendLine("License: " + c.license)
            appendLine("RAM: " + c.ram + "; storage: " + c.storage)
            appendLine("Eligibility: BLOCKED")
        }
        appendLine(provenance)
        appendLine(safety)
        appendLine("Reviewed packages: 0; generation enabled: false")
    }
}
