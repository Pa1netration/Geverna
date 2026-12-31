# LI.6 — Sequential Runtime Preview

Baseline LI.5.9 (104); target 105. The new diagnostic runs four existing fixed CPU probes in order: MNN, ONNX, MNN, ONNX. Checks existing resource guard before and after each step, stops on failure, and permits cancellation between steps (not inside a native call). The atomic guard only covers this new diagnostic, not other application runtimes or local chat. Existing UI busy state is retained. The report measures elapsed wall time and boundary heap/RAM/thermal, not peak memory. Session cleanup relies on existing probes. No external model, actual classifier, diffusion generation or approval is added.

Android: Image Studio > Local preview > Diagnostics > Sequential runtime diagnostics (LI.6). Run and export TXT; repeat in airplane mode. Test existing individual MNN and ONNX probes, chat, and APK audit. Do not infer diffusion performance from fixed probes.

JVM smoke test (Kotlin compiler required):
```
kotlinc app/src/main/kotlin/com/geverna/presentation/ui/studio/SequentialRuntimeDiagnostic.kt scripts/tests/SequentialRuntimeDiagnosticSmoke.kt -include-runtime -d /tmp/li6-smoke.jar
java -jar /tmp/li6-smoke.jar
```
Actual classifier and diffusion artifacts, independent safety validation and distribution rights remain release blockers. Generate Locally remains disabled. No new dependencies or migrations.
