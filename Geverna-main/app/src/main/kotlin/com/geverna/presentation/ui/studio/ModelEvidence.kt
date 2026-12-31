package com.geverna.presentation.ui.studio

/** Records assertions only; never authorizes loading or generation. */
internal object ModelEvidence {
    private val digest = Regex("[0-9a-fA-F]{64}")
    data class Result(val metadataComplete: Boolean, val fingerprintMatches: Boolean, val auditPresent: Boolean) {
        val approved: Boolean get() = false
        fun text(): String = "Geverna LI.5.1 — unverified evidence snapshot\nMetadata complete: $metadataComplete\nAudit present: $auditPresent\nClaimed fingerprint matches audit: $fingerprintMatches\nIndependent provenance, license and checksum verification: NOT VERIFIED\nNative compatibility and content safety: NOT VALIDATED\nGeneration: BLOCKED"
    }
    fun assess(publisher: String, revision: String, license: String, claimedFingerprint: String, auditedFingerprint: String?): Result {
        val complete = listOf(publisher, revision, license).all { it.isNotBlank() && it.length <= 256 && it.none(Char::isISOControl) } && digest.matches(claimedFingerprint)
        val present = auditedFingerprint != null && digest.matches(auditedFingerprint)
        return Result(complete, present && digest.matches(claimedFingerprint) && claimedFingerprint.equals(auditedFingerprint, ignoreCase = true), present)
    }
}
