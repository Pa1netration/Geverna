import hashlib
import json
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch
import zipfile
import prepare_sd15_candidate as p

class CandidateTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.source = self.root / 'model'
        self.source.mkdir()
        self.out = self.root / 'candidate.zip'
        for name in p.ROLES:
            (self.source / name).write_bytes(('TEST ONLY '+name).encode())
        self.pins = {name: hashlib.sha256((self.source / name).read_bytes()).hexdigest() for name in p.PUBLISHED}
        self.patch = patch.object(p, 'PUBLISHED', self.pins)
        self.patch.start()
        self.addCleanup(self.patch.stop)

    def test_valid_envelope(self):
        result = p.build_candidate(self.source,self.out)
        with zipfile.ZipFile(self.out) as z:
            self.assertEqual(z.namelist()[0], 'manifest.tsv')
            self.assertEqual(len(z.namelist()),9)
            self.assertIsNone(z.testzip())
            lines=z.read('manifest.tsv').decode().splitlines()
            self.assertEqual(lines[0],p.HEADER)
            for row in lines[1:]:
                role,name,n,sha=row.split('\t')
                data=z.read(name)
                self.assertEqual(int(n),len(data))
                self.assertEqual(sha,hashlib.sha256(data).hexdigest())
            fingerprint=hashlib.sha256((lines[0]+'\n'+'\n'.join(sorted(lines[1:],key=lambda r:r.split('\t')[1]))).encode()).hexdigest()
            self.assertEqual(result['fingerprint'],fingerprint)
            self.assertFalse(json.loads(z.read('candidate-metadata.json'))['nativeInitializationReviewed'])
            self.assertFalse(result['generationEnabled'])

    def test_missing_mtok(self):
        (self.source/'tokenizer.mtok').unlink()
        with self.assertRaisesRegex(ValueError,'tokenizer.mtok'):p.build_candidate(self.source,self.out)
        self.assertFalse(self.out.exists())

    def test_modified_weight(self):
        (self.source/'unet.mnn.weight').write_bytes(b'changed')
        with self.assertRaisesRegex(ValueError,'digest mismatch'):p.build_candidate(self.source,self.out)
        self.assertFalse(self.out.exists())

    def test_empty_graph(self):
        (self.source/'text_encoder.mnn').write_bytes(b'')
        with self.assertRaisesRegex(ValueError,'Empty'):p.build_candidate(self.source,self.out)

    def test_existing_output_preserved(self):
        self.out.write_bytes(b'old')
        with self.assertRaisesRegex(ValueError,'already exists'):p.build_candidate(self.source,self.out)
        self.assertEqual(self.out.read_bytes(),b'old')

    def test_no_symlink(self):
        target=self.source/'tokenizer.mtok'
        target.unlink(); target.symlink_to(self.source/'unet.mnn')
        with self.assertRaisesRegex(ValueError,'Missing regular file'):p.build_candidate(self.source,self.out)

    def test_payload_cap(self):
        with patch.object(p,'MAX_PAYLOAD',8):
            with self.assertRaisesRegex(ValueError,'too large'):p.build_candidate(self.source,self.out)

if __name__=='__main__':unittest.main()
