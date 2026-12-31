package com.geverna.presentation.ui.studio
fun main() {
    val c = ClassifierCompatibility
    val checks = listOf(
        c.weightBytes(2_000_000_000L,4)==1_000_000_000L,
        c.weightBytes(4_000_000_000L,16)==8_000_000_000L,
        c.weightBytes(1,4)==1L, c.weightBytes(0,4)==null,
        c.weightBytes(-1,4)==null, c.weightBytes(1,3)==null,
        c.weightBytes(Long.MAX_VALUE,16)==null,
        c.comparison(10,9).contains("exceeds"),
        c.comparison(10,10).contains("runtime fit unknown"),
        c.comparison(10,null)=="Unknown", c.comparison(null,10)=="Unknown",
        c.comparison(10,-1)=="Unknown", c.report(null).contains("Generation: BLOCKED"),
        c.report(4_000_000_000L).contains("UNAVAILABLE")
    )
    checks.forEachIndexed { i, ok -> check(ok) { "Check ${i+1} failed" } }
    println("${checks.count { it }}/${checks.size} PASS")
}
