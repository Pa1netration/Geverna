#!/usr/bin/env python3
"""Remove obsolete v1.7.9 source paths after extracting the v1.7.10 archive.
Never delete a locally modified file or an unlisted path.
"""
import argparse
import hashlib
import json
from pathlib import Path


def migrate(root, manifest, check=False):
    root = Path(root).resolve()
    moves = json.loads(Path(manifest).read_text(encoding='utf-8'))['moves']
    def safe_path(name):
        rel = Path(name)
        if rel.is_absolute() or '..' in rel.parts:
            raise ValueError(f'Unsafe migration path: {name}')
        p = root / rel
        if p.resolve() != p:
            raise ValueError(f'Symlink or noncanonical migration path: {name}')
        return p
    pending = []
    for item in moves:
        old, new = safe_path(item['old']), safe_path(item['new'])
        if old == new:
            raise ValueError(f'Invalid move: {old}')
        if old.exists():
            if not old.is_file() or hashlib.sha256(old.read_bytes()).hexdigest() != item['old_sha256']:
                raise ValueError(f'Old source differs from v1.7.9: {item["old"]}. Back up and review it manually.')
            if not check and not new.is_file():
                raise ValueError(f'Replacement is missing: {item["new"]}')
            pending.append(old)
        elif not check and not new.is_file():
            raise ValueError(f'Neither source path exists: {item["new"]}')
    if not check:
        for old in pending:
            old.unlink()
        for parent in sorted({p.parent for p in pending}, key=lambda p: len(p.parts), reverse=True):
            while parent != root:
                try: parent.rmdir()
                except OSError: break
                parent = parent.parent
    print(f'{"Validated" if check else "Removed"} {len(pending)} obsolete paths; no locally modified file was deleted.')
    return len(pending)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--root', type=Path, default=Path.cwd())
    parser.add_argument('--manifest', type=Path, default=Path(__file__).with_name('studio-namespace-migration.json'))
    parser.add_argument('--check', action='store_true')
    args = parser.parse_args()
    try: migrate(args.root, args.manifest, args.check)
    except (OSError, ValueError, KeyError) as error: parser.exit(1, f'{error}\n')
