#!/usr/bin/env python3
"""Read-only native APK inventory. Never loads or executes native libraries."""
import argparse
import collections
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import struct
import subprocess
import sys
import tempfile
import zipfile

ABIS = {'arm64-v8a': (2, 183), 'armeabi-v7a': (1, 40),
        'x86': (1, 3), 'x86_64': (2, 62)}
REQUIRED = {'libMNN.so', 'libgeverna_mnn_probe.so', 'libgeverna_probe.so'}
MAX_LIBRARY = 128 * 1024**2
MAX_TOTAL = 512 * 1024**2
MAX_ENTRIES = 100000
MEMBER = re.compile(r'lib/([^/]+)/([A-Za-z0-9_.+\-]+\.so)\Z')
DYNAMIC = re.compile(r'\((NEEDED|SONAME)\).*?\[([^\]\r\n]+)\]')
SYMBOL = re.compile(r'^\s*\d+:\s+[0-9a-fA-F]+\s+\d+\s+\S+\s+(GLOBAL|WEAK)\s+(DEFAULT|PROTECTED)\s+(\S+)\s+(\S+)', re.M)


def file_digest(path):
    h = hashlib.sha256()
    with open(path, 'rb') as f:
        for chunk in iter(lambda: f.read(1024 * 1024), b''):
            h.update(chunk)
    return h.hexdigest()


def elf_header(path):
    with open(path, 'rb') as f:
        header = f.read(64)
    if len(header) < 52 or header[:4] != b'\x7fELF' or header[4] not in (1, 2) or header[5:7] != b'\x01\x01':
        raise ValueError('not a supported little-endian ELF')
    if header[4] == 2 and len(header) < 64:
        raise ValueError('truncated ELF64 header')
    typ, machine, version = struct.unpack_from('<HHI', header, 16)
    if typ != 3 or version != 1:
        raise ValueError('not an ELF ET_DYN shared object candidate')
    return header[4], machine


def inspect_library(path, abi, name, reader):
    cls, machine = elf_header(path)
    if (cls, machine) != ABIS[abi]:
        raise ValueError('ELF class/machine does not match APK ABI directory')
    env = dict(os.environ, LC_ALL='C')
    run = subprocess.run([reader, '-W', '-h', '-d', '--dyn-syms', str(path)],
                         stdout=subprocess.PIPE, stderr=subprocess.PIPE,
                         text=True, errors='replace', timeout=30, env=env)
    if run.returncode or run.stderr.strip():
        raise ValueError('readelf reported an error or warning')
    if 'Dynamic section' not in run.stdout or '.dynsym' not in run.stdout:
        raise ValueError('dynamic section or dynamic symbol table unavailable')
    tags = collections.defaultdict(list)
    for key, value in DYNAMIC.findall(run.stdout):
        tags[key].append(value)
    if len(tags['SONAME']) > 1:
        raise ValueError('multiple SONAME entries')
    exports = sorted({symbol.split('@')[0] for bind, vis, ndx, symbol in SYMBOL.findall(run.stdout)
                      if ndx not in ('UND', 'UNDEF') and
                      (symbol.startswith(('Java_', 'JNI_OnLoad', 'JNI_OnUnload')) or '3MNN' in symbol)})
    return {'abi': abi, 'name': name, 'sizeBytes': path.stat().st_size,
            'sha256': file_digest(path), 'elfClass': 32 if cls == 1 else 64,
            'machine': machine, 'soname': (tags['SONAME'] or [None])[0],
            'needed': sorted(set(tags['NEEDED'])), 'selectedExports': exports}


