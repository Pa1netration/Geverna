package com.geverna.studio.engine.canvas

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import com.geverna.studio.engine.ControlNetCatalog
import com.geverna.studio.engine.Family
import com.geverna.studio.engine.NODE_TYPES
import com.geverna.studio.engine.Node
import com.geverna.studio.engine.SdSampler
import com.geverna.studio.engine.goldenPath
import com.geverna.studio.engine.pose.OpenPoseRender
import com.geverna.studio.engine.pose.ReadyPose
import com.geverna.studio.engine.ui.GevernaStudioTheme
import com.geverna.studio.engine.ui.ToolRow
import com.geverna.studio.engine.drawGolden
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** ⭐ Anima's ControlNet beside the Swap models': one panel ([ControlNetPanel]) in one place, whatever the model reads inside. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h1500dp-xxhdpi")
class PosePanelsScreenshotTest {
    @Before fun elite() = com.geverna.studio.engine.DeviceProbe.measuredForTest(S25_CAPS)
    @After fun back() = com.geverna.studio.engine.DeviceProbe.measuredForTest(null)

    private fun sources(vararg s: Pair<String, String>) = s.associate { (port, node) -> port to com.geverna.studio.engine.Source(node) }

    private fun shoot(name: String, anima: Boolean, dark: Boolean = true, open: Boolean = true, here: Boolean = true, picked: Boolean = true) {
        val family = if (anima) Family.ANIMA_DIT else Family.SDXL_SWAP
        val type = if (anima) "animadit.sample" else SdSampler.SDXL_SWAP.name
        val id = ControlNetCatalog.idFor(family, "openpose")
        val figure = OpenPoseRender.render(listOf(ReadyPose.WAVING.pose(832f / 1216)), 832, 1216).asImageBitmap()
        drawGolden(filePath = goldenPath(this, name)) {
            GevernaStudioTheme(darkTheme = dark) { Surface(Modifier.fillMaxSize()) {
                NodeInspectorBody(
                    nodeId = "generate",
                    node = Node(
                        "generate", type,
                        params = mapOf(
                            "model" to if (anima) "anima_turbo_1_1" else "mine_swap", "width" to "832", "height" to "1216",
                            SdSampler.CONTROLNET to "openpose", SdSampler.CONTROL_STRENGTH to "0.8",
                        ),
                        inputs = if (picked) sources(SdSampler.CONTROL to "pose", "prompt" to "prompt") else sources("prompt" to "prompt"),
                    ),
                    type = NODE_TYPES[type],
                    onSetParam = { _, _, _ -> }, onDelete = {}, onReset = {},
                    controlSource = figure.takeIf { picked },
                    cnRows = mapOf(id to ToolRow(label = if (anima) "Anima ControlNet" else "Openpose ControlNet", bytes = if (anima) 595_906_144L else 1_250_000_000L, installed = here)),
                    inlinePopupTab = if (open) 0 else null,
                )
            } }
        }
    }

    @Test fun swapNode() = shoot("poses-node-swap", anima = false, open = false)
    @Test fun animaNode() = shoot("poses-node-anima", anima = true, open = false)
    @Test fun swap() = shoot("poses-swap", anima = false)
    @Test fun anima() = shoot("poses-anima", anima = true)
    @Test fun animaLight() = shoot("poses-anima-light", anima = true, dark = false)
    @Test fun swapDownload() = shoot("poses-swap-download", anima = false, here = false, picked = false)
    @Test fun animaDownload() = shoot("poses-anima-download", anima = true, here = false, picked = false)
}
