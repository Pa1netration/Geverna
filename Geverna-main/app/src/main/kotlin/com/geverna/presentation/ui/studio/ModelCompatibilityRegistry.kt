package com.geverna.presentation.ui.studio

import java.security.MessageDigest

/** Offline reviewed catalog. An envelope's self-declared metadata never establishes trust. */
internal object ModelCompatibilityRegistry {
    data class ReviewedModel(
        val fingerprint: String,
        val id: String,
        val publisher: String,
        val sourceRevision: String,
        val license: String,
        val architecture: String,
        val runtime: String,
        val minimumAvailableRam: Long,
        val minimumFreeStorage: Long,
        // Must be set only by independent review of the exact MNN SD 1.5 layout and native loading.
        val nativeInitializationReviewed: Boolean = false,
    )
    data class Assessment(
        val fingerprint: String,
        val model: ReviewedModel?,
        val abiOk: Boolean,
        val resourceOk: Boolean?,
        val runtimeMetadataMatches: Boolean?,
    )
    // Deliberately empty until a real model's publisher, revision, license and exact
    // component digests are independently reviewed. Never populate from imported files.
    val reviewedModels: List<ReviewedModel> = emptyList()

    fun fingerprint(entries: List<ModelPackageAudit.Entry>): String {
        val canonical = "GEVERNA-MODEL-PACKAGE\t1\tMNN\t3.6.1\n" +
            entries.sortedBy { it.name }.joinToString("\n") { "${it.role}\t${it.name}\t${it.size}\t${it.hash}" }
        return MessageDigest.getInstance("SHA-256").digest(canonical.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 255) }
    }

    fun assess(
        audit: ModelPackageAudit.Result,
        availableRam: Long,
        freeStorage: Long,
        arm64Process: Boolean,
        lowMemory: Boolean,
        thermalStatus: Int?,
        catalog: List<ReviewedModel> = reviewedModels,
    ): Assessment {
        val digest = fingerprint(audit.entries)
        val record = catalog.singleOrNull { it.fingerprint == digest }
        val resources = record?.let {
            arm64Process && !lowMemory && thermalStatus != null && thermalStatus in 0..2 &&
                it.minimumAvailableRam > 0 && it.minimumFreeStorage >= audit.payloadBytes &&
                availableRam >= it.minimumAvailableRam && freeStorage >= it.minimumFreeStorage
        }
        return Assessment(digest, record, arm64Process, resources,
            record?.let { it.architecture == "arm64-v8a" && it.runtime == "MNN 3.6.1" })
    }

    fun report(result: Assessment): String = buildString {
        appendLine("Component fingerprint: ${result.fingerprint}")
        val model = result.model
        appendLine(if (model == null) "Registry match: Not reviewed" else "Registry match: ${model.id}")
        appendLine("Publisher: ${model?.publisher ?: "Unverified"}")
        appendLine("Source revision: ${model?.sourceRevision ?: "Unverified"}")
        appendLine("Reviewed license metadata: ${model?.license ?: "Unverified"}")
        appendLine("ARM64 process: ${if (result.abiOk) "Available" else "Unsupported"}")
        appendLine("Declared architecture/runtime match: ${result.runtimeMetadataMatches?.let { if (it) "Yes" else "No" } ?: "Unknown"}")
        appendLine("Reviewed resource budget: ${result.resourceOk?.let { if (it) "Meets declared budget" else "Not met" } ?: "Unknown"}")
        appendLine("Native model format and actual memory requirements: Not validated")
        appendLine("Content safety: Not validated. Generate locally: Disabled")
    }
}
