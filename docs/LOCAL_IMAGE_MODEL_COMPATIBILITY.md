# Geverna 1.6.3 Phase A — Model Compatibility & Provenance

This is an offline, read-only compatibility assessment foundation. The reviewed catalog ships empty. No external model is approved, installed, initialized, or executed. Local image generation remains disabled.

## Package assessment

Use Image Studio > Local > Model package audit. The existing bounded streaming validator checks each declared component's size and SHA-256. On success, the new registry computes a SHA-256 fingerprint over the fixed manifest header and component rows sorted by filename. ZIP compression, timestamps, and manifest row order do not change the fingerprint. Component roles, names, sizes, or digests do. A valid envelope is not proof of authenticity, valid native MNN format, or content safety. The fingerprint is not a signature or a checksum of the complete ZIP file.

An unmatched fingerprint shows Not reviewed, publisher/revision/license Unverified, and resource budget Unknown. No data is uploaded, no network lookup or native model loading occurs, and the existing audit is not an installation step.

## Future catalog review prerequisites

Before adding a reviewed catalog record, independently establish the publisher, immutable source revision, exact component hashes, license terms applicable to the converted weights, and redistribution obligations. Record architecture/runtime metadata and a conservative independently established resource budget. Metadata matching and a device budget check do not certify native format compatibility or actual inference memory. Actual model compatibility and content safety require separate verification. Keep generation disabled until validated safeguards are available. Never trust provenance or license declarations merely because they appear inside an imported archive.

## Smoke tests

ModelCompatibilityRegistrySmoke.kt uses test-only records, not production catalog entries. Test with the earlier valid audit fixture and confirm the invalid fixture still fails. Verify all ten integrated runtime checks, update without uninstall, signed APK publishing, chat regression and diagnostics export on Android. The JVM checks do not compile Android Compose or validate native model execution.