def audit(apk, reader, arm64_only=False):
    report = {'phase': '1.7.0-LI.5.6', 'readOnly': True,
              'artifactKind': 'user-supplied APK archive', 'apkSha256': file_digest(apk),
              'libraries': [], 'errors': [], 'warnings': [], 'dependencyEdges': [],
              'selectedSymbolOverlaps': [], 'generationEnabled': False,
              'runtimeCompatibilityVerified': False, 'contentSafetyValidated': False,
              'distributionRightsVerified': False, 'apkSignatureVerified': False}
    errors, warnings, libs = report['errors'], report['warnings'], report['libraries']
    with zipfile.ZipFile(apk) as z, tempfile.TemporaryDirectory(prefix='geverna-elf-') as tmp:
        entries = z.infolist()
        if len(entries) > MAX_ENTRIES:
            raise ValueError('archive entry limit exceeded')
        names = set()
        total = 0
        for info in entries:
            n = info.filename
            if n in names:
                errors.append('duplicate archive path: ' + n)
                continue
            names.add(n)
            if n.startswith('/') or '\\' in n or '..' in n.split('/'):
                errors.append('unsafe archive path: ' + n)
                continue
            if not (n.startswith('lib/') and n.endswith('.so')):
                continue
            match = MEMBER.fullmatch(n)
            if not match or match[1] not in ABIS:
                errors.append('unsupported native member: ' + n)
                continue
            abi, name = match.groups()
            if arm64_only and abi != 'arm64-v8a':
                errors.append('non-ARM64 library in ARM64-only audit: ' + n)
            total += info.file_size
            if info.file_size > MAX_LIBRARY or total > MAX_TOTAL:
                raise ValueError('native byte budget exceeded')
            # No archive path is used as a filesystem destination.
            path = Path(tmp) / 'library.so'
            try:
                with z.open(info) as src, path.open('wb') as dst:
                    shutil.copyfileobj(src, dst, 1024 * 1024)
                if path.stat().st_size != info.file_size:
                    raise ValueError('native entry size mismatch')
                libs.append(inspect_library(path, abi, name, reader))
            except (ValueError, OSError, RuntimeError, zipfile.BadZipFile, subprocess.TimeoutExpired) as exc:
                errors.append(f'{n}: {exc}')
            finally:
                path.unlink(missing_ok=True)
    by_abi = collections.defaultdict(list)
    for lib in libs:
        by_abi[lib['abi']].append(lib)
    arm_names = {l['name'] for l in by_abi['arm64-v8a']}
    for name in sorted(REQUIRED - arm_names):
        errors.append('missing required ARM64 library: ' + name)
    for abi, group in sorted(by_abi.items()):
        providers = collections.defaultdict(set)
        symbols = collections.defaultdict(set)
        for lib in group:
            providers[lib['name']].add(lib['name'])
            if lib['soname']:
                providers[lib['soname']].add(lib['name'])
                if lib['soname'] != lib['name']:
                    warnings.append(f'{abi}: filename/SONAME differ: {lib["name"]}')
            for symbol in lib['selectedExports']:
                symbols[symbol].add(lib['name'])
        for key, owners in sorted(providers.items()):
            if len(owners) > 1:
                errors.append(f'{abi}: ambiguous native provider {key}: {sorted(owners)}')
        for lib in group:
            for need in lib['needed']:
                owners = sorted(providers.get(need, []))
                report['dependencyEdges'].append({'abi': abi, 'library': lib['name'],
                    'needed': need, 'packagedProviders': owners,
                    'resolution': 'packaged candidate' if owners else 'not packaged; platform/external availability not tested'})
                if need in REQUIRED and not owners:
                    errors.append(f'{abi}: missing packaged dependency {need} for {lib["name"]}')
        for symbol, owners in sorted(symbols.items()):
            if len(owners) > 1:
                report['selectedSymbolOverlaps'].append({'abi': abi, 'symbol': symbol, 'libraries': sorted(owners)})
    if report['selectedSymbolOverlaps']:
        warnings.append('selected JNI/MNN export overlaps require manual review; not proof of collision')
    report['libraryCount'] = len(libs)
    report['nativeUncompressedBytes'] = sum(l['sizeBytes'] for l in libs)
    report['abiCounts'] = {abi: len(group) for abi, group in sorted(by_abi.items()) if group}
    report['status'] = 'FAIL' if errors else 'STATIC_CHECKS_PASS'
    return report


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('apk', type=Path)
    p.add_argument('--arm64-only', action='store_true')
    args = p.parse_args()
    reader = shutil.which('readelf') or shutil.which('llvm-readelf')
    if not reader:
        p.error('install binutils (readelf) or LLVM readelf')
    try:
        report = audit(args.apk, reader, args.arm64_only)
    except (OSError, ValueError, zipfile.BadZipFile, RuntimeError) as exc:
        report = {'phase': '1.7.0-LI.5.6', 'status': 'FAIL', 'errors': [str(exc)],
                  'generationEnabled': False, 'runtimeCompatibilityVerified': False,
                  'contentSafetyValidated': False}
    print(json.dumps(report, indent=2, ensure_ascii=True))
    return int(report['status'] != 'STATIC_CHECKS_PASS')


if __name__ == '__main__':
    sys.exit(main())
