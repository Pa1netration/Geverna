import re
import unittest
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
APP = ROOT / 'app'
STUDIO = ROOT / 'studio-engine/app'
SRC = STUDIO / 'src/main/java/com/geverna/studio/engine'
A = '{http://schemas.android.com/apk/res/android}'

class BuiltInStudioTests(unittest.TestCase):
    def test_single_application_module(self):
        self.assertIn('id("com.android.library")', (STUDIO/'build.gradle.kts').read_text())
        self.assertNotIn('applicationId =', (STUDIO/'build.gradle.kts').read_text())
        self.assertIn('implementation(project(":studio-engine"))', (APP/'build.gradle.kts').read_text())
        self.assertIn('applicationId = "com.geverna.ai"', (APP/'build.gradle.kts').read_text())
    def test_internal_entry_only(self):
        app = ET.parse(STUDIO/'src/main/AndroidManifest.xml').getroot().find('application')
        self.assertNotIn(A+'name',app.attrib)
        self.assertFalse(app.findall('.//intent-filter'))
        activity = app.find('activity')
        self.assertEqual(activity.get(A+'exported'),'false')
        self.assertEqual(activity.get(A+'process'),':studio')
        self.assertTrue(all(e.get(A+'exported')=='false' for e in app.findall('service')+app.findall('activity-alias')))
    def test_in_package_navigation(self):
        p = APP/'src/main/kotlin/com/geverna/presentation/ui/studio/GevernaStudioPanel.kt'
        text=p.read_text()
        self.assertIn('setClassName(context.packageName, "com.geverna.studio.engine.MainActivity")',text)
        self.assertNotIn('getLaunchIntentForPackage',text)
        self.assertIn('"Open Geverna Studio" to "home"',text)
        activity=(SRC/'MainActivity.kt').read_text()
        for section in ('image','video','music','all','quick-image','home'):self.assertIn('"'+section+'"',activity)
    def test_storage_cleanup_boundary(self):
        text=(SRC/'TempCleaner.kt').read_text()
        self.assertIn('context.studioCacheDir',text)
        self.assertNotIn('context.cacheDir',text)
        paths=(SRC/'StudioPaths.kt').read_text()
        self.assertIn('private const val ROOT = "geverna_studio"',paths)
        self.assertIn('geverna_studio/share/', (STUDIO/'src/main/res/xml/studio_file_paths.xml').read_text())
    def test_required_safety_controls_retained(self):
        p=(SRC/'Prefs.kt').read_text()
        self.assertIn('contentFilter = true',p)
        self.assertIn('matureContent = false',p)
        self.assertIn('fun enabled(ctx: Context): Boolean = false',(SRC/'api/ApiSettings.kt').read_text())
        self.assertIn('COULD_NOT_CHECK',(SRC/'ContentFilter.kt').read_text())
    def test_required_media_sources(self):
        for name in ['BackendProcess.kt','Executor.kt','npu/WanVideoNode.kt','music/MusicEngine.kt','music/MusicNode.kt','DitEngine.kt']:
            self.assertTrue((SRC/name).is_file(),name)
        for name in ['LICENSE','NOTICE']:
            self.assertTrue((STUDIO/'src/main/assets/studio-engine-notices'/name).is_file())
    def test_ci_one_final_apk(self):
        wf=(ROOT/'.github/workflows/built-in-studio.yml').read_text()
        self.assertIn(':app:assembleRelease -PgevernaBuiltInStudio=true',wf)
        self.assertIn('signed/Geverna-1.10.2-studio-arm64.apk',wf)
        self.assertNotIn('assembleDebug',wf)
        self.assertFalse((ROOT/'.github/workflows/studio-companion-build.yml').exists())
    def test_no_resource_collision(self):
        def resources(root):
            out=set()
            for f in root.glob('*/*'):
                if not f.is_file():continue
                typ=f.parent.name.split('-')[0]
                if typ=='values':
                    for e in ET.parse(f).getroot():
                        if 'name' in e.attrib:out.add((e.tag,e.get('name')))
                else:out.add((typ,f.name.split('.')[0]))
            return out
        self.assertFalse(resources(APP/'src/main/res') & resources(STUDIO/'src/main/res'))

if __name__ == '__main__': unittest.main()
