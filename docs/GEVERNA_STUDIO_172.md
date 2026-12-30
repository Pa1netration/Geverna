# Geverna Studio 1.7.2 integration preview

Base: Geverna 1.7.1 (108). Adapted donor: Geverna 1.7.4 Studio Brand Fix. New host and Studio metadata: 1.7.2 (109). Same package `com.geverna.ai`. This updates 108 with the same signing certificate; Android will reject an ordinary downgrade from the donor's 111. Do not uninstall merely to change variants.

## Build
The standard debug-build and automatic release remain **core-only**, but the Core build no longer runs automatically on a main push. Core remains available by manual dispatch and pull request validation. They retain v1.7.1 caching and image/HTML/SVG changes. The `built-in-studio.yml` workflow runs automatically on main pushes in private repositories and is available by manual dispatch. It builds one ARM64 APK with the Studio library in separate internal processes, and signs with the existing key in an isolated job. It does not publish a GitHub Release. Use it for private evaluation only if the applicable licenses permit the build and the repository/storage arrangements. The combined target uses ONNX Runtime 1.29.0 as requested by the donor; core continues using 1.23.2. No claim of runtime compatibility or performance.

## Preserved
Host Aurora UI, chat response parser and image rendering, cloud image studio, Local preview and safety-model storage, database and package identity. Original Studio image/video/music workflow source, UI and attribution retained. No model weights are shipped. Original internal JNI names and preference namespaces remain. Backups exclude Studio private data.

## Preview boundaries
Studio workspace navigation/editor is integrated. Media execution is blocked in the common Android run paths and native startup pending safety evaluation. Donor's mandatory output filter, mature mode restriction and disabled LAN API remain. Progressive image previews are disabled. This is not a production security assessment, nor a claim that every underlying Studio component is validated. No change to the original Local preview's generation block.

## Licensing
GPLv3 host code and CC BY-NC 4.0 Studio-derived source retain their original notices. Combined distribution rights remain unresolved; this integration is not authorization to publish a combined APK. Keep upstream notices. Existing core releases exclude Studio.

## Tests
Run `python3 -B -m unittest discover -s scripts/tests`. The source tests cover version metadata, module structure, preview guards, protected files, Aurora and preservation of existing media code. Android compilation, device rendering, JNI and model execution are not proven by these tests.

The supplied donor archive remains the reference for historical screenshot goldens and the standalone guide. These large non-build files were omitted from this source repack; screenshot tests need their baselines restored/re-recorded before use. `docs/STUDIO_AURORA_174.md` and the older integration notes are historical donor references; this document defines the new version and build behavior.
