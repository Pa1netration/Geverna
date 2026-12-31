import hashlib
import importlib.util
import json
import tempfile
import unittest
from pathlib import Path
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[2]
SRC = ROOT / 'studio-engine/app/src/main/java/com/geverna/studio/engine'
MANIFEST = ROOT / 'scripts/ci/studio-chat-retired.json'
SPEC = importlib.util.spec_from_file_location('remove_chat', ROOT / 'scripts/ci/remove-studio-chat.py')
MOD = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(MOD)

class StudioMediaOnlyTest(unittest.TestCase):
    def test_retired_sources_absent(self):
        for path in json.loads(MANIFEST.read_text()):
            self.assertFalse((ROOT / path).exists(), path)
        self.assertFalse(list((SRC / 'agent').glob('*.kt')))

    def test_no_chat_navigation(self):
        for name in ('MainActivity.kt', 'Prefs.kt', 'HarnessViewModel.kt', 'canvas/CanvasScreen.kt', 'ui/SettingsScreen.kt'):
            code = (SRC / name).read_text()
            for symbol in ('MainView.AGENT', 'hideChat', 'agentContent', 'AgentSession(', 'AgentScreen('):
                self.assertNotIn(symbol, code, name)
        self.assertIn('MODELS, FLOWS, RESULTS, NODES, GRAPH;', (SRC / 'Prefs.kt').read_text())
        self.assertIn('savedView == "AGENT"', (SRC / 'Prefs.kt').read_text())

    def test_chat_resources_absent(self):
        for p in (ROOT / 'studio-engine/app/src/main/res').glob('values*/strings.xml'):
            for element in ET.parse(p).getroot():
                key = element.get('name', '')
                self.assertFalse(key.startswith('agent_') or key.startswith('views_hide_chat') or key == 'views_info_chat', key)

    def test_cleanup_refuses_local_changes_atomically(self):
        with tempfile.TemporaryDirectory() as d:
            root = Path(d)
            (root/'a').write_bytes(b'a')
            (root/'b').write_bytes(b'edited')
            m = root/'manifest.json'
            m.write_text(json.dumps({'a':hashlib.sha256(b'a').hexdigest(), 'b':hashlib.sha256(b'b').hexdigest()}))
            with self.assertRaises(ValueError): MOD.remove(root,m)
            self.assertTrue((root/'a').exists())
            (root/'b').write_bytes(b'b')
            self.assertEqual(MOD.remove(root,m),2)
            self.assertEqual(MOD.remove(root,m),0)

if __name__ == '__main__': unittest.main()
