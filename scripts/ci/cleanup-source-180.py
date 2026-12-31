#!/usr/bin/env python3
"""Retire only exact, known files; never follow symlinks or delete edited paths."""
import argparse, hashlib, json
from pathlib import Path
ROOT = Path(__file__).resolve().parents[2]

def cleanup(root, manifest, apply=False):
    root = root.resolve()
    records = json.loads(manifest.read_text())
    pending = []
    for name, expected in records.items():
        rel = Path(name)
        if rel.is_absolute() or '..' in rel.parts or not rel.parts:
            raise ValueError(f"Unsafe path: {name}")
        p = root / rel
        if any(q.is_symlink() for q in [p, *p.parents] if q != root and root in q.parents):
            raise ValueError(f"Symlink refused: {name}")
        if not p.exists(): continue
        if not p.is_file() or hashlib.sha256(p.read_bytes()).hexdigest() != expected:
            raise ValueError(f"Locally modified path; no files deleted: {name}")
        pending.append(p)
    for p in pending:
        print(('Remove: ' if apply else 'Would remove: ') + str(p.relative_to(root)))
    if apply:
        for p in pending: p.unlink()
    return len(pending)

if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('--apply', action='store_true')
    args = parser.parse_args()
    print(f"{cleanup(ROOT, ROOT/'scripts/ci/retired-source-180.json', args.apply)} exact paths checked")
