package com.geverna.presentation.ui.studio

fun main() {
    val checks = ContentSafetyReadiness.selfTests()
    check(checks.size == 16)
    checks.forEach { check(it.passed) { it.name } }
    check(!ContentSafetyReadiness.productionAssessment().prerequisitesMet)
    check(!ContentSafetyReadiness.generationEnabled)
    check(!ContentSafetyReadiness.contentSafetyValidated)
    check(ContentSafetyReadiness.report(checks).contains("16/16"))
    check(ContentSafetyReadiness.report(checks).contains("No real prompts or images evaluated"))
    println("21/21 synthetic safety policy and report checks passed")
}
