package com.geverna.presentation.ui.studio
fun main() {
    val all = ReadinessSuite.names.map { ReadinessStep(it, "PASS", "ok") }
    check(ReadinessSuite.classification(emptyList()) == "Not fully verified")
    check(ReadinessSuite.classification(all) == "Basic runtime checks passed")
    check(ReadinessSuite.classification(all.dropLast(1)) == "Not fully verified")
    check(ReadinessSuite.classification(all.reversed()) == "Not fully verified")
    check(ReadinessSuite.classification(listOf(ReadinessStep("a", "FAIL", "x"))) == "Failed")
    check(ReadinessSuite.classification(listOf(ReadinessStep("a", "STOPPED", "x"))) == "Stopped — resource guard")
    check(ReadinessSuite.auditFixture().startsWith("PASS:"))
    check(ReadinessSuite.report(all, false).contains("Generate locally: Disabled"))
    check(ReadinessSuite.report(all, true).contains("Status: Cancelled"))
    println("9/9 readiness smoke checks passed")
}
