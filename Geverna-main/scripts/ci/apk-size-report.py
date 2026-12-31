#!/usr/bin/env python3
"""Measure actual compressed APK payloads; report ZIP/signing overhead separately."""
import argparse
from collections import defaultdict
from pathlib import Path
from zipfile import ZipFile


def group(name):
    if name.startswith('lib/'):
        return 'Native libraries / ' + name.split('/')[1]
    if name.startswith('classes') and name.endswith('.dex'):
        return 'DEX bytecode'
    if name.startswith('assets/'):
        return 'Assets'
    if name.startswith('res/') or name == 'resources.arsc':
        return 'Android resources'
    return 'Other ZIP entries'


def inspect(path):
    sizes = defaultdict(int)
    entries = []
    with ZipFile(path) as apk:
        if apk.testzip() is not None:
            raise ValueError(f'Corrupt APK: {path}')
        names = apk.namelist()
        if len(names) != len(set(names)):
            raise ValueError(f'Duplicate entries: {path}')
        for item in apk.infolist():
            if item.is_dir():
                continue
            sizes[group(item.filename)] += item.compress_size
            entries.append((item.filename, item.compress_size, item.file_size))
    total = path.stat().st_size
    sizes['ZIP headers / alignment / signing overhead'] = total - sum(sizes.values())
    abis = {name.split('/')[1] for name, _, _ in entries if name.startswith('lib/') and name.endswith('.so')}
    return total, dict(sizes), sorted(entries, key=lambda item: item[1], reverse=True), abis


def mib(n):
    return f'{n / 1048576:,.2f}'


def report(debug, universal, arm64):
    data = [inspect(p) for p in (debug, universal, arm64)]
    if data[2][3] != {'arm64-v8a'}:
        raise ValueError(f'ARM64 APK includes incorrect ABIs: {data[2][3]}')
    for index in (0, 1, 2):
        if 'arm64-v8a/liblitertlm_jni.so' not in {name.removeprefix('lib/') for name, _, _ in data[index][2]}:
            raise ValueError('Missing ARM64 LiteRT-LM JNI')
    if data[1][3] != data[0][3]:
        raise ValueError('Universal release ABIs differ from debug')
    names = ['Debug universal', 'Release universal', 'Release ARM64']
    lines = ['# Geverna APK size audit', '', 'Measured APK files from the same build. Release values are before signing; the signing job reports signed byte counts. MiB = 1,048,576 bytes.', '', '| Build | Bytes | MiB | Reduction vs debug | ABIs |', '|---|---:|---:|---:|---|']
    baseline = data[0][0]
    for name, (total, _, _, abis) in zip(names, data):
        lines.append(f'| {name} | {total:,} | {mib(total)} | {(1-total/baseline)*100:.1f}% | {", ".join(sorted(abis))} |')
    lines += ['', '## Compressed payload by category (MiB)', '', '| Category | Debug universal | Release universal | Release ARM64 |', '|---|---:|---:|---:|']
    for key in sorted(set().union(*(d[1].keys() for d in data))):
        lines.append('| '+key+' | '+' | '.join(mib(d[1].get(key, 0)) for d in data)+' |')
    for label, (_, _, entries, _) in zip(names, data):
        lines += ['', f'## {label}: 20 largest entries', '', '| File | Compressed MiB | Uncompressed MiB |', '|---|---:|---:|']
        lines.extend(f'| `{name}` | {mib(compressed)} | {mib(raw)} |' for name, compressed, raw in entries[:20])
    return '\n'.join(lines)+'\n'


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ('debug', 'universal', 'arm64', 'output'):
        parser.add_argument('--'+name, type=Path, required=True)
    args = parser.parse_args()
    args.output.write_text(report(args.debug, args.universal, args.arm64), encoding='utf-8')
