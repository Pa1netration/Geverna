package com.geverna.util

import java.io.InputStream

/** Read at most limit + 1 bytes, rejecting oversized data instead of silently truncating it. */
internal fun InputStream.readBoundedBytes(limit: Int): ByteArray {
    require(limit in 0 until Int.MAX_VALUE)
    val buffer = ByteArray(limit + 1)
    try {
        var count = 0
        while (count < buffer.size) {
            val read = read(buffer, count, buffer.size - count)
            if (read < 0) break
            if (read == 0) {
                val byte = read()
                if (byte < 0) break
                buffer[count++] = byte.toByte()
            } else {
                count += read
            }
        }
        require(count <= limit) { "Input exceeds the size limit." }
        return buffer.copyOf(count)
    } finally {
        buffer.fill(0)
    }
}
