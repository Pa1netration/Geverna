import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
STUDIO = ROOT / 'studio-engine/app/src/main'
SRC = STUDIO / 'java/com/geverna/studio/engine'

class StudioBrandCompletionTests(unittest.TestCase):
    def test_cutout_export_brand(self):
        text = (SRC/'canvas/MaskWindow.kt').read_text()
        self.assertIn('"geverna-studio-cutout-"', text)
        self.assertNotIn('"nightmare-cutout-"', text)

    def test_network_client_brand(self):
        for name in ('LoraSources.kt', 'MrjCatalog.kt'):
            text = (SRC/name).read_text()
            self.assertIn('"User-Agent", "GevernaStudio"', text)

    def test_png_writes_new_keyword_and_reads_both(self):
        text = (SRC/'PngInfo.kt').read_text()
        self.assertIn('const val STUDIO = "geverna-studio"', text)
        self.assertIn('b.write(textChunk(STUDIO, info.json, forceUtf8 = true))', text)
        self.assertNotIn('b.write(textChunk(NIGHTMARE,', text)
        self.assertIn('(out[STUDIO] ?: out[NIGHTMARE])?.let', text)
        self.assertIn('out[NIGHTMARE] = flow', text)
        self.assertIn('out[STUDIO] = flow', text)

    def test_release_and_wakelock(self):
        gradle = (ROOT/'app/build.gradle.kts').read_text()
        self.assertIn('versionCode = 145', gradle)
        self.assertIn('versionName = "1.10.2"', gradle)
        self.assertIn('"geverna-studio:run"', (SRC/'RunWakeLock.kt').read_text())

if __name__ == '__main__':
    unittest.main()
