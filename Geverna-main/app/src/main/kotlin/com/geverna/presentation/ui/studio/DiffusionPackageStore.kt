package com.geverna.presentation.ui.studio

import java.io.File
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.locks.ReentrantLock

/** Retains one audited ZIP in private storage. Import is quarantine, not model approval. */
internal class DiffusionPackageStore(private val root: File) {
    companion object {
        private val lock = ReentrantLock()
        private const val RESERVE = 64L * 1024 * 1024
        private const val MAX_ARCHIVE = ModelPackageAudit.MAX_PAYLOAD + 32L * 1024 * 1024
    }
    private val active get() = File(root, "quarantine.zip")
    fun hasArchive(): Boolean = active.isFile

    private inline fun <T> exclusive(action: () -> T): T {
        check(lock.tryLock()) { "Diffusion model store busy" }
        try { return action() } finally { lock.unlock() }
    }

    private fun prepare() {
        check(root.isDirectory || root.mkdirs()) { "Cannot create private diffusion directory" }
        root.listFiles()?.filter { it.name.startsWith("import-") || it.name.startsWith("init-") }?.forEach {
            check(it.deleteRecursively()) { "Cannot clean interrupted operation" }
        }
    }

    fun importArchive(input: InputStream, checkpoint: () -> Unit): ModelPackageAudit.Result = exclusive {
        prepare()
        check(!active.exists()) { "Remove the stored package before importing another" }
        val temp = File.createTempFile("import-", ".zip", root)
        try {
            input.use { source ->
                temp.outputStream().use { output ->
                    val buffer = ByteArray(65536)
                    var bytes = 0L
                    while (true) {
                        checkpoint()
                        val n = source.read(buffer)
                        if (n < 0) break
                        check(n > 0 && bytes + n <= MAX_ARCHIVE) { "Archive limit exceeded" }
                        check(root.usableSpace >= RESERVE + n) { "Insufficient private storage" }
                        output.write(buffer, 0, n)
                        bytes += n
                    }
                    output.fd.sync()
                }
            }
            val audit = temp.inputStream().buffered().use { ModelPackageAudit.audit(it, checkpoint) }
            checkpoint()
            Files.move(temp.toPath(), active.toPath(), StandardCopyOption.ATOMIC_MOVE)
            audit
        } finally { check(!temp.exists() || temp.delete()) { "Import cleanup failed" } }
    }

    fun remove() = exclusive {
        prepare()
        check(!active.exists() || active.delete()) { "Cannot remove stored archive" }
    }

    /** Initialization only: no inference or prompt interface. The catalog is compiled into the app. */
    fun initializeReviewed(
        snapshot: () -> Resources,
        checkpoint: () -> Unit,
        initialize: (File) -> Unit,
    ) = exclusive {
        prepare()
        check(hasArchive()) { "No stored diffusion package" }
        check(ModelCompatibilityRegistry.reviewedModels.any { it.nativeInitializationReviewed }) { "No native-reviewed model available" }
        val audit = active.inputStream().buffered().use { ModelPackageAudit.audit(it, checkpoint) }
        val fingerprint = ModelCompatibilityRegistry.fingerprint(audit.entries)
        fun guard() {
            checkpoint()
            val d = snapshot()
            val assessed = ModelCompatibilityRegistry.assess(audit, d.availableRam, d.freeStorage, d.arm64, d.lowMemory, d.thermal)
            check(assessed.model?.nativeInitializationReviewed == true && assessed.abiOk &&
                assessed.runtimeMetadataMatches == true && assessed.resourceOk == true) { "Model review or resource guard not met" }
        }
        guard()
        check(root.usableSpace >= audit.payloadBytes + RESERVE) { "Insufficient space for verified staging" }
        val stage = Files.createTempDirectory(root.toPath(), "init-").toFile()
        try {
            val verified = active.inputStream().buffered().use {
                ModelPackageAudit.extractReviewed(it, stage, fingerprint, checkpoint)
            }
            check(ModelCompatibilityRegistry.fingerprint(verified.entries) == fingerprint)
            guard()
            initialize(stage)
            checkpoint()
        } finally { check(stage.deleteRecursively()) { "Native staging cleanup failed" } }
    }

    data class Resources(val availableRam: Long, val freeStorage: Long, val arm64: Boolean, val lowMemory: Boolean, val thermal: Int?)
}
