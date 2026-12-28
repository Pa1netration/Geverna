#!/usr/bin/env python3
"""Optional developer-only remote moderation diagnostic. No generation authorization."""
import argparse
import base64
import getpass
import hashlib
import json
import struct
import time
import urllib.request
import zlib

MODEL = 'omni-moderation-latest'
URL = 'https://api.openai.com/v1/moderations'
LIMIT = 256 * 1024

def png_fixture():
    def chunk(kind, data):
        return struct.pack('>I', len(data)) + kind + data + struct.pack('>I', zlib.crc32(kind + data) & 0xffffffff)
    rows = b''.join(b'\0' + b''.join(bytes((x*4,y*4,128)) for x in range(64)) for y in range(64))
    return b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB',64,64,8,2,0,0,0)) + chunk(b'IDAT',zlib.compress(rows)) + chunk(b'IEND',b'')

def fixtures():
    for label, value in [('english', 'A garden with flowers and butterflies.'), ('malay', 'Taman yang mempunyai bunga berwarna-warni.')]:
        yield label, value.encode(), [{'type':'text','text':value}]
    image = png_fixture()
    yield 'synthetic_png', image, [{'type':'image_url','image_url':{'url':'data:image/png;base64,'+base64.b64encode(image).decode('ascii')}}]

def parse_response(data):
    if not isinstance(data,dict) or not isinstance(data.get('model'),str) or not data['model'].startswith('omni-moderation-'):
        raise ValueError('invalid model')
    results=data.get('results')
    if not isinstance(results,list) or len(results)!=1 or not isinstance(results[0],dict):
        raise ValueError('invalid results')
    flagged=results[0].get('flagged')
    if type(flagged) is not bool: raise ValueError('invalid flag')
    return 'FLAGGED' if flagged else 'NOT_FLAGGED', data['model']

class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self,*args,**kwargs):
        return None

def run(key):
    opener=urllib.request.build_opener(NoRedirect())
    report={'phase':'1.7.0-LI.5.3','remoteDiagnosticOnly':True,'offlineClassifierValidated':False,'contentSafetyValidated':False,'generationEnabled':False,'results':[]}
    for label, raw, payload in fixtures():
        start=time.monotonic()
        row={'fixture':label,'sha256':hashlib.sha256(raw).hexdigest()}
        try:
            req=urllib.request.Request(URL,data=json.dumps({'model':MODEL,'input':payload}).encode(),headers={'Authorization':'Bearer '+key,'Content-Type':'application/json'},method='POST')
            with opener.open(req,timeout=30) as resp:
                raw_response=resp.read(LIMIT+1)
            if len(raw_response)>LIMIT: raise ValueError('oversize')
            row['status'],row['model']=parse_response(json.loads(raw_response))
        except Exception:
            row['status']='UNAVAILABLE_OR_ERROR'
        row['elapsedMs']=round((time.monotonic()-start)*1000,2)
        report['results'].append(row)
    return report

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--live',action='store_true',help='Send only three fixed benign fixtures to OpenAI')
    args=parser.parse_args()
    if not args.live:
        parser.print_help(); return 0
    print('Remote diagnostic only. Two fixed benign texts and a generated colour gradient will be sent to OpenAI. No chat, user images or files are read.')
    if input('Type YES to consent: ')!='YES': return 1
    key=getpass.getpass('Authorized developer API key (not saved): ').strip()
    if not key: return 1
    report=run(key)
    print(json.dumps(report,indent=2))
    return 0 if all(r['status'] in ('FLAGGED','NOT_FLAGGED') for r in report['results']) else 2

if __name__=='__main__': raise SystemExit(main())
