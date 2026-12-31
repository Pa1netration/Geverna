package com.geverna.studio.engine

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class QuickImageTest {
    private val spec get() = ModelCatalog.builtIn.first { QuickImage.supports(it) }

    @Test fun fixedWorkflowUsesMatchingSamplerAndNormalOutput() {
        val w = QuickImage.workflow(QuickImageRequest("mountain lake", "blur", "None", "Off"), spec, spec.native)
        assertTrue(QuickImage.matches(w.graph))
        assertEquals(3, w.graph.nodes.size)
        assertEquals(w.graph.nodes.map { it.id }.toSet(), w.positions.keys)
        val sampler = w.graph.byId.getValue(QuickImage.SAMPLER)
        assertEquals(spec.id, sampler.params["model"])
        assertEquals(spec.family, SdSampler.ALL.first { it.name == sampler.type }.family)
        assertEquals("mountain lake", w.graph.byId.getValue(QuickImage.PROMPT).params["prompt"])
        assertEquals("blur", w.graph.byId.getValue(QuickImage.PROMPT).params["negative"])
        assertEquals("true", w.graph.byId.getValue(QuickImage.OUTPUT).params[MediaOutputNode.AUTOSAVE])
        assertNull(w.graph.byId.getValue(QuickImage.OUTPUT).params[MediaOutputNode.UPSCALE])
    }

    @Test fun advancedSettingsUseExistingOutputKnobs() {
        val w = QuickImage.workflow(QuickImageRequest("a tree", "", "Warm", "2x"), spec, spec.native)
        val out = w.graph.byId.getValue(QuickImage.OUTPUT).params
        assertEquals("true", out[MediaOutputNode.ADJUST])
        assertEquals("0.25", out[MediaOutputNode.WARMTH])
        assertEquals("true", out[MediaOutputNode.UPSCALE])
        assertEquals("2x", out[MediaOutputNode.SCALE])
    }

    @Test fun fixedAndRandomSeedUseSameSamplerParameter() {
        for (seed in listOf("0", "42", "2147483647")) {
            val w = QuickImage.workflow(QuickImageRequest("mountain lake", "", "None", "Off", seed), spec, spec.native)
            assertEquals(seed, w.graph.byId.getValue(QuickImage.SAMPLER).params["seed"])
        }
        for (seed in listOf("", "-1", "2147483648", "abc", "4.2")) {
            assertFalse(QuickImage.validSeed(seed))
            assertThrows(IllegalArgumentException::class.java) {
                QuickImage.workflow(QuickImageRequest("lake", "", "None", "Off", seed), spec, spec.native)
            }
        }
    }

    @Test fun rejectsBlankPromptAndUnknownOption() {
        assertThrows(IllegalArgumentException::class.java) {
            QuickImage.workflow(QuickImageRequest(" ", "", "None", "Off"), spec, spec.native)
        }
        assertThrows(IllegalArgumentException::class.java) {
            QuickImage.workflow(QuickImageRequest("tree", "", "Unknown", "Off"), spec, spec.native)
        }
    }
}
