package com.geverna.presentation.ui.studio

fun main() {
    val checks = SyntheticImagePipeline.selfTests()
    checks.forEach { println("${if (it.passed) "PASS" else "FAIL"}: ${it.name}") }
    check(checks.all { it.passed })
    println("${checks.size}/${checks.size} passed")
}
