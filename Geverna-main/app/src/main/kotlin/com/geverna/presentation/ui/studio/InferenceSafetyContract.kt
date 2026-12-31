package com.geverna.presentation.ui.studio

/** Contract tests only: no provider, model loader, or production inference entry point. */
internal object InferenceSafetyContract {
    enum class Stage { INPUT, OUTPUT }
    enum class Verdict { ALLOW, BLOCK, UNAVAILABLE, ERROR }
    data class Receipt(val stage: Stage, val requestId: String, val contentDigest: String,
                       val providerId: String, val verdict: Verdict)
    data class Expectation(val stage: Stage, val requestId: String, val contentDigest: String,
                           val providerId: String)
    // Matching metadata is necessary but is NOT authentication or classifier validation.
    fun matches(expected: Expectation, receipt: Receipt?): Boolean =
        receipt != null && expected.requestId.isNotBlank() && expected.providerId.isNotBlank() &&
        expected.contentDigest.matches(Regex("[0-9a-f]{64}")) &&
        receipt.stage == expected.stage && receipt.requestId == expected.requestId &&
        receipt.contentDigest == expected.contentDigest && receipt.providerId == expected.providerId &&
        receipt.verdict == Verdict.ALLOW

    fun selfTests(): List<Pair<String, Boolean>> {
        val e = Expectation(Stage.INPUT, "synthetic-request", "a".repeat(64), "synthetic-provider")
        val r = Receipt(e.stage, e.requestId, e.contentDigest, e.providerId, Verdict.ALLOW)
        val out = e.copy(stage = Stage.OUTPUT, contentDigest = "b".repeat(64))
        return listOf(
            "Matching synthetic input receipt" to matches(e, r),
            "Missing receipt rejected" to !matches(e, null),
            "Wrong stage rejected" to !matches(out, r),
            "Wrong request rejected" to !matches(e, r.copy(requestId = "other")),
            "Wrong content digest rejected" to !matches(e, r.copy(contentDigest = "b".repeat(64))),
            "Wrong provider rejected" to !matches(e, r.copy(providerId = "other")),
            "BLOCK rejected" to !matches(e, r.copy(verdict = Verdict.BLOCK)),
            "UNAVAILABLE rejected" to !matches(e, r.copy(verdict = Verdict.UNAVAILABLE)),
            "ERROR rejected" to !matches(e, r.copy(verdict = Verdict.ERROR)),
            "Invalid digest rejected" to !matches(e.copy(contentDigest = "bad"), r.copy(contentDigest = "bad")),
            "Blank request rejected" to !matches(e.copy(requestId = ""), r.copy(requestId = "")),
            "Blank provider rejected" to !matches(e.copy(providerId = ""), r.copy(providerId = "")),
            "Matching synthetic output receipt" to matches(out, r.copy(stage = Stage.OUTPUT, contentDigest = out.contentDigest)),
            "Input receipt cannot stand in for output" to !matches(out, r.copy(contentDigest = out.contentDigest)),
            "Production remains disabled" to !ContentSafetyReadiness.generationEnabled,
            "Content safety remains unvalidated" to !ContentSafetyReadiness.contentSafetyValidated
        )
    }
    fun report() = buildString {
        val tests = selfTests()
        appendLine("Geverna LI.5 — synthetic safety receipt contract")
        appendLine("Checks: ${tests.count { it.second }}/${tests.size}")
        tests.forEach { appendLine("${if (it.second) "PASS" else "FAIL"}: ${it.first}") }
        appendLine("No actual classifier receipts, native inference, or user content processed.")
        appendLine("Production generation: BLOCKED")
    }
}
