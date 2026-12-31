import hashlib
import importlib.util
import json
import tempfile
import unittest
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
STUDIO = ROOT/'studio-engine/app/src/main'
NS = 'com.geverna.studio.engine'
LEGACY = STUDIO/'java/com/abrah/nightmare/vlm/VlmNative.kt'
MANIFEST = ROOT/'scripts/ci/studio-namespace-migration.json'
SPEC = importlib.util.spec_from_file_location('migration', ROOT/'scripts/ci/apply-studio-namespace-migration.py')
MIGRATION = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(MIGRATION)

class StudioNamespaceMigrationTests(unittest.TestCase):
    def test_old_paths_absent_and_new_paths_present(self):
        moves = json.loads(MANIFEST.read_text())['moves']
        self.assertGreater(len(moves), 800)
        for item in moves:
            self.assertFalse((ROOT/item['old']).exists(), item['old'])
            self.assertTrue((ROOT/item['new']).is_file(), item['new'])

    def test_legacy_vlm_only(self):
        self.assertEqual(list((STUDIO/'java/com/abrah/nightmare').rglob('*.kt')), [LEGACY])
        self.assertIn('package com.abrah.nightmare.vlm', LEGACY.read_text())
        self.assertIn('import com.abrah.nightmare.vlm.VlmNative', (STUDIO/'java/com/geverna/studio/engine/vlm/VlmService.kt').read_text())
        self.assertIn('com.abrah.nightmare.vlm.VlmNative$Sink', (STUDIO.parent.parent/'proguard-rules.pro').read_text())

    def test_namespace_and_component_registration(self):
        self.assertIn(f'namespace = "{NS}"', (STUDIO.parent.parent/'build.gradle.kts').read_text())
        a = '{http://schemas.android.com/apk/res/android}'
        app = ET.parse(STUDIO/'AndroidManifest.xml').getroot().find('application')
        for child in app:
            name = child.get(a+'name', '')
            if child.tag in ('activity', 'activity-alias', 'service', 'provider') and name != 'ai.onnxruntime.TelemetryInitializer':
                self.assertTrue(name.startswith(NS+'.'), name)
        self.assertIn('applicationId = "com.geverna.ai"', (ROOT/'app/build.gradle.kts').read_text())

    def test_owned_jni_references(self):
        for p in (STUDIO/'cpp').rglob('*'):
            if p.suffix not in ('.c', '.cpp', '.h', '.hpp'): continue
            text = p.read_text(errors='replace')
            self.assertNotIn('Java_com_abrah_nightmare_', text, p)
            self.assertNotIn('com/abrah/nightmare/', text, p)
        self.assertIn('Java_com_geverna_studio_engine_', (STUDIO/'cpp/nmjs.c').read_text())

    def test_cleanup_preserves_modified_files(self):
        with tempfile.TemporaryDirectory() as d:
            root = Path(d)
            (root/'old.kt').write_bytes(b'base')
            (root/'new.kt').write_bytes(b'new')
            manifest = root/'moves.json'
            manifest.write_text(json.dumps({'moves':[{'old':'old.kt','new':'new.kt','old_sha256':hashlib.sha256(b'base').hexdigest()}]}))
            self.assertEqual(MIGRATION.migrate(root, manifest, check=True),1)
            (root/'old.kt').write_bytes(b'local edit')
            with self.assertRaises(ValueError): MIGRATION.migrate(root, manifest)
            self.assertEqual((root/'old.kt').read_bytes(),b'local edit')
            (root/'old.kt').write_bytes(b'base')
            self.assertEqual(MIGRATION.migrate(root, manifest),1)
            self.assertFalse((root/'old.kt').exists())
            self.assertEqual(MIGRATION.migrate(root, manifest),0)

if __name__ == '__main__': unittest.main()
