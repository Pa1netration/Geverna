package com.geverna.presentation.ui.studio

/** Read-only association of an audited envelope with a user-selected research candidate. */
internal object CandidatePackageAssessment {
    data class Report(val candidate: String, val fingerprint: String, val entries: List<ModelPackageAudit.Entry>,
        val payloadBytes: Long, val freeStorage: Long, val availableRam: Long, val abiOk: Boolean) {
        val payloadFits: Boolean get() = freeStorage >= payloadBytes
        fun text(): String = buildString {
            appendLine("Geverna LI.2 — candidate package audit snapshot")
            appendLine("Selected research candidate: $candidate (user association only)")
            appendLine("Envelope integrity: PASS; fingerprint: $fingerprint")
            entries.forEach { appendLine("${it.role}: ${it.name}; ${it.size} bytes; SHA-256 ${it.hash}") }
            appendLine("Payload bytes: $payloadBytes; free storage bytes: $freeStorage; available RAM bytes: $availableRam")
            appendLine("Payload fits snapshot: $payloadFits (not installation budget)")
            appendLine("ARM64 process: $abiOk; manifest runtime declaration: MNN 3.6.1")
            appendLine("Architecture, native format, publisher, revision, license, actual RAM and installation budget: Unverified")
            appendLine("Content safety: Not validated; loading and generation: BLOCKED")
        }
    }
    fun assess(index: Int, audit: ModelPackageAudit.Result, freeStorage: Long, availableRam: Long, abiOk: Boolean): Report {
        require(index in DiffusionCandidateResearch.candidates.indices)
        require(freeStorage >= 0 && availableRam >= 0)
        return Report(DiffusionCandidateResearch.candidates[index].name, ModelCompatibilityRegistry.fingerprint(audit.entries),
            audit.entries.toList(), audit.payloadBytes, freeStorage, availableRam, abiOk)
    }
}
