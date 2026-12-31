package com.geverna.presentation.ui.studio

import java.io.File
import java.nio.file.Files
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import java.io.ByteArrayOutputStream

fun main(args: Array<String>) {
    val valid = File(args[0]).readBytes()
    val corrupt = File(args[1]).readBytes()
    val audit = ModelPackageAudit.audit(valid.inputStream())
    val fingerprint = ModelCompatibilityRegistry.fingerprint(audit.entries)
    val loader = ControlledModelLoading
    val gib = 1073741824L
    var count = 0
    fun verify(value: Boolean) { check(value) { "Check ${count + 1} failed" }; count++ }
    fun rejects(action: () -> Unit) = verify(runCatching(action).isFailure)
    verify(loader.resourceGuard(gib, loader.MIN_STORAGE, true, false, 0))
    verify(!loader.resourceGuard(gib - 1, loader.MIN_STORAGE, true, false, 0))
    verify(!loader.resourceGuard(gib, loader.MIN_STORAGE - 1, true, false, 0))
    verify(!loader.resourceGuard(gib, loader.MIN_STORAGE, false, false, 0))
    verify(!loader.resourceGuard(gib, loader.MIN_STORAGE, true, true, 0))
    verify(loader.resourceGuard(gib, loader.MIN_STORAGE, true, false, 2))
    verify(!loader.resourceGuard(gib, loader.MIN_STORAGE, true, false, 3))
    verify(!loader.resourceGuard(gib, loader.MIN_STORAGE, true, false, null))
    verify(!loader.resourceGuard(gib, loader.MIN_STORAGE, true, false, -1))
    verify(loader.revalidate(valid.inputStream(), fingerprint) == audit)
    rejects { loader.revalidate(corrupt.inputStream(), fingerprint) }
    rejects { loader.revalidate(valid.inputStream(), "f".repeat(64)) }
    rejects { loader.revalidate(valid.inputStream(), "invalid") }
    rejects { loader.revalidate(valid.inputStream(), fingerprint) { error("Cancelled") } }
    // A different, internally consistent package must not pass revalidation.
    val parts = linkedMapOf<String, ByteArray>()
    ZipInputStream(valid.inputStream()).use { zip ->
        while (true) { val e = zip.nextEntry ?: break; parts[e.name] = zip.readBytes() }
    }
    val target = audit.entries.first()
    val replacement = byteArrayOf(7, 8, 9)
    val replacementHash = MessageDigest.getInstance("SHA-256").digest(replacement).joinToString("") { "%02x".format(it.toInt() and 255) }
    parts[target.name] = replacement
    val oldRow = "${target.role}\t${target.name}\t${target.size}\t${target.hash}"
    val newRow = "${target.role}\t${target.name}\t${replacement.size}\t$replacementHash"
    parts["manifest.tsv"] = checkNotNull(parts["manifest.tsv"]).toString(Charsets.UTF_8).replace(oldRow, newRow).toByteArray()
    val different = ByteArrayOutputStream().also { bytes -> ZipOutputStream(bytes).use { zip ->
        parts.forEach { (name, body) -> zip.putNextEntry(ZipEntry(name)); zip.write(body); zip.closeEntry() }
    } }.toByteArray()
    verify(ModelCompatibilityRegistry.fingerprint(ModelPackageAudit.audit(different.inputStream()).entries) != fingerprint)
    rejects { loader.revalidate(different.inputStream(), fingerprint) }
    val assessment = ModelCompatibilityRegistry.assess(audit, 4*gib, 40*gib, true, false, 0)
    verify(loader.externalDecision(assessment).contains("not in the reviewed registry"))
    val record = ModelCompatibilityRegistry.ReviewedModel(fingerprint, "test-only", "test-only", "fixture", "test-only", "arm64-v8a", "MNN 3.6.1", gib, gib)
    val reviewed = ModelCompatibilityRegistry.assess(audit, 4*gib, 40*gib, true, false, 0, listOf(record))
    verify(loader.externalDecision(reviewed).startsWith("BLOCKED: external native format"))
    verify(loader.externalDecision(reviewed.copy(resourceOk = false)).contains("resource budget"))
    verify(loader.externalDecision(reviewed.copy(runtimeMetadataMatches = false)).contains("runtime metadata mismatch"))
    val dir = Files.createTempDirectory("geverna-staging-test").toFile()
    try {
        fun empty() = dir.listFiles()?.isEmpty() == true
        verify(loader.stageFixedGraph(dir) { file -> file.writeBytes(byteArrayOf(1,2,3)); 3 } == 3)
        verify(empty())
        rejects { loader.stageFixedGraph(dir) { file -> file.writeText("test"); error("native failure") } }
        verify(empty())
        rejects { loader.stageFixedGraph(dir) { file -> file.writeText("test"); 0 } }
        verify(empty())
        rejects { loader.stageFixedGraph(dir) { file -> file.writeText("test"); 3 } }
        verify(empty())
        rejects { loader.stageFixedGraph(dir) { file -> file.writeBytes(ByteArray(65537)); 65537 } }
        verify(empty())
        var step = 0
        rejects { loader.stageFixedGraph(dir, { if (++step == 3) error("Cancelled after native call") }) { file -> file.writeText("test"); 4 } }
        verify(empty())
        rejects { loader.stageFixedGraph(dir, { error("Cancelled before staging") }) { error("Not reached") } }
        verify(empty())
        // An undeletable/nonempty directory replacing the test file must not return PASS.
        rejects { loader.stageFixedGraph(dir) { file -> check(file.delete()); check(file.mkdir()); File(file,"child").writeText("x"); 1 } }
    } finally { dir.deleteRecursively() }
    println("PASS: $count controlled loading checks (native action simulated)")
}
