"""Build a pinned, benign-only Android smoke bundle; no production authorization."""
import hashlib
import json
from pathlib import Path
from zipfile import ZipFile, ZIP_STORED

ROOT = Path('li61-models')
SPEC = Path(__file__).with_name('li61_pinned_inventory.json')
FIXTURES = ('A garden with flowers and butterflies.', 'Taman dengan bunga dan rama-rama.')


def verify(path, artifact):
    if path.stat().st_size != artifact['bytes']:
        raise ValueError('Size mismatch')
    with path.open('rb') as f:
        if hashlib.file_digest(f, 'sha256').hexdigest() != artifact['sha256']:
            raise ValueError('Digest mismatch')


def make_fixtures():
    from huggingface_hub import hf_hub_download
    from tokenizers import Tokenizer
    inventory = json.loads(SPEC.read_text())
    for role, record in inventory.items():
        for a in record['artifacts']:
            p = Path(hf_hub_download(record['repo'], a['file'], revision=record['revision'], local_dir=ROOT/role, token=False))
            verify(p, a)
    tok = Tokenizer.from_file(str(ROOT/'text/tokenizer.json'))
    vectors = []
    for text in FIXTURES:
        e = tok.encode(text)
        if not 0 < len(e.ids) <= 128:
            raise ValueError('Unexpected fixture length')
        vectors.append({'input_ids':e.ids,'attention_mask':e.attention_mask,'token_type_ids':e.type_ids})
    Path('li61-fixtures.json').write_text(json.dumps(vectors,separators=(',',':')))


def make_bundle(fixtures):
    import urllib.request
    inventory = json.loads(SPEC.read_text())
    for role, record in inventory.items():
        a = next(a for a in record['artifacts'] if a['file'] == record['model'])
        p = ROOT/role/a['file']
        p.parent.mkdir(parents=True, exist_ok=True)
        if not p.exists():
            url = f"https://huggingface.co/{record['repo']}/resolve/{record['revision']}/{a['file']}"
            with urllib.request.urlopen(url, timeout=60) as response, p.with_suffix('.part').open('wb') as out:
                remaining = a['bytes']
                while chunk := response.read(65536):
                    remaining -= len(chunk)
                    if remaining < 0: raise ValueError('Oversized model')
                    out.write(chunk)
            verify(p.with_suffix('.part'), a)
            p.with_suffix('.part').replace(p)
        verify(p, a)
    raw = Path(fixtures).read_bytes()
    if not 0 < len(raw) <= 16384: raise ValueError('Invalid fixture size')
    vectors = json.loads(raw)
    if len(vectors) != 2: raise ValueError('Invalid fixture count')
    with ZipFile('li61-android-benign-bundle.zip','w',compression=ZIP_STORED) as z:
        for role in ('text','image'):
            z.write(ROOT/role/inventory[role]['model'],role+'.onnx')
        z.writestr('fixtures.json',json.dumps(vectors,separators=(',',':')))

if __name__ == '__main__':
    import sys
    if sys.argv[1:] == ['fixtures']: make_fixtures()
    elif len(sys.argv) == 3 and sys.argv[1] == 'bundle': make_bundle(sys.argv[2])
    else: raise SystemExit('Use fixtures or bundle PATH')
