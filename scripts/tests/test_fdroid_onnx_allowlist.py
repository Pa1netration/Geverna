import hashlib
import importlib.util
from pathlib import Path
import tempfile
import unittest
import warnings
from zipfile import ZipFile

spec = importlib.util.spec_from_file_location('fdroid_audit', Path(__file__).resolve().parents[1] / 'ci/fdroid-audit.py')
audit = importlib.util.module_from_spec(spec)
spec.loader.exec_module(audit)

class OnnxAllowlistTests(unittest.TestCase):
    def check_apk(self, abis=(), extra=None, remove=None, duplicate=False):
        files = {name: b'fixture' for name in audit.REQUIRED_NOTICES | {audit.TENSOR_DISPATCH} | audit.MNN_PROBE_LIBRARIES | audit.MNN_PROBE_NOTICES}
        files['assets/mnn-probe-notices/SOURCE.txt'] = b'd407447ed56c4121a11ccbd266dc184ca1ead0c2'
        files['assets/mnn-probe-notices/SHA256SUMS.txt'] = '\n'.join(f'{hashlib.sha256(files[n]).hexdigest()}  {n[4:]}' for n in sorted(audit.MNN_PROBE_LIBRARIES)).encode()
        for abi in abis:
            for name in ('libonnxruntime.so','libonnxruntime4j_jni.so'):
                files[f'lib/{abi}/{name}'] = b'fixture'
        files.update(extra or {})
        if remove: del files[remove]
        with tempfile.TemporaryDirectory() as folder:
            path = Path(folder)/'fixture.apk'
            with ZipFile(path,'w') as apk:
                for name, data in files.items(): apk.writestr(name,data)
                if duplicate:
                    with warnings.catch_warnings():
                        warnings.simplefilter('ignore',UserWarning)
                        apk.writestr(audit.TENSOR_DISPATCH,b'duplicate')
            audit.audit_apk(path,require_mnn_probe=True)
    def test_existing_baseline(self): self.check_apk()
    def test_arm64(self): self.check_apk(('arm64-v8a',))
    def test_universal(self): self.check_apk(audit.ABIS)
    def test_unknown_library(self):
        with self.assertRaisesRegex(ValueError,'Unexpected'): self.check_apk(extra={'lib/arm64-v8a/libunknown.so':b'x'})
    def test_unknown_abi(self):
        with self.assertRaisesRegex(ValueError,'Unexpected'): self.check_apk(('riscv64',))
    def test_wrong_location(self):
        with self.assertRaisesRegex(ValueError,'Unexpected'): self.check_apk(extra={'assets/libonnxruntime.so':b'x'})
    def test_similar_name(self):
        with self.assertRaisesRegex(ValueError,'Unexpected'): self.check_apk(extra={'lib/arm64-v8a/libonnxruntime_extra.so':b'x'})
    def test_vendor_rejection(self):
        with self.assertRaisesRegex(ValueError,'Unexpected'): self.check_apk(extra={'assets/qnn.bin':b'x'})
    def test_mnn_digest(self):
        with self.assertRaisesRegex(ValueError,'checksum mismatch'): self.check_apk(extra={'lib/arm64-v8a/libMNN.so':b'changed'})
    def test_tensor_required(self):
        with self.assertRaisesRegex(ValueError,'Missing or empty required Tensor'): self.check_apk(remove=audit.TENSOR_DISPATCH)
    def test_duplicate(self):
        with self.assertRaisesRegex(ValueError,'Duplicate ZIP'): self.check_apk(duplicate=True)
    def test_notice_required(self):
        with self.assertRaisesRegex(ValueError,'Missing or empty required Tensor'): self.check_apk(remove=sorted(audit.REQUIRED_NOTICES)[0])

if __name__ == '__main__': unittest.main()
