import unittest
from test_fdroid_onnx_allowlist import OnnxAllowlistTests, audit

class DjlRuntimeTests(unittest.TestCase):
    def check(self, abis, omit=None, empty=None, extra=None):
        files = {audit.NDK_NOTICE: b'notice fixture'}
        for abi in abis:
            for name in ('libdjl_tokenizer.so', 'libc++_shared.so'):
                files[f'lib/{abi}/{name}'] = b'fixture'
        if omit: files.pop(omit)
        if empty: files[empty] = b''
        files.update(extra or {})
        OnnxAllowlistTests().check_apk(extra=files)
    def test_arm64(self): self.check(['arm64-v8a'])
    def test_universal(self): self.check(audit.ABIS)
    def test_missing_runtime(self):
        with self.assertRaisesRegex(ValueError, 'DJL runtime dependency'): self.check(['arm64-v8a'], omit='lib/arm64-v8a/libc++_shared.so')
    def test_wrong_abi(self):
        with self.assertRaisesRegex(ValueError, 'DJL runtime dependency'): self.check(['arm64-v8a'], omit='lib/arm64-v8a/libc++_shared.so', extra={'lib/x86_64/libc++_shared.so':b'x'})
    def test_empty_runtime(self):
        with self.assertRaisesRegex(ValueError, 'DJL runtime dependency'): self.check(['arm64-v8a'], empty='lib/arm64-v8a/libc++_shared.so')
    def test_missing_notice(self):
        with self.assertRaisesRegex(ValueError, 'DJL runtime dependency'): self.check(['arm64-v8a'], omit=audit.NDK_NOTICE)
    def test_empty_notice(self):
        with self.assertRaisesRegex(ValueError, 'DJL runtime dependency'): self.check(['arm64-v8a'], empty=audit.NDK_NOTICE)
    def test_unapproved_runtime_name(self):
        with self.assertRaisesRegex(ValueError, 'Unexpected'): self.check(['arm64-v8a'], extra={'lib/arm64-v8a/libc++_extra.so':b'x'})
