# Geverna 1.7.11 — Static Artifact Preview fix

Base: user-supplied Geverna-main.zip (46a52882d7f12ede55af99f7e7bc267d83c4571a). App version and signing remain unchanged (1.7.11 / 118).

## Diagnosis
The exact user bulb SVG and a syntactically corrected transcription of the blue rectangle SVG pass the original JVM validator. The HTML img fragment fails because img is not allowlisted. The Android screenshots show validator rejection, but the exact model-generated source from the screenshots and Android parser behavior remain unverified. The bulb fixture's left labels extend beyond its viewBox; it is preserved unchanged.

## Changes
- Explicit non-namespace SAX processing and qualified attribute names; optional external entity/DTD feature restrictions; precise attribute and parse-location diagnostics.
- Multiline simple CSS, additional static HTML tags/attributes, responsive nested SVG sizing and bare HTML/image/self-closing SVG detection. XML-compatible subset remains required; no arbitrary browser HTML parser.
- A filename-only image becomes an inert placeholder and warning. No disk or network access. Actual embedded PNG/JPEG data may render with signature, type, size and dimension checks (maximum four images, each 2048x2048 and 24,576 decoded bytes; overall 32,768-character artifact limit). PNG container structure checked; animation and compressed metadata forbidden. Not a full raster decoder.
- Explicit selected tabs, wrapped source, warnings, UTF-8 and inline image loading. JavaScript, network, file/content access and navigation remain blocked. Export uses reconstructed HTML; Copy code preserves source.
- Model instructions require quoted attributes, valid markup and real image bytes, not fictional filenames. Studio native code, signing, application ID and workflows untouched.
- Update integrity manifest for exactly the three intentionally changed host files. Historical Studio migration tests are not disabled or modified.

## Verification
Run `bash scripts/tests/run_chat_artifact_smoke.sh /tmp/geverna-artifacts` (requires JDK and kotlinc). 52 original artifact, 23 media, 34 visual and 51 new preview checks passed (160 total). Six sanitized examples rendered in Chromium: bulb, rectangle, dashboard, filename placeholder, PNG and JPEG. Browser administrator policy blocked top-level data URL navigation, so rendering was tested via document content loading instead. Android WebView is not verified.

The original and patched Python suites each ran 183 tests with the same five failures and one error in the historical test_studio172_merge suite (old version/path/hash expectations). No new failure in the compared runs. Android SDK and device not available; APK and instrumented tests are unverified.

## Android verification
On a configured Android development machine:

```sh
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
./gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.geverna.presentation.ui.chat.ChatArtifactPreviewInstrumentedTest
```

Paste the exact bulb fixture and HTML in fenced svg/html blocks; check card, full-screen preview, source, copy and export. If still rejected, collect original Copy code text, new diagnostic, WebView version and logcat. A filename alone cannot generate a JPEG.
