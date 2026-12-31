import unittest
from pathlib import Path
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[2]
STUDIO = ROOT / 'studio-engine/app/src/main'
UI = STUDIO / 'java/com/geverna/studio/engine/ui'

class StudioHeaderCleanupTests(unittest.TestCase):
    def test_brand_has_no_version_subtitle(self):
        body = (UI/'LibraryScreen.kt').read_text().split('fun BrandMark(', 1)[1].split('\n/**', 1)[0]
        self.assertIn('Text("Geverna Studio"', body)
        self.assertNotIn('Text("v$version"', body)

    def test_promotional_menu_removed_in_all_languages(self):
        drawer = (UI/'ShellDrawer.kt').read_text()
        for word in ('SupportDialog', 'COFFEE_URL', 'AFDIAN_URL', 'drawer_support', 'support_coffee'):
            self.assertNotIn(word, drawer)
        for path in (STUDIO/'res').glob('values*/strings.xml'):
            keys = {e.get('name') for e in ET.parse(path).getroot()}
            self.assertFalse(keys & {'drawer_support', 'support_title', 'support_coffee', 'support_afdian', 'support_body', 'support_more', 'support_npuforge', 'support_facefusion'}, path)
            self.assertIn('studio_licenses', keys)

    def test_attribution_still_accessible(self):
        drawer = (UI/'ShellDrawer.kt').read_text()
        self.assertIn('StudioLicensesDialog', drawer)
        self.assertIn('context.assets.open("studio-engine-notices/$file")', drawer)
        for name in ('NOTICE', 'LICENSE'):
            self.assertEqual((STUDIO/'assets/studio-engine-notices'/name).read_bytes(), (ROOT/'studio-engine'/name).read_bytes())

if __name__ == '__main__': unittest.main()
