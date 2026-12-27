package com.geverna.presentation.ui.studio

import java.io.File
import java.io.InputStream

/** Phase B separates external read-only revalidation from the fixed internal native probe. */
internal object ControlledModelLoading {
    const val MIN_RAM = 1073741824L
    const val MIN_STORAGE = 1048576L
    const val MAX_GRAPH_BYTES = 65536

    fun resourceGuard(availableRam: Long, freeStorage: Long, arm64Process: Boolean,
                      lowMemory: Boolean, thermalStatus: Int?): Boolean =
        arm64Process && !lowMemory && availableRam >= MIN_RAM && freeStorage >= MIN_STORAGE &&
            thermalStatus != null && thermalStatus in 0..2

    /** Re-open and hash every component. Never returns a native path or a loading token. */
    fun revalidate(input: InputStream, expectedFingerprint: String, checkpoint: () -> Unit = {}): ModelPackageAudit.Result {
        return input.use {
            require(expectedFingerprint.matches(Regex("[0-9a-f]{64}"))) { "Invalid previous fingerprint" }
            val audit = ModelPackageAudit.audit(it, checkpoint)
            checkpoint()
            require(ModelCompatibilityRegistry.fingerprint(audit.entries) == expectedFingerprint) { "Package fingerprint changed" }
            audit
        }
    }

    /** Even reviewed metadata alone cannot authorize native parsing in this preview. */
    fun externalDecision(assessment: ModelCompatibilityRegistry.Assessment): String = when {
        assessment.model == null -> "BLOCKED: package is not in the reviewed registry."
        !assessment.abiOk || assessment.runtimeMetadataMatches != true -> "BLOCKED: architecture or runtime metadata mismatch."
        assessment.resourceOk != true -> "BLOCKED: reviewed resource budget not met."
        else -> "BLOCKED: external native format and content safety are not validated."
    }

    /** Only for the internally generated arithmetic graph. No imported data is written here. */
    fun stageFixedGraph(cacheDir: File, checkpoint: () -> Unit = {}, action: (File) -> Int): Int {
        checkpoint()
        val file = File.createTempFile("geverna-fixed-graph-", ".mnn", cacheDir)
        try {
            checkpoint()
            val bytes = action(file)
            check(bytes in 1..MAX_GRAPH_BYTES && file.length() == bytes.toLong()) { "Invalid staged graph size" }
            checkpoint()
            return bytes
        } finally {
            check(file.delete() || !file.exists()) { "Temporary graph cleanup failed" }
        }
    }
}
