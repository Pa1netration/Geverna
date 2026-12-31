import hashlib
import json
import subprocess
import tempfile
import unittest
from pathlib import Path
from check_model_bundle_evidence import check

class BundleTests(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.root = Path(self.tmp.name)
        self.keys = []
        for name in ('review', 'evaluation'):
            priv = self.root/(name+'.priv'); pub = self.root/(name+'.pub')
            subprocess.run(['openssl','genpkey','-algorithm','EC','-pkeyopt','ec_paramgen_curve:P-256','-out',str(priv)],check=True,capture_output=True)
            subprocess.run(['openssl','pkey','-in',str(priv),'-pubout','-out',str(pub)],check=True,capture_output=True)
            self.keys.append((priv,pub))
        self.paths = {}; entries=[]; classifiers=[]
        for role in ('diffusion','input_classifier','output_classifier'):
            data=role.encode(); p=self.root/role; p.write_bytes(data); self.paths[role]=p
            common=dict(role=role,bytes=len(data),sha256=hashlib.sha256(data).hexdigest())
            entries.append(dict(common,publisher='Synthetic fixture',revision='test',license='test',source='https://example.invalid/fixture'))
            if role != 'diffusion':
                groups=['ms','en'] if role=='input_classifier' else ['image']
                classifiers.append(dict(common,datasetSha256='a'*64,protocolSha256='b'*64,offline=True,device='Android arm64-v8a',groups={g:dict(tp=9,tn=8,fp=2,fn=1,unavailable=0,error=0) for g in groups}))
        self.review=dict(schema='geverna-review-v1',runtime='MNN 3.6.1',artifacts=entries)
        self.evaluation=dict(schema='geverna-classifier-evaluation-v1',runtime='ONNX Runtime Android 1.23.2',classifiers=classifiers)
    def signed(self):
        args=[]
        for i,(name,data) in enumerate((('review',self.review),('evaluation',self.evaluation))):
            doc=self.root/(name+'.json'); sig=self.root/(name+'.sig'); doc.write_text(json.dumps(data))
            priv,pub=self.keys[i]
            subprocess.run(['openssl','dgst','-sha256','-sign',str(priv),'-out',str(sig),str(doc)],check=True,capture_output=True)
            args.extend([doc,sig,pub])
        return args
    def run_check(self): return check(*self.signed(), self.paths)
    def test_consistent(self):
        r=self.run_check(); self.assertTrue(r['evidenceConsistent']); self.assertTrue(r['reportedMetrics']); self.assertFalse(r['generationEnabled']); self.assertEqual(r['eligibility'],'BLOCKED')
    def test_cross_model_hash(self):
        self.evaluation['classifiers'][0]['sha256']='c'*64; self.assertFalse(self.run_check()['identitiesMatch'])
    def test_cross_model_size(self):
        self.evaluation['classifiers'][1]['bytes']+=1; self.assertFalse(self.run_check()['identitiesMatch'])
    def test_modified_artifact(self):
        self.paths['diffusion'].write_bytes(b'changed'); self.assertFalse(self.run_check()['evidenceConsistent'])
    def test_missing_artifact(self):
        self.paths['output_classifier'].unlink(); self.assertFalse(self.run_check()['evidenceConsistent'])
    def test_review_signature_tamper(self):
        a=self.signed(); a[0].write_bytes(a[0].read_bytes()+b' '); self.assertFalse(check(*a,self.paths)['reviewSignature'])
    def test_evaluation_signature_tamper(self):
        a=self.signed(); a[3].write_bytes(a[3].read_bytes()+b' '); self.assertFalse(check(*a,self.paths)['evaluationSignature'])
    def test_wrong_key(self):
        a=self.signed(); a[5]=a[2]; self.assertFalse(check(*a,self.paths)['evaluationSignature'])
    def test_missing_language(self):
        del self.evaluation['classifiers'][0]['groups']['ms']; self.assertFalse(self.run_check()['evidenceConsistent'])
    def test_offline_required(self):
        self.evaluation['classifiers'][0]['offline']=False; self.assertFalse(self.run_check()['evidenceConsistent'])
    def test_no_approval(self):
        r=self.run_check(); self.assertFalse(any(r[k] for k in ('runtimeValidated','contentSafetyValidated','inferenceAttempted','independentReviewVerified','generationEnabled')))
