# Geverna Studio namespace migration — 1.7.10

The built-in Studio module now uses `com.geverna.studio.engine` for its Android namespace, owned Kotlin/Java classes, component registrations and source-built JNI bindings. The host application ID and signing configuration remain unchanged. The application and API classes are named StudioApplication and StudioApi. The build helper has a Geverna Studio namespace. The public app name, Aurora theme, localized labels and export folders continue to use Geverna branding.

This is an identity migration, not a new inference engine. Existing generation behavior, safety controls, preferences, model and workflow storage, backend protocols, plugin identifiers and model download sources are preserved. The VLM downloaded native binary still exports a historical ABI, so its small compatibility class and keep rules are retained; the native VLM source is unchanged. Historical metadata/import aliases, upstream names in license and attribution notices, developer reference documentation, URLs, and some private compatibility/diagnostic identifiers are intentionally retained. Do not globally replace these values. Existing native model and workflow data need not be renamed. Android build and device upgrade tests are still required.

## Updating a 1.7.9 checkout

Start with a clean checkout of the unmodified 1.7.9 source. Extract the ZIP over the checkout, then run `python scripts/ci/apply-studio-namespace-migration.py` before staging changes. The migration verifies the SHA-256 of every obsolete source file before deleting any, refuses locally modified old files and never deletes unlisted files. The legacy VLM compatibility class is not in the deletion manifest. A fresh checkout of 1.7.10 does not need cleanup. Review `git status` and build with the existing built-in Studio workflow.

## Verification

Existing protected-file hashes were updated only after comparing the protected files to the 1.7.9 baseline and verifying that differences were identity-only replacements. Regression tests cover source paths, namespace registration, source-built JNI references, the retained VLM ABI and migration refusal of locally modified files. This does not certify successful Android compilation or device execution.
