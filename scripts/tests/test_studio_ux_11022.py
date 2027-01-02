"""Source wiring checks; real navigation, Compose and inference require Android."""
from pathlib import Path
import unittest
ROOT = Path(__file__).resolve().parents[2]
SRC = ROOT/'studio-engine/app/src/main/java/com/geverna/studio/engine'
HOST = ROOT/'app/src/main/kotlin/com/geverna/presentation/ui/studio'
ACTIVITY = (SRC/'MainActivity.kt').read_text()
VM = (SRC/'HarnessViewModel.kt').read_text()

def ui(name): return (SRC/'ui'/name).read_text()

class StudioUXTests(unittest.TestCase):
    def test_home_and_legacy_routes(self):
        self.assertIn('"Open Geverna Studio" to "home"', (HOST/'GevernaStudioPanel.kt').read_text())
        self.assertIn('setOf("home", "image", "video", "music", "all", "quick-image", LocalImageEditor.SECTION)',ACTIVITY)
        self.assertIn('StudioHomeScreen(vm, canNavigate, navigate', ACTIVITY)
        self.assertIn('QuickImageScreen(vm, onLeaveQuick)', ACTIVITY)
        self.assertIn('} else CanvasScreen(', ACTIVITY)
    def test_destinations_are_local_and_complete(self):
        source=ui('StudioDestination.kt')
        for label in ('HOME("home", StudioLibraryTarget.NONE)', 'CREATE("quick-image", StudioLibraryTarget.NONE)', 'EDIT("image-editor", StudioLibraryTarget.FLOWS)', 'LIBRARY("home", StudioLibraryTarget.RESULTS)', 'MODELS("home", StudioLibraryTarget.MODELS)', 'VIDEO("video", StudioLibraryTarget.FLOWS)', 'MUSIC("music", StudioLibraryTarget.FLOWS)', 'WORKFLOWS("workflows", StudioLibraryTarget.FLOWS)'):
            self.assertIn(label,source)
        self.assertIn('StudioDestination.primary.forEach',ui('StudioHomeScreen.kt'))
        for action in ('vm.setModelsVisible(true)', 'vm.setWorkflowsVisible(true)', 'vm.setResultsVisible(true)'):
            self.assertIn(action,ACTIVITY.split('when (destination.library)',1)[1].split('    // Keep the shell',1)[0])
    def test_idle_navigation_and_draft_preservation(self):
        block=ACTIVITY.split('val canNavigate =',1)[1].split('// Keep the shell',1)[0]
        for label in ('!vm.working','!vm.quickPreparing','!vm.renderingNow','RunLock.heldBy == null','vm.pendingSend == null','if (!canNavigate)','vm.closeLibrary()'):
            self.assertIn(label,block)
        self.assertIn('createState.SaveableStateProvider("studio-local-create")',ACTIVITY)
        self.assertIn('activeSection != "home" && !vm.libraryOpen',ACTIVITY)
        self.assertIn('if (!quickPreparing) shellWorkflowEpoch++',VM)
        self.assertIn('LaunchedEffect(vm.shellWorkflowEpoch)',ACTIVITY)
        self.assertIn('clearSection()',ACTIVITY.split('LaunchedEffect(vm.shellWorkflowEpoch)',1)[1].split('LaunchedEffect(activeSection)',1)[0])
    def test_home_real_recent_results(self):
        s=ui('StudioHomeScreen.kt')
        for label in ('vm.kept.sortedByDescending { it.savedAt }.take(3)', 'vm.thumbnailFor(result.id)', 'vm.resultsRead','BrandMark(', 'AuroraAction','StudioCard','Local Creative Intelligence'):
            self.assertIn(label,s)
        self.assertIn('if (activeSection == "home") vm.refreshResults()',ACTIVITY)
        self.assertNotIn('https://',s)
        self.assertNotIn('http://',s)
    def test_create_model_filter_and_real_generation(self):
        s=ui('QuickImageScreen.kt')
        for label in ('Text("Simple")','Text("Advanced")','vm.quickModels.forEach','vm.chooseQuickModel(spec.id)','vm.startQuickImage(QuickImageRequest','seedValid && validOptions','key(id) { rememberSaveable(id)','footer?.invoke()'):
            self.assertIn(label,s)
        models=VM.split('internal val quickModels:',1)[1].split('internal fun prepareQuickNavigation()',1)[0]
        for label in ('it.id in installed','QuickImage.supports(it)','!it.chipBlocked(deviceCaps)','!it.int8Blocked(deviceCaps)','quickModels.any { it.id == id }','if (chosen != null) models.firstOrNull { it.id == chosen }'):
            self.assertIn(label,models)
        self.assertNotIn('selectModel(',models)
        self.assertLess(s.index('QuickChoice("Output aspect ratio"'),s.index('if (advanced) StudioCard'))
    def test_editor_and_existing_workflows(self):
        self.assertIn('LocalImageEditor.SECTION -> LocalImageEditor.supports(it.id)',ACTIVITY)
        self.assertIn('if (vm.openLocalEditorRecipe(recipe, usePending = true)) clearSection()',ACTIVITY)
        self.assertIn('editorPicker.launch(arrayOf("image/*"))',ACTIVITY)
        self.assertIn('Text("Edit an image"', ui('WorkflowsScreen.kt'))
        for token in ('vm.openResultFlow(it.id)','onOpenSaved = vm::openSaved','vm::thumbnailFor','vm::toggleResultFavourite','vm::askUse','vm::deleteModel'):
            self.assertIn(token,ACTIVITY)
    def test_shared_navigation_and_landscape(self):
        self.assertIn('footer?.invoke()',ui('LibraryScreen.kt'))
        self.assertIn('StudioBottomNavigation(selected, canNavigate, navigate)',ACTIVITY)
        self.assertIn('if (shortWindow()) return',ui('StudioHomeScreen.kt'))
        self.assertIn('onHome = { navigate(StudioDestination.HOME) }',ACTIVITY)
        self.assertIn('onHome?.let',ui('ShellDrawer.kt'))
    def test_notices_rebrand_preserves_original_documents(self):
        s=ui('ShellDrawer.kt')
        self.assertIn('Geverna Studio 2027',s)
        self.assertIn('Third-party attributions',s)
        self.assertIn('if (page == "summary") null',s)
        self.assertIn('if (page == "attributions") "NOTICE" else "LICENSE"',s)
        self.assertIn('CC BY-NC 4.0',s)
        self.assertNotIn('Nightmare Mobile',s)
        for name in ('NOTICE','LICENSE'):
            self.assertEqual((ROOT/'studio-engine/app/src/main/assets/studio-engine-notices'/name).read_bytes(),(ROOT/'studio-engine'/name).read_bytes())
    def test_release_and_safety(self):
        gradle=(ROOT/'app/build.gradle.kts').read_text()
        self.assertIn('versionName = "1.10.2"',gradle)
        self.assertIn('versionCode = 145',gradle)
        self.assertIn('fun enabled(ctx: Context): Boolean = false',(SRC/'api/ApiSettings.kt').read_text())
        self.assertIn('LocalMediaResources.refusalMessage(getApplication())',VM)
        self.assertIn('fun runCanvas() = runCanvas(auto = false)',VM)
        self.assertIn('chargePolicy.needsConfirmation',(HOST/'ImageStudioScreen.kt').read_text())

if __name__=='__main__': unittest.main()
