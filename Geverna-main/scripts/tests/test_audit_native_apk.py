import json
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest
import warnings
import zipfile

from audit_native_apk import audit, REQUIRED


class NativeAuditTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.reader = shutil.which('readelf') or shutil.which('llvm-readelf')
        cls.clang = shutil.which('clang')
        if not cls.reader or not cls.clang:
            raise RuntimeError('readelf and clang/lld required for real ELF fixture tests')
        cls.tmp = tempfile.TemporaryDirectory()
        cls.addClassCleanup(cls.tmp.cleanup)
        cls.root = Path(cls.tmp.name)
        cls.files = {}
        for name in sorted(REQUIRED):
            cls.files['lib/arm64-v8a/' + name] = cls.compile(name)
        cls.x86 = cls.compile('libother.so', target='x86_64-linux-android31')
        cls.alias = cls.compile('libalias.so', soname='libMNN.so')
        cls.dependent = cls.compile('libdependent.so', needed=True)
        cls.overlap1 = cls.compile('libone.so', overlap=True)
        cls.overlap2 = cls.compile('libtwo.so', overlap=True)

    @classmethod
    def compile(cls, name, target='aarch64-linux-android31', soname=None, needed=False, overlap=False):
        c = cls.root / (name + '.c')
        c.write_text('extern int gvn_test(void); int probe(void){return gvn_test();}' if needed else
                     'int Java_com_example_fixture_ping(void){return 42;}' if overlap else
                     'int gvn_test(void){return 42;}')
        out = cls.root / name
        command = [cls.clang, '--target='+target, '-fuse-ld=lld', '-nostdlib', '-shared',
                   '-Wl,-soname,'+(soname or name), str(c)]
        if needed:
            command += ['-L'+str(cls.root), '-Wl,--no-as-needed', '-lMNN']
        subprocess.run(command+['-o',str(out)], check=True, capture_output=True)
        return out.read_bytes()

    def run_audit(self, updates=None, remove=(), duplicate=False, only=False):
        files = dict(self.files)
        for n in remove:
            files.pop(n)
        files.update(updates or {})
        apk = self.root/'fixture.apk'
        with zipfile.ZipFile(apk, 'w') as z:
            for n, b in files.items():
                z.writestr(n, b)
            if duplicate:
                with warnings.catch_warnings():
                    warnings.simplefilter('ignore', UserWarning)
                    z.writestr(next(iter(files)), next(iter(files.values())))
        return audit(apk, self.reader, only)

    def test_real_arm64_elf(self):
        r = self.run_audit(only=True)
        self.assertEqual(r['status'], 'STATIC_CHECKS_PASS')
        self.assertEqual(r['libraryCount'], 3)
        self.assertTrue(all(x['machine']==183 and len(x['sha256'])==64 for x in r['libraries']))

    def test_wrong_architecture(self):
        self.assertEqual(self.run_audit({'lib/arm64-v8a/libother.so': self.x86})['status'], 'FAIL')

    def test_non_elf(self):
        self.assertEqual(self.run_audit({'lib/arm64-v8a/libbad.so': b'bad'})['status'], 'FAIL')

    def test_missing_mnn(self):
        self.assertEqual(self.run_audit(remove=['lib/arm64-v8a/libMNN.so'])['status'], 'FAIL')

    def test_duplicate_path(self):
        self.assertEqual(self.run_audit(duplicate=True)['status'], 'FAIL')

    def test_path_traversal(self):
        self.assertEqual(self.run_audit({'lib/arm64-v8a/../bad.so': b'bad'})['status'], 'FAIL')

    def test_soname_collision(self):
        r = self.run_audit({'lib/arm64-v8a/libalias.so': self.alias})
        self.assertTrue(any('ambiguous native provider' in e for e in r['errors']))

    def test_packaged_dependency(self):
        r = self.run_audit({'lib/arm64-v8a/libdependent.so': self.dependent})
        self.assertTrue(any(e['needed']=='libMNN.so' and e['packagedProviders']==['libMNN.so'] for e in r['dependencyEdges']))

    def test_symbol_overlap_is_advisory(self):
        r = self.run_audit({'lib/arm64-v8a/libone.so':self.overlap1,'lib/arm64-v8a/libtwo.so':self.overlap2})
        self.assertTrue(r['selectedSymbolOverlaps'])
        self.assertEqual(r['status'],'STATIC_CHECKS_PASS')

    def test_arm64_only(self):
        self.assertEqual(self.run_audit({'lib/x86_64/libother.so':self.x86},only=True)['status'],'FAIL')

    def test_universal_inventory(self):
        r = self.run_audit({'lib/x86_64/libother.so':self.x86})
        self.assertEqual(r['status'],'STATIC_CHECKS_PASS')
        self.assertEqual(r['abiCounts']['x86_64'],1)

    def test_no_approval(self):
        r = self.run_audit()
        for k in ('generationEnabled','runtimeCompatibilityVerified','contentSafetyValidated','distributionRightsVerified','apkSignatureVerified'):
            self.assertIs(r[k],False)
        json.dumps(r)


if __name__ == '__main__':
    unittest.main()
