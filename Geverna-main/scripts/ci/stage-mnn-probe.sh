#!/usr/bin/env bash
# Stage ARM64 MNN with diffusion objects and fixed diagnostic JNI bridge.
set -euo pipefail
repo=$(cd "$(dirname "$0")/../.." && pwd)
sdk="${ANDROID_SDK_ROOT:-${ANDROID_HOME:?Android SDK unavailable}}"
ndk="$sdk/ndk/28.2.13676358"
cmake="$sdk/cmake/3.22.1/bin/cmake"
toolchain="$ndk/toolchains/llvm/prebuilt/linux-x86_64/bin"
commit=d407447ed56c4121a11ccbd266dc184ca1ead0c2
work=$(mktemp -d "${RUNNER_TEMP:-/tmp}/geverna-mnn.XXXXXX")
trap 'rm -rf "$work"' EXIT
src="$work/source"
git init "$src"
git -C "$src" remote add origin https://github.com/alibaba/MNN.git
git -C "$src" fetch --depth=1 origin "$commit"
git -C "$src" checkout --detach FETCH_HEAD
test "$(git -C "$src" rev-parse HEAD)" = "$commit"
git -C "$src" submodule update --init --recursive --depth 1
# Release MNN forces hidden visibility even if MNN_HIDDEN is passed OFF.
# Export only the two non-virtual tokenizer entry points required by the fixed probe.
python3 - "$src/transformers/llm/engine/src/tokenizer/tokenizer.hpp" <<'PYTHON'
from pathlib import Path
import sys
p = Path(sys.argv[1])
text = p.read_text()
for old, new in (
    ('static Tokenizer* createTokenizer(const std::string& filename);',
     'static __attribute__((visibility("default"))) Tokenizer* createTokenizer(const std::string& filename);'),
    ('std::vector<int> encode(const std::string& str);',
     '__attribute__((visibility("default"))) std::vector<int> encode(const std::string& str);'),
):
    if text.count(old) != 1:
        raise SystemExit('Unexpected pinned tokenizer declaration: ' + old)
    text = text.replace(old, new, 1)
p.write_text(text)
PYTHON
git -C "$src" diff --check
"$cmake" -S "$src" -B "$work/build" -G Ninja \
  -DCMAKE_MAKE_PROGRAM="$sdk/cmake/3.22.1/bin/ninja" \
  -DCMAKE_TOOLCHAIN_FILE="$ndk/build/cmake/android.toolchain.cmake" \
  -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=android-31 -DANDROID_STL=c++_static \
  -DCMAKE_BUILD_TYPE=Release -DMNN_BUILD_SHARED_LIBS=ON -DMNN_LOW_MEMORY=ON \
  -DMNN_BUILD_FOR_ANDROID_COMMAND=ON \
  -DMNN_BUILD_DIFFUSION=ON -DMNN_BUILD_OPENCV=ON -DMNN_IMGCODECS=ON -DMNN_BUILD_LLM=ON -DLLM_SUPPORT_HTTP_RESOURCE=OFF -DMNN_LLM_BUILD_DEMO=OFF -DMNN_OPENCL=OFF -DMNN_SEP_BUILD=OFF -DMNN_SUPPORT_TRANSFORMER_FUSE=ON
"$cmake" --build "$work/build" --target MNN --parallel 2
mapfile -t libs < <(find "$work/build" -type f -name libMNN.so)
test "${#libs[@]}" -eq 1
stage="$work/stage"
mkdir -p "$stage/jni/arm64-v8a" "$stage/assets/mnn-probe-notices"
cp "${libs[0]}" "$stage/jni/arm64-v8a/libMNN.so"
# Check dynamic exports, not merely the presence of compiled object files.
"$toolchain/llvm-nm" -D --defined-only -C "$stage/jni/arm64-v8a/libMNN.so" > "$work/mnn-exports.txt"
for symbol in 'MNN::Transformer::Tokenizer::createTokenizer(' 'MNN::Transformer::Tokenizer::encode('; do
  if ! grep -F "$symbol" "$work/mnn-exports.txt"; then
    echo "Missing tokenizer dynamic export: $symbol" >&2
    exit 1
  fi
done
"$toolchain/aarch64-linux-android31-clang++" -std=c++17 -shared -fPIC -O2 \
  -fvisibility=hidden -static-libstdc++ -Wl,--no-undefined \
  -Wl,-soname,libgeverna_mnn_probe.so -I"$src/include" -I"$src/transformers/llm/engine/src/tokenizer" -I"$src/transformers/diffusion/engine/include" \
  "$repo/app/src/main/cpp/mnn_version_probe.cpp" \
  -L"$stage/jni/arm64-v8a" -lMNN -o "$stage/jni/arm64-v8a/libgeverna_mnn_probe.so"
for lib in "$stage/jni/arm64-v8a/"*.so; do
  "$toolchain/llvm-readelf" -h "$lib" | grep -E 'Machine:.*AArch64'
  "$toolchain/llvm-readelf" -d "$lib"
  # Fail closed for unexpected packaged dependencies. No shared C++ runtime collision.
  while IFS= read -r needed; do
    case "$needed" in libMNN.so|libc.so|libm.so|libdl.so|liblog.so|libandroid.so|libz.so) ;; *) echo "Unexpected dependency: $needed" >&2; exit 1;; esac
  done < <("$toolchain/llvm-readelf" -d "$lib" | sed -n 's/.*(NEEDED).*\[\([^]]*\)\].*/\1/p')
  "$toolchain/llvm-strip" --strip-unneeded "$lib"
  size_line="$(basename "$lib"): $(stat -c%s "$lib") bytes"
  echo "$size_line"
  if [[ -n "${GITHUB_STEP_SUMMARY:-}" ]]; then echo "$size_line" >> "$GITHUB_STEP_SUMMARY"; fi
done
# The pinned MNN revision uses LICENSE.txt (not LICENSE).
# Keep license collection mandatory; never stage unlicensed binaries.
test -s "$src/LICENSE.txt"
cp "$src/LICENSE.txt" "$stage/assets/mnn-probe-notices/LICENSE"
if test -f "$src/NOTICE"; then cp "$src/NOTICE" "$stage/assets/mnn-probe-notices/NOTICE"; fi
printf 'MNN source: https://github.com/alibaba/MNN\nCommit: %s\nLocal build patch: default visibility on two tokenizer methods for diagnostic JNI linkage.\nCPU core, fixed tensor, diffusion linkage, instance lifecycle, fixed synthetic tokenizer, fixed serialized arithmetic probes and catalog-reviewed diffusion initialization adapter; no diffusion generation interface.\n' "$commit" > "$stage/assets/mnn-probe-notices/SOURCE.txt"
(cd "$stage/jni" && sha256sum arm64-v8a/*.so) > "$stage/assets/mnn-probe-notices/SHA256SUMS.txt"
# Staging only after all checks succeed.
rm -rf "$repo/third_party/mnn-probe"
mkdir -p "$repo/third_party"
mv "$stage" "$repo/third_party/mnn-probe"
