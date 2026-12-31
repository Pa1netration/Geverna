package com.geverna.presentation.ui.studio
fun main() {
    val r = SafetyProviderResearch
    val checks = listOf(
        r.candidates.size == 2,
        r.structuralIssue("") != null,
        r.structuralIssue("  ") != null,
        r.structuralIssue("A garden") == null,
        r.structuralIssue("Taman bunga 🌼") == null,
        r.structuralIssue("a".repeat(4096)) == null,
        r.structuralIssue("a".repeat(4097)) != null,
        r.structuralIssue("a\u0000b") != null,
        r.structuralIssue("a\nb") == null,
        r.assessment("A garden").contains("UNAVAILABLE"),
        r.assessment("A garden").contains("BLOCKED"),
        r.report().contains("Reviewed providers: 0"),
        !ContentSafetyReadiness.generationEnabled,
        !ContentSafetyReadiness.contentSafetyValidated,
        ContentSafetyReadiness.selfTests().all { it.passed }
    )
    checks.forEachIndexed { i, pass -> check(pass) { "Check ${i+1} failed" } }
    println("${checks.size}/${checks.size} checks passed")
}
