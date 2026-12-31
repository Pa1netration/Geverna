package com.geverna.util

import java.io.ByteArrayInputStream
import java.io.InputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class BoundedInputTest {
    @Test fun acceptsEmptyAndExactLimit() {
        assertArrayEquals(byteArrayOf(), ByteArrayInputStream(byteArrayOf()).readBoundedBytes(0))
        assertArrayEquals(byteArrayOf(1, 2), ByteArrayInputStream(byteArrayOf(1, 2)).readBoundedBytes(2))
    }

    @Test fun oversizedInputReadsOnlyOneExtraByte() {
        val stream = ByteArrayInputStream(ByteArray(100))
        assertThrows(IllegalArgumentException::class.java) { stream.readBoundedBytes(4) }
        assertEquals(95, stream.available())
    }

    @Test fun handlesShortAndZeroLengthReads() {
        val stream = object : InputStream() {
            private val source = ByteArrayInputStream(byteArrayOf(10, 20, 30))
            override fun read(): Int = source.read()
            override fun read(b: ByteArray, off: Int, len: Int): Int = 0
        }
        assertArrayEquals(byteArrayOf(10, 20, 30), stream.readBoundedBytes(3))
    }
}
