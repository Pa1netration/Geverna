import hashlib
import tempfile
import unittest
from pathlib import Path
from li61_android_bundle import verify

class IntegrityTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.path = Path(self.temp.name)/'fixture'
        self.path.write_bytes(b'abc')
        self.spec = {'bytes':3,'sha256':hashlib.sha256(b'abc').hexdigest()}
    def test_valid(self): verify(self.path,self.spec)
    def test_wrong_size(self):
        self.path.write_bytes(b'ab')
        with self.assertRaises(ValueError): verify(self.path,self.spec)
    def test_wrong_hash(self):
        self.path.write_bytes(b'abd')
        with self.assertRaises(ValueError): verify(self.path,self.spec)
