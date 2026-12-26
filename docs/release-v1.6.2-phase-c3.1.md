# Phase C3.1 — diffusion lifecycle preview

Version 1.6.2, code 63, prerelease tag `v1.6.2-phase-c3.1`. Baseline C2 plus CMake fix. Follow [C2 release procedure](release-v1.6.2-phase-c2.md) with updated code and tag.

The fixed JNI probe constructs an upstream CPU diffusion instance with an empty model path and immediately destroys it using RAII. It never calls load or run. This verifies constructor/destructor only, not model-backed initialization, model inference, peak memory or content safety. The generation button remains disabled. MNN_BUILD_LLM remains OFF; the pinned StableDiffusion::load requires tokenizer support, so model-backed loading is not supported by this build.

Acceptance: build and update over C2; prior native/core/tensor/linkage tests pass; lifecycle result reports instance created and released; repeat offline; no crash; RAM/thermal snapshots; generation disabled; creators and licenses retained; cloud studio and chat regression; APK size report and Android validation. Stop testing if memory/thermal warnings occur.
