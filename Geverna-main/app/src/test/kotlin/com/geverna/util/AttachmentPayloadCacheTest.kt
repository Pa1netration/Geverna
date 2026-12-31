package com.geverna.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AttachmentPayloadCacheTest {

    @Test
    fun `cache evicts oldest entries when capacity is exceeded`() {
        AttachmentPayloadCache.clear()

        repeat(AttachmentPayloadCache.MAX_ENTRIES + 1) { index ->
            AttachmentPayloadCache.put(
                "file-$index",
                FileUtils.EncodedImage(
                    mimeType = "image/jpeg",
                    base64Data = "payload-$index"
                )
            )
        }

        assertNull(AttachmentPayloadCache.get("file-0"))
        assertEquals("payload-1", AttachmentPayloadCache.get("file-1")?.base64Data)
    }
    @Test
    fun `oversized payload is not cached`() {
        AttachmentPayloadCache.clear()
        AttachmentPayloadCache.put("large", FileUtils.EncodedImage("image/jpeg", "x".repeat(AttachmentPayloadCache.MAX_CHARS.toInt() + 1)))
        assertNull(AttachmentPayloadCache.get("large"))
    }

    @Test
    fun `cache evicts by payload size`() {
        AttachmentPayloadCache.clear()
        val payload = FileUtils.EncodedImage("image/jpeg", "x".repeat(AttachmentPayloadCache.MAX_CHARS.toInt() / 2 + 1))
        AttachmentPayloadCache.put("first", payload)
        AttachmentPayloadCache.put("second", payload)
        assertNull(AttachmentPayloadCache.get("first"))
        assertEquals(payload, AttachmentPayloadCache.get("second"))
    }
}
