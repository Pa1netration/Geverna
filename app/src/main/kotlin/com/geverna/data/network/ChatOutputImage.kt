package com.geverna.data.network

import java.io.File
import java.net.URI
import java.security.MessageDigest
import java.util.Base64

/** Output images are references, not arbitrary file paths or executable markup. */
internal const val OUTPUT_IMAGE_MAX_BYTES = 8 * 1024 * 1024
private const val OUTPUT_CACHE_MAX_BYTES = 64L * 1024 * 1024
private val imageRef = Regex("geverna-image://[a-f0-9]{64}")
private val dataPrefix = Regex("^data:image/(png|jpeg|jpg|gif|webp|bmp|avif);base64,", RegexOption.IGNORE_CASE)
private val imageLine = Regex("""^!\[([^\]\r\n]{0,120})\]\(([^\s()]+)\)$""")

internal data class ChatOutputImage(val label: String, val reference: String)
internal fun isStoredImageReference(value: String): Boolean = imageRef.matches(value)
internal fun safeRemoteImageReference(value: String): Boolean = runCatching {
    if (value.length !in 9..8192 || value.any { it.isISOControl() || it.isWhitespace() || it in "()<>\\" }) return false
    val uri = URI(value)
    uri.scheme.equals("https", true) && uri.host != null && uri.userInfo == null && uri.fragment == null && uri.port in setOf(-1, 443)
}.getOrDefault(false)
internal fun parseChatOutputImage(line: String): ChatOutputImage? {
    val match = imageLine.matchEntire(line.trim()) ?: return null
    val ref = match.groupValues[2]
    if (!isStoredImageReference(ref) && !safeRemoteImageReference(ref)) return null
    return ChatOutputImage(match.groupValues[1].ifBlank { "Image" }, ref)
}
internal fun hasChatOutputImage(text: String): Boolean = text.lineSequence().any { parseChatOutputImage(it) != null }
internal fun stripChatOutputImages(text: String): String = text.lineSequence().joinToString("\n") {
    if (parseChatOutputImage(it) != null) "[Image displayed in chat]" else it
}

internal fun isRasterImage(bytes: ByteArray): Boolean {
    fun at(offset: Int, vararg values: Int): Boolean = offset + values.size <= bytes.size && values.indices.all { (bytes[offset + it].toInt() and 255) == values[it] }
    fun ascii(offset: Int, value: String): Boolean = at(offset, *value.map(Char::code).toIntArray())
    return at(0, 137, 80, 78, 71, 13, 10, 26, 10) || at(0, 255, 216, 255) || ascii(0, "GIF87a") || ascii(0, "GIF89a") || (ascii(0, "RIFF") && ascii(8, "WEBP")) || ascii(0, "BM") || (ascii(4, "ftyp") && (ascii(8, "avif") || ascii(8, "avis")))
}

/** Bounded app-private cache, content-addressed; history stores small references only. */
class ChatOutputImageStore(private val directory: File) {
    @Synchronized
    internal fun accept(value: String): String? {
        if (safeRemoteImageReference(value)) return value
        val prefix = dataPrefix.find(value) ?: return null
        val payload = value.substring(prefix.range.last + 1)
        if (payload.length > (OUTPUT_IMAGE_MAX_BYTES / 3 + 1) * 4 || payload.isEmpty()) return null
        val bytes = try { Base64.getDecoder().decode(payload) } catch (_: IllegalArgumentException) { return null }
        if (bytes.size > OUTPUT_IMAGE_MAX_BYTES || !isRasterImage(bytes)) return null
        val hash = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        return runCatching {
            check(directory.isDirectory || directory.mkdirs())
            val target = File(directory, hash)
            if (!target.isFile) {
                val temp = File.createTempFile("output-", ".tmp", directory)
                try { temp.writeBytes(bytes); check(temp.renameTo(target)) } finally { temp.delete() }
            }
            target.setLastModified(System.currentTimeMillis())
            val files = directory.listFiles().orEmpty().filter { it.isFile && it.name.matches(Regex("[a-f0-9]{64}")) }.sortedBy { it.lastModified() }
            var total = files.sumOf { it.length() }
            for (file in files) {
                if (total <= OUTPUT_CACHE_MAX_BYTES) break
                if (file != target) { val size = file.length(); if (file.delete()) total -= size }
            }
            "geverna-image://$hash"
        }.getOrNull()
    }

    internal fun read(reference: String): ByteArray? {
        if (!isStoredImageReference(reference)) return null
        val file = File(directory, reference.substringAfter("://"))
        if (!file.isFile || file.length() !in 1L..OUTPUT_IMAGE_MAX_BYTES.toLong()) return null
        return runCatching { file.readBytes().takeIf { it.size <= OUTPUT_IMAGE_MAX_BYTES && isRasterImage(it) } }.getOrNull()
    }
}
