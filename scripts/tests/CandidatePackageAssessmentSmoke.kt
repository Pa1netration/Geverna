package com.geverna.presentation.ui.studio
import java.io.File
fun main(args: Array<String>) {
    val audit = File(args[0]).inputStream().use { ModelPackageAudit.audit(it) }
    val a = CandidatePackageAssessment.assess(0, audit, audit.payloadBytes, 123, true)
    check(a.candidate == "Stable Diffusion 1.5")
    check(a.entries.size == 5)
    check(a.fingerprint == ModelCompatibilityRegistry.fingerprint(audit.entries))
    check(a.payloadFits)
    check(!CandidatePackageAssessment.assess(1, audit, 0, 0, false).payloadFits)
    check(a.text().contains("BLOCKED"))
    check(a.text().contains("user association only"))
    check(runCatching { CandidatePackageAssessment.assess(-1, audit, 0, 0, false) }.isFailure)
    check(runCatching { CandidatePackageAssessment.assess(0, audit, -1, 0, false) }.isFailure)
    check(runCatching { File(args[1]).inputStream().use { ModelPackageAudit.audit(it) } }.isFailure)
    println("10/10 checks passed")
}
