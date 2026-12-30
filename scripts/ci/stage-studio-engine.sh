#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
cd "$ROOT/studio-engine"
: "${ANDROID_HOME:?Android SDK required}"
# Do not let the host NDK override Nightmare's pinned backend NDK.
unset ANDROID_NDK_ROOT ANDROID_NDK_HOME
bash backend/build.sh
python3 backend/fetch_qairt.py --app-headers
bash tools/fetch_quickjs.sh
bash tools/build_foxlet.sh
bash tools/fetch_prebuilt_assets.sh
unzip -p app/libs/foxlet-release.aar classes.jar > app/libs/foxlet-classes.jar
test -s app/libs/foxlet-classes.jar
test -s app/src/main/jniLibs/arm64-v8a/libstable_diffusion_core.so
