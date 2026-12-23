# Geverna 1.1.0 — release procedure

Version code 48. Keep the existing signing certificate and application ID. Follow the build and verification steps in [1.0.0 procedure](release-v1.0.0.md), substituting version 1.1.0, including the release tag. Test both old and newly added model choices, manual download without a token, inference and upgrade compatibility before dispatching draft-release.yml with acceptance_confirmed=true. The previous tag is untouched.

## Catalog notes

Public model cards and exact Git LFS pointer sizes were checked on 2026-12-23. Anonymous binary download and Android inference were not tested. New entries use CPU only, except the restored DeepSeek configuration. New context ceilings are conservative policy limits, not guaranteed native capacities. No weights are bundled. Gemma 4 remains gated. Two Qwen3 INT4 entries are different prompt-template variants of the same underlying model.

- SmolLM2-360M-Instruct: https://huggingface.co/litert-community/SmolLM2-360M-Instruct/blob/507c99cfe6541ba2bcd84818786f7b025935e5e1/SmolLM2_360M_instruct.litertlm — 373719040 bytes.
- Qwen3-0.6B INT4 (No-think): https://huggingface.co/litert-community/Qwen3-0.6B-int4/blob/677c3daa175e7950962460ef052355a7f92e3049/qwen3_0.6b_nothink_q4_block32_ekv1280.litertlm — 347251840 bytes.
- Qwen3-0.6B INT4 (Reasoning): https://huggingface.co/litert-community/Qwen3-0.6B-int4/blob/677c3daa175e7950962460ef052355a7f92e3049/qwen3_0.6b_q4_block32_ekv1280.litertlm — 347251840 bytes.
- Qwen2-1.5B-Instruct: https://huggingface.co/litert-community/Qwen2-1.5B-Instruct/blob/b94dd1e2ac51bf91c58c56f6c78af42143a67d3c/Qwen2_1.5B_Instruct.litertlm — 1802843056 bytes.
- SmolLM2-1.7B-Instruct: https://huggingface.co/litert-community/SmolLM2-1.7B-Instruct/blob/c0ee765a9f197467ead8f22b9bf7bbeb4e6307c7/SmolLM2-1_7B-Instruct_dynamic_wi8_afp32.litertlm — 1730949280 bytes.
- TinySwallow-1.5B-Instruct: https://huggingface.co/litert-community/TinySwallow-1.5B-Instruct/blob/95b421352bcbd4324630b516374364383cf1722e/TinySwallow-1.5B-Instruct.litertlm — 1567604736 bytes.
- Qwen2.5-Coder-1.5B INT4: https://huggingface.co/litert-community/Qwen2.5-Coder-1.5B-Instruct/blob/7840209bfd393408ef028cf55921d831baa1e4bf/Qwen2.5-Coder-1.5B-Instruct_int4.litertlm — 1117385648 bytes.
- Qwen2.5-Coder-3B-Instruct: https://huggingface.co/litert-community/Qwen2.5-Coder-3B-Instruct/blob/28a2cdaa34499413137d434ff242fc2a7faf7f63/Qwen2.5_Coder_3B_It.litertlm — 3433083824 bytes.
- Restored DeepSeek: https://huggingface.co/litert-community/DeepSeek-R1-Distill-Qwen-1.5B/resolve/e34bb88632342d1f9640bad579a45134eb1cf988/DeepSeek-R1-Distill-Qwen-1.5B_multi-prefill-seq_q8_ekv4096.litertlm?download=true
