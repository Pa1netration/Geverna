package com.geverna.presentation.ui.studio
fun main() {
    val c = DiffusionCandidateResearch.candidates
    check(c.size == 3)
    check(c.map { it.name }.distinct().size == c.size)
    check(c.all { it.license.contains("not verified") })
    check(c.all { it.ram.startsWith("Unknown") })
    check(c.all { it.storage.startsWith("Unknown") })
    check(!DiffusionCandidateResearch.generationEnabled)
    check(DiffusionCandidateResearch.reviewedPackages == 0)
    check(DiffusionCandidateResearch.report().lines().count { it == "Eligibility: BLOCKED" } == c.size)
    println("8/8 research metadata checks passed")
}
