# Geverna 1.7.4 — Aurora Studio redesign

One APK, `com.geverna.ai`, version code 111. Use **Build Geverna — Built-in Studio (one APK)**. Output `Geverna-1.7.4-studio-arm64.apk`.

## Changes
- Product display name is **Geverna Studio**; Aurora is the design system only. The Studio entry panel and shared wordmark use the product name, not Geverna Aurora. Cloud and Local preview labels remain unchanged.
- Default Studio theme mirrors host Geverna light and dark ColorScheme tokens. Other accent, AMOLED and dynamic Material options remain. Shared controls now use Aurora gradient cards, border brushes, main-action treatment, larger radii and a common graph/canvas background; existing node category hues and status meaning remain.
- All workflow routes, media panels, model manager, results, settings, dialogs and editor retain their existing actions. Shared components restyle these surfaces; this is not a from-scratch rewrite of each screen.
- New wordmark and logo from the host app; old standalone launcher graphics removed. Five string resource sets updated; new filenames, notification titles and share credit use Geverna Studio. Public folders are Download/GevernaStudio, Pictures/GevernaStudio, Movies/GevernaStudio, Music/GevernaStudio. Old files are not automatically moved or deleted.
- Upstream support links are identified as such. Licenses and source notices are unchanged.

## Compatibility
Internal package names (JNI), old preference keys, plugin IDs, model URLs, diagnostic inputs, backend protocol and PNG metadata keys are deliberately preserved. Changing these without a coordinated migration could break imports, binaries and downloads. They are not the app's display name. Legacy saved logs can still be read. Existing settings remain separate from Local preview. Native files and safety gates are checked against the 1.7.3 baseline.

## Verification and limitations
Run `python3 -B -m unittest discover -s scripts/tests`. Android compilation, instrumentation, screenshots and real media rendering have not been run in this environment. Original screenshot golden files are historical and must be re-recorded and reviewed on Android after this intentional visual change. Check light/dark, narrow/landscape layouts, model downloads, each media workflow, cancellation, results export/share, switching back to Cloud and Local preview. Check that content safety blocks remain effective. No special memory benchmark requested.

The single-APK license compatibility issue described in the previous integration remains unresolved for distribution; do not remove upstream credits or notices.
