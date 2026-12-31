package com.geverna.util

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class BoundedMediaCopyTest {
    @Test fun exactLimit() {
        val bytes = byteArrayOf(1, 2, 3)
        val output = ByteArrayOutputStream()
        assertEquals(3L, copyBoundedMedia(ByteArrayInputStream(bytes), output, 3))
        assertArrayEquals(bytes, output.toByteArray())
    }
    @Test(expected = IOException::class) fun overLimit() {
        copyBoundedMedia(ByteArrayInputStream(ByteArray(4)), ByteArrayOutputStream(), 3)
    }
}
