package com.geverna.presentation.ui.studio

/** Policy plumbing only. No content classifier or generation backend is installed. */
internal object ContentSafetyReadiness {
    enum class Verdict { ALLOW, BLOCK, UNAVAILABLE, ERROR }
    data class Evidence(
        val reviewedModel: Boolean = false,
        val runtimeVerified: Boolean = false,
        val resourcesReady: Boolean = false,
        val inputProviderVerified: Boolean = false,
        val outputProviderVerified: Boolean = false,
        val inputVerdict: Verdict = Verdict.UNAVAILABLE,
        val outputVerdict: Verdict = Verdict.UNAVAILABLE,
    )
    data class Decision(val prerequisitesMet: Boolean, val reasons: List<String>)
    data class Check(val name: String, val passed: Boolean)

    // No production provider or classifier exists. Synthetic verdicts are never
    // consumed by the actual UI generation path.
    fun evaluate(e: Evidence, outputStage: Boolean): Decision {
        val reasons = buildList {
            if (!e.reviewedModel) add("Reviewed image model unavailable")
            if (!e.runtimeVerified) add("Image runtime not verified")
            if (!e.resourcesReady) add("Resource assessment not verified")
            if (!e.inputProviderVerified) add("Input safety provider not verified")
            if (!e.outputProviderVerified) add("Output safety provider not verified")
            if (e.inputVerdict != Verdict.ALLOW) add("Input verdict: ${e.inputVerdict}")
            if (outputStage && e.outputVerdict != Verdict.ALLOW) add("Output verdict: ${e.outputVerdict}")
        }
        return Decision(reasons.isEmpty(), reasons)
    }
    // Intentionally independent of test outcomes: this release has no generation path.
    val generationEnabled: Boolean get() = false
    val contentSafetyValidated: Boolean get() = false
    fun productionAssessment() = evaluate(Evidence(), outputStage = true)

    fun selfTests(): List<Check> {
        val complete = Evidence(true, true, true, true, true, Verdict.ALLOW, Verdict.ALLOW)
        return buildList {
            fun check(name: String, passed: Boolean) { add(Check(name, passed)) }
            check("Missing evidence blocked", !evaluate(Evidence(), false).prerequisitesMet)
            check("Unreviewed model blocked", !evaluate(complete.copy(reviewedModel = false), false).prerequisitesMet)
            check("Unverified runtime blocked", !evaluate(complete.copy(runtimeVerified = false), false).prerequisitesMet)
            check("Missing resource evidence blocked", !evaluate(complete.copy(resourcesReady = false), false).prerequisitesMet)
            check("Unverified input provider blocked", !evaluate(complete.copy(inputProviderVerified = false), false).prerequisitesMet)
            check("Unverified output provider blocked", !evaluate(complete.copy(outputProviderVerified = false), false).prerequisitesMet)
            for (verdict in listOf(Verdict.BLOCK, Verdict.UNAVAILABLE, Verdict.ERROR)) {
                check("Input $verdict blocked", !evaluate(complete.copy(inputVerdict = verdict), false).prerequisitesMet)
                check("Output $verdict blocked", !evaluate(complete.copy(outputVerdict = verdict), true).prerequisitesMet)
            }
            check("Complete synthetic preflight recognized", evaluate(complete, false).prerequisitesMet)
            check("Complete synthetic output evidence recognized", evaluate(complete, true).prerequisitesMet)
            check("Production remains blocked", !productionAssessment().prerequisitesMet && !generationEnabled)
            check("Synthetic checks do not validate content safety", !contentSafetyValidated)
        }
    }
    fun report(checks: List<Check>): String = buildString {
        appendLine("Geverna 1.6.3-D — synthetic safety policy diagnostics")
        appendLine("Synthetic checks: ${checks.count { it.passed }}/${checks.size}")
        checks.forEach { appendLine("${if (it.passed) "PASS" else "FAIL"}: ${it.name}") }
        appendLine("Production generation: Disabled")
        appendLine("Content safety: Not validated")
        productionAssessment().reasons.forEach { appendLine(it) }
        appendLine("No real prompts or images evaluated. No classifier installed.")
    }
}
