<div align="center">
<img width="160" height="160" src="images/logo.png" alt="Geverna logo">

# Geverna

Multi-provider chat, on-device models and custom plugins for Android.

**v0.17.0 · Optimization Edition**
</div>

## Features

- Multi-provider chat with configurable models, endpoints and prompts.
- Local inference with LiteRT-LM: curated catalog, explicit downloads and on-device execution.
- Custom MCP Streamable HTTP connections with public, bearer and adaptive OAuth authentication.
- Independent Plugin Hub, favorites, dynamic tool forms, direct execution and session activity.
- Chat composer plugin controls: Automatic, Manual and Disabled.
- Structured tool results, local chat history, attachment support and encrypted credentials.
- Material 3 / Aurora, dark mode and localized interface.

## Install and build

Build using the Gradle wrapper and Android SDK specified in `app/build.gradle.kts`, or use the repository’s Debug build APK workflow. Main branch builds use the configured permanent signing secrets on a separate runner. Download `geverna-signed-arm64-apk` for ARM64 phones, or `geverna-signed-apk` for the universal release. `geverna-apk-size-report` contains measured payload sizes. No public store listing is asserted.

The installed application ID remains `com.geverna.ai` for update compatibility. The source namespace is `com.geverna`. Keep the existing keystore and its alias unchanged. MCP OAuth redirect remains `com.geverna.ai://oauth/mcp/`.

## Documentation

- [Optimization and APK size audit](docs/optimization-v0.17.0.md)

- [Aurora redesign and acceptance tests](docs/aurora-v0.16.2.md)
- [Custom plugin setup](docs/custom-plugins.md)
- [Plugin Hub](docs/plugin-hub.md)
- [Agent tools and privacy](docs/agent-tools.md)
- [Composer controls](docs/composer-v0.15.1.md)
- [Cloud reliability hotfix and testing](docs/cloud-reliability-v0.16.1.md)
- [Identity migration and acceptance checks](docs/identity-v0.16.0.md)

## Privacy

Chats are stored locally. Selected providers and enabled tools may receive the data required for a request. Local inference does not require a cloud inference API. Credentials are protected by Android Keystore. Review each connected provider’s and tool’s policies.

## License

See [LICENSE](LICENSE) and [SOURCE_NOTICE.md](SOURCE_NOTICE.md) for licensing and source provenance. Third-party notices remain included. Modified source is distributed under the existing GPL-3.0 terms unless a separate applicable license is established.
