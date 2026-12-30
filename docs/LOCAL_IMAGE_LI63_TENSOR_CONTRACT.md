# LI.6.3 preparation — classifier tensor contract hardening

Apply over LI.6.2 version code 107 with the Gradle assets fix already installed.
This is a maintenance patch, not a complete LI.6.3 implementation. No version bump, new dependency, model download, or migration.

The installed and imported smoke-test paths now validate the unpadded single-sequence token vectors and distinguish the 16-element finite text output from the 3-element normalized image probability output. The image model publisher documents baked-in softmax; the precise pinned revision documentation could not be retrieved, so the Android check may reveal a contract mismatch. No safety thresholds or approval decisions are introduced. Model loading and existing resource checks are unchanged. The generation gate stays blocked.

The Kotlin JVM checks cover the pure tensor validation logic only. Full Android compilation and real model execution were not performed here. No diffusion backend, model weights, or generation UI were added. No raw scores are exported.

Run optional developer check:

```
kotlinc app/src/main/kotlin/com/geverna/presentation/ui/studio/ClassifierTensorContract.kt scripts/tests/ClassifierTensorContractSmoke.kt -include-runtime -d /tmp/classifier-contract.jar
java -jar /tmp/classifier-contract.jar
```

Do not interpret a passing tensor contract as evidence of content safety effectiveness. Actual classifier policy, independent evaluation, and safe diffusion integration remain required.
