import importlib.util
from pathlib import Path
from tempfile import TemporaryDirectory
import unittest
from zipfile import ZipFile, ZIP_DEFLATED

ROOT = Path(__file__).resolve().parents[2]
spec = importlib.util.spec_from_file_location('apk_size_report', ROOT / 'scripts/ci/apk-size-report.py')
audit = importlib.util.module_from_spec(spec)
spec.loader.exec_module(audit)


class ApkSizeReportTest(unittest.TestCase):
    def apk(self, path, universal=True):
        with ZipFile(path, 'w', compression=ZIP_DEFLATED) as z:
            z.writestr('classes.dex', b'x' * 100)
            z.writestr('lib/arm64-v8a/liblitertlm_jni.so', b'arm' * 100)
            if universal:
                z.writestr('lib/x86_64/liblitertlm_jni.so', b'x86' * 100)
            z.writestr('assets/mathjax/tex-svg.js', b'asset' * 100)
        return path

    def test_totals_and_abi_classification(self):
        with TemporaryDirectory() as tmp:
            p = self.apk(Path(tmp) / 'test.apk')
            total, groups, _, abis = audit.inspect(p)
            self.assertEqual(total, sum(groups.values()))
            self.assertEqual(abis, {'arm64-v8a', 'x86_64'})
            self.assertIn('DEX bytecode', groups)
            self.assertIn('Native libraries / x86_64', groups)

    def test_comparison_and_wrong_abi(self):
        with TemporaryDirectory() as tmp:
            d = self.apk(Path(tmp) / 'debug.apk')
            u = self.apk(Path(tmp) / 'universal.apk')
            a = self.apk(Path(tmp) / 'arm.apk', False)
            report = audit.report(d, u, a)
            self.assertIn('Release ARM64', report)
            self.assertIn('ZIP headers / alignment / signing overhead', report)
            with self.assertRaisesRegex(ValueError, 'incorrect ABIs'):
                audit.report(d, u, u)
