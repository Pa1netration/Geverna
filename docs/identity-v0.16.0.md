# Geverna 0.16.0 identity migration

- Product name: Geverna. Source namespace: com.geverna. Application ID: com.geverna.ai (unchanged). Version code 40.
- Preserved Room table definitions, schema versions and identity hashes, database filenames, settings, credentials and OAuth callback. Room schema directory names follow the new namespace.
- Existing Android Keystore alias remains unchanged so encrypted credentials stay readable. WorkManager maps the former download-worker class name to the new Hilt worker. These two strings are compatibility identifiers, not visible branding.
- The old promotional screenshots and upstream store/support/funding links were removed. No unverified new repository URL is supplied. Source provenance remains in the legal notice.
- Product branding was removed from About; GPL and third-party legal information remains accessible.
- The built-in plugin catalog/manifest feature is deferred; this release focuses on identity.

## Upgrade checks

Build the signed APK using the existing key. Install over 0.15.1 and verify app label, launcher, onboarding, About, legal screen, all languages, history, profiles, saved credentials, MCP OAuth, favorites, composer modes, cloud/local chats, and manual downloads (including a download started before upgrading). Check shortcuts/launcher after update and Android notification labels.

## Repository migration

Use the supplied cleanup script from the repository root after extracting. It removes only explicitly listed obsolete tracked files from the previous distribution. Start with a clean Git working tree and review the staged diff before committing.
