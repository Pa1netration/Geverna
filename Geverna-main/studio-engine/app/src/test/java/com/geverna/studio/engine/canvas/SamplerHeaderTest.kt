package com.geverna.studio.engine.canvas

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import com.geverna.studio.engine.IMAGE_SAMPLER_TYPES
import com.geverna.studio.engine.NODE_TYPES
import com.geverna.studio.engine.Node
import com.geverna.studio.engine.R
import com.geverna.studio.engine.SdSampler
import com.geverna.studio.engine.Source
import com.geverna.studio.engine.VIDEO_SAMPLER_TYPES
import com.geverna.studio.engine.goldenPath
import com.geverna.studio.engine.nodeNameOf
import com.geverna.studio.engine.npu.H3Node
import com.geverna.studio.engine.ui.GevernaStudioTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** ⭐ The Default view headed a sampler with its generated id ("generate", "video"); it names the job, and a typed name wins (2026-12-29). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w320dp-h300dp-xhdpi")
class SamplerHeaderTest {

    @get:Rule(order = com.geverna.studio.engine.FastIdle.OUTER)
    val fastIdle = com.geverna.studio.engine.FastIdle()

    @get:Rule
    val rule = createComposeRule()

    private fun sheet(node: Node) = rule.setContent {
        GevernaStudioTheme(darkTheme = true) {
            NodeInspectorBody(
                nodeId = node.id, node = node, type = NODE_TYPES[node.type], onSetParam = { _, _, _ -> }, onDelete = {}, onReset = {}, nodeActions = false,
                swapFlows = RECIPES.take(2).mapIndexed { i, r -> SwapFlow(r, takesPicture = i == 1, current = i == 0) },
            )
        }
    }

    /** ⚠ Every flow of the app, so a new sampler cannot come back to its id. */
    @Test
    fun noFlowsSamplerIsCalledByItsId() {
        val samplers = RECIPES.flatMap { r -> r.build().graph.nodes.filter { it.type in IMAGE_SAMPLER_TYPES + VIDEO_SAMPLER_TYPES }.map { r.id to it } }
        assertTrue("${samplers.size}", samplers.size > 10 && samplers.any { it.second.type == "music.sample" } && samplers.any { it.second.type == H3Node.name })
        assertEquals(emptyList<String>(), samplers.filter { (_, n) -> nodeNameOf(n).primary == n.id }.map { (r, n) -> "$r: ${n.id} (${n.type})" })
    }

    @Test
    fun theOtherNodesAndATypedNameStay() {
        assertEquals("prompt", nodeNameOf(Node("prompt", "core.prompt")).primary)
        assertEquals("harbour clip", nodeNameOf(Node("harbour clip", H3Node.name)).primary)
        assertEquals("Text to video with sound", nodeNameOf(Node("harbour clip", H3Node.name)).secondary)
    }

    /** A picture wired or taken out renames it at once: it reads the node, nothing is kept. */
    @Test
    fun aPictureNodeSaysTextToImage() {
        sheet(Node("generate", SdSampler.SD15.name))
        rule.onNodeWithText("Text to image").assertIsDisplayed()
        assertEquals("Image to video with sound", nodeNameOf(Node("video", H3Node.name, inputs = mapOf("image" to Source("photo")))).primary)
        assertEquals("Text to video with sound", nodeNameOf(Node("video", H3Node.name)).primary)
    }

    /** ⭐ The longest name there is, beside the swap icon, on the narrowest phone: whole, and the icon in reach. */
    private fun longest(lang: String) {
        RuntimeEnvironment.setQualifiers("+$lang")
        val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        sheet(Node("video", H3Node.name, inputs = mapOf(H3Node.REFERENCE to Source("photo"))))
        val title = rule.onNodeWithText(app.getString(R.string.title_ref2v_sound)).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val swap = rule.onNodeWithContentDescription(app.getString(R.string.swap_flow)).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue("$title $swap", !title.overlaps(swap) && swap.right <= 640f && title.right <= 640f)
        rule.onRoot().captureRoboImage(goldenPath(this, "sampler-header-$lang"))
    }

    @Test fun longestEn() = longest("en")
    @Test fun longestRu() = longest("ru")
    @Test fun longestZh() = longest("zh")
    @Test fun longestJa() = longest("ja")
    @Test fun longestKo() = longest("ko")
}
