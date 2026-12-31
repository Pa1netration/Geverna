package com.geverna.presentation.ui.studio

import java.io.File
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.zip.ZipInputStream
import java.util.concurrent.locks.ReentrantLock

/** Persistent private storage for the exact two classifier revisions from LI.6.1.
 * Installed is an integrity state, NOT a content-safety or generation approval. */
internal class PinnedSafetyModelStore(private val root: File) {
    internal data class Artifact(val bytes: Long, val sha256: String)
    companion object {
        internal val inventory = linkedMapOf(
            "text.onnx" to Artifact(141509564L, "156b2b60eb1606d4f3c25913bb4dfc234b0be9b7bb85f29365cf29729f3ce2aa"),
            "tokenizer.json" to Artifact(34363287L, "aebee76d0312011b0d73b08a255d4d11d25c83e9639324870c7b916ea102e13e"),
            "tokenizer_config.json" to Artifact(46578L, "134a11838e9e0701714a98f1c20ed00f345808906abbc4fc3f378aaf30c7a95f"),
            "special_tokens_map.json" to Artifact(1051L, "6e3204c5a4004719c185007a745d1940471a6fb02521cfa0a00306dbb6bc5903"),
            "config.json" to Artifact(2783L, "8a106ae47f17aad162a8748f42f97971bfb9aaaf8c5d41f2809832e6c58f7d26"),
            "image.onnx" to Artifact(13137569L, "8c28c49d9075f3ad15ebdc2961f02d5b3f99be944815b848b49c9f0e6f3fb689"),
        )
        val requiredBytes = inventory.values.sumOf { it.bytes }
        private val lock = ReentrantLock()
    }
    private val active get() = File(root, "active")

    fun hasPackage(): Boolean = active.exists()

    fun installed(): Boolean = active.isDirectory && active.list()?.toSet() == inventory.keys &&
        inventory.all { (name, item) -> File(active, name).let { it.isFile && it.length() == item.bytes } }

    private inline fun <T> exclusive(action: () -> T): T {
        check(lock.tryLock()) { "Safety model store is busy" }
        try { return action() } finally { lock.unlock() }
    }

    private fun prepareRoot() {
        check(root.isDirectory || root.mkdirs()) { "Cannot create private model directory" }
        // Interrupted installs cannot become active. Clean only our own staging paths.
        root.listFiles()?.filter { it.name.startsWith("stage-") }?.forEach {
            check(it.deleteRecursively()) { "Cannot remove interrupted install" }
        }
    }

    fun install(input: InputStream, checkpoint: () -> Unit) = exclusive {
        prepareRoot()
        check(!active.exists()) { "Remove the previous package before installing" }
        check(root.usableSpace >= requiredBytes + 64L * 1024 * 1024) { "Insufficient private storage" }
        val staging = Files.createTempDirectory(root.toPath(), "stage-").toFile()
        try {
            ZipInputStream(input.buffered()).use { zip ->
                val seen = mutableSetOf<String>()
                while (true) {
                    checkpoint()
                    val entry = zip.nextEntry ?: break
                    val spec = inventory[entry.name] ?: error("Unexpected model member")
                    check(!entry.isDirectory && seen.add(entry.name)) { "Duplicate or invalid member" }
                    val digest = MessageDigest.getInstance("SHA-256")
                    var count = 0L
                    File(staging, entry.name).outputStream().use { out ->
                        val buf = ByteArray(65536)
                        while (true) {
                            checkpoint()
                            val n = zip.read(buf)
                            if (n < 0) break
                            count += n
                            check(count <= spec.bytes) { "Oversized member" }
                            digest.update(buf, 0, n)
                            out.write(buf, 0, n)
                        }
                        out.fd.sync()
                    }
                    check(count == spec.bytes && hex(digest.digest()) == spec.sha256) { "Model integrity mismatch" }
                    zip.closeEntry()
                }
                check(seen == inventory.keys) { "Incomplete model package" }
            }
            checkpoint()
            // No copy fallback: either the complete directory is promoted or nothing is installed.
            Files.move(staging.toPath(), active.toPath(), StandardCopyOption.ATOMIC_MOVE)
            Unit
        } finally {
            if (staging.exists()) staging.deleteRecursively()
        }
    }

    fun remove() = exclusive {
        prepareRoot()
        check(active.deleteRecursively() || !active.exists()) { "Cannot remove package" }
        Unit
    }

    fun <T> withVerifiedModels(checkpoint: () -> Unit, action: (File) -> T): T = exclusive {
        prepareRoot()
        check(installed()) { "No complete installed package" }
        inventory.forEach { (name, spec) ->
            checkpoint()
            val digest = MessageDigest.getInstance("SHA-256")
            var count = 0L
            File(active, name).inputStream().buffered().use { input ->
                val buf = ByteArray(65536)
                while (true) {
                    checkpoint()
                    val n = input.read(buf)
                    if (n < 0) break
                    count += n
                    check(count <= spec.bytes)
                    digest.update(buf, 0, n)
                }
            }
            check(count == spec.bytes && hex(digest.digest()) == spec.sha256) { "Installed model integrity mismatch" }
        }
        checkpoint()
        action(active)
    }

    private fun hex(bytes: ByteArray) = bytes.joinToString("") { "%02x".format(it.toInt() and 255) }
}
