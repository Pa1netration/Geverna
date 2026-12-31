# Phase C3.3 — Tokenizer Runtime Preview

Version 1.6.2, code 65; prerelease tag v1.6.2-phase-c3.3.

MNN LLM build enabled for tokenizer support only; HTTP resource support and LLM demo targets disabled. Existing chat runtime unchanged. MNN hidden visibility disabled for diagnostic JNI linkage; native size and dependency audit remain mandatory.

Run the tokenizer self-test in Image Studio / Local preview. Expected encoded IDs 1 and 2 and decoded words hello and world. The fixed BERT vocabulary is generated in private cache and deleted after use. No model or arbitrary tokenizer import, prompt, or generation is enabled. This is not a diffusion model tokenizer validation.

Verify build, upgrade, existing probes, integrity test, tokenizer output, repeat offline, no crash, creators, chat, cloud studio, plugins, tests/lint, APK size report. Preserve model and content safety gates.

Android compilation and on-device execution are pending.
