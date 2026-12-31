#!/usr/bin/env python3
"""Remove only retired Studio chat source files, checking all hashes before deletion."""
import hashlib
import json
from pathlib import Path


def remove(root, manifest):
    root = Path(root).resolve()
    pending = []
    for name, digest in json.loads(Path(manifest).read_text()).items():
        rel = Path(name)
        path = root / rel
        if rel.is_absolute() or '..' in rel.parts or path.resolve() != path:
            raise ValueError(f'Unsafe path: {name}')
        if not path.exists():
            continue
        if not path.is_file() or hashlib.sha256(path.read_bytes()).hexdigest() != digest:
            raise ValueError(f'Local file differs; back up and review before continuing: {name}')
        pending.append(path)
    for path in pending:
        path.unlink()
    print(f'Removed {len(pending)} retired Studio chat source paths.')
    return len(pending)


if __name__ == '__main__':
    try:
        remove(Path(__file__).resolve().parents[2], Path(__file__).with_name('studio-chat-retired.json'))
    except (ValueError, OSError) as exc:
        raise SystemExit(str(exc))
