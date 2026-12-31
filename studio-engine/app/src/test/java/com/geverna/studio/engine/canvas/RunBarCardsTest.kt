package com.geverna.studio.engine.canvas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.geverna.studio.engine.DeviceProbe
import com.geverna.studio.engine.ModelCatalog
import com.geverna.studio.engine.RunOn
import com.geverna.studio.engine.goldenPath
import com.geverna.studio.engine.ui.GevernaStudioTheme
import com.geverna.studio.engine.ui.PANEL_PAD
import com.geverna.studio.engine.ui.PanelCard
import com.geverna.studio.engine.ui.SCREEN_GUTTER
import com.geverna.studio.engine.drawGolden
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

internal val S25_CAPS = DeviceProbe.Caps(arch = 79, vtcmMb = 8, measured = true, soc = "SM8750", ramBytes = 11L shl 30)

/** ⭐ The cards right of the seed ([RunBarCards]): every state of the row at the run bar's own width, on three phones. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h700dp-xxhdpi")
class RunBarCardsScreenshotTest {

    private val moss = ModelCatalog.byId("moss_image_4step")!!

    private fun shoot(name: String) = drawGolden(filePath = goldenPath(this, name)) {
        GevernaStudioTheme(darkTheme = true) {
            Column(Modifier.padding(SCREEN_GUTTER), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val random = SeedState(null, nodeId = "a")
                val locked = random.copy(value = "1312268168")
                val ram = "RAM 2.8 / 11.6 GB free · CPU 40° GPU 40° NPU 38° · Battery 31°"
                val int8 = RunCards(S25_CAPS, moss, "NPU INT8")
                for ((seeds, cards, r) in listOf(
                    Triple(listOf(random), int8, null),
                    Triple(listOf(locked), int8, null),
                    Triple(listOf(random), int8, ram),
                    // ⭐ SD 1.5, SDXL, video, music: the NPU alone.
                    Triple(listOf(random), RunCards(S25_CAPS), null),
                    Triple(listOf(random), RunCards(DeviceProbe.Caps(68, 4, false, "MT6991", qualcomm = false), moss, "CPU"), null),
                    Triple(listOf(random.copy(label = "a"), locked.copy(nodeId = "b", label = "b")), int8, null),
                    Triple(listOf(random, locked.copy(param = com.geverna.studio.engine.detail.Detailer.FIX_SEED)), int8, null),
                )) PanelCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(PANEL_PAD)) { SeedChipRow(seeds, {}, emptyList(), {}, r, cards) }
                }
            }
        }
    }

    @Test fun at411() = shoot("run-bar-cards")

    @Test @Config(qualifiers = "w360dp-h760dp-xxhdpi") fun at360() = shoot("run-bar-cards-w360")

    @Test @Config(qualifiers = "w320dp-h860dp-xxhdpi") fun at320() = shoot("run-bar-cards-w320")
}

/** ⭐ What the cards open, and what "HTP" says on a phone with no Snapdragon NPU or one nothing is known of. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class RunBarCardsTest {

    @get:Rule(order = com.geverna.studio.engine.FastIdle.OUTER) val fastIdle = com.geverna.studio.engine.FastIdle()
    @get:Rule val rule = createComposeRule()

    @Test
    fun eachCardOpensItsPopup() {
        var device = 0
        var picked: RunOn? = null
        val moss = ModelCatalog.byId("moss_image_4step")!!
        rule.setContent {
            GevernaStudioTheme {
                RunBarCards(RunCards(S25_CAPS, moss, "NPU INT8", onDevice = { device++ }, onRunOn = { _, on -> picked = on }))
            }
        }
        rule.onNodeWithText("v79").performClick()
        assertEquals(1, device)
        rule.onNodeWithText("NPU INT8").performClick()
        rule.onNodeWithText("Run ${moss.label} on").assertIsDisplayed()
        rule.onNodeWithText("CPU").performClick()
        assertEquals(RunOn.CPU, picked)
        rule.onNodeWithText("Run ${moss.label} on").assertDoesNotExist()
    }

    /** ⚠ As on the Models page, no Run on change while the app works; the phone's card still opens. */
    @Test
    fun theModeCannotBeChangedMidRun() {
        var device = 0
        val moss = ModelCatalog.byId("moss_image_4step")!!
        rule.setContent { GevernaStudioTheme { RunBarCards(RunCards(S25_CAPS, moss, "NPU INT8", onDevice = { device++ }, canChoose = false)) } }
        rule.onNodeWithText("NPU INT8").performClick()
        rule.onNodeWithText("Run ${moss.label} on").assertDoesNotExist()
        rule.onNodeWithText("v79").performClick()
        assertEquals(1, device)
    }

    @Test
    fun theArchOrNothing() {
        assertEquals("v79", htpOf(S25_CAPS))
        assertEquals("v68", htpOf(DeviceProbe.Caps(68, 4, false, "SM8350")))
        assertNull("a MediaTek", htpOf(DeviceProbe.Caps(68, 4, false, "MT6991", qualcomm = false)))
        assertNull("the floor, not a detection", htpOf(DeviceProbe.Caps(68, 4, false, "SM9999")))
    }
}
