package com.geverna.data.localruntime

import com.geverna.data.catalog.CatalogEntry
import com.geverna.data.catalog.SocVariant
import org.junit.Assert.assertEquals
import org.junit.Test

class LocalEngineMaxTokensTest {

    @Test
    fun `NPU clamps requested max tokens to the matching SOC variant context`() {
        val maxTokens = resolvedEngineMaxTokens(
            requestedMaxTokens = 4096,
            accelerator = LocalAccelerators.NPU,
            entry = npuEntry(),
            deviceSocModel = "SM8750"
        )

        assertEquals(1280, maxTokens)
    }

    @Test
    fun `NPU still clamps when the profile max tokens is already below the catalog default`() {
        val maxTokens = resolvedEngineMaxTokens(
            requestedMaxTokens = 2048,
            accelerator = LocalAccelerators.NPU,
            entry = npuEntry(),
            deviceSocModel = "Tensor G5"
        )

        assertEquals(1280, maxTokens)
    }

    @Test
    fun `NPU keeps a requested limit that is already inside the variant context`() {
        val maxTokens = resolvedEngineMaxTokens(
            requestedMaxTokens = 512,
            accelerator = LocalAccelerators.NPU,
            entry = npuEntry(),
            deviceSocModel = "SM8750"
        )

        assertEquals(512, maxTokens)
    }

    @Test
    fun `GPU does not clamp to the NPU variant context`() {
        val maxTokens = resolvedEngineMaxTokens(
            requestedMaxTokens = 4096,
            accelerator = LocalAccelerators.GPU,
            entry = npuEntry(),
            deviceSocModel = "SM8750"
        )

        assertEquals(4096, maxTokens)
    }

    @Test
    fun `NPU without a matching variant uses the requested max tokens`() {
        val maxTokens = resolvedEngineMaxTokens(
            requestedMaxTokens = 4096,
            accelerator = LocalAccelerators.NPU,
            entry = npuEntry(),
            deviceSocModel = "Tensor G4"
        )

        assertEquals(4096, maxTokens)
    }

    @Test
    fun `Qwen artifact context is capped at 4096 on CPU and GPU`() {
        val entry = CatalogEntry(id = "qwen2.5-1.5b-instruct", downloadUrl = "https://example.invalid/model_ekv4096.litertlm")
        for (accelerator in listOf(LocalAccelerators.CPU, LocalAccelerators.GPU)) {
            assertEquals(4096, resolvedEngineMaxTokens(8192, accelerator, entry, ""))
            assertEquals(2048, resolvedEngineMaxTokens(2048, accelerator, entry, ""))
        }
    }

    @Test
    fun `unknown artifact respects application ceiling without claiming native support`() {
        assertEquals(32768, resolvedEngineMaxTokens(100000, LocalAccelerators.CPU, null, ""))
        assertEquals(1, resolvedEngineMaxTokens(0, LocalAccelerators.CPU, null, ""))
    }

    @Test
    fun `new model context policy clamps CPU context`() {
        val entry = CatalogEntry(id = "new-model", contextLimit = 1280)
        assertEquals(1280, resolvedEngineMaxTokens(4096, LocalAccelerators.CPU, entry, ""))
        assertEquals(1024, resolvedEngineMaxTokens(1024, LocalAccelerators.CPU, entry, ""))
    }

    private fun npuEntry() = CatalogEntry(
        id = "gemma3-1b-it",
        supportedAccelerators = listOf("gpu", "cpu", "npu"),
        socToModelFiles = mapOf(
            "SM8750" to SocVariant(modelFile = "npu-sm8750.litertlm", contextSize = 1280),
            "Tensor G5" to SocVariant(modelFile = "npu-tensor-g5.litertlm", contextSize = 1280)
        )
    )
}
