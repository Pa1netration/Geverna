<div align="center">
<img src="images/logo.png" width="144" alt="Geverna logo">

# Geverna

**Your models. Your conversations. Your tools.**

Multi-provider chat, on-device intelligence and custom MCP plugins for Android.

**v0.18.1 · Release Candidate · Aurora**
</div>

## Highlights

- Cloud and local models in one chat experience; configurable providers, prompts and generation settings.
- On-device LiteRT-LM with curated models, explicit downloads and configurable context length.
- Plugin Hub and Plugin Store with MCP Streamable HTTP, adaptive OAuth, direct execution, dynamic forms, favorites and manifest import/export.
- Automatic, Manual and Disabled plugin modes; explicit permission for AI chat access.
- Aurora light/dark interface, attachments, Markdown and math rendering, local chat history and encrypted credential storage.

## Install

Requires Android 12 (API 31) or later. Local inference additionally depends on model, backend and device memory.

| GitHub Actions artifact | Contents |
| --- | --- |
| `geverna-signed-arm64-apk` | `Geverna-arm64-v8a.apk` for ARM64 Android devices |
| `geverna-signed-apk` | `Geverna.apk` (universal supported ABIs) |
| `geverna-release-verification` | SHA-256 checksums, APK package identity and certificate fingerprints |
| `geverna-apk-size-report` | Measured debug/release APK size breakdown |

Download from a successful main-branch **Debug build APK** workflow run. Use the ARM64 package if your device reports `arm64-v8a` in `adb shell getprop ro.product.cpu.abilist`. Install updates over the existing app using the same signing certificate. Do not uninstall or clear app data merely to upgrade.

The v0.17.0 device tester reported 14 MB ARM64 and 24 MB universal (previous APK: 106 MB). These are reported APK sizes, not the installed footprint or a measured size for this RC. Downloaded model weights are separate.

## Build and validate

Use the Gradle wrapper, JDK 17 and Android SDK/NDK versions in `app/build.gradle.kts`. The existing CI prepares native inputs and verifies licenses and native hashes. See [release procedure](docs/release-candidate-v0.18.0.md) for build, signing and acceptance gates. Do not commit signing keys or provider credentials.

The application ID `com.geverna.ai` and the MCP callback `com.geverna.ai://oauth/mcp/` remain unchanged for compatibility. The Kotlin namespace is `com.geverna`.

## Documentation

See the [documentation index](docs/README.md) for plugins, local models, architecture, troubleshooting and historical validation. See [CHANGELOG.md](CHANGELOG.md) for release highlights and [SECURITY.md](SECURITY.md) for security guidance and reporting.

## Privacy

Chats are stored locally. Cloud providers and enabled remote plugins receive data needed for requests; review their policies before connecting. Local inference does not require a cloud inference API, but model downloads and enabled remote tools may use the network. Credentials are stored using Android Keystore-backed encryption. Use HTTPS for remote endpoints; HTTP is retained for compatible custom/local configurations and is not encrypted.

## License

[GPL-3.0](LICENSE). [Source provenance and notices](SOURCE_NOTICE.md). Third-party licenses are included in the app. This is a release candidate, not a claim of complete security or device compatibility.
