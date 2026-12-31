# LI.6.3 — SD 1.5 candidate preparation (developer tools only)

Keep the accepted version code 107 and LI.6.3 diffusion initialization preview. No APK changes, no registry entries, no generation, and no change to safety classifiers or native guards. This does not authorize native loading.

## Actual compatibility finding

The selected candidate is the 8-bit general-backend MNN export of SD 1.5, repository `taobao-mnn/stable-diffusion-v1-5-mnn-general`, revision `56c93a62ac9d6b5d18605632b85e25f87281f317`. Publisher listing is about 1.15 GB. Four publicly listed weight/graph SHA-256 values are pinned in the packer. Remaining graphs and tokenizer still need provenance review. The repository declares Apache-2.0, but the base SD 1.5 model declares CreativeML OpenRAIL-M; redistribution and applicable base terms need review.

The exact Geverna MNN source revision `d407447ed56c4121a11ccbd266dc184ca1ead0c2` loads `text_encoder.mnn`, `unet.mnn`, `vae_decoder.mnn` and requires `tokenizer.mtok`. The older candidate repository includes `vocab.json`, `merges.txt` and `alphas.txt`, not `tokenizer.mtok`. Renaming a tokenizer is not conversion. The older package must not be claimed compatible as-is.

## Developer packaging tools

`export_sd15_mtok_candidate.py` is a local-only wrapper for the pinned MNN tokenizer exporter. Requires a clean pinned MNN checkout, Python with Transformers/Tokenizers and the exporter dependencies, and the local CLIP tokenizer source files (`vocab.json`, `merges.txt`, `tokenizer_config.json`, `special_tokens_map.json`). It attempts export using the built-in CLIP tokenizer, with offline loading, and records a candidate hash. The real export has not been run in this environment. Do not treat the output as validated.

`prepare_sd15_candidate.py` accepts a local flat folder containing the three MNN graphs, their three `.weight` files and the actual exported `tokenizer.mtok`. It verifies the four pinned digests and records SHA-256 of all components. It creates the manifest-first envelope already accepted by ModelPackageAudit, and generates a `candidate-metadata.json` for the mandatory config role. That metadata is not an MNN config or an approval. Output must be in private local storage with hard-link support (e.g. Termux home), not Android shared Downloads directly. It never fetches or executes model weights. The result can only be imported into quarantine; native initialization remains disabled because the compiled reviewed catalog is empty.

```sh
python scripts/tests/export_sd15_mtok_candidate.py /path/to/pinned/MNN /path/to/local/clip /path/to/candidate/tokenizer.mtok
python scripts/tests/prepare_sd15_candidate.py /path/to/candidate "$HOME/geverna-sd15-candidate.zip"
```

The paths above are placeholders for developer-supplied files. No actual weights are included. Do not distribute them without the applicable notices and license review. No generation or safety approval is implied by a successful export or packaging operation.

## Test

```sh
python -B -m unittest discover -s scripts/tests -p test_prepare_sd15_candidate.py -v
```

7 Python fixture tests passed in development (mocked published digests, not real models). Network retrieval failed due to DNS; actual export, real model package and native loading remain untested. No further APK build or repetitive acceptance testing is required to use these developer tools. Independent model and mandatory content-safety review are required before generation.
