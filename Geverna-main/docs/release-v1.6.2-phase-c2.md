# Phase C2 — diffusion linkage preview

Version name 1.6.2, code 62, prerelease tag v1.6.2-phase-c2. Baseline C1 plus header and creators fixes. Follow the existing [C1 build and signing procedure](release-v1.6.2-phase-c1.md) with the new tag and code.

MNN 3.6.1 pinned source builds diffusion and OpenCV/image codecs into the monolithic ARM64 libMNN.so. The JNI probe references the actual diffusion factory without calling it. The linker must resolve the factory with --no-undefined. No prompt, model path, engine creation or inference interface is exposed. Existing license, ELF dependency and SHA-256 checks remain mandatory.

Acceptance: build and install over C1; verify About creators, native arithmetic, core version, tensor output and diffusion linkage in airplane mode; check elapsed/heap/RAM/thermal reports, cloud studio and chat regression; record APK size. Engine initialization, lifecycle, safety validation and model inference are not demonstrated. Keep Generate locally disabled.
