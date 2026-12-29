# LI.5.7 — Offline safety runtime foundation

Version 1.7.0 (102). Adds pinned ONNX Runtime Android 1.23.2 and an original fixed Add graph. No Nightmare code, classifier weights, diffusion weights or arbitrary model loader. No network calls. The probe runs only after the existing resource guard and closes tensor, result, session and options objects. The process-wide ONNX environment is retained by the library. The heap delta is a boundary sample, not peak RAM.

## Device acceptance
Build signed ARM64 and universal APKs. Check license catalog and native notices, rerun LI.5.6 APK audit, and test the new button in Diagnostics in Airplane Mode. Expect [4, 6], repeat after existing MNN self-tests and restart. Record APK size, library inventory and report. No classifier verdict is produced. A native crash or packaging conflict is a failure, not a successful test.

## Release gate
Actual age-appropriate input and output classifiers, independent model review, on-device diffusion, safe output delivery, cancellation and resource tests remain required. A successful arithmetic probe does not validate any classifier or enable generation. Do not publish a local-generation release until these conditions are met.

Dependency: https://central.sonatype.com/artifact/com.microsoft.onnxruntime/onnxruntime-android/1.23.2 ; retain upstream license and third-party notices, inspect AAR and resulting APK before release.
