import hashlib, json, unittest
from pathlib import Path
ROOT = Path(__file__).resolve().parents[2]
SRC = ROOT/'studio-engine/app/src/main/java/com/abrah/nightmare'
class Studio172MergeTests(unittest.TestCase):
    def test_core_171_media_and_ci_unchanged(self):
        records=json.loads(Path(__file__).with_name('studio172_core_baseline_sha256.json').read_text())
        for p,h in records.items(): self.assertEqual(hashlib.sha256((ROOT/p).read_bytes()).hexdigest(),h,p)
    def test_version_and_runtime_target(self):
        a=(ROOT/'app/build.gradle.kts').read_text()
        self.assertIn('versionCode = 109',a); self.assertIn('versionName = "1.7.2"',a)
        self.assertIn('onnxruntime-android:1.23.2',a); self.assertIn('onnxruntime-android:1.29.0',a)
        s=(ROOT/'studio-engine/app/build.gradle.kts').read_text()
        self.assertIn('1.7.2',s); self.assertIn('"VERSION_CODE", "109"',s)
    def test_preview_guards_present(self):
        self.assertIn('MEDIA_EXECUTION_VALIDATED = false',(SRC/'StudioReleaseReadiness.kt').read_text())
        for f in ('HarnessViewModel.kt','HarnessOps.kt','Executor.kt','BackendProcess.kt','music/MusicNode.kt'):
            self.assertIn('StudioReleaseReadiness.MEDIA_EXECUTION_VALIDATED',(SRC/f).read_text(),f)
        self.assertIn('ditLivePreview = false',(SRC/'Prefs.kt').read_text())
    def test_core_and_studio_workflows_separate(self):
        w=ROOT/'.github/workflows'
        self.assertIn('geverna-signed-arm64-apk',(w/'auto-release.yml').read_text())
        self.assertIn('workflow_dispatch:',(w/'built-in-studio.yml').read_text())
        self.assertNotIn('contents: write',(w/'built-in-studio.yml').read_text())
        self.assertIn('Geverna-1.7.2-studio-arm64.apk',(w/'built-in-studio.yml').read_text())
    def test_local_preview_preserved(self):
        screen=(ROOT/'app/src/main/kotlin/com/geverna/presentation/ui/studio/ImageStudioScreen.kt').read_text()
        self.assertIn('LocalImageReadinessPanel()',screen);self.assertIn('GevernaStudioPanel()',screen)
        self.assertIn('"Cloud"',screen);self.assertIn('"Local preview"',screen)
