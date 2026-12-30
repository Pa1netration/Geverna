#!/usr/bin/env python3
"""Fail the build if an embedded Studio APK loses its engine or gains another launcher."""
import sys, zipfile, subprocess, re
from pathlib import Path

def verify(apk, aapt2):
    with zipfile.ZipFile(apk) as z:
        paths = z.namelist()
        names = set(paths)
        if len(paths) != len(names): raise RuntimeError('Duplicate APK entries')
        abis = {n.split('/')[1] for n in names if n.startswith('lib/') and n.endswith('.so')}
        if abis != {'arm64-v8a'}: raise RuntimeError(f'Unexpected ABIs: {abis}')
        required = {
            'lib/arm64-v8a/libstable_diffusion_core.so', 'lib/arm64-v8a/libnmqnn.so',
            'lib/arm64-v8a/libnmjs.so', 'lib/arm64-v8a/libnmmp3.so',
            'lib/arm64-v8a/libMNN.so', 'lib/arm64-v8a/libgeverna_mnn_probe.so',
            'assets/studio-engine-notices/LICENSE', 'assets/studio-engine-notices/NOTICE',
        }
        missing = required - names
        if missing: raise RuntimeError(f'Missing built-in components: {sorted(missing)}')
        if not all(z.getinfo(n).file_size > 0 for n in required): raise RuntimeError('Empty embedded components')
    badging = subprocess.check_output([aapt2, 'dump', 'badging', str(apk)], text=True)
    if not re.search(r"^package: name='com\.geverna\.ai' versionCode='109' versionName='1\.7\.2'", badging, re.M): raise RuntimeError('Unexpected package or version')
    launchers = re.findall(r"launchable-activity: name='([^']+)'", badging)
    if launchers != ['com.geverna.presentation.ui.main.MainActivity']: raise RuntimeError(f'Unexpected launchers: {launchers}')
    manifest = subprocess.check_output([aapt2, 'dump', 'xmltree', str(apk), '--file', 'AndroidManifest.xml'], text=True)
    for needed in ['com.abrah.nightmare.MainActivity', ':studio', 'com.abrah.nightmare.StudioFileProvider', 'com.abrah.nightmare.DownloadJob']:
        if needed not in manifest: raise RuntimeError(f'Missing embedded component: {needed}')
    for forbidden in ['com.geverna.studio.companion', 'ai.onnxruntime.TelemetryInitializer']:
        if forbidden in manifest: raise RuntimeError(f'Unexpected component: {forbidden}')
    print('PASS: Geverna package, sole launcher, embedded native engine and notices')

if __name__ == '__main__':
    verify(Path(sys.argv[1]), sys.argv[2])
