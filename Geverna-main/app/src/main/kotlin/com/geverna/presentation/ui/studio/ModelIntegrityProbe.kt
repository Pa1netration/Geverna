package com.geverna.presentation.ui.studio

import java.io.InputStream
import java.security.MessageDigest

/** Bounded synthetic integrity test. No external model files are opened. */
internal object ModelIntegrityProbe {
    private val fixture = "abc".toByteArray(Charsets.UTF_8)
    private const val digest = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
    internal fun verify(input: InputStream, expectedSize: Long, expectedHash: String): Boolean {
        if (expectedSize !in 1..65536 || !expectedHash.matches(Regex("[0-9a-f]{64}"))) return false
        val sha = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(4096)
        var total = 0L
        while (true) {
            val n = input.read(buffer)
            if (n == -1) break
            if (n <= 0) return false
            total += n
            if (total > expectedSize) return false
            sha.update(buffer, 0, n)
        }
        val actual = sha.digest().joinToString("") { "%02x".format(it.toInt() and 255) }
        return total == expectedSize && actual == expectedHash
    }
    fun run(): String {
        check(fixture.inputStream().use { verify(it, 3, digest) })
        check(!"abd".byteInputStream().use { verify(it, 3, digest) })
        check(!"ab".byteInputStream().use { verify(it, 3, digest) })
        check(!"abcd".byteInputStream().use { verify(it, 3, digest) })
        check(!fixture.inputStream().use { verify(it, 3, "invalid") })
        return "PASS: synthetic SHA-256 integrity checks (5/5). No real model or tokenizer validated."
    }
}
