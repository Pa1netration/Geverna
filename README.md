## Geverna 1.7.5 — Stability, Media and CI Performance

Use **Build Geverna — Built-in Studio (one APK)** (also triggered by pushes to main). See [patch integration notes](docs/STABILITY_MEDIA_CI_175.md).

## Geverna 1.7.4 — Aurora Studio redesign preview

The built-in Studio uses Geverna branding and Aurora shared UI components. One signed APK; see `docs/STUDIO_AURORA_174.md`.

## Geverna 1.7.3 — Built-in Studio integration preview

For the single-APK ARM64 Studio build, use GitHub Actions **Build Geverna — Built-in Studio (one APK)**. The ordinary legacy workflows remain core-only; they are not the Studio build. See [integration notes](docs/LOCAL_MEDIA_BUILT_IN_STUDIO.md). Do not publicly redistribute combined binaries until upstream licensing permissions are resolved.

<div align="center">
<img src="images/logo.png" width="144" alt="Geverna logo">

# Geverna

**Your models. Your conversations. Your tools.**

Multi-provider chat, on-device intelligence and custom MCP plugins for Android.

**v1.6.2 · Aurora · Static Artifacts Preview**
</div>

## Highlights

- Full long assistant answers in the main chat scroll; native bar, pie, line and numeric infographic rendering from validated data-only `geverna-chart` fences. Static XML-compatible HTML/SVG artifacts can be opened explicitly; no executable JavaScript or network access.

- Local Image Studio native bridge self-test and readiness preview: RAM, app storage, ARM64 and thermal snapshots. GitHub APKs also stage the ARM64 MNN core and a fixed JNI version query. No diffusion execution or offline generation.

- Image Studio: cloud text-to-image, local image history, full-screen preview, export and share. Requires a supported provider account and API key.

- Cloud and local models in one chat experience; configurable providers, prompts and generation settings.
- On-device LiteRT-LM with 16 curated model options (15 public configurations), explicit downloads and configurable context length. Local Intelligence dashboard, device-fit filters and manual CPU benchmark.
- Plugin Hub and Plugin Store with MCP Streamable HTTP, adaptive OAuth, Microsoft Learn and Context7 presets, direct execution, dynamic forms, favorites and manifest import/export.
- Automatic, Manual and Disabled plugin modes; explicit permission for AI chat access.
- Aurora light/dark interface, attachments, Markdown and math rendering, local chat history and encrypted credential storage.

## Install

Requires Android 12 (API 31) or later. Local inference additionally depends on model, backend and device memory.

Open **Releases** on this repository and choose the latest published stable version. Download an APK directly from its Assets section; a GitHub Actions account or artifact ZIP is not required for public repositories.

| Release asset | Contents |
| --- | --- |
| `Geverna-arm64-v8a.apk` | Recommended for ARM64 Android devices |
| `Geverna.apk` | Universal APK for supported ABIs |
| `SHA256SUMS.txt` | Integrity checksums for both APKs |
| `Geverna.apk.cert.txt` | Signing certificate information |
| `apk-size-report.md` | Measured APK size breakdown |

Check your device ABI using `adb shell getprop ro.product.cpu.abilist` or `getprop ro.product.cpu.abilist` in Termux. Install updates over the existing app using the same signing certificate. Verify the downloaded APK against its checksum and compare the certificate to a trusted prior build. Do not uninstall or clear app data merely to upgrade.

The v0.17.0 and v0.18.0 device tester reported 14 MB ARM64 and 24 MB universal (previous APK: 106 MB). These are reported baseline APK sizes, not a measurement of v1.0.0 or its installed footprint. Model weights are downloaded separately.

## Build and validate

Use the Gradle wrapper, JDK 17 and Android SDK/NDK versions in `app/build.gradle.kts`. The existing CI prepares native inputs and verifies licenses and native hashes. See [release procedure](docs/release-v1.6.2-chat-phase-c.md) for build, signing and acceptance gates. Do not commit signing keys or provider credentials.

The application ID `com.geverna.ai` and the MCP callback `com.geverna.ai://oauth/mcp/` remain unchanged for compatibility. The Kotlin namespace is `com.geverna`.

## Documentation

See the [documentation index](docs/README.md) for plugins, local models, architecture, troubleshooting and historical validation. See [CHANGELOG.md](CHANGELOG.md) for release highlights and [SECURITY.md](SECURITY.md) for security guidance and reporting.

## Privacy

Chats are stored locally. Cloud providers and enabled remote plugins receive data needed for requests; review their policies before connecting. Local inference does not require a cloud inference API, but model downloads and enabled remote tools may use the network. Credentials are stored using Android Keystore-backed encryption. Use HTTPS for remote endpoints; HTTP is retained for compatible custom/local configurations and is not encrypted.

## License

[GPL-3.0](LICENSE). [Source provenance and notices](SOURCE_NOTICE.md). Third-party licenses are included in the app. No release is a claim of complete security or device compatibility.
