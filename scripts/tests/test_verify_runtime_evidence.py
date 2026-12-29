import hashlib, json, tempfile, unittest, subprocess
from pathlib import Path
from verify_runtime_evidence import assess, parse_manifest, ROLES

class EvidenceTests(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory(); self.addCleanup(self.tmp.cleanup)
        self.p = Path(self.tmp.name)
        self.paths = {}
        entries = []
        for role in sorted(ROLES):
            b = ('synthetic fixture '+role).encode(); path = self.p/role; path.write_bytes(b); self.paths[role]=path
            entries.append(dict(role=role,publisher='Fixture',revision='test',license='test only',source='https://example.invalid',bytes=len(b),sha256=hashlib.sha256(b).hexdigest()))
        self.data = dict(schema='geverna-review-v1',runtime='MNN 3.6.1',artifacts=entries)
        self.m=self.p/'manifest'; self.s=self.p/'sig'; self.k=self.p/'pub'; private=self.p/'private'
        subprocess.run(['openssl','genpkey','-algorithm','EC','-pkeyopt','ec_paramgen_curve:P-256','-out',str(private)],check=True,capture_output=True)
        subprocess.run(['openssl','pkey','-in',str(private),'-pubout','-out',str(self.k)],check=True,capture_output=True)
        self.m.write_text(json.dumps(self.data)); subprocess.run(['openssl','dgst','-sha256','-sign',str(private),'-out',str(self.s),str(self.m)],check=True,capture_output=True)
    def run_assessment(self): return assess(self.m,self.s,self.k,self.paths)
    def test_valid_signature_and_bytes(self):
        r=self.run_assessment(); self.assertTrue(r['signatureVerified']); self.assertEqual(r['artifactMatches'],dict.fromkeys(ROLES,True)); self.assertFalse(r['generationEnabled']); self.assertFalse(r['runtimeValidated'])
    def test_changed_manifest(self):
        self.m.write_bytes(self.m.read_bytes()+b' '); self.assertFalse(self.run_assessment()['signatureVerified'])
    def test_changed_artifact(self):
        self.paths['diffusion'].write_bytes(b'bad'); self.assertFalse(self.run_assessment()['artifactMatches']['diffusion'])
    def test_missing_artifact(self):
        self.paths['input_classifier'].unlink(); self.assertFalse(self.run_assessment()['artifactMatches']['input_classifier'])
    def test_bad_signature(self):
        self.s.write_bytes(b'bad'); self.assertFalse(self.run_assessment()['signatureVerified'])
    def test_duplicate_role(self):
        self.data['artifacts'][1]=self.data['artifacts'][0]; self.assertRaises(ValueError,parse_manifest,json.dumps(self.data))
    def test_duplicate_key(self): self.assertRaises(ValueError,parse_manifest,b'{"schema":1,"schema":2}')
    def test_wrong_runtime(self):
        self.data['runtime']='other'; self.assertRaises(ValueError,parse_manifest,json.dumps(self.data))
    def test_missing_key(self):
        self.k.unlink(); self.assertFalse(self.run_assessment()['signatureVerified'])
