package com.geverna.studio.engine.canvas

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.geverna.studio.engine.Family
import com.geverna.studio.engine.LoraSources
import com.geverna.studio.engine.NODE_TYPES
import com.geverna.studio.engine.Node
import com.geverna.studio.engine.R
import com.geverna.studio.engine.SdSampler
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** ⭐ A MOSS node's LoRA list has Search online, and it opens the browser on MOSS (a tester, 2026-12-24: the button was not there). */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class MossLoraSearchTest {

    @get:Rule(order = com.geverna.studio.engine.FastIdle.OUTER)
    val fastIdle = com.geverna.studio.engine.FastIdle()

    @get:Rule
    val rule = createComposeRule()

    @Test
    fun aMossNodesLoraListSearchesMossLoras() {
        val name = SdSampler.typeFor(Family.MOSS, inpaint = false)
        val type = NODE_TYPES[name] as SdSampler
        assertEquals(Family.MOSS, type.family)
        val opened = mutableListOf<LoraSources.Target>()
        rule.setContent {
            NodeLoraPicker(
                nodeId = "generate", node = Node("generate", name, mapOf("model" to "moss_image")), type = type, loraEpoch = 0,
                onSetParam = { _, _, _ -> }, onImportLora = {}, onBrowseLoras = { opened += it },
                onAddToPrompt = null, onReplacePrompt = null, onDeleteLora = null, onDismiss = {},
            )
        }
        val label = ApplicationProvider.getApplicationContext<android.content.Context>().getString(R.string.lb_open)
        // The list of files is read off the main thread; the dialog comes with it.
        rule.waitUntil(10_000) { rule.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText(label).performClick()
        rule.waitForIdle()
        assertEquals(listOf(LoraSources.Target.MOSS), opened)
    }
}
