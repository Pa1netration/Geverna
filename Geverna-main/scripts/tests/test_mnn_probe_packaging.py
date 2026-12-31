"""Synthetic APK tests for the opt-in MNN packaging gate (no actual Android build)."""
import hashlib
import importlib.util
from pathlib import Path
import tempfile
import unittest
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[2]
spec = importlib.util.spec_from_file_location("mnn_apk_audit", ROOT / "scripts/ci/fdroid-audit.py")
audit = importlib.util.module_from_spec(spec)
spec.loader.exec_module(audit)


class MnnProbePackagingTests(unittest.TestCase):
    def make_apk(self, folder, mode):
        path = Path(folder) / "fake.apk"
        with ZipFile(path, "w") as apk:
            for entry in audit.REQUIRED_NOTICES | {audit.TENSOR_DISPATCH}:
                apk.writestr(entry, b"fixture")
            if mode == "absent":
                return path
            checksums = []
            for entry in sorted(audit.MNN_PROBE_LIBRARIES):
                data = entry.encode()
                checksums.append(hashlib.sha256(data).hexdigest() + "  " + entry.removeprefix("lib/"))
                apk.writestr(entry, b"changed" if mode == "tamper" else data)
            apk.writestr("assets/mnn-probe-notices/LICENSE", "fixture")
            apk.writestr("assets/mnn-probe-notices/SOURCE.txt", "d407447ed56c4121a11ccbd266dc184ca1ead0c2")
            apk.writestr("assets/mnn-probe-notices/SHA256SUMS.txt", "\n".join(checksums) + "\n")
        return path

    def test_opt_in_requires_both_libraries_and_notices(self):
        with tempfile.TemporaryDirectory() as folder:
            apk = self.make_apk(folder, "absent")
            audit.audit_apk(apk)
            with self.assertRaisesRegex(ValueError, "Missing or empty MNN"):
                audit.audit_apk(apk, True)

    def test_opt_in_allows_verified_probe_but_default_is_strict(self):
        with tempfile.TemporaryDirectory() as folder:
            apk = self.make_apk(folder, "valid")
            audit.audit_apk(apk, True)
            with self.assertRaisesRegex(ValueError, "Unexpected native"):
                audit.audit_apk(apk)

    def test_tampered_probe_is_rejected(self):
        with tempfile.TemporaryDirectory() as folder:
            with self.assertRaisesRegex(ValueError, "checksum mismatch"):
                audit.audit_apk(self.make_apk(folder, "tamper"), True)
