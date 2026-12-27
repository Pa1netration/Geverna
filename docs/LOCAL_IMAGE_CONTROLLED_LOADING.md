# Geverna 1.6.3 Phase B — Controlled Model Loading Preview

This phase exercises two independent paths. No external image model can be staged, installed, parsed by MNN, or executed. The reviewed image-model registry is intentionally empty. Generation remains disabled, irrespective of audit or self-test results.

- **Revalidate last audited package:** retain the URI and fingerprint of the most recent successful audit in the current UI session, reopen the URI, stream every component and verify its declared SHA-256 and size, then compare the newly computed fingerprint to the saved fingerprint. A self-consistent replacement is rejected if its fingerprint differs. Re-evaluate the registry metadata and live resource snapshot. Always block external native loading in this preview, even if reviewed metadata matches. Failure or cancellation invalidates the remembered audit reference. No persistent URI permission or imported model copy is created.
- **Run fixed staged graph self-test:** create a unique temporary app-private cache file. JNI builds its own small fixed arithmetic graph using the existing MNN serialization path, writes it to that file, reads exactly the expected number of bytes back and checks byte-for-byte equality including EOF. Only this read-back buffer is passed to MNN's existing CPU initialization path. Check tensor presence, release the session and interpreter, and delete the temporary file in Kotlin `finally`. Reject invalid size or failed cleanup. No `runSession` call in this probe. Neither the document picker nor registry feeds a native path or arbitrary data to this probe.

Guards: ARM64 64-bit process, at least 1 GiB available RAM, 1 MiB free app storage, no low-memory signal, known thermal status 0–2. Revalidation checks cancellation and the 5-minute time budget between reads, sampling device resources at most once per second, plus a final check. Staged graph limit: 64 KiB. These are diagnostic thresholds, not the requirements of an actual diffusion model. Cancellation cannot immediately interrupt a blocked document provider or a synchronous native call. Temporary graph cleanup occurs during normal unwinding; abrupt process termination may leave a small synthetic cache file. No external model or prompt data is staged.

## Acceptance

1. Run the existing ten integrated tests; ensure they still pass.
2. Audit the valid synthetic fixture; revalidate it. Expect SHA-256/fingerprint PASS and external loading BLOCKED.
3. Audit the corrupt fixture; expect FAIL and revalidation disabled. Audit the valid fixture again. Revalidate it again, including in airplane mode.
4. Run the fixed staged graph self-test. Expect a small nonzero graph size, successful read-back comparison, CPU initialization/release and temporary file removal. Check elapsed time, heap delta, RAM and thermal status. Do not deliberately induce thermal or memory pressure.
5. Check automatic APK release, signing and version 1.6.3 / 84, and regressions in chat, reports, visualizations, document functions, cloud image generation and existing local chat.

The Kotlin smoke suite uses a simulated native action and synthetic ZIPs; Android compilation, actual JNI staging and device resource behavior require GitHub/device testing. External model format, actual diffusion resource requirements, GPU/NPU and content safety are not validated.
