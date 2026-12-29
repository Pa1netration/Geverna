"""Prepare the exact six classifier files for local installation. No diffusion or safety approval."""
import json
import os
import tempfile
import urllib.request
from pathlib import Path
from zipfile import ZIP_STORED, ZipFile
from li61_android_bundle import verify

SPEC = Path(__file__).with_name('li61_pinned_inventory.json')


def members():
    inventory = json.loads(SPEC.read_text())
    for role, record in inventory.items():
        for item in record['artifacts']:
            name = role + '.onnx' if item['file'] == record['model'] else item['file']
            yield name, role, record, item


def acquire(cache, role, record, item):
    path = cache / role / item['file']
    path.parent.mkdir(parents=True, exist_ok=True)
    if path.exists():
        verify(path, item)
        return path
    url = f"https://huggingface.co/{record['repo']}/resolve/{record['revision']}/{item['file']}"
    with tempfile.NamedTemporaryFile(dir=path.parent, prefix='.part-', delete=False) as tmp:
        partial = Path(tmp.name)
    try:
        with urllib.request.urlopen(url, timeout=90) as response, partial.open('wb') as out:
            if not response.geturl().startswith('https://'):
                raise ValueError('Non-HTTPS download')
            remaining = item['bytes']
            while chunk := response.read(65536):
                remaining -= len(chunk)
                if remaining < 0:
                    raise ValueError('Oversized download')
                out.write(chunk)
        verify(partial, item)
        os.replace(partial, path)
        return path
    finally:
        partial.unlink(missing_ok=True)


def build(cache, destination):
    if destination.exists():
        raise FileExistsError('Remove existing output first')
    specs = list(members())
    if len(specs) != 6 or len({m[0] for m in specs}) != 6:
        raise ValueError('Unexpected inventory')
    with tempfile.NamedTemporaryFile(dir=destination.parent, prefix='.bundle-', delete=False) as tmp:
        partial = Path(tmp.name)
    try:
        with ZipFile(partial, 'w', compression=ZIP_STORED) as archive:
            for name, role, record, item in specs:
                print(f'Preparing {name}', flush=True)
                path = acquire(cache, role, record, item)
                verify(path, item)
                archive.write(path, name)
        os.replace(partial, destination)
    finally:
        partial.unlink(missing_ok=True)


if __name__ == '__main__':
    import argparse
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--cache', type=Path, default=Path('li61-models'))
    parser.add_argument('--output', type=Path, default=Path('geverna-li62-safety-models.zip'))
    args = parser.parse_args()
    build(args.cache, args.output)
    print('Package ready for private local installation. Content safety is NOT validated.')
