package com.geverna.data.agent.provider

import com.geverna.data.database.entity.PlatformV2
import com.geverna.data.model.ClientType
import org.junit.Assert.*
import org.junit.Test

class CloudVisionPolicyTest {
    private fun profile(model: String, type: ClientType = ClientType.GROQ, url: String = "https://api.groq.com/openai/v1/") =
        PlatformV2(name = "Test", compatibleType = type, apiUrl = url, model = model)

    @Test fun deepSeekFlashAndProCapabilities() {
        val flash = profile("deepseek-flash", ClientType.CUSTOM, "https://api.deepseek.com/")
        val pro = flash.copy(model = "deepseek-v4-pro")
        assertEquals(CloudVisionCapability.VISION, cloudVisionCapability(flash))
        assertNull(cloudVisionBlockReason(flash, true))
        assertNotNull(cloudVisionBlockReason(pro, true))
        assertNull(cloudVisionBlockReason(pro, false))
        assertEquals(CloudVisionCapability.UNKNOWN, cloudVisionCapability(pro.copy(apiUrl = "https://proxy.example")))
    }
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
