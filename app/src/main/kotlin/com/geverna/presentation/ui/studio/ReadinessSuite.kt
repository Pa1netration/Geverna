package com.geverna.presentation.ui.studio

import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

internal data class ReadinessStep(val name: String, val status: String, val detail: String)

internal object ReadinessSuite {
    val names = listOf("Native bridge", "MNN core", "Tensor execution", "Diffusion linkage", "Diffusion lifecycle", "Synthetic integrity", "Tokenizer", "Package audit fixture", "Serialized initialization", "Serialized inference")
    fun classification(steps: List<ReadinessStep>): String = when {
        steps.any { it.status == "FAIL" } -> "Failed"
        steps.any { it.status == "STOPPED" } -> "Stopped — resource guard"
        steps.size == names.size && steps.map { it.name } == names && steps.all { it.status == "PASS" } -> "Basic runtime checks passed"
        else -> "Not fully verified"
    }
    fun auditFixture(): String {
        fun fixture(corrupt: Boolean): ByteArray {
            val roles = listOf("config", "tokenizer", "text_encoder", "denoiser", "vae_decoder")
            val payload = byteArrayOf(1, 2, 3)
            val hash = MessageDigest.getInstance("SHA-256").digest(payload).joinToString("") { "%02x".format(it.toInt() and 255) }
            val manifest = "GEVERNA-MODEL-PACKAGE\t1\tMNN\t3.6.1\n" + roles.joinToString("\n") { "$it\t$it.bin\t3\t$hash" }
            val bytes = ByteArrayOutputStream()
            ZipOutputStream(bytes).use { zip ->
                fun entry(name: String, data: ByteArray) {
                    zip.putNextEntry(ZipEntry(name)); zip.write(data); zip.closeEntry()
                }
                entry("manifest.tsv", manifest.toByteArray(Charsets.UTF_8))
                roles.forEachIndexed { index, role -> entry("$role.bin", if (corrupt && index == 0) byteArrayOf(1, 2, 4) else payload) }
            }
            return bytes.toByteArray()
        }
        val good = ModelPackageAudit.audit(fixture(false).inputStream())
        check(good.files == 5 && good.payloadBytes == 15L)
        val rejected = try { ModelPackageAudit.audit(fixture(true).inputStream()); false } catch (_: IllegalArgumentException) { true }
        check(rejected) { "Corrupt fixture accepted" }
        return "PASS: synthetic package accepted and corrupt checksum rejected; no model installed"
    }
    fun report(steps: List<ReadinessStep>, cancelled: Boolean): String = buildString {
        appendLine("Geverna 1.6.2 / C3.4.4 — Basic runtime diagnostics")
        appendLine("Status: ${if (cancelled) "Cancelled" else classification(steps)}")
        appendLine("Completed: ${steps.size}/${names.size}")
        steps.forEach { appendLine("${it.status}: ${it.name}\n${it.detail}") }
        appendLine("External image model, provenance, license, diffusion inference, GPU/NPU and content safety: Not validated")
        appendLine("Generate locally: Disabled")
        appendLine("Heap deltas are snapshots, not peak memory or leak measurements.")
    }
}
