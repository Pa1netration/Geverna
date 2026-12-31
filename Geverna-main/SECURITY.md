# Security policy

## Status

Geverna 1.0.0 is the first stable release target. This repository does not claim an independent security audit. Use the latest device-tested build, verify its signing certificate and review the release notes before upgrading.

## Reporting

Use the repository's private vulnerability reporting feature (if enabled), or contact the repository maintainer privately. Do not include API keys, OAuth tokens, keystore files, private endpoint URLs, full chat exports or other personal data. Include app version, affected feature, reproduction steps using synthetic data and redacted logs. Avoid testing on systems you do not control.

## Operational guidance

- Keep the permanent signing key and its passwords in GitHub Actions secrets, never in source or artifacts. Verify the SHA-256 checksum and compare certificate fingerprints against a trusted earlier release; checksums alone do not establish publisher authenticity.
- Use HTTPS for remote cloud/MCP endpoints. Cleartext HTTP remains enabled for compatible local/custom endpoints; avoid sending credentials over HTTP. Review custom server URLs and trust the server before connecting.
- Newly installed plugins should remain disabled for AI chat until explicitly enabled. Treat remote tool output as untrusted; do not rely on model instructions alone to authorize consequential operations.
- Exported manifests omit credential fields and reject query parameters/userinfo; secrets embedded in a URL path or plugin name are still possible. Review files before sharing.
- Credentials are stored in a Keystore-backed vault under no-backup storage. Backup exclusions and sanitized backup code must remain intact. Never include real credentials in test fixtures or logs.
- Model weights are downloaded separately. Use the curated catalog and verify runtime compatibility before increasing context capacity.

## Limitations

Geverna includes bounded reads and release verification, not a complete penetration test, dependency vulnerability assessment or proof against prompt injection. Live OAuth, network security, backup/restore and all provider/backend combinations require device testing.
