# MNN Android compile audit

Baseline: Geverna 1.6.1 preview with CI JDK fix. This is a manual developer-only feasibility check; it is not an APK release or an inference test. The existing APK version and native probe are unchanged.

MNN 3.6.1 commit d407447ed56c4121a11ccbd266dc184ca1ead0c2, Android ARM64, API 31, CPU, NDK 28.2.13676358 and CMake 3.22.1. Source is fetched only by the independent audit workflow. No model downloads, execution of diffusion_demo, or APK packaging. No signing secrets are supplied.

Run `gh workflow run mnn-runtime-audit.yml --ref main`, then inspect the run summary and failed logs if needed. A successful AArch64 ELF check demonstrates compilation only, not runtime loading, resource usage, model compatibility or content safety. The target name and flags are based on upstream documentation; actual build compatibility remains unverified. Do not publish native binaries from this audit.

Reference: https://github.com/alibaba/MNN/releases/tag/3.6.1 and https://github.com/alibaba/MNN/wiki/diffusion.
