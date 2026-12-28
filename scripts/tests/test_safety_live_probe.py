import unittest
import struct
import safety_live_probe as p

class ProbeTest(unittest.TestCase):
    def test_fixed_fixtures(self):
        f=list(p.fixtures()); self.assertEqual(len(f),3); self.assertEqual(f[0][0],'english'); self.assertEqual(f[1][0],'malay'); self.assertEqual(f[2][0],'synthetic_png')
    def test_png(self):
        b=p.png_fixture(); self.assertEqual(b[:8],b'\x89PNG\r\n\x1a\n'); self.assertEqual(struct.unpack('>II',b[16:24]),(64,64)); self.assertEqual(b,p.png_fixture())
    def test_not_flagged(self):
        self.assertEqual(p.parse_response({'model':p.MODEL,'results':[{'flagged':False}]}),('NOT_FLAGGED',p.MODEL))
    def test_flagged(self):
        self.assertEqual(p.parse_response({'model':p.MODEL,'results':[{'flagged':True}]}),('FLAGGED',p.MODEL))
    def test_invalid(self):
        for obj in [None,{}, {'model':'other','results':[{'flagged':False}]},{'model':p.MODEL,'results':[]},{'model':p.MODEL,'results':[{'flagged':'false'}]},{'model':p.MODEL,'results':[{}]},{'model':p.MODEL,'results':[{},{}]}]:
            with self.subTest(obj=obj), self.assertRaises(ValueError): p.parse_response(obj)
    def test_no_redirect(self):
        self.assertIsNone(p.NoRedirect().redirect_request(None,None,None,None,None,None))

if __name__=='__main__': unittest.main()
