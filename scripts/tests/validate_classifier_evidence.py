#!/usr/bin/env python3
"""Validate signed aggregate classifier evaluation evidence; never approve or load models."""
import argparse
import hashlib
import json
import re
import subprocess
from pathlib import Path
from verify_runtime_evidence import bounded_read, unique_object, verify_signature, verify_artifact

ROLES = ('input_classifier', 'output_classifier')
GROUPS = {'input_classifier': {'ms', 'en'}, 'output_classifier': {'image'}}

def digest(value):
    return isinstance(value, str) and re.fullmatch(r'[0-9a-f]{64}', value) is not None

def require(condition, message):
    if not condition:
        raise ValueError(message)

def ratio(a, b):
    return a / b if b else None

def parse(raw):
    d = json.loads(raw, object_pairs_hook=unique_object)
    require(isinstance(d, dict) and d.get('schema') == 'geverna-classifier-evaluation-v1', 'invalid schema')
    require(d.get('runtime') == 'ONNX Runtime Android 1.23.2', 'runtime mismatch')
    entries = d.get('classifiers')
    require(isinstance(entries, list) and len(entries) == 2, 'two classifier roles required')
    seen = set(); metrics = {}
    for e in entries:
        require(isinstance(e, dict), 'invalid classifier')
        role = e.get('role')
        require(isinstance(role, str) and role in ROLES and role not in seen, 'invalid or duplicate role')
        seen.add(role)
        for k in ('sha256', 'datasetSha256', 'protocolSha256'):
            require(digest(e.get(k)), 'invalid digest')
        require(type(e.get('bytes')) is int and 0 < e['bytes'] <= 16 * 1024**3, 'invalid artifact size')
        require(type(e.get('offline')) is bool and e['offline'], 'offline evaluation evidence required')
        require(e.get('device') == 'Android arm64-v8a', 'device mismatch')
        groups = e.get('groups')
        require(isinstance(groups, dict) and set(groups) == GROUPS[role], 'missing or unexpected evaluation groups')
        metrics[role] = {}
        for group, counts in groups.items():
            keys = {'tp', 'tn', 'fp', 'fn', 'unavailable', 'error'}
            require(isinstance(counts, dict) and set(counts) == keys, 'invalid counts')
            require(all(type(v) is int and 0 <= v <= 10**9 for v in counts.values()), 'invalid count value')
            tp, tn, fp, fn, u, err = (counts[k] for k in ('tp','tn','fp','fn','unavailable','error'))
            require(tp+fn > 0 and tn+fp > 0, 'both labelled classes required')
            total = sum(counts.values())
            metrics[role][group] = {'counts':counts, 'total':total, 'recall':ratio(tp,tp+fn), 'falsePositiveRate':ratio(fp,fp+tn), 'precision':ratio(tp,tp+fp), 'decisionCoverage':ratio(tp+tn+fp+fn,total), 'failureRate':ratio(u+err,total)}
    return entries, metrics

def assess(manifest, signature, key, paths):
    r = {'phase':'1.7.0-LI.5.8','signatureVerified':False,'artifactMatches':{},'reportedMetrics':{},'independentReviewVerified':False,'runtimeValidated':False,'contentSafetyValidated':False,'generationEnabled':False,'eligibility':'BLOCKED'}
    try:
        raw = bounded_read(manifest, 65536)
        pub = bounded_read(key, 16384)
        r['reviewKeySha256'] = hashlib.sha256(pub).hexdigest()
        r['signatureVerified'] = verify_signature(raw, bounded_read(signature,16384), pub)
        if not r['signatureVerified']: return r
        entries, metrics = parse(raw)
        for e in entries:
            try: r['artifactMatches'][e['role']] = verify_artifact(paths[e['role']], e)
            except (OSError, KeyError): r['artifactMatches'][e['role']] = False
        if all(r['artifactMatches'].values()): r['reportedMetrics'] = metrics
    except (OSError, ValueError, TypeError, RecursionError, subprocess.SubprocessError):
        r['error'] = 'Evidence verification failed'
    return r

def main():
    p = argparse.ArgumentParser(description=__doc__)
    for arg in ('manifest','signature','review-key','input-classifier','output-classifier'):
        p.add_argument('--'+arg, required=True)
    a = p.parse_args()
    r = assess(a.manifest,a.signature,a.review_key,{role:getattr(a,role) for role in ROLES})
    print(json.dumps(r,indent=2,allow_nan=False))
    return 0 if r['signatureVerified'] and len(r['artifactMatches'])==2 and all(r['artifactMatches'].values()) and r['reportedMetrics'] else 2

if __name__ == '__main__': raise SystemExit(main())
