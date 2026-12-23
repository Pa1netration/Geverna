# Geverna 1.1.1 — Aurora UI polish

Version code 49. Follow [the stable release procedure](release-v1.0.0.md), using tag `v1.1.1`. Keep the same signing certificate and application ID. Build and validation must pass for the same main-branch commit, and the exact signed APK must pass device acceptance before preparing the draft.

## Device regression checks

- Provider chooser, platform form, Save enabled/disabled state and navigation.
- Local model picker: search, public-only filter, selected border, selection without auto-download, manual download and progress. Verify the existing gated sign-in path and downloaded models.
- Local model manager: filters, download, cancel, retry and delete confirmation.
- Plugin Hub: search, favorites, OAuth reconnect, edit/delete, AI Chat consent and direct execution.
- Plugin Store: categories, install confirmation, import/export, diagnostics, scroll and Close.
- About: logo, version copying and licenses.
- Light, dark and dynamic themes; small screen, large font and keyboard visibility.
- Existing chat, inference, credentials and upgrade behavior.

No model catalog changes or new runtime dependencies. Android compilation and device checks are required; visual previews or static tests do not prove runtime behavior.
