import tempfile
import unittest
import warnings
import zipfile
from pathlib import Path
from audit_backend_metadata import inspect_archive, MAX_METADATA

FIXTURE = {
    'LICENSE': 'Attribution-NonCommercial 4.0',
    'NOTICE': 'xororz/local-dream\nQualcomm\nMNN 3.2.1\nOpenNSFW2',
    'backend/deps.lock': 'MNN ' + 'a' * 40 + ' Apache-2.0',
    'backend/CMakeLists.txt': 'set(MNN_BUILD_SHARED_LIBS OFF)\nset(NM_QAIRT_VERSION 2.49.0.260730)',
    'app/build.gradle.kts': 'minSdk = 31\nabiFilters += "arm64-v8a"\nimplementation("com.microsoft.onnxruntime:onnxruntime-android:1.29.0")',
}

class AuditTests(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.path = Path(self.tmp.name) / 'source.zip'

    def write(self, files=None, extra=()):
        with warnings.catch_warnings():
            warnings.simplefilter('ignore', UserWarning)
            with zipfile.ZipFile(self.path, 'w') as z:
                for key, value in (FIXTURE if files is None else files).items():
                    z.writestr('source/' + key, value)
                for name, value in extra:
                    z.writestr(name, value)

    def test_metadata(self):
        self.write()
        d = inspect_archive(self.path)['sourceDeclarations']
        self.assertEqual(d['mnnRevision'], 'a' * 40)
        self.assertEqual(d['mnnVersionMentioned'], '3.2.1')
        self.assertTrue(d['mnnStaticBuildDeclared'])
        self.assertEqual(d['minSdk'], 31)
        self.assertTrue(d['arm64FilterDeclared'])
        self.assertEqual(d['onnxAndroidVersion'], '1.29.0')

    def test_license_flags(self):
        self.write()
        d = inspect_archive(self.path)['sourceDeclarations']
        self.assertTrue(d['nonCommercialLicenseTextPresent'])
        self.assertTrue(d['localDreamAttributionPresent'])

    def test_never_approves(self):
        self.write()
        d = inspect_archive(self.path)
        for key in ('rightsVerified', 'abiValidated', 'contentSafetyValidated', 'externalBackendIntegrated', 'generationEnabled'):
            self.assertIs(d[key], False)
        self.assertEqual(d['decision'], 'BLOCKED')

    def test_digest_changes(self):
        self.write()
        old = inspect_archive(self.path)['metadataSha256']['NOTICE']
        self.write(dict(FIXTURE, NOTICE='changed'))
        self.assertNotEqual(old, inspect_archive(self.path)['metadataSha256']['NOTICE'])

    def test_missing_metadata(self):
        self.write({k:v for k,v in FIXTURE.items() if k != 'LICENSE'})
        with self.assertRaises(ValueError): inspect_archive(self.path)

    def test_duplicate_path(self):
        self.write(extra=[('source/LICENSE','duplicate')])
        with self.assertRaises(ValueError): inspect_archive(self.path)

    def test_path_traversal(self):
        self.write(extra=[('../outside','no')])
        with self.assertRaises(ValueError): inspect_archive(self.path)

    def test_oversized_metadata(self):
        self.write(dict(FIXTURE, NOTICE='x' * (MAX_METADATA+1)))
        with self.assertRaises(ValueError): inspect_archive(self.path)

    def test_ambiguous_root(self):
        self.write(extra=[('other/backend/deps.lock','other')])
        with self.assertRaises(ValueError): inspect_archive(self.path)

    def test_no_extraction(self):
        self.write(extra=[('source/never-run.sh','exit 1')])
        before = set(Path(self.tmp.name).iterdir())
        inspect_archive(self.path)
        self.assertEqual(before, set(Path(self.tmp.name).iterdir()))

    def test_unknown_declarations(self):
        self.write(dict(FIXTURE, NOTICE='unknown', **{'backend/deps.lock':'unknown'}))
        d = inspect_archive(self.path)['sourceDeclarations']
        self.assertIsNone(d['mnnRevision'])
        self.assertIsNone(d['mnnVersionMentioned'])

if __name__ == '__main__': unittest.main()
