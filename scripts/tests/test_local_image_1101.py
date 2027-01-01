"""Source integration checks; Android Compose and native inference require a device."""
from pathlib import Path
import unittest
import xml.etree.ElementTree as ET
ROOT = Path(__file__).resolve().parents[2]
SRC = ROOT/'studio-engine/app/src/main/java/com/geverna/studio/engine'

class LocalImageTests(unittest.TestCase):
    def test_runtime_parameters(self):
        code = (SRC/'QuickImage.kt').read_text()
        for field in ('steps', 'cfg', 'scheduler', 'aspect'):
            self.assertIn(f'sampler["{field}"]', code)
        self.assertIn('params = sampler', code)
        self.assertIn('spec.serves(context, it)', code)
        self.assertIn('spec.availableResolutions(context)', code)
        self.assertIn('if (spec.fixedCanvas) return emptyList()', code)
        self.assertIn('Family.SD15 || spec.family == Family.SDXL', code)
    def test_revalidate_before_workflow(self):
        code = (SRC/'HarnessViewModel.kt').read_text().split('internal fun startQuickImage(',1)[1].split('fun runCanvas()',1)[0]
        for check in ('LocalMediaResources.refusalMessage', 'options.allowed(', 'spec.serves(getApplication(), res)'):
            self.assertLess(code.index(check), code.index('QuickImage.workflow('))
        self.assertIn('runCanvas()?.let { quickNotice = it }',code)
    def test_ui_wiring(self):
        code = (SRC/'ui/QuickImageScreen.kt').read_text()
        for label in ('Render resolution','Output aspect ratio','Save preset','Load preset','Reset settings','Sampler'):
            self.assertIn('"'+label+'"', code)
        self.assertIn('seedValid && validOptions',code)
        self.assertIn('else seedText, options)', code)
        self.assertIn('rememberSaveable(id)',code)
        self.assertIn('saved.allowed(id, sizes, aspects, samplers, tuning)',code)
    def test_private_presets(self):
        code = (SRC/'QuickImagePresets.kt').read_text()
        self.assertIn('Context.MODE_PRIVATE',code)
        self.assertIn('"$id/saved"',code)
        for key in ('prompt','negative','seed','apiKey'):
            self.assertNotIn('putString("$id/'+key,code)
        for filename in ('backup_rules','data_extraction_rules'):
            tree = ET.parse(ROOT/'app/src/main/res/xml'/f'{filename}.xml')
            sections = [tree.getroot()] if filename == 'backup_rules' else list(tree.getroot())
            for section in sections:
                self.assertTrue(any(e.get('path')=='geverna_studio_quick_image_presets_v1.xml' and e.get('domain')=='sharedpref' for e in section.findall('exclude')))
    def test_existing_safety_path(self):
        code = (SRC/'QuickImage.kt').read_text()
        self.assertIn('!spec.mature',code)
        self.assertIn('MediaOutputNode.name',code)
        self.assertIn('MediaOutputNode.AUTOSAVE',code)
        self.assertIn('SdSampler.typeFor(spec.family, false)',code)
        self.assertNotIn('http://',code)
        self.assertNotIn('https://',code)

if __name__ == '__main__': unittest.main()
