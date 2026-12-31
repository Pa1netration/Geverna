package com.geverna.presentation.ui.studio

/** Read-only preflight. An audit snapshot is not permission to open a native session. */
internal object InitializationReadiness {
    fun blockers(auditAvailable: Boolean, fingerprintMatches: Boolean, arm64: Boolean,
                 lowMemory: Boolean, thermal: Int?, availableRam: Long, freeStorage: Long,
                 payloadBytes: Long?): List<String> = buildList {
        if (!auditAvailable) add("Candidate audit required")
        if (!fingerprintMatches) add("Current audit identity unavailable or mismatched")
        if (!arm64) add("ARM64 process required")
        if (lowMemory || availableRam < 1073741824L) add("Basic memory guard not met")
        if (thermal == null || thermal !in 0..2) add("Thermal guard not met")
        if (payloadBytes == null || payloadBytes <= 0 || freeStorage < payloadBytes) add("Payload storage check not met")
        add("Reviewed model provenance and license required")
        add("Native format and runtime compatibility not validated")
        add("Actual model RAM and installation budget unknown")
        add("Verified input and output classifiers required")
    }
    fun report(reasons: List<String>) = "Geverna LI.4 — read-only initialization preflight\n" +
        reasons.joinToString("\n") { "BLOCK: $it" } +
        "\nInitialization: NOT RUN\nGeneration: BLOCKED\nNo external session created."
}
