package com.geverna.presentation.ui.studio
fun main() {
    val tests = InferenceSafetyContract.selfTests()
    tests.forEach { (name, passed) -> check(passed) { name } }
    check(tests.size == 16)
    println(InferenceSafetyContract.report())
}
