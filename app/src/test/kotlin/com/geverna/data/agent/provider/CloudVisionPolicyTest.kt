package com.geverna.data.agent.provider

import com.geverna.data.database.entity.PlatformV2
import com.geverna.data.model.ClientType
import org.junit.Assert.*
import org.junit.Test

class CloudVisionPolicyTest {
    private fun profile(model: String, type: ClientType = ClientType.GROQ, url: String = "https://api.groq.com/openai/v1/") =
        PlatformV2(name = "Test", compatibleType = type, apiUrl = url, model = model)

    @Test fun groqTextOnlyRejectsImagesButNotText() {
        val p = profile("openai/gpt-oss-120b")
        assertNotNull(cloudVisionBlockReason(p, true))
        assertNull(cloudVisionBlockReason(p, false))
    }
    @Test fun cloudflareTextOnlyRejectsImages() {
        val p = profile("@cf/meta/llama-3.3-70b-instruct-sd", ClientType.OPENAI, "https://api.cloudflare.com/client/v4/accounts/example/ai/v1/")
        assertEquals(CloudVisionCapability.TEXT_ONLY, cloudVisionCapability(p))
        assertNotNull(cloudVisionBlockReason(p, true))
    }
    @Test fun visionAndUnknownRetainExistingRouting() {
        assertEquals(CloudVisionCapability.VISION, cloudVisionCapability(profile("qwen/qwen3.6-27b")))
        assertNull(cloudVisionBlockReason(profile("qwen/qwen3.6-27b"), true))
        assertEquals(CloudVisionCapability.UNKNOWN, cloudVisionCapability(profile("custom-model", ClientType.CUSTOM)))
        assertNull(cloudVisionBlockReason(profile("custom-model", ClientType.CUSTOM), true))
    }
    @Test fun cloudflareVisionRemainsAvailable() {
        val p = profile("@cf/meta/llama-3.2-11b-vision-instruct", ClientType.OPENAI, "https://api.cloudflare.com/client/v4/accounts/example/ai/v1/")
        assertEquals(CloudVisionCapability.VISION, cloudVisionCapability(p))
        assertNull(cloudVisionBlockReason(p, true))
    }
}
