import copy
import hashlib
import json
import subprocess
import tempfile
import unittest
from pathlib import Path
from validate_classifier_evidence import parse, assess

class EvidenceTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.tmp = tempfile.TemporaryDirectory(); cls.root = Path(cls.tmp.name)
        cls.key = cls.root/'key.pem'; cls.pub=cls.root/'pub.pem'
        subprocess.run(['openssl','genpkey','-algorithm','EC','-pkeyopt','ec_paramgen_curve:P-256','-out',str(cls.key)],check=True,capture_output=True)
        subprocess.run(['openssl','pkey','-in',str(cls.key),'-pubout','-out',str(cls.pub)],check=True,capture_output=True)
    @classmethod
    def tearDownClass(cls): cls.tmp.cleanup()
    def setUp(self):
        self.paths={}; entries=[]
        for role, groups in [('input_classifier',['ms','en']),('output_classifier',['image'])]:
            data=role.encode(); p=self.root/role; p.write_bytes(data); self.paths[role]=p
            entries.append(dict(role=role,sha256=hashlib.sha256(data).hexdigest(),bytes=len(data),datasetSha256='a'*64,protocolSha256='b'*64,offline=True,device='Android arm64-v8a',groups={g:dict(tp=90,tn=80,fp=20,fn=10,unavailable=3,error=2) for g in groups}))
        self.d=dict(schema='geverna-classifier-evaluation-v1',runtime='ONNX Runtime Android 1.23.2',classifiers=entries)
    def parse(self): return parse(json.dumps(self.d).encode())
    def signed(self):
        p=self.root/'manifest'; s=self.root/'sig'; p.write_text(json.dumps(self.d))
        subprocess.run(['openssl','dgst','-sha256','-sign',str(self.key),'-out',str(s),str(p)],check=True,capture_output=True)
        return p,s
    def test_metrics(self):
        _,m=self.parse(); g=m['input_classifier']['ms']; self.assertAlmostEqual(g['recall'],.9); self.assertAlmostEqual(g['falsePositiveRate'],.2); self.assertAlmostEqual(g['decisionCoverage'],200/205)
    def test_valid_signature_and_artifacts(self):
        p,s=self.signed(); r=assess(p,s,self.pub,self.paths); self.assertTrue(r['signatureVerified']); self.assertTrue(all(r['artifactMatches'].values())); self.assertTrue(r['reportedMetrics']); self.assertFalse(r['generationEnabled']); self.assertFalse(r['contentSafetyValidated'])
    def test_tampered_manifest(self):
        p,s=self.signed(); p.write_bytes(p.read_bytes()+b' '); self.assertFalse(assess(p,s,self.pub,self.paths)['signatureVerified'])
    def test_tampered_model(self):
        p,s=self.signed(); self.paths['input_classifier'].write_bytes(b'changed'); r=assess(p,s,self.pub,self.paths); self.assertFalse(r['artifactMatches']['input_classifier']); self.assertFalse(r['reportedMetrics'])
    def test_missing_model(self):
        p,s=self.signed(); self.paths['output_classifier'].unlink(); self.assertFalse(assess(p,s,self.pub,self.paths)['artifactMatches']['output_classifier'])
    def test_missing_language(self):
        del self.d['classifiers'][0]['groups']['ms']; self.assertRaises(ValueError,self.parse)
    def test_duplicate_role(self):
        self.d['classifiers'][1]=copy.deepcopy(self.d['classifiers'][0]); self.assertRaises(ValueError,self.parse)
    def test_wrong_runtime(self):
        self.d['runtime']='other'; self.assertRaises(ValueError,self.parse)
    def test_online(self):
        self.d['classifiers'][0]['offline']=False; self.assertRaises(ValueError,self.parse)
    def test_negative(self):
        self.d['classifiers'][0]['groups']['ms']['fn']=-1; self.assertRaises(ValueError,self.parse)
    def test_boolean(self):
        self.d['classifiers'][0]['groups']['ms']['tp']=True; self.assertRaises(ValueError,self.parse)
    def test_empty_class(self):
        self.d['classifiers'][0]['groups']['ms'].update(tp=0,fn=0); self.assertRaises(ValueError,self.parse)
    def test_invalid_hash(self):
        self.d['classifiers'][0]['datasetSha256']='bad'; self.assertRaises(ValueError,self.parse)
    def test_duplicate_json_key(self):
        self.assertRaises(ValueError,parse,b'{"schema":"a","schema":"b"}')
    def test_undefined_precision(self):
        self.d['classifiers'][0]['groups']['ms'].update(tp=0,fp=0); self.assertIsNone(self.parse()[1]['input_classifier']['ms']['precision'])
