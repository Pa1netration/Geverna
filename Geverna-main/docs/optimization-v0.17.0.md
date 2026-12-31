# Geverna 0.17.0 optimization and size audit

Baseline: 0.16.3 (user-reported 33/33 acceptance checks and 106 MB APK). No compiled baseline APK was supplied. This is a source-based analysis; the exact native and DEX contribution is unknown until CI runs.

## Packaging

- The previous main workflow assembled a debug APK, then signed it with the permanent key. Debug has no code/resource shrinking and includes Compose debug tooling. Signing itself does not meaningfully explain 106 MB.
- LiteRT-LM 0.17.0 and Tensor NPU dispatch are native binaries. The existing native allowlist permits ARM64 and x86_64 LiteRT JNI libraries; their actual compressed sizes must be measured. The model catalog is bundled, but the 647 MB, 1.60 GB and 2.59 GB model files are separately downloaded, not bundled.
- Material Icons Extended, Markdown/MathJax, Compose, two Ktor engines and MCP dependencies may contribute to DEX/assets; no dependency was removed without a compatibility test. Existing JNI R8 keep rules and required licenses are retained.
- Main builds now compile a debug universal comparison APK, optimized release universal, and ARM64 release using `-PgevernaAbi=arm64-v8a`. PRs still build debug. The signed artifacts retain the same application ID and signing secrets. The main signing job is separated from Gradle and repository code. Tag release uses the same key; its existing AAB path remains available.
- The size report compares unsigned release files with the debug APK from the same source revision (not the old signed 106 MB file). It measures compressed ZIP payload by group and ABI, top 20 members, and ZIP overhead. The sign job reports actual signed byte counts. The ARM64 guard fails if another ABI appears or the ARM64 JNI library is missing.
- Release uses R8 and resource shrinking already configured in the baseline; additional keep-name protection covers the persisted local model download worker. Test a debug-to-release upgrade before distributing. Do not replace the signing key or clear data.

## Local context

In Settings > Local platform > Advanced Generation Settings > Context length, choose a preset or enter an integer. Blank uses the existing 1024 default. This controls EngineConfig.maxNumTokens (total context capacity), not a separate maximum output limit. Existing per-profile storage is reused; no database schema changes. The bundled Qwen2.5 artifact name specifies ekv4096; a conservative 4096 cap is enforced. Tensor variants retain their 1280/4096 limits. Other model artifacts have no verified context limit here; 32768 is only an app ceiling, not a promise of support. Values above 4096 show a memory warning. Context changes require engine reload via the existing engine holder.

Local MCP result strings passed to inference have an approximate UTF-8 byte budget of 2 × context tokens, bounded to 256–8192 bytes. Truncation is labeled and preserves UTF-8 boundaries; original tool evidence and direct results are not changed by this new local limit. This is not exact tokenization. Existing context compaction and output reserve remain. Large tool payloads may require narrower queries or larger verified context.

## Security and memory

Ktor request/response logging is disabled (previously header logging with selected header sanitization), to avoid accidental disclosure via headers or URLs. Existing redaction remains. Signing is isolated from build code. A low-memory callback guard skips unnecessary dependency resolution below the existing threshold; existing idle-only engine release and startup recovery are retained. No network retries were added for side-effecting operations. No benchmark has been run; startup, battery, memory, network, and UI improvements must be validated on a device. Comprehensive credential/manifest and network reliability audits remain pending, as does separate output cap support in LiteRT-LM.

## Device acceptance

1. Verify the GitHub build and report; compare signed file bytes and architecture. Install ARM64 on an ARM64 phone over 0.16.3 with the same signature. Confirm chat history, profiles, downloaded models and pending downloads survive.
2. Test local CPU/GPU/NPU (where available), context presets and custom value, Qwen cap, NPU cap, long conversations, model switching, stop generation, and local MCP results. Test a larger result for marked truncation without losing direct result data.
3. Retest Aurora light/dark, Cloudflare Auto/Manual/Off, Groq GPT-OSS, other cloud providers, plugin import/export and OAuth. Check that credentials do not appear in logs.
4. Collect device startup, peak memory and battery measurements; no target size or performance improvement is guaranteed without actual builds and tests.
