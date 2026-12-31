import hashlib, importlib.util, json, tempfile, unittest
from pathlib import Path
ROOT = Path(__file__).resolve().parents[2]
SPEC = importlib.util.spec_from_file_location('cleanup180', ROOT/'scripts/ci/cleanup-source-180.py')
MOD = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(MOD)

class SecurityCleanupTests(unittest.TestCase):
    def test_mathjax_limits(self):
        text = (ROOT/'app/src/main/kotlin/com/geverna/presentation/ui/chat/MathJaxView.kt').read_text()
        for setting in ('allowFileAccess = false', 'allowContentAccess = false', 'allowFileAccessFromFileURLs = false', 'allowUniversalAccessFromFileURLs = false', 'blockNetworkLoads = true', 'MIXED_CONTENT_NEVER_ALLOW'):
            self.assertIn(setting, text)
        self.assertNotIn('allowFileAccess = true', text)
        self.assertIn('tex-svg.js', text)
    def test_version_and_retention(self):
        self.assertIn('versionName = "1.8.0"', (ROOT/'app/build.gradle.kts').read_text())
        self.assertIn('"VERSION_CODE", "119"', (ROOT/'studio-engine/app/build.gradle.kts').read_text())
        wf = (ROOT/'.github/workflows/built-in-studio.yml').read_text()
        self.assertIn('retention-days: 14', wf)
        self.assertIn('retention-days: 1', wf)
    def test_retired_files_absent(self):
        for name in json.loads((ROOT/'scripts/ci/retired-source-180.json').read_text()):
            self.assertFalse((ROOT/name).exists(), name)
    def test_cleanup_dry_run_and_modified_refusal(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp); a=root/'a'; b=root/'b'; m=root/'manifest.json'
            a.write_bytes(b'a'); b.write_bytes(b'b')
            m.write_text(json.dumps({'a':hashlib.sha256(b'a').hexdigest(),'b':hashlib.sha256(b'b').hexdigest()}))
            self.assertEqual(MOD.cleanup(root,m),2); self.assertTrue(a.exists())
            b.write_bytes(b'edited')
            with self.assertRaises(ValueError): MOD.cleanup(root,m,True)
            self.assertTrue(a.exists()); b.write_bytes(b'b')
            self.assertEqual(MOD.cleanup(root,m,True),2)
            self.assertEqual(MOD.cleanup(root,m,True),0)
