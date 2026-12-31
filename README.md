<div align="center">
  <img src="images/logo.png" width="144" alt="Geverna logo">

  # Geverna

  **Your models. Your conversations. Your tools.**

  A multi-provider Android AI workspace for cloud and on-device models, personal memory, visual artifacts and MCP tools.

  ![Android](https://img.shields.io/badge/Android-12%2B-3DDC84?logo=android&logoColor=white)
  ![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white)
  ![License](https://img.shields.io/badge/Core-GPL--3.0-blue)

</div>

## Overview

Geverna brings configurable AI providers, local inference, personal context and creative tools together in one Android application. Its Aurora interface supports light, dark and dynamic color themes. Bring your own API credentials or use compatible on-device models.

## Features

| Area | Capabilities |
| --- | --- |
| AI chat | Cloud and local models, streaming responses, configurable prompts and generation settings, attachments, Markdown and LaTeX |
| Local intelligence | LiteRT-LM model catalog, explicit model downloads, context configuration, device-fit information and CPU benchmarks |
| Shared memory | User-managed notes shared across permitted chat models, text import, suggestions with approval, categories, search and duplicate detection |
| Contextual retrieval | On-device relevance ranking, adaptive memory token budgeting and selection diagnostics; up to 64,000 characters subject to UTF-8 storage limits |
| Visual artifacts | Static HTML/SVG, embedded raster images, Mermaid diagrams and 13 native chart types including numeric XY and grouped bar charts |
| Artifact Viewer | Full-screen preview, source highlighting, line numbers, zoom/pan, copy and HTML/SVG export |
| Image Studio | Supported cloud image generation, local generation capabilities depending on device/model, built-in Studio, preview, history, export and sharing |
| MCP plugins | Plugin Hub, Streamable HTTP, supported OAuth flows, configurable endpoints, explicit permissions and direct tool execution |
| API intelligence | Reported token usage, provider/model comparison, request history, CSV and JSON export |
| Portable backup | Password-encrypted export and restore of supported credentials, provider/model settings, MCP configurations, memory and text chat history |
| Software update | In-app release checks, APK downloads and verification before opening Android's installer |

## Getting started

**Requirements:** Android 12 (API 31) or later; ARM64 for the built-in Studio release. Local inference and image generation depend on device RAM, storage, model compatibility and backend availability. Model weights may require separate downloads.

1. Open the repository's **Releases** tab and select an appropriate published APK, where available and authorized for distribution.
2. Verify the APK against the release metadata and a trusted signing certificate. Install using the Android package installer.
3. Open Geverna and configure a supported provider, or select a compatible local model. Provider API access may require an account and may incur charges.
4. Start a conversation, configure optional MCP tools, or open Memory settings to add personal context.

The built-in Studio release assets follow this naming convention:

| Asset | Purpose |
| --- | --- |
| `Geverna-<version>-studio-arm64.apk` | Signed ARM64 application package |
| `geverna-update.json` | Package identity, release version, size and SHA-256 metadata |

## Software updates

Open **Settings → About → Software update**. Geverna checks the latest regular GitHub Release when About is opened and also supports manual checks. If a newer version is available, download it, allow verification to finish and confirm installation in Android's installer.

The updater checks package identity, version code, size, checksum and signing certificate. It requires accessible public release assets; it does not embed a GitHub personal access token. Install updates over the existing application using the same signing identity. Do not uninstall or clear app data merely to upgrade. A backup is recommended before updating.

## Memory and device migration

### Personal memory

Open **Settings → Memory → Manage / import memory** to add, edit or import UTF-8 text notes from another AI application. Review imported text before saving. Choose Off, on-device models only, or all chat models. Cloud access is opt-in and selected notes may be sent to the chosen provider. Suggestions from chat require user approval; retrieval uses local keyword-based ranking rather than an external embedding service. Recall depends on the model and available context budget.

### Backup & Restore

Open **Settings → Backup & Restore** to export a password-protected `.gevbackup` file to a chosen local storage location. Transfer it to another device and restore using the backup password. Backups use AES-256-GCM with PBKDF2-HMAC-SHA256 key derivation. Restore is intended for a fresh destination without existing user configurations or chats; merge/overwrite is not supported. OAuth sessions may require sign-in again, and attachments, downloaded model weights and the Studio image gallery are not included. Memory access permission must be enabled again after restore. The backup payload is limited to 16 MiB.

Keep backup files and passwords separately and never commit either to GitHub. Lost backup passwords cannot be recovered by Geverna.

## Build and development

Use the Gradle wrapper, JDK 17 and the SDK/NDK configuration in [`app/build.gradle.kts`](app/build.gradle.kts).

The **Build Geverna — Built-in Studio (one APK)** workflow in [GitHub Actions](.github/workflows/built-in-studio.yml) prepares the native inputs, runs source checks, builds the ARM64 APK and signs it using configured signing credentials. The publication job can publish signed APKs and update metadata to GitHub Releases when configured for public distribution. Legacy workflows are not equivalent to the built-in Studio build.

For updates, retain application ID `com.geverna.ai`, permanent signing identity and increasing Android version codes. The Kotlin namespace is `com.geverna`; the MCP OAuth callback is `com.geverna.ai://oauth/mcp/`.

Never commit provider credentials, signing keys or private backup files. Automated checks do not replace device acceptance testing.

## Privacy and security

- Chats are stored locally; credentials and memory use Android Keystore-backed encrypted storage.
- Cloud providers and enabled remote plugins receive the data necessary for requests. Review their policies and permissions before connecting. Local inference itself does not require cloud inference, but model downloads and remote tools may use the network.
- HTML and SVG previews use validated static markup; executable JavaScript and external resources are blocked. Unsupported markup falls back to source code.
- Use HTTPS for remote endpoints. Compatible custom/local HTTP endpoints are not encrypted.
- Removing memory stops its use in new requests but does not erase prior chats, backups or provider-side copies.

See [SECURITY.md](SECURITY.md) for security guidance and reporting. No release is a guarantee of complete security or device compatibility.

## Documentation and roadmap

- [Documentation index](docs/README.md) — architecture, plugins, local models and historical validation.
- [Changelog](CHANGELOG.md) — historical release notes; newer changes may be described in GitHub Releases.
- [Source provenance and notices](SOURCE_NOTICE.md) — upstream projects and licensing information.

Current development focuses on the Aurora interface, portable configuration, contextual memory, artifact rendering and application updates. Future roadmap items include conversation branching, intelligent context management, summarization, model selection, Studio improvements, plugin ecosystem and project workspaces. These are planned capabilities, not claims of current implementation.

## License and acknowledgments

Geverna's core source is distributed under [GPL-3.0](LICENSE) and includes modified code from [GPT Mobile](https://github.com/Taewan-P/gpt_mobile). Original authors and contributors retain their rights. Third-party license terms and notices remain applicable.

The optional built-in Studio includes components with separate upstream notices and terms, including Nightmare Mobile and Local Dream. Review [SOURCE_NOTICE.md](SOURCE_NOTICE.md) and the Studio notices before distribution. Resolve combined binary distribution rights before publishing; the existence of a build or release workflow does not itself grant redistribution permission.
