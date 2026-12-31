import hashlib
import json
import re
import unittest
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
STUDIO = ROOT/'studio-engine/app/src/main'
SRC = STUDIO/'java/com/geverna/studio/engine'
RES = STUDIO/'res'
HOST = ROOT/'app/src/main'

class AuroraStudioTests(unittest.TestCase):
    def test_protected_native_safety_and_host_files(self):
        data = json.loads(Path(__file__).with_name('aurora_protected_sha256.json').read_text())
        for path, expected in data.items():
            self.assertEqual(hashlib.sha256((ROOT/path).read_bytes()).hexdigest(), expected, path)

    def test_palette_matches_host(self):
        host = (HOST/'kotlin/com/geverna/presentation/theme/Color.kt').read_text()
        studio = (SRC/'ui/Aurora.kt').read_text()
        for mode in ('Dark', 'Light'):
            block = studio.split(f'fun aurora{mode}Scheme()', 1)[1].split('\n)', 1)[0]
            roles = re.findall(r'(\w+) = Color\((0x[0-9A-F]+)\)', block)
            self.assertEqual(len(roles), 35)
            for role, color in roles:
                self.assertIn(f'val {role}{mode} = Color({color})', host)
        self.assertIn('auroraDarkScheme()', (SRC/'ui/Theme.kt').read_text())
        self.assertIn('auroraLightScheme()', (SRC/'ui/Theme.kt').read_text())

    def test_shared_aurora_surfaces(self):
        for name in ('Studio.kt', 'ShellDrawer.kt', 'PullDownSheet.kt', 'ScreenHeader.kt'):
            self.assertIn('auroraCardBrush()', (SRC/'ui'/name).read_text(), name)
        self.assertIn('background(AuroraAction)', (SRC/'ui/StudioControls.kt').read_text())
        self.assertIn('auroraCardBrush()', (SRC/'canvas/CanvasScreen.kt').read_text())
        self.assertIn('0xFF0E121B', (SRC/'canvas/GraphCanvas.kt').read_text())

    def test_visible_localized_brand(self):
        for path in RES.glob('values*/strings.xml'):
            root = ET.parse(path).getroot()
            keys = [e.get('name') for e in root]
            self.assertEqual(len(keys), len(set(keys)), path)
            self.assertNotIn('nightmare', path.read_text().lower(), path)
            self.assertEqual(root.find("string[@name='studio_app_name']").text, 'Geverna Studio')

    def test_logo_and_share_credit(self):
        self.assertEqual((RES/'drawable-nodpi/brand_logo.png').read_bytes(), (HOST/'res/drawable-nodpi/aurora_logo.png').read_bytes())
        self.assertFalse(list(RES.glob('mipmap-*/ic_launcher*')))
        credit = (SRC/'ShareCredit.kt').read_text()
        self.assertIn('const val APP = "Geverna Studio"', credit)
        self.assertIn('R.drawable.brand_logo', credit)
        self.assertIn('Text("Geverna Studio"', (SRC/'ui/LibraryScreen.kt').read_text())

    def test_studio_brand_not_theme_name(self):
        panel = (HOST/'kotlin/com/geverna/presentation/ui/studio/GevernaStudioPanel.kt').read_text()
        self.assertIn('Text("Geverna Studio"', panel)
        self.assertNotIn('GEVERNA AURORA', panel.upper())
        self.assertIn('measurer.measure("Geverna Studio"', (SRC/'ui/LibraryScreen.kt').read_text())

    def test_public_output_names(self):
        self.assertIn('const val FOLDER = "GevernaStudio"', (SRC/'ModelStorage.kt').read_text())
        self.assertIn('const val FOLDER = "GevernaStudio"', (SRC/'ImageSaver.kt').read_text())
        self.assertIn('Movies/GevernaStudio', (SRC/'npu/VideoWriter.kt').read_text())
        self.assertIn('Music/GevernaStudio', (SRC/'music/MusicAudio.kt').read_text())
        self.assertIn('"geverna-studio-" + id', (SRC/'HarnessViewModel.kt').read_text())

    def test_legacy_keys_and_theme(self):
        self.assertIn('const val NIGHTMARE = "nightmare"', (SRC/'PngInfo.kt').read_text())
        self.assertIn('LEGACY_ERROR_HEADER', (SRC/'ErrorReport.kt').read_text())
        self.assertIn('Theme.GevernaStudio', (STUDIO/'AndroidManifest.xml').read_text())
        self.assertIn('Theme.GevernaStudio', (RES/'values/themes.xml').read_text())

if __name__ == '__main__': unittest.main()
