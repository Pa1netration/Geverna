#!/usr/bin/env python3
"""Package a local MNN SD1.5 candidate for Geverna's quarantine importer.
No model execution, network access, registry changes or safety approval.
"""
import argparse
import hashlib
import json
from pathlib import Path
import os
import shutil
import tempfile
import zipfile

HEADER = 'GEVERNA-MODEL-PACKAGE\t1\tMNN\t3.6.1'
MAX_PAYLOAD = 4 * 1024**3
MODEL_REVISION = '56c93a62ac9d6b5d18605632b85e25f87281f317'
MNN_REVISION = 'd407447ed56c4121a11ccbd266dc184ca1ead0c2'
ROLES = {
    'text_encoder.mnn': 'text_encoder',
    'text_encoder.mnn.weight': 'auxiliary',
    'unet.mnn': 'denoiser',
    'unet.mnn.weight': 'auxiliary',
    'vae_decoder.mnn': 'vae_decoder',
    'vae_decoder.mnn.weight': 'auxiliary',
    'tokenizer.mtok': 'tokenizer',
}
# Publisher SHA-256 values displayed for this revision. The remaining files
# require independent provenance review; locally computed hashes are not proof.
PUBLISHED = {
    'text_encoder.mnn.weight': 'c245ac80dd8a72279976414435801d579a8dcf83aba84e121c4e4a0b74bbed3d',
    'unet.mnn': '3895d9101b16f99660010c87cf1413407103a237636d6a112de11a674a960d4c',
    'unet.mnn.weight': '904302004049d81dfa88035dc945e18ea9823a1bfa75bdfefb8f792ade9ea8bb',
    'vae_decoder.mnn.weight': '251c9025a6ae2164746ca549ebfc3ce63df418e23abab5abe41c2bc0b1f9b7ff',
}


def digest(stream, copy=None, limit=MAX_PAYLOAD):
    sha = hashlib.sha256()
    size = 0
    while True:
        chunk = stream.read(1024 * 1024)
        if not chunk:
            break
        size += len(chunk)
        if size > limit:
            raise ValueError('Payload limit exceeded')
        sha.update(chunk)
        if copy is not None:
            copy.write(chunk)
    if not size:
        raise ValueError('Empty component')
    return size, sha.hexdigest()


def build_candidate(source, output):
    source, output = Path(source), Path(output)
    if not source.is_dir():
        raise ValueError('Model directory not found')
    if output.exists():
        raise ValueError('Output already exists; choose a new filename')
    if not output.parent.is_dir():
        raise ValueError('Output directory does not exist')
    paths = {name: source / name for name in ROLES}
    for name, path in paths.items():
        if not path.is_file() or path.is_symlink():
            raise ValueError(f'Missing regular file: {name}')
    sizes = sum(p.stat().st_size for p in paths.values())
    if sizes > MAX_PAYLOAD:
        raise ValueError('Payload too large')
    if shutil.disk_usage(output.parent).free < sizes + 64 * 1024**2:
        raise ValueError('Insufficient storage for archive')
    records = []
    for name, path in paths.items():
        with path.open('rb') as handle:
            size, sha = digest(handle)
        expected = PUBLISHED.get(name)
        if expected is not None and sha != expected:
            raise ValueError(f'Publisher digest mismatch: {name}')
        records.append({'role': ROLES[name], 'name': name, 'bytes': size,
                        'sha256': sha, 'publisherDigestMatched': expected is not None})
    # This metadata fills the envelope's mandatory config role. It is NOT an
    # upstream runtime config or an authenticated model approval record.
    metadata = {
        'scope': 'quarantine candidate only', 'generationEnabled': False,
        'nativeInitializationReviewed': False, 'contentSafetyValidated': False,
        'candidate': 'taobao-mnn/stable-diffusion-v1-5-mnn-general',
        'referenceRevision': MODEL_REVISION, 'runtimeRevision': MNN_REVISION,
        'licenseReview': 'pending; converted repository metadata and base-model terms differ',
        'tokenizerProvenance': 'not independently verified',
        'components': records,
    }
    config = (json.dumps(metadata, sort_keys=True, indent=2) + '\n').encode()
    rows = records + [{'role': 'config', 'name': 'candidate-metadata.json',
                       'bytes': len(config), 'sha256': hashlib.sha256(config).hexdigest()}]
    if sum(r['bytes'] for r in rows) > MAX_PAYLOAD:
        raise ValueError('Payload too large including metadata')
    manifest = (HEADER + '\n' + '\n'.join(
        f"{r['role']}\t{r['name']}\t{r['bytes']}\t{r['sha256']}" for r in rows
    ) + '\n').encode()
    fd, tmp = tempfile.mkstemp(prefix='.geverna-', suffix='.zip', dir=output.parent)
    os.close(fd)
    try:
        with zipfile.ZipFile(tmp, 'w', compression=zipfile.ZIP_STORED, allowZip64=True) as z:
            z.writestr('manifest.tsv', manifest)
            for r in records:
                with paths[r['name']].open('rb') as inp, z.open(r['name'], 'w', force_zip64=True) as out:
                    actual = digest(inp, out, r['bytes'])
                if actual != (r['bytes'], r['sha256']):
                    raise ValueError(f"File changed during packaging: {r['name']}")
            z.writestr('candidate-metadata.json', config)
        # Exclusive publish: no accidental replacement of an existing archive.
        with open(tmp, 'rb') as f:
            os.fsync(f.fileno())
        os.link(tmp, output)
    finally:
        Path(tmp).unlink(missing_ok=True)
    canonical = HEADER + '\n' + '\n'.join(
        f"{r['role']}\t{r['name']}\t{r['bytes']}\t{r['sha256']}" for r in sorted(rows, key=lambda r: r['name']))
    return {'status': 'CANDIDATE_PACKAGED', 'files': len(rows),
            'payloadBytes': sum(r['bytes'] for r in rows),
            'fingerprint': hashlib.sha256(canonical.encode()).hexdigest(),
            'generationEnabled': False, 'nativeInitializationReviewed': False}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('model_directory', type=Path)
    parser.add_argument('output_zip', type=Path)
    args = parser.parse_args()
    try:
        print(json.dumps(build_candidate(args.model_directory, args.output_zip), indent=2))
    except (ValueError, OSError) as exc:
        parser.exit(1, f'Candidate packaging stopped: {exc}\n')


if __name__ == '__main__':
    main()
