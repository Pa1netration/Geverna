"""Source checks; Compose rendering, Android AtomicFile and media playback need device tests."""
from pathlib import Path
import unittest
ROOT=Path(__file__).resolve().parents[2]
SRC=ROOT/'studio-engine/app/src/main/java/com/geverna/studio/engine'
UI=SRC/'ui'
SCREEN=(UI/'ResultsScreen.kt').read_text()
DIALOG=(UI/'MediaLibraryDialog.kt').read_text()
STORE=(UI/'MediaCollectionStore.kt').read_text()
POLICY=(UI/'MediaLibraryPolicy.kt').read_text()

class LocalMediaLibraryTests(unittest.TestCase):
    def test_existing_gallery_and_navigation(self):
        main=(SRC/'MainActivity.kt').read_text()
        for token in ('groups = vm.keptGroups','results = vm.kept','onDiskBytes = vm.keptBytes','vm.openResultFlow(it.id)','vm.offerSendResult(it.id)','vm::detailsOf','vm::toggleResultFavourite','vm::deleteSelectedResults'):
            self.assertIn(token,main)
        self.assertIn('StudioLibraryTarget.RESULTS',(UI/'StudioDestination.kt').read_text())
    def test_query_uses_existing_metadata(self):
        for token in ('r.prompt, r.model, r.seed','r.width, r.height, r.batchLabel','r.videoPath != null, r.isSong','libraryFilter.apply(metadata','if (!libraryFilter.active) candidates'):
            self.assertIn(token,SCREEN)
        self.assertIn('terms.all',POLICY)
    def test_collection_storage_is_private_and_non_destructive(self):
        for token in ('context.studioNoBackupFilesDir','AtomicFile','media-collections-v1.json','readLocked() == expected','file.failWrite(out)','readLocked() == updated','MAX_BYTES'):
            self.assertIn(token,STORE)
        for token in ('ResultsStore(','.delete()','http://','https://','API_KEY','MediaStore','copyTo('):
            self.assertNotIn(token,STORE)
        self.assertIn('Saved results will remain',DIALOG)
    def test_filter_selection_and_empty_state(self):
        for token in ('selected.intersect(visibleIds)','onRetainSelection(visible)','if (valid != libraryFilter) onClearSelection()','emptyResultsText(filtered = filter.active || libraryFilter.active)','if (libraryFilter.active) "Library tools •"'):
            self.assertIn(token,SCREEN)
        self.assertLess(SCREEN.index('if (libraryTools) MediaLibraryDialog('),SCREEN.index('if (results.isEmpty()) {'))
    def test_collection_mutations_and_limits(self):
        for token in ('catalog.create(','catalog.rename(','catalog.delete(','catalog.add(','catalog.remove(','Confirm delete collection'):
            self.assertIn(token,DIALOG)
        self.assertIn('picked.intersect(visible)',POLICY)
        self.assertIn('MAX_COLLECTIONS = 50',POLICY)
        self.assertIn('MAX_MEMBERSHIPS = 2000',POLICY)
    def test_async_storage(self):
        self.assertIn('kotlinx.coroutines.Dispatchers.IO) { runCatching { collectionStore.read() }',SCREEN)
        self.assertIn('runCatching { collectionStore.save(expected, updated) }',SCREEN)
        self.assertIn('catalog = null',SCREEN)
    def test_no_runtime_changes(self):
        self.assertIn('fun enabled(ctx: Context): Boolean = false',(SRC/'api/ApiSettings.kt').read_text())
        self.assertIn('LocalMediaResources.refusalMessage(getApplication())',(SRC/'HarnessViewModel.kt').read_text())
        self.assertIn('onShareResults(ids, false)',SCREEN)
    def test_version(self):
        self.assertIn('versionName = "1.10.3"',(ROOT/'app/build.gradle.kts').read_text())
        self.assertIn('versionCode = 147',(ROOT/'app/build.gradle.kts').read_text())
        self.assertIn('Geverna-1.10.3-studio-arm64.apk',(ROOT/'.github/workflows/built-in-studio.yml').read_text())

if __name__=='__main__': unittest.main()
