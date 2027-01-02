import json, re, unittest
from pathlib import Path
ROOT=Path(__file__).resolve().parents[2]
SRC=ROOT/'app/src/main/kotlin/com/geverna'
class LocalPlugins11031(unittest.TestCase):
    def test_selection_menu(self):
        s=(SRC/'presentation/ui/chat/ChatDialogs.kt').read_text().split('internal fun ChatModelMenu(',1)[1].split('fun ChatTitleDialog(',1)[0]
        for t in ['DropdownMenu(', 'downloadedLocalModels.map', 'cloudOptions[uid].orEmpty()', 'onSelected(uid, option.id); onDismissRequest()']:
            self.assertIn(t,s)
        for t in ['OutlinedTextField', 'SmartModelPolicy', 'Enter model ID', 'Update Models', 'LocalModelPicker']:
            self.assertNotIn(t,s)
    def test_composer(self):
        s=(SRC/'presentation/ui/chat/ChatScreen.kt').read_text()
        self.assertIn('modelMenu = {',s); self.assertIn('mapOf(uid to model)',s)
        self.assertIn('maxWidth >= 320.dp',s); self.assertIn('maxLines = 2',s)
    def test_fallback(self):
        s=(SRC/'data/agent/provider/LiteRtLmAdapter.kt').read_text()
        self.assertIn('tool.definition.readOnly &&',s); self.assertIn('tool.definition.name == "web_search"',s)
        self.assertIn('}.take(8)',s); self.assertIn('definitions.length > 6000',s)
        self.assertIn('if (selection == null)',s); self.assertIn('return@flow',s)
        self.assertIn('if (fallbackTools.isNotEmpty() && latestAttachments.isNotEmpty())',s)
        self.assertIn('fallbackTools.associateBy',s); self.assertIn('val registeredTools = if (toolsCapable) boundTools else emptyList()',s)
    def test_read_only_schema(self):
        s=(SRC/'data/agent/provider/LocalPluginPlan.kt').read_text()
        self.assertIn('it.name == name && it.readOnly',s); self.assertIn('containsAll(required)',s); self.assertIn('containsAll(args.keys)',s); self.assertIn('value.longOrNull',s)
    def test_catalog_candidates(self):
        data=json.loads((ROOT/'model_catalog.json').read_text()); models={m['id']:m for m in data['models']}
        self.assertEqual(data,json.loads((ROOT/'app/src/main/assets/model_catalog.json').read_text()))
        self.assertEqual(len(models),18)
        for id in ['qwen3.5-4b-int4','gemma-4-e4b-it']:
            m=models[id]; self.assertIn('Experimental',m['displayName']); self.assertEqual(m['supportedAccelerators'],['cpu']); self.assertRegex(m['downloadUrl'],r'/resolve/[a-f0-9]{40}/[^/]+\.litertlm\?download=true$'); self.assertGreater(m['sizeInBytes'],0)
        self.assertFalse(models['qwen3.5-4b-int4']['capabilities']['tools']); self.assertTrue(models['gemma-4-e4b-it']['capabilities']['tools'])
    def test_version_runtime(self):
        s=(ROOT/'app/build.gradle.kts').read_text(); self.assertIn('versionCode = 147',s); self.assertIn('versionName = "1.10.3"',s)
        self.assertIn('litertlm = "0.17.0"',(ROOT/'gradle/libs.versions.toml').read_text())
if __name__=='__main__': unittest.main()
