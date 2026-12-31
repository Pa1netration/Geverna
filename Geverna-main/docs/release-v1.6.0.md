# 1.6.0 — Local Image Readiness Preview

Baseline: 1.5.1, application ID com.geverna.ai, version code 58.
This is a partial experimental milestone, not a functioning offline image generator.
The Local preview tab only reads Android system resource snapshots. It does not download models, load native libraries, run inference or make cloud requests. The generation control remains disabled.

## Runtime audit
MNN upstream documents Android diffusion support (https://github.com/alibaba/MNN/blob/master/README.md), but Geverna has not validated a pinned native build, JNI lifecycle, model licensing, memory peaks, cancellation, or a content safety pipeline. No runtime or weights are bundled. ARM64 availability alone is not evidence of support.

## Acceptance
- Build, update in place, open Studio, switch Cloud / Local preview.
- Verify total/available RAM, free storage, ARM64, low-memory and thermal snapshot; refresh works and unavailable information is handled.
- Verify local generation remains unavailable and the panel needs no network.
- Verify existing Cloudflare credentials, Phoenix/FLUX, gallery and history remain intact; cloud generation and cancellation work.
- Recheck chat, local models, MCP, themes, tests and lint.

Use existing debug-build.yml and pr-validation.yml; draft-release.yml creates a prerelease draft only after acceptance. Do not label this as a completed offline generation release. Full Android compilation and device validation remain required.
