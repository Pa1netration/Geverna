# Geverna 1.0.0 — Stable release procedure

Baseline: v0.18.0 passed 44/44 device acceptance tests, including unit tests/lint as reported by the maintainer, and v0.18.1 passed 18/18 logo hotfix tests. Version code 47. No runtime or signing changes are introduced in 1.0.0. The new APKs must still be built and tested before publication.

1. Push 1.0.0 to `main`. Use the successful `debug-build.yml` run on that commit. Download `geverna-signed-arm64-apk`, `geverna-signed-apk`, `geverna-release-verification` and `geverna-apk-size-report` from its run ID into one directory. Verify both APKs with `sha256sum -c SHA256SUMS.txt` and compare the signing certificate to a trusted prior APK.
2. Run `gh workflow run pr-validation.yml --ref main`. Confirm unit tests and lint succeeded on the same commit. Record its run ID.
3. Install the appropriate signed APK over v0.18.1. Complete the [device regression gates](release-candidate-v0.18.0.md#device-regression-gates), including the logo check. Verify version 1.0.0, data compatibility and actual sizes. Do not confirm acceptance if there are unresolved failures.
4. Run `gh workflow run draft-release.yml --ref main -f run_id=BUILD_RUN_ID -f validation_run_id=VALIDATION_RUN_ID -f acceptance_confirmed=true` replacing both placeholders with actual IDs. The workflow requires the same current main commit for both successful runs. It downloads and checks the exact signed build artifacts; it never rebuilds or signs another APK. A pre-existing v1.0.0 tag is rejected. Do not create the tag manually first.
5. Review the draft on the repository's Releases page. Confirm the tag target, notes, both APKs, checksums and certificate information. Publish only after review, as a normal release (not a prerelease), optionally marking it latest. CLI alternative: `gh release edit v1.0.0 --draft=false --prerelease=false --latest`.
6. Confirm release downloads work from the Releases page. Public repositories allow public downloads; private repositories retain their normal access restrictions. The separate manual/tag AAB build is not needed for this release.

APK assets are stored in GitHub Releases rather than source commits or GitHub Packages. GitHub generates source archive links for the release tag; retain the corresponding source, GPL license and third-party notices. Never upload signing keys, provider credentials, chat data or private logs.

If main changes before preparing the draft, run the build, validation and device tests again on the new commit. Do not change the tested draft tag target or replace the APKs without retesting. No automatic publication is enabled.

No independent penetration test or all-device performance benchmark is claimed. The 14 MB/24 MB baseline is user-reported; measure v1.0.0 after the build.
