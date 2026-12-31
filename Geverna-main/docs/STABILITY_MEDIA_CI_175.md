# Geverna 1.7.5 — Stability, Media and CI Performance

Base: Geverna 1.7.4 Studio Brand Fix. Input: 15-file v1.7.1 stability-performance patch.

- Integrated the 11 Kotlin application files and ChatMedia171Smoke.kt.
- Adapted Gradle version only (1.7.5 / 112), preserving embedded module, SDK and ABI selection.
- Applied CI caching to debug and built-in workflows. Main push trigger lives in the built-in workflow only; debug stays diagnostic/manual/PR. Existing permanent signing remains.
- The legacy draft-release patch is retained under docs/archived-core-workflows and is not executable as a GitHub workflow.
- Studio engine and content-safety code untouched; legacy Local preview unchanged.
- Updated the Aurora hash baseline for eight deliberately modified host chat files only. Native and safety hashes remain unchanged.
- Android compilation, signing and device inference require GitHub/device validation. No extra RAM test required.

Final signed artifact: Geverna-1.7.5-studio-arm64.apk.
