package com.geverna.presentation.ui.studio

import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

fun main() {
    val roles = listOf("config", "tokenizer", "text_encoder", "denoiser", "vae_decoder")
    val hash = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
    val rows = roles.map { "$it\t$it.bin\t3\t$hash" }
    val header = "GEVERNA-MODEL-PACKAGE\t1\tMNN\t3.6.1"
    val files = roles.map { "$it.bin" to "abc" }
    fun pack(manifest: String, contents: List<Pair<String,String>> = files, first: Boolean = true): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            val all = if (first) listOf("manifest.tsv" to manifest) + contents else contents + ("manifest.tsv" to manifest)
            all.forEach { (name, body) ->
                zip.putNextEntry(ZipEntry(name)); zip.write(body.toByteArray()); zip.closeEntry()
            }
        }
        return out.toByteArray()
    }
    fun manifest(r: List<String> = rows, h: String = header) = (listOf(h) + r).joinToString("\n", postfix="\n")
    fun rejects(bytes: ByteArray) = check(runCatching { ModelPackageAudit.audit(bytes.inputStream()) }.isFailure)
    val good = pack(manifest())
    check(ModelPackageAudit.audit(good.inputStream()).let { it.files == 5 && it.payloadBytes == 15L && it.entries.size == 5 })
    rejects(pack(manifest(h="bad")))
    rejects(pack(manifest(rows.dropLast(1))))
    rejects(pack(manifest(rows + rows.first().replace("config.bin", "config2.bin"))))
    rejects(pack(manifest(rows.map { it.replace("tokenizer.bin", "../tokenizer.bin") })))
    rejects(pack(manifest(rows.map { it.replace(hash, "bad") })))
    rejects(pack(manifest(rows.map { it.replace("\t3\t", "\t4294967296\t") })))
    rejects(pack(manifest(), files.dropLast(1)))
    rejects(pack(manifest(), files + ("extra.bin" to "abc")))
    rejects(pack(manifest(), files.map { if (it.first == "config.bin") it.first to "abd" else it }))
    rejects(pack(manifest(), files.map { if (it.first == "config.bin") it.first to "ab" else it }))
    rejects(pack(manifest(), files.map { if (it.first == "config.bin") it.first to "abcd" else it }))
    rejects(pack(manifest(), first=false))
    rejects(pack("x".repeat(16385)))
    rejects(pack(manifest(rows.map { it.replace("tokenizer.bin", "CONFIG.bin") })))
    rejects(byteArrayOf(1,2,3))
    check(runCatching { ModelPackageAudit.audit(good.inputStream()) { error("cancelled") } }.isFailure)
    println("PASS: 17 package audit checks")
}
