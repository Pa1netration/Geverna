# Geverna 0.18.0 Release Candidate

Baseline: v0.17.0 accepted by the device tester after initially reporting 32/33 checks, 14 MB ARM64 and 24 MB universal. Version code 45; application ID and signing key remain unchanged.

## Build and release workflow

1. Push main. `debug-build.yml` builds debug and optimized release APKs, verifies licenses and native hashes, reports APK payload sizes, then signs on a separate runner. Download the two signed artifacts plus `geverna-release-verification` and `geverna-apk-size-report` from the **same run ID**.
2. Verify `sha256sum -c SHA256SUMS.txt` with both APKs in one directory. Compare the certificate SHA-256 digest with a trusted installed/prior release. The CI checks both signatures, zip alignment and package identity consistency. A checksum alone is not proof of origin.
3. Run `pr-validation.yml` manually on the same main revision for JVM unit tests and Android lint; review failures before release. Complete the device regression gates below. Do not promote a build with unresolved failures.
4. Optional: dispatch `draft-release.yml` on main, with the tested build run ID and `acceptance_confirmed=true` only after acceptance. It checks run origin, successful completion, same main commit, and SHA-256 checksums; creates a **draft prerelease** with the two exact tested APKs, checksums and size report. It does not publish the draft. The workflow will refuse a run from a different revision. The existing version-tag/manual build workflow retains signed universal APK/AAB outputs, independently built; it is not needed to prepare this draft.
5. Review release notes, tag target, license notices and artifacts manually before any publication. If you need to rebuild, test the new artifacts before promotion.

## Device regression gates

- Upgrade v0.17.0 without uninstall; verify history, profiles, API keys, settings, downloaded models and pending downloads.
- Test multi-provider cloud chat, streaming/non-streaming, retry/revision, cancellation, attachments, Markdown/math, notifications, history search, rename/delete/duplicate and export/import if applicable.
- Test all three local catalog models available on the device, model switching, context presets and limits, long conversation, cancellation and MCP. Test each supported accelerator available on the device, record untested ones.
- Test plugin store, favorites, import/export, malformed UTF-8, >32 KiB, valid exact-boundary manifests, slow document provider, OAuth, permission denial, Auto/Manual/Off, direct execution and structured results. Confirm manifest exports contain no credential fields; inspect paths before sharing.
- Test Cloudflare greeting in old/new chat, Off without tools, permitted Daash call, Groq GPT-OSS request budget and other providers. Do not use real private data in shared test logs.
- Test light/dark/dynamic theme, orientation, accessibility/font scaling, About/licenses, cold and warm startup, and repeated model switches. Record failures, measured startup and memory where tooling permits.
- Verify ARM64 APK size, universal size, same certificate and version, and compare APK size report (not only displayed file size). Check crash logs for regressions after R8.

## Source audit findings and scope

- The previous main build already had isolated signing, license and native hash checks, and R8/resource shrinking. These are retained. The older standalone release workflow used MD5 reporting; switched to SHA-256 with alignment/signature verification. No new dependency is introduced.
- The manifest picker previously did bounded reads on the UI callback and decoded malformed UTF-8 with replacement; IO now runs on Dispatchers.IO, with a shared bounded reader and strict UTF-8 decoding. Manifest validation also enforces bytes rather than characters. A slow document provider can still delay completion; there is no hard timeout.
- Vault records had size validation after an unbounded read. They are now bounded before decode; format, key alias, AES-GCM and record paths stay the same. An oversized/corrupt record is rejected rather than truncated; recovery may require re-entering the affected credential. No automatic credential deletion added.
- Existing cleartext support, local-network permissions, backup behavior and custom endpoints are retained for compatibility. Review these when deploying. No complete security or performance audit is claimed; no measured startup/RAM improvement is asserted.
- Historical pre-Geverna notes moved to docs/archive. Preserve LICENSE and SOURCE_NOTICE and all third-party notices. ZIP overlay updates require removal of the two old document paths only.

## Evidence required before v1.0.0

Successful build, unit tests/lint, device acceptance for the exact signed APK, measured sizes, certificate continuity, and documented outstanding limitations. No RC is automatically published as stable.
