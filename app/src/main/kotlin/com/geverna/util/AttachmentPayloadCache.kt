package com.geverna.util

object AttachmentPayloadCache {
    internal const val MAX_ENTRIES: Int = 32
    internal const val MAX_CHARS: Long = 8L * 1024 * 1024
    private val payloads = LinkedHashMap<String, FileUtils.EncodedImage>(16, 0.75f, true)
    private var chars = 0L
    fun get(filePath: String): FileUtils.EncodedImage? = synchronized(this) { payloads[filePath] }
    fun put(filePath: String, payload: FileUtils.EncodedImage) = synchronized(this) {
        remove(filePath)
        if (payload.base64Data.length.toLong() <= MAX_CHARS) {
            payloads[filePath] = payload
            chars += payload.base64Data.length
            while (payloads.size > MAX_ENTRIES || chars > MAX_CHARS) {
                remove(payloads.entries.first().key)
            }
        }
    }
    fun remove(filePath: String) { synchronized(this) {
        chars -= payloads.remove(filePath)?.base64Data?.length ?: 0
    } }
    internal fun clear() { synchronized(this) { payloads.clear(); chars = 0L } }
}
