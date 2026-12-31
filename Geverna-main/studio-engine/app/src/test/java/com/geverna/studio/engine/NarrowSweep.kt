package com.geverna.studio.engine

import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/*
 * ⭐⭐⭐ EVERY golden class, again, at 360dp and 320dp.
 *
 * ⚠⚠ Reported from the phone 2026-09-23: the Settings gear and "+ Node"
 * vanished on a 384dp S25 Ultra while every golden — all at 411dp — stayed
 * green. The user then asked whether "the icons/btns on all pages will fit all
 * screen sizes", and nothing could answer that. These subclasses re-run each
 * class's tests unchanged at the narrow widths; the pictures land in
 * `screenshots/narrow/` ([goldenPath]) and are verified like any other.
 *
 * ⚠ 360dp is the common narrow Android width, and the one that caught the
 * old canvas bar (Robolectric's font is narrower than Samsung's, so 384dp
 * here passes what 384dp on the phone did not). 320dp is margin.
 */

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h780dp-xxhdpi")
class Narrow360Canvas : com.geverna.studio.engine.canvas.CanvasScreenshotTest()

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h780dp-xxhdpi")
class Narrow360Palette : com.geverna.studio.engine.canvas.PaletteScreenshotTest()

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h780dp-xxhdpi")
class Narrow360InpaintInspector : com.geverna.studio.engine.canvas.InpaintInspectorScreenshotTest()

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h780dp-xxhdpi")
class Narrow360Img2ImgInspector : com.geverna.studio.engine.canvas.Img2ImgInspectorScreenshotTest()

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h780dp-xxhdpi")
class Narrow360ReferenceInspector : com.geverna.studio.engine.canvas.ReferenceInspectorScreenshotTest()

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h780dp-xxhdpi")
class Narrow360Models : com.geverna.studio.engine.ModelsScreenshotTest()

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w320dp-h690dp-xxhdpi")
class Narrow320Canvas : com.geverna.studio.engine.canvas.CanvasScreenshotTest()

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w320dp-h690dp-xxhdpi")
class Narrow320Palette : com.geverna.studio.engine.canvas.PaletteScreenshotTest()

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w320dp-h690dp-xxhdpi")
class Narrow320InpaintInspector : com.geverna.studio.engine.canvas.InpaintInspectorScreenshotTest()

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w320dp-h690dp-xxhdpi")
class Narrow320Img2ImgInspector : com.geverna.studio.engine.canvas.Img2ImgInspectorScreenshotTest()

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w320dp-h690dp-xxhdpi")
class Narrow320ReferenceInspector : com.geverna.studio.engine.canvas.ReferenceInspectorScreenshotTest()

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w320dp-h690dp-xxhdpi")
class Narrow320Models : com.geverna.studio.engine.ModelsScreenshotTest()

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h780dp-xxhdpi")
class Narrow360OptionRows : com.geverna.studio.engine.canvas.OptionRowsTest()

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w320dp-h640dp-xxhdpi")
class Narrow320OptionRows : com.geverna.studio.engine.canvas.OptionRowsTest()

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w384dp-h832dp-xxhdpi")
class Narrow384OptionRows : com.geverna.studio.engine.canvas.OptionRowsTest()

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h780dp-xxhdpi")
class Narrow360LooksRow : com.geverna.studio.engine.canvas.LooksRowTest()

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w320dp-h640dp-xxhdpi")
class Narrow320LooksRow : com.geverna.studio.engine.canvas.LooksRowTest()

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w384dp-h832dp-xxhdpi")
class Narrow384LooksRow : com.geverna.studio.engine.canvas.LooksRowTest()


@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w320dp-h690dp-xxhdpi")
class Narrow320ModelsTab : com.geverna.studio.engine.ui.ModelsTabTest()
