package com.geverna.presentation.ui.studio

import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

fun main() {
    val root = Files.createTempDirectory("diffusion-store-test").toFile()
    var count = 0
    fun test(ok: Boolean) { check(ok) { "Check ${count + 1} failed" }; count++ }
    val roles = listOf("config", "tokenizer", "text_encoder", "denoiser", "vae_decoder")
    val hash = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
    fun fixture(modified: Boolean = false, traversal: Boolean = false): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            val manifest = "GEVERNA-MODEL-PACKAGE\t1\tMNN\t3.6.1\n" + roles.joinToString("\n", postfix = "\n") {
                "$it\t${if (traversal && it == "config") "../bad" else "$it.bin"}\t3\t$hash"
            }
            zip.putNextEntry(ZipEntry("manifest.tsv")); zip.write(manifest.toByteArray()); zip.closeEntry()
            roles.forEach {
                zip.putNextEntry(ZipEntry("$it.bin")); zip.write((if (modified && it == "config") "abd" else "abc").toByteArray()); zip.closeEntry()
            }
        }
        return out.toByteArray()
    }
    try {
        val store = DiffusionPackageStore(root)
        test(!store.hasArchive())
        test(runCatching { store.importArchive(fixture(modified = true).inputStream()) {} }.isFailure)
        test(!store.hasArchive() && root.list()?.isEmpty() == true)
        test(runCatching { store.importArchive(fixture(traversal = true).inputStream()) {} }.isFailure)
        test(runCatching { store.importArchive(fixture().inputStream()) { error("cancelled") } }.isFailure)
        test(!store.hasArchive() && root.list()?.isEmpty() == true)
        val result = store.importArchive(fixture().inputStream()) {}
        test(result.files == 5 && result.payloadBytes == 15L)
        test(store.hasArchive() && DiffusionPackageStore(root).hasArchive())
        test(root.list()?.toList() == listOf("quarantine.zip"))
        test(runCatching { store.importArchive(fixture().inputStream()) {} }.isFailure)
        var invoked = false
        test(runCatching { store.initializeReviewed({ DiffusionPackageStore.Resources(Long.MAX_VALUE, Long.MAX_VALUE, true, false, 0) }, {}) { invoked = true } }.isFailure)
        test(!invoked && store.hasArchive())
        val extract = File(root, "unused").apply { mkdir() }
        test(runCatching { ModelPackageAudit.extractReviewed(fixture().inputStream(), extract, ModelCompatibilityRegistry.fingerprint(result.entries)) {} }.isFailure)
        test(extract.list()?.isEmpty() == true)
        extract.delete()
        store.remove()
        test(!store.hasArchive() && root.list()?.isEmpty() == true)
        test(!ContentSafetyReadiness.generationEnabled)
        println("PASS: $count diffusion storage and fail-closed checks")
    } finally { root.deleteRecursively() }
}
