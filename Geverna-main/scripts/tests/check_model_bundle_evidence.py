#!/usr/bin/env python3
"""Cross-check signed model review and classifier evaluation evidence. Read-only; never authorizes loading."""
import argparse
import hashlib
import json
import subprocess
from verify_runtime_evidence import bounded_read, parse_manifest, verify_signature, verify_artifact
from validate_classifier_evidence import parse, ROLES

ALL_ROLES = ('diffusion', *ROLES)


def check(review, review_sig, review_key, evaluation, evaluation_sig, evaluation_key, paths):
    report = dict(phase='1.7.0-LI.5.9', reviewSignature=False, evaluationSignature=False,
                  identitiesMatch=False, artifactMatches={}, evidenceConsistent=False,
                  independentReviewVerified=False, runtimeValidated=False,
                  contentSafetyValidated=False, inferenceAttempted=False,
                  generationEnabled=False, eligibility='BLOCKED', blockers=[])
    def signed_document(doc, sig, key, field):
        raw = bounded_read(doc, 65536)
        public = bounded_read(key, 16384)
        report[field+'KeySha256'] = hashlib.sha256(public).hexdigest()
        report[field+'Signature'] = verify_signature(raw, bounded_read(sig, 16384), public)
        if not report[field+'Signature']:
            raise ValueError('signature verification failed')
        return raw
    try:
        review_entries = parse_manifest(signed_document(review, review_sig, review_key, 'review'))
        eval_entries, metrics = parse(signed_document(evaluation, evaluation_sig, evaluation_key, 'evaluation'))
        reviewed = {e['role']: e for e in review_entries}
        evaluated = {e['role']: e for e in eval_entries}
        report['identitiesMatch'] = all(
            reviewed[r]['sha256'] == evaluated[r]['sha256'] and reviewed[r]['bytes'] == evaluated[r]['bytes']
            for r in ROLES)
        if report['identitiesMatch']:
            for role in ALL_ROLES:
                try:
                    report['artifactMatches'][role] = verify_artifact(paths[role], reviewed[role])
                except (OSError, KeyError):
                    report['artifactMatches'][role] = False
            report['evidenceConsistent'] = all(report['artifactMatches'].values())
            if report['evidenceConsistent']:
                report['reportedMetrics'] = metrics
    except (OSError, ValueError, TypeError, RecursionError, subprocess.SubprocessError):
        report['error'] = 'Evidence unavailable or invalid'
    if not report['evidenceConsistent']:
        report['blockers'].append('Consistent signed evidence and matching artifact bytes required')
    report['blockers'] += ['Independent reviewer trust and distribution rights not established',
                           'Actual model and classifier runtime compatibility not validated',
                           'Content safety effectiveness not validated',
                           'Controlled offline image inference not tested']
    return report


def main():
    p = argparse.ArgumentParser(description=__doc__)
    for arg in ('review','review-signature','review-key','evaluation','evaluation-signature','evaluation-key', 'diffusion','input-classifier','output-classifier'):
        p.add_argument('--'+arg, required=True)
    a = p.parse_args()
    result = check(a.review, a.review_signature, a.review_key, a.evaluation, a.evaluation_signature, a.evaluation_key, {r:getattr(a,r) for r in ALL_ROLES})
    print(json.dumps(result, indent=2, allow_nan=False))
    return 0 if result['evidenceConsistent'] else 2

if __name__ == '__main__':
    raise SystemExit(main())
