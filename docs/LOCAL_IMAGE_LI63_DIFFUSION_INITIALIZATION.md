# LI.6.3 — diffusion package storage and reviewed native initialization

Apply to the accepted version-code-107 LI.6.3 tensor-contract preparation baseline. No new dependencies, version bump, migration, classifier changes or signing changes. This is a partial integration of the actual MNN diffusion API, not a working image generator.

Models > Local diffusion package can import one existing Geverna model envelope into private no-backup storage. The archive is copied with a size and free-space cap, audited, and atomically promoted. Failed/cancelled imports are cleaned up. The archive remains quarantined; its self-declared component hashes do not establish publisher identity, native compatibility or content safety. Remove stored diffusion package affects only this archive. The previously provided valid dummy ZIP can exercise storage; it is not a model.

The pinned MNN 3.6.1 header at commit d407447ed56c4121a11ccbd266dc184ca1ead0c2 exposes Diffusion::load(). The JNI adapter creates an SD 1.5 CPU instance, calls load(), and releases it. The Kotlin controller admits only an exact compiled-in catalog fingerprint with an independent native-initialization review, ABI/runtime checks and resource budget. It stages and rehashes files in private storage and removes them after the call. There are no approved entries in this build, so the initialize button is disabled. No import can change that catalog. No model format is claimed validated, and no prompt, run(), output path, or diffusion inference entry point is exposed. The production generation gate remains unchanged. The current package envelope's flat layout must be checked against the exact chosen model before native approval. Native loading may allocate memory or cache data and may not be interruptible during the call; actual runtime behavior has not been measured.

Source reference: https://github.com/alibaba/MNN/blob/d407447ed56c4121a11ccbd266dc184ca1ead0c2/transformers/diffusion/engine/include/diffusion/diffusion.hpp

Developer checks executed in this environment: 16 storage/fail-closed Kotlin JVM checks and 17 existing package-audit checks. Registry regression compilation did not finish within the time limit. Android compilation, NDK linking, reviewed-model extraction with real weights, native load and generation were not run.

Optional focused smoke check:

```
K=app/src/main/kotlin/com/geverna/presentation/ui/studio
kotlinc "$K/ModelPackageAudit.kt" "$K/ModelCompatibilityRegistry.kt" "$K/DiffusionPackageStore.kt" "$K/ContentSafetyReadiness.kt" scripts/tests/DiffusionPackageStoreSmoke.kt -include-runtime -d /tmp/diffusion-store.jar
java -jar /tmp/diffusion-store.jar
```

Next required integration work: obtain and independently review a compatible model package and its licensing and native resource behavior; complete and validate mandatory content-safety decisions before exposing any generation. Do not treat this patch or a stored archive as approval to generate.
