package com.geverna.presentation.ui.studio
fun main() {
    val h = "a".repeat(64)
    fun assess(p: String = "Publisher", r: String = "revision", l: String = "license", c: String = h, a: String? = h) = ModelEvidence.assess(p,r,l,c,a)
    val checks = listOf(
        assess().metadataComplete, assess().fingerprintMatches, assess().auditPresent,
        !assess().approved, !assess(p="").metadataComplete, !assess(r=" ").metadataComplete,
        !assess(l="bad\nvalue").metadataComplete, !assess(p="x".repeat(257)).metadataComplete,
        !assess(c="invalid").metadataComplete, !assess(c="b".repeat(64)).fingerprintMatches,
        !assess(a=null).auditPresent, !assess(a=null).fingerprintMatches,
        assess(c=h.uppercase()).fingerprintMatches, !assess(a="bad").fingerprintMatches,
        assess().text().contains("Generation: BLOCKED")
    )
    checks.forEachIndexed { i, ok -> check(ok) { "Check ${i+1} failed" } }
    println("${checks.count { it }}/${checks.size} PASS")
}
