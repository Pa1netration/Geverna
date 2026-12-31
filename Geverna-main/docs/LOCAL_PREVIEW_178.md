# Geverna 1.7.8 — Simplified Local Preview

Local preview now launches an internal screen of the existing Studio activity using a navigation-only intent. There is still one application ID, one installation APK, and the same :studio process and process-scoped ViewModel. The old diagnostic panel is no longer reachable from Image Studio; its research/diagnostic source is retained, not used as a generation fallback. Core-only builds cannot generate using this screen.

The quick screen contains prompt, Generate, model status, final result, save/share, history and cancellation. Advanced is a collapsed section (not a mode or separate tab) with negative prompt, colour presets and native output upscaling. Models and results are shared with the full Studio. The selected installed compatible model is preferred; otherwise the first compatible installed text-to-image checkpoint is used. Negative prompt effectiveness depends on the checkpoint's existing defaults. Upscaling may require an additional model and is subject to the original limits. There is no automatic generation on navigation.

Every request builds the normal three-node text-to-image graph with a model-matching sampler and normal media output. It goes through the existing canvas execution, model/dependency checks, post-processing, safety policy, and result storage. No direct rendering path or live unapproved preview was added. The active canvas is shared, so a dirty flow is backed up as `local-preview-backup-<timestamp>` before the quick graph replaces it. Saved workflows remain in the library. First-time quick entry uses the normal model manager instead of the view-choice/starter-model wizard. The full Studio remains available from its separate tab.

## Acceptance on a real device

1. Build the signed single APK through Built-in Studio workflow and install over 1.7.7.
2. Select Local preview; verify a simple prompt UI, no Default/Advanced/Chat switch. Open Advanced and collapse it again.
3. On a phone with a compatible installed Studio model, generate a neutral prompt such as a mountain lake; verify final preview, history, save and share. On a clean installation, open Models and install the required model and safety dependencies using normal dialogs.
4. Repeat with a negative prompt, auto colour, warm/cool/vivid presets and 2x/3x/4x upscaling; verify model-dependent behavior and original limits.
5. Cancel an active render and verify no incomplete image is presented as finished. Test unavailable model and failed generation. Verify mandatory content checking continues to fail closed on unavailable or rejected output.
6. Verify back navigation, rotation and a second generation. Verify Cloud, full Studio image/video/music, existing workflows, notices, signing and model files are unaffected. A dirty full Studio graph should be available as a backup after quick generation.

Source regression checks are in `scripts/tests/test_quick_local_preview.py`. Kotlin graph tests are in `QuickImageTest.kt`. Android compilation and device generation must still be verified; static tests alone cannot establish runtime correctness.
