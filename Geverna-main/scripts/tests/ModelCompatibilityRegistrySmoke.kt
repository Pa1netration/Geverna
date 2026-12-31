package com.geverna.presentation.ui.studio

import java.io.File

fun main(args: Array<String>) {
    val audit = File(args.single()).inputStream().use { ModelPackageAudit.audit(it) }
    val registry = ModelCompatibilityRegistry
    val digest = registry.fingerprint(audit.entries)
    val gib = 1073741824L
    var count = 0
    fun verify(value: Boolean) { check(value) { "Check ${count + 1} failed" }; count++ }
    verify(digest.matches(Regex("[0-9a-f]{64}")))
    verify(digest == registry.fingerprint(audit.entries.reversed()))
    verify(digest != registry.fingerprint(audit.entries.mapIndexed { i, entry -> if (i == 0) entry.copy(hash = "0".repeat(64)) else entry }))
    verify(digest != registry.fingerprint(audit.entries.mapIndexed { i, entry -> if (i == 0) entry.copy(name = "changed.bin") else entry }))
    verify(digest != registry.fingerprint(audit.entries.mapIndexed { i, entry -> if (i == 0) entry.copy(size = entry.size + 1) else entry }))
    verify(registry.reviewedModels.isEmpty())
    val unknown = registry.assess(audit, 4*gib, 40*gib, true, false, 0)
    verify(unknown.model == null && unknown.resourceOk == null && unknown.runtimeMetadataMatches == null)
    verify(registry.report(unknown).contains("Registry match: Not reviewed"))
    verify(registry.report(unknown).contains("Generate locally: Disabled"))
    // Test-only metadata; does not register or authorize any model in the APK.
    val entry = ModelCompatibilityRegistry.ReviewedModel(digest, "test-only", "test-only", "fixture", "test-only", "arm64-v8a", "MNN 3.6.1", 2*gib, 2*gib)
    fun assess(ram: Long = 4*gib, storage: Long = 40*gib, abi: Boolean = true, low: Boolean = false, thermal: Int? = 0, catalog: List<ModelCompatibilityRegistry.ReviewedModel> = listOf(entry)) = registry.assess(audit, ram, storage, abi, low, thermal, catalog)
    verify(assess().model == entry)
    verify(assess().resourceOk == true && assess().runtimeMetadataMatches == true)
    verify(assess(ram = gib).resourceOk == false)
    verify(assess(storage = gib).resourceOk == false)
    verify(assess(abi = false).resourceOk == false)
    verify(assess(low = true).resourceOk == false)
    verify(assess(thermal = 3).resourceOk == false)
    verify(assess(thermal = null).resourceOk == false)
    verify(assess(catalog = listOf(entry.copy(runtime = "other"))).runtimeMetadataMatches == false)
    verify(assess(catalog = listOf(entry, entry)).model == null)
    verify(assess(catalog = listOf(entry.copy(fingerprint = "f".repeat(64)))).model == null)
    verify(assess(catalog = listOf(entry.copy(minimumFreeStorage = 0))).resourceOk == false)
    verify(registry.report(assess()).contains("Native model format and actual memory requirements: Not validated"))
    println("PASS: $count model compatibility checks")
}
