# LI.5.2 — Classifier compatibility research
Version code 97. No new runtime dependency or model weights. No production inference.

Sources: https://deepmind.google/models/gemma/shieldgemma-2/ ; https://gemma.ai/models/shieldgemma/model-card-v2/ ; https://developers.google.cn/edge/mediapipe/solutions/text/text_classifier ; https://developers.google.cn/edge/mediapipe/solutions/vision/image_classifier

Generic classifier APIs are not safety models. Estimates use nominal parameter counts, exclude activations, metadata, quantization overhead and runtime allocations. A fit against available RAM is not runtime compatibility. Actual package provenance, license, multilingual policy coverage, accuracy and runtime memory remain unverified. No safety gate changes.

Test: refresh device snapshot, open Diagnostics, inspect compatibility estimates and export TXT. Repeat offline. Verify existing diagnostics and generation blocked.
