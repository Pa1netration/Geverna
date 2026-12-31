"""Source integration contracts; Android/inference is covered separately on-device."""
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
HOST = ROOT / 'app/src/main/kotlin/com/geverna/presentation/ui/studio'
SRC = ROOT / 'studio-engine/app/src/main/java/com/geverna/studio/engine'

class QuickLocalPreviewTests(unittest.TestCase):
    def test_navigation_replaces_old_preview(self):
        host = (HOST / 'ImageStudioScreen.kt').read_text()
        self.assertIn('"com.geverna.studio.SECTION", "quick-image"', host)
        self.assertNotIn('LocalImageReadinessPanel()', host)
        self.assertIn('BuildConfig.BUILT_IN_STUDIO', host)
        activity = (SRC / 'MainActivity.kt').read_text()
        self.assertIn('QuickImageScreen(vm, onLeaveQuick)', activity)
        self.assertIn('} else CanvasScreen(', activity)

    def test_same_executor_and_final_output(self):
        vm = (SRC / 'HarnessViewModel.kt').read_text()
        quick = vm.split('internal fun startQuickImage(', 1)[1].split('fun runCanvas()', 1)[0]
        self.assertIn('runCanvas()', quick)
        self.assertIn('guardedOpen(', quick)
        self.assertIn('RunLock.heldBy', quick)
        self.assertIn('store.save(name, canvas.workflow', quick)
        self.assertIn('canvas.workflow.graph != next.graph', quick)
        result = vm.split('internal val quickResultId:', 1)[1].split('internal fun startQuickImage', 1)[0]
        for token in ('!working', 'runError == null', 'runLog.totalMs != null', 'canvas.previews[QuickImage.OUTPUT]'):
            self.assertIn(token, result)

    def test_fixed_recipe_and_native_postprocessing(self):
        builder = (SRC / 'QuickImage.kt').read_text()
        for token in ('defaultWorkflow()', 'SdSampler.typeFor(spec.family, false)', 'MediaOutputNode.name',
                      'MediaOutputNode.AUTO_COLOR', 'MediaOutputNode.ADJUST', 'MediaOutputNode.UPSCALE',
                      'MediaOutputNode.SCALE', 'MediaOutputNode.AUTOSAVE', '!spec.mature'):
            self.assertIn(token, builder)
        self.assertIn('"seed" to request.seed.toInt().toString()', builder)
        self.assertIn('val seed: String = "0"', builder)
        self.assertNotIn("Open local image generator", (HOST / "ImageStudioScreen.kt").read_text())
        self.assertIn('Text("Local Generation")', (HOST / "ImageStudioScreen.kt").read_text())

    def test_seed_mode_reuses_existing_sampler_and_screened_result(self):
        screen = (SRC / 'ui/QuickImageScreen.kt').read_text()
        vm = (SRC / 'HarnessViewModel.kt').read_text()
        builder = (SRC / 'QuickImage.kt').read_text()
        self.assertIn('listOf("Random", "Fixed")', screen)
        self.assertIn('if (seedMode == "Random") "0" else seedText', screen)
        self.assertIn('seedValid', screen)
        self.assertIn('Reuse seed', screen)
        self.assertIn('quickResultId?.let { seedOf(', vm)
        self.assertIn('validSeed(request.seed)', builder)

    def test_prompt_only_with_collapsed_advanced(self):
        screen = (SRC / 'ui/QuickImageScreen.kt').read_text()
        self.assertIn('var advanced by rememberSaveable { mutableStateOf(false) }', screen)
        self.assertIn('if (advanced) StudioCard', screen)
        for text in ('Negative prompt', 'Photo filter', 'Resolution upscaler', 'Generate', 'History', 'Save', 'Share'):
            self.assertIn('"' + text + '"', screen)
        self.assertNotIn('ViewSwitch', screen)
        self.assertNotIn('CanvasScreen(', screen)
        self.assertNotIn('vm.image\n', screen)
        self.assertIn('vm.quickResultId', screen)

if __name__ == '__main__': unittest.main()
