package com.geverna.util

import java.io.InputStream
import java.io.OutputStream
import java.io.IOException

internal fun copyBoundedMedia(input: InputStream, output: OutputStream, limit: Long): Long {
    require(limit >= 0)
    val buffer = ByteArray(8192)
    var total = 0L
    while (true) {
        val count = input.read(buffer)
        if (count < 0) break
        if (count == 0) continue
        if (count.toLong() > limit - total) throw IOException("Attachment exceeds size limit")
        output.write(buffer, 0, count)
        total += count
    }
    return total
}
