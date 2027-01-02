"""Source integration checks; real Compose and native image inference require Android."""
from pathlib import Path
import re
import unittest
ROOT = Path(__file__).resolve().parents[2]
SRC = ROOT/'studio-engine/app/src/main/java/com/geverna/studio/engine'
VM = (SRC/'HarnessViewModel.kt').read_text()
ACTIVITY = (SRC/'MainActivity.kt').read_text()

class LocalEditorTests(unittest.TestCase):
    def test_editor_entry_and_filter(self):
        panel = (ROOT/'app/src/main/kotlin/com/geverna/presentation/ui/studio/GevernaStudioPanel.kt').read_text()
        self.assertIn('"Open Geverna Studio" to "home"', panel)
        self.assertIn('EDIT("image-editor", StudioLibraryTarget.FLOWS)', (SRC/'ui/StudioDestination.kt').read_text())
        self.assertIn('LocalImageEditor.SECTION -> LocalImageEditor.supports(it.id)', ACTIVITY)
        self.assertIn('if (vm.openLocalEditorRecipe(recipe)) clearSection()', ACTIVITY)
        self.assertIn('"Open image"', (SRC/'ui/WorkflowsScreen.kt').read_text())
    def test_editor_only_built_in_still_image_recipes(self):
        policy = (SRC/'LocalImageEditor.kt').read_text()
        ids = re.findall(r'"([a-z_0-9]+)"',policy.split('recipeIds = setOf(',1)[1].split(')',1)[0])
        self.assertEqual(set(ids), {'img2img','inpaint','flux_edit','upscale','remove_bg'})
        flows = (SRC/'canvas/Workflows.kt').read_text()
        for function in ('img2imgWorkflow','inpaintWorkflow','fluxEditWorkflow','upscaleWorkflow','removeBgWorkflow'):
            self.assertIn('::'+function,flows)
        self.assertIn('fun supports(id: String): Boolean = id in recipeIds',policy)
    def test_source_picker_and_bounded_copy(self):
        self.assertIn('editorPicker.launch(arrayOf("image/*"))', ACTIVITY)
        self.assertIn('vm.receiveShared(listOf(uri), editorOnly = true)', ACTIVITY)
        receive = VM.split('fun receiveShared(',1)[1].split('private fun offerSend(',1)[0]
        for token in ('uris.take(if (editorOnly) 1 else SHARE_MAX_PICTURES)', 'copyShared(it, f, SHARE_MAX_BYTES)', 'inJustDecodeBounds = true', 'if (!picture) f.delete()'):
            self.assertIn(token,receive)
        self.assertNotIn('openOutputStream(uri)',receive)
    def test_screened_quick_image_only(self):
        offer = VM.split('internal fun offerLocalEditImage(',1)[1].split('fun offerSendResult(',1)[0]
        self.assertIn('quickResultId != imageId',offer)
        self.assertIn('offerSend(editorOnly = true)',offer)
        self.assertIn('Bitmap.CompressFormat.PNG',offer)
        ui = (SRC/'ui/QuickImageScreen.kt').read_text()
        self.assertIn('vm.offerLocalEditImage(imageId)',ui)
        self.assertIn('val imageId = vm.quickResultId',ui)
        self.assertIn('if (vm.openLocalEditorRecipe(recipe, usePending = true)) clearSection()',ACTIVITY)
    def test_busy_device_and_pending_guards_before_switch(self):
        block = VM.split('internal fun openLocalEditorRecipe(',1)[1].split('fun sendToRecipe(',1)[0]
        for token in ('working || quickPreparing || renderingNow || RunLock.heldBy != null', 'LocalImageEditor.supports(it.id)', 'r.runsOnDevice(DeviceProbe.caps())', 's.recipes.none { it.id == r.id }'):
            self.assertLess(block.index(token),block.index('guardedOpen(r.label)'))
        for token in ('openRecipeNow(r, draft = false)', 'draftKey = null', 'placeSent(s.all)', 'pendingSend = null'):
            self.assertIn(token,block)
        self.assertLess(block.index('placeSent(s.all)'),block.index('pendingSend = null'))
        for token in ('runCanvas(', 'runBatch(', 'runOp(', 'Executor(', 'http://', 'https://'):
            self.assertNotIn(token,block)
    def test_editor_pending_is_isolated_and_cancel_cleans_copy(self):
        offer = VM.split('private suspend fun offerFiles(',1)[1].split('fun sendToCurrent(',1)[0]
        self.assertIn('!editorOnly || LocalImageEditor.supports(it.id)',offer)
        self.assertIn('if (editorOnly) emptyList() else store.saved()',offer)
        self.assertIn('current = if (editorOnly) emptyList()',offer)
        for name in ('sendToCurrent','sendToRecipe','sendToSaved'):
            block = VM.split('fun '+name+'(',1)[1].split('\n    }',1)[0]
            self.assertIn('pendingSend?.takeUnless { it.editorOnly } ?: return',block)
        self.assertIn('pendingSend?.discard()',VM.split('fun cancelSend()',1)[1].split('fun offerSendImage(',1)[0])
    def test_copy_names_match_existing_cleanup_and_failed_write_removed(self):
        self.assertEqual(VM.count('java.util.UUID.randomUUID().toString().replace("-", "")'),2)
        picked = (SRC/'PickedFiles.kt').read_text()
        pattern = picked.split('private val SENT_NAME = Regex("""',1)[1].split('"""',1)[0]
        self.assertTrue(re.fullmatch(pattern,'sent_'+'ab'*16+'.png'))
        self.assertTrue(re.fullmatch(pattern,'shared_'+'ab'*16+'_0.img'))
        self.assertIn('file.delete()', VM.split('private fun offerSend(',1)[1].split('internal fun sendRecipes(',1)[0])
    def test_version_and_existing_resource_gate(self):
        gradle = (ROOT/'app/build.gradle.kts').read_text()
        self.assertIn('versionName = "1.10.3"',gradle)
        self.assertIn('versionCode = 147',gradle)
        self.assertIn('LocalMediaResources.refusalMessage(getApplication())',VM)
        self.assertIn('fun runCanvas() = runCanvas(auto = false)',VM)

if __name__ == '__main__': unittest.main()
