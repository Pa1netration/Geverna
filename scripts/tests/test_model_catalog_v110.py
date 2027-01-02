import json
import re
import unittest
from pathlib import Path
from urllib.parse import urlsplit

ROOT = Path(__file__).resolve().parents[2]

class ModelCatalogExpansionTests(unittest.TestCase):
    def setUp(self):
        self.catalog = json.loads((ROOT / 'model_catalog.json').read_text())
        self.models = self.catalog['models']

    def test_bundled_catalog_matches_root(self):
        self.assertEqual(self.catalog, json.loads((ROOT / 'app/src/main/assets/model_catalog.json').read_text()))
        self.assertEqual(self.catalog['catalogVersion'], 9)

    def test_unique_choices_and_public_count(self):
        self.assertEqual(len(self.models), 18)
        self.assertEqual(len({m['id'] for m in self.models}), 18)
        self.assertEqual(sum(not m['isGated'] for m in self.models), 16)
        self.assertEqual([m['id'] for m in self.models if m['isGated']], ['gemma-4-e2b-it', 'gemma-4-e4b-it'])

    def test_new_downloads_pinned_and_context_bounded(self):
        for m in self.models:
            if m['minAppVersion'] not in ('1.1.0', '1.2.0'):
                continue
            url = urlsplit(m['downloadUrl'])
            self.assertEqual((url.scheme, url.netloc), ('https', 'huggingface.co'))
            self.assertRegex(url.path, r'^/litert-community/[^/]+/resolve/[0-9a-f]{40}/[^/]+\.litertlm$')
            self.assertGreater(m['sizeInBytes'], 0)
            self.assertFalse(m['isGated'])
            self.assertFalse(m['capabilities']['tools'])
            self.assertLessEqual(m['defaultConfig']['maxTokens'], m['contextLimit'])

    def test_original_model_ids_present(self):
        self.assertTrue({'qwen2-0.5b-instruct', 'qwen2.5-1.5b-instruct', 'gemma-4-e2b-it'} <= {m['id'] for m in self.models})
