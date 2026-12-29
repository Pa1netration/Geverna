import unittest
import tempfile
from pathlib import Path
from li61_classifier_probe import choose_image_file, digest, validate_output

class ProbeTests(unittest.TestCase):
    def test_unique(self): self.assertEqual(choose_image_file(['model.onnx','model_fp16.onnx']), 'model.onnx')
    def test_ambiguous(self):
        with self.assertRaises(ValueError): choose_image_file(['a.onnx','b.onnx'])
    def test_missing(self):
        with self.assertRaises(ValueError): choose_image_file(['a_fp16.onnx'])
    def test_finite(self): validate_output([0.,1.,2.],3)
    def test_nan(self):
        with self.assertRaises(ValueError): validate_output([float('nan')],1)
    def test_length(self):
        with self.assertRaises(ValueError): validate_output([1.],3)
    def test_digest(self):
        with tempfile.TemporaryDirectory() as d:
            p=Path(d)/'x'; p.write_bytes(b'abc')
            self.assertEqual(digest(p),'ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad')
if __name__=='__main__': unittest.main()
