#!/usr/bin/env python3
"""Read-only source archive metadata review; never extracts or executes source."""
import argparse
import hashlib
import json
import re
import stat
import zipfile
from pathlib import PurePosixPath

REQUIRED = ('LICENSE', 'NOTICE', 'backend/deps.lock', 'backend/CMakeLists.txt', 'app/build.gradle.kts')
MAX_METADATA = 512 * 1024
MAX_ENTRIES = 20000


def inspect_archive(path):
    with zipfile.ZipFile(path) as archive:
        entries = archive.infolist()
        if len(entries) > MAX_ENTRIES:
            raise ValueError('Too many archive entries')
        files = {}
        for info in entries:
            name = info.filename
            parts = PurePosixPath(name).parts
            if ('\\' in name or name.startswith('/') or ':' in name or '..' in parts
                    or any(c in name for c in ('\x00', '\n', '\r'))):
                raise ValueError('Unsafe archive path')
            if info.is_dir():
                continue
            if stat.S_ISLNK(info.external_attr >> 16):
                raise ValueError('Symbolic link in archive')
            if name in files:
                raise ValueError('Duplicate archive path')
            files[name] = info
        roots = [name[:-len('backend/deps.lock')] for name in files
                 if name == 'backend/deps.lock' or name.endswith('/backend/deps.lock')]
        if len(roots) != 1:
            raise ValueError('Expected one backend metadata root')
        root = roots[0]
        metadata = {}
        hashes = {}
        for name in REQUIRED:
            info = files.get(root + name)
            if info is None or info.file_size > MAX_METADATA:
                raise ValueError('Missing or oversized metadata: ' + name)
            with archive.open(info) as stream:
                raw = stream.read(MAX_METADATA + 1)
            if len(raw) > MAX_METADATA:
                raise ValueError('Metadata limit exceeded')
            metadata[name] = raw.decode('utf-8', errors='strict')
            hashes[name] = hashlib.sha256(raw).hexdigest()
        lock = metadata['backend/deps.lock']
        notice = metadata['NOTICE']
        cmake = metadata['backend/CMakeLists.txt']
        gradle = metadata['app/build.gradle.kts']
        revisions = re.findall(r'^MNN\s+([0-9a-fA-F]{40})\b', lock, re.M)
        version = re.search(r'\bMNN\b[\s\S]{0,500}?\b(3\.2\.1)\b', notice)
        sdk = re.search(r'set\(NM_QAIRT_VERSION\s+([\d.]+)\)', cmake)
        min_sdk = re.search(r'\bminSdk\s*=\s*(\d+)', gradle)
        onnx = re.search(r'com\.microsoft\.onnxruntime:onnxruntime-android:([\d.]+)', gradle)
        return {
            'phase': '1.7.0-LI.5.5', 'reviewType': 'static_metadata_only',
            'fileCount': len(files), 'metadataSha256': hashes,
            'sourceDeclarations': {
                'nonCommercialLicenseTextPresent': 'Attribution-NonCommercial 4.0' in metadata['LICENSE'],
                'localDreamAttributionPresent': 'xororz/local-dream' in notice,
                'qualcommTermsMentioned': 'Qualcomm' in notice,
                'mnnRevision': revisions[0].lower() if len(revisions) == 1 else None,
                'mnnVersionMentioned': version.group(1) if version else None,
                'mnnStaticBuildDeclared': bool(re.search(r'set\(MNN_BUILD_SHARED_LIBS\s+OFF\b', cmake)),
                'qairtBuildVersion': sdk.group(1) if sdk else None,
                'minSdk': int(min_sdk.group(1)) if min_sdk else None,
                'arm64FilterDeclared': bool(re.search(r'abiFilters[^\n]*"arm64-v8a"', gradle)),
                'onnxAndroidVersion': onnx.group(1) if onnx else None,
                'outputSafetyCandidateMentioned': 'OpenNSFW2' in notice,
            },
            'gevernaBaseline': {'mnnVersion': '3.6.1', 'minSdk': 31, 'versionCode': 99},
            'reviewRequirements': ['Independent distribution rights review', 'Third-party license review',
                                   'Native ABI and dependency validation', 'Mandatory age-appropriate input and output safety validation'],
            'rightsVerified': False, 'abiValidated': False, 'contentSafetyValidated': False,
            'externalBackendIntegrated': False, 'generationEnabled': False, 'decision': 'BLOCKED'
        }


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('archive', help='Local source ZIP (read only)')
    args = parser.parse_args()
    try:
        print(json.dumps(inspect_archive(args.archive), indent=2))
    except (OSError, ValueError, RuntimeError, zipfile.BadZipFile) as exc:
        parser.exit(2, 'Audit rejected: ' + str(exc) + '\n')


if __name__ == '__main__':
    main()
