#!/usr/bin/env python3
"""Read-only verification of signed review evidence and local artifact bytes.
Never initializes models or authorizes generation.
"""
import argparse
import hashlib
import json
import re
import subprocess
import tempfile
from pathlib import Path

ROLES = {'diffusion', 'input_classifier', 'output_classifier'}
MAX_MANIFEST = 65536

def bounded_read(path, limit):
    with Path(path).open('rb') as f:
        data = f.read(limit + 1)
    if len(data) > limit:
        raise ValueError('evidence exceeds size limit')
    return data

def unique_object(pairs):
    result = {}
    for k, v in pairs:
        if k in result:
            raise ValueError('duplicate JSON key')
        result[k] = v
    return result

def parse_manifest(raw):
    d = json.loads(raw, object_pairs_hook=unique_object)
    if not isinstance(d, dict) or d.get('schema') != 'geverna-review-v1' or d.get('runtime') != 'MNN 3.6.1':
        raise ValueError('invalid schema or runtime declaration')
    entries = d.get('artifacts')
    if not isinstance(entries, list) or len(entries) != 3:
        raise ValueError('three artifact roles required')
    seen = set()
    for e in entries:
        if not isinstance(e, dict) or e.get('role') not in ROLES or e['role'] in seen:
            raise ValueError('invalid or duplicate role')
        seen.add(e['role'])
        for field in ('publisher', 'revision', 'license', 'source'):
            v = e.get(field)
            if not isinstance(v, str) or not v.strip() or len(v) > 1024 or any(ord(c)<32 for c in v):
                raise ValueError('invalid metadata')
        if not e['source'].startswith('https://'):
            raise ValueError('HTTPS source declaration required')
        if not isinstance(e.get('sha256'), str) or not re.fullmatch('[0-9a-f]{64}', e['sha256']):
            raise ValueError('invalid digest')
        if type(e.get('bytes')) is not int or e['bytes'] <= 0:
            raise ValueError('invalid size')
    return entries

def verify_signature(raw, signature, key):
    # Verify exact bytes with an independently obtained RSA/ECDSA public key.
    with tempfile.TemporaryDirectory() as tmp:
        p = Path(tmp)
        for name, data in [('manifest',raw),('signature',signature),('key',key)]:
            (p/name).write_bytes(data)
        r = subprocess.run(['openssl','dgst','-sha256','-verify',str(p/'key'),'-signature',str(p/'signature'),str(p/'manifest')],capture_output=True,timeout=15)
        return r.returncode == 0

def verify_artifact(path, entry):
    h = hashlib.sha256(); size = 0
    with Path(path).open('rb') as f:
        while True:
            b = f.read(1024*1024)
            if not b: break
            size += len(b)
            if size > entry['bytes']: return False
            h.update(b)
    return size == entry['bytes'] and h.hexdigest() == entry['sha256']

def assess(manifest, signature, key, paths):
    report = {'phase':'1.7.0-LI.5.4','signatureVerified':False,'artifactMatches':{},'runtimeValidated':False,'contentSafetyValidated':False,'initializationAttempted':False,'generationEnabled':False,'eligibility':'BLOCKED'}
    try:
        raw = bounded_read(manifest, MAX_MANIFEST)
        entries = parse_manifest(raw)
        pub = bounded_read(key, 16384)
        report['reviewKeySha256'] = hashlib.sha256(pub).hexdigest()
        report['signatureVerified'] = verify_signature(raw, bounded_read(signature, 16384), pub)
        if not report['signatureVerified']: return report
        for e in entries:
            try: report['artifactMatches'][e['role']] = verify_artifact(paths[e['role']], e)
            except (OSError, KeyError): report['artifactMatches'][e['role']] = False
    except (OSError, ValueError, TypeError, subprocess.SubprocessError):
        report['error'] = 'Evidence verification failed'
    return report

def main():
    p = argparse.ArgumentParser(description=__doc__)
    for arg in ('manifest','signature','review-key','diffusion','input-classifier','output-classifier'):
        p.add_argument('--'+arg, required=True)
    a = p.parse_args()
    r = assess(a.manifest,a.signature,a.review_key,{role:getattr(a,role) for role in ROLES})
    print(json.dumps(r,indent=2))
    return 0 if r['signatureVerified'] and len(r['artifactMatches'])==3 and all(r['artifactMatches'].values()) else 2

if __name__ == '__main__': raise SystemExit(main())
