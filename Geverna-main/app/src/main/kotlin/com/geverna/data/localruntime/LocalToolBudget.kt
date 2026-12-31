package com.geverna.data.localruntime

/** Conservative UTF-8 byte budget, not a tokenizer. Full tool evidence is emitted separately. */
fun boundedLocalToolResult(text: String, contextTokens: Int): String {
    val limit = (contextTokens.coerceIn(128, 4096) * 2)
    val marker = "\n[Tool result truncated to fit local context; remaining data unavailable to model.]"
    val bytes = text.toByteArray(Charsets.UTF_8)
    if (bytes.size <= limit) return text
    val available = limit - marker.toByteArray(Charsets.UTF_8).size
    var end = available
    // Exclude an incomplete code point rather than introducing a replacement character.
    while (end > 0 && (bytes[end].toInt() and 0xc0) == 0x80) end--
    return bytes.copyOfRange(0, end).toString(Charsets.UTF_8) + marker
}
