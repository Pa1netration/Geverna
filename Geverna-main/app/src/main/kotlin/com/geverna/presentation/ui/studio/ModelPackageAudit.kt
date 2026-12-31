package com.geverna.presentation.ui.studio

import java.io.InputStream
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipInputStream

/** Read-only audit of a Geverna package envelope. Never loads native model code. */
internal object ModelPackageAudit {
    const val MAX_PAYLOAD = 4L * 1024 * 1024 * 1024
    private const val MANIFEST_LIMIT = 16384
    private val roles = setOf("config", "tokenizer", "text_encoder", "denoiser", "vae_decoder")
    private val namePattern = Regex("[A-Za-z0-9][A-Za-z0-9_.-]{0,95}")
    private val hashPattern = Regex("[0-9a-f]{64}")
    data class Entry(val role: String, val name: String, val size: Long, val hash: String)
    data class Result(val files: Int, val payloadBytes: Long, val entries: List<Entry>)

    private fun parse(text: String): List<Entry> {
        val lines = text.removeSuffix("\n").split('\n').map { it.removeSuffix("\r") }
        require(lines.firstOrNull() == "GEVERNA-MODEL-PACKAGE\t1\tMNN\t3.6.1") { "Unsupported manifest header" }
        require(lines.size in 6..33) { "Invalid component count" }
        val entries = lines.drop(1).map { line ->
            val fields = line.split('\t')
            require(fields.size == 4) { "Invalid manifest row" }
            val (role, name, sizeText, hash) = fields
            require(role in roles || role == "auxiliary") { "Unknown component role" }
            require(namePattern.matches(name) && name != "manifest.tsv" && !name.contains("..")) { "Unsafe component name" }
            val size = sizeText.toLongOrNull() ?: error("Invalid component size")
            require(size in 1..MAX_PAYLOAD && hashPattern.matches(hash)) { "Invalid size or digest" }
            Entry(role, name, size, hash)
        }
        require(entries.map { it.name.lowercase(java.util.Locale.ROOT) }.distinct().size == entries.size) { "Duplicate component name" }
        require(roles.all { role -> entries.count { it.role == role } == 1 }) { "Missing or duplicate required component" }
        require(entries.sumOf { it.size } <= MAX_PAYLOAD) { "Package exceeds payload limit" }
        return entries
    }

    fun audit(input: InputStream, checkpoint: () -> Unit = {}): Result = scan(input, null, null, checkpoint)

    /** Only a catalog-reviewed exact fingerprint may be extracted for native initialization. */
    fun extractReviewed(input: InputStream, destination: File, fingerprint: String, checkpoint: () -> Unit): Result {
        require(ModelCompatibilityRegistry.reviewedModels.any { it.fingerprint == fingerprint && it.nativeInitializationReviewed }) {
            "Native initialization review required"
        }
        require(destination.isDirectory && destination.list()?.isEmpty() == true) { "Private staging directory must be empty" }
        return scan(input, destination, fingerprint, checkpoint)
    }

    private fun scan(input: InputStream, destination: File?, fingerprint: String?, checkpoint: () -> Unit): Result = ZipInputStream(input).use { zip ->
        checkpoint()
        val first = zip.nextEntry ?: error("Empty package")
        require(first.name == "manifest.tsv" && !first.isDirectory) { "Manifest must be first" }
        val raw = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(65536)
        while (true) {
            checkpoint()
            val n = zip.read(buffer, 0, minOf(buffer.size, MANIFEST_LIMIT + 1 - raw.size()))
            if (n == -1) break
            require(n > 0 && raw.size() + n <= MANIFEST_LIMIT) { "Manifest exceeds limit" }
            raw.write(buffer, 0, n)
        }
        val text = Charsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(raw.toByteArray())).toString()
        val entries = parse(text)
        if (destination != null) {
            require(fingerprint == ModelCompatibilityRegistry.fingerprint(entries)) { "Reviewed manifest mismatch" }
        }
        val pending = entries.associateBy { it.name }.toMutableMap()
        var bytes = 0L
        while (true) {
            checkpoint()
            val item = zip.nextEntry ?: break
            require(!item.isDirectory) { "Unexpected directory" }
            val expected = pending.remove(item.name) ?: error("Unexpected or duplicate entry")
            val sha = MessageDigest.getInstance("SHA-256")
            var count = 0L
            val output = destination?.let { File(it, expected.name).outputStream() }
            try {
                while (true) {
                    checkpoint()
                    val n = zip.read(buffer, 0, minOf(buffer.size.toLong(), expected.size - count + 1).toInt())
                    if (n == -1) break
                    require(n > 0 && count + n <= expected.size) { "Component exceeds declared size" }
                    sha.update(buffer, 0, n)
                    output?.write(buffer, 0, n)
                    count += n
                }
                output?.fd?.sync()
            } finally { output?.close() }
            require(count == expected.size) { "Component size mismatch" }
            val actual = sha.digest().joinToString("") { "%02x".format(it.toInt() and 255) }
            require(actual == expected.hash) { "Component SHA-256 mismatch" }
            bytes += count
        }
        require(pending.isEmpty()) { "Missing component files" }
        Result(entries.size, bytes, entries.toList())
    }
}
