# Geverna 1.7.0 Phase A — Unified Chat Composer

Baseline: v1.6.3 Stable Candidate (89). Preview version code 90.

- The composer shows the resolved selected models and opens the existing model dialog.
- The existing plugin selector is inside the composer; no change to tool permissions or routing.
- The plus menu retains image and document pickers, adds editable task starters and an Image Studio shortcut.
- Known incompatible vision selections disable image picking; existing send validation stays in place. Unknown vision capability is not asserted to be supported.
- Task starters append to the existing draft after flushing the bounded editor. They never send automatically, change models, or execute tools. A 48 Ki-character cap applies only to inserting a starter; oversized existing drafts remain unchanged.
- Image Studio navigation flushes the current editor. No camera capture or new attachment formats are introduced. Existing document imports remain editable text after confirmation.
- Local image generation remains disabled; no change to model safety, native runtime, database, signing or auto-release workflow.

Validation: 24 standalone Kotlin task checks and 27 Python regression checks passed locally. Android Compose compilation and device behavior remain unverified. Test switching model selections, long draft preservation, document import/confirmation, image selection/removal, plugin control, thinking effort, streaming/cancel, Image Studio back navigation, offline local chat and theme changes. Verify signed upgrade from version code 89 and release version code 90.
