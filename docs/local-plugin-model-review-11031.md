# Geverna 1.10.3.1 (build 147) — local chat plugins

Runtime remains LiteRT-LM 0.17.0. Existing Studio inference is untouched. New candidates are not device-tested.

- Qwen3.5-4B: https://huggingface.co/litert-community/Qwen3.5-4B — pinned mixed INT4, CPU only, 4096 context, 8 GB estimate. Pre-0.19 Qwen tool-call format is not natively parsed. Use the read-only JSON planner, not a native-tools badge. Confirm engine load first; external weights compatibility on 0.17 is not established.
- Gemma-4-E4B-it: https://github.com/google-ai-edge/gallery/blob/main/model_allowlists/1_0_19.json — pin 28299f30ee4d43294517a4ac93abd6163412f07f, 3659530240 bytes, 12 GB estimate; CPU-only, text-only in this Geverna release. Native tools based on upstream agent-chat capability, not tested in Geverna. Gated flag conservative; no account or token bypass.
- Nemotron Nano 4B and Nemotron 3.5 Bolt E4B are distinct models. Candidate Bolt conversion: https://huggingface.co/litert-community/NVIDIA-Nemotron-3.5-Bolt-E4B — latest Android GPU bundle requires 0.19+, reports tool behavior depending on thinking mode. No download entry until runtime/device validation.
- Nanbeige4.3-3B: https://huggingface.co/mlboydaisuke/Nanbeige4.3-3B-LiteRT-LM — 4096-context INT4 file, Android GPU tested with 0.20.2, CPU with newer runtime; native tools unverified here. No download entry until runtime/device validation.

Fallback uses existing routed tools only, at most eight descriptors, one read-only invocation, no cloud model. Web search and MCP may contact external services; local inference does not imply offline plugins. MCP readOnlyHint is server-declared, not a security proof: only enable trusted servers. Existing global consent, credential store, provider routing, and traces remain. Unknown or oversized plans fail closed. Native path unchanged. No automatic retry. No APK build or live tool test performed.
