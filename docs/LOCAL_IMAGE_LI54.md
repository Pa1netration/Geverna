# LI.5.4 — signed runtime evidence preview

Baseline 98, target 99. Read-only developer verifier: no extraction, network, model initialization, inference or authorization. Requires Python 3 and OpenSSL. Tests generate ephemeral signing keys and harmless synthetic byte fixtures only.

Run `python -m unittest discover -s scripts/tests -p test_verify_runtime_evidence.py -v`.

An independent qualified reviewer must supply the public verification key through an authenticated channel and a detached SHA-256 RSA/ECDSA signature over exact UTF-8 JSON bytes. The key is not pinned by this script: a valid signature under an arbitrary key does not establish trust. Never use test keys as production evidence. A signed claim does not prove the claim is true. No signature or actual reviewed packages are included.

Manifest schema: object with schema `geverna-review-v1`, runtime `MNN 3.6.1` (target diffusion runtime declaration), artifacts array of three distinct roles `diffusion`, `input_classifier`, `output_classifier`. Each entry includes role, publisher, revision, license, source (HTTPS declaration), bytes (positive integer), sha256 (64 lowercase hex characters). Classifier runtime compatibility is not asserted by the manifest. The SHA-256 is over each entire local artifact, not the component fingerprint of earlier audits.

Run `python scripts/tests/verify_runtime_evidence.py --help` for arguments. Only use independently reviewed artifacts and evidence. Results are diagnostic only: exit 0 means signature and artifact bytes match, not approval. No key or model download, extraction, or loading is performed. All reports retain runtimeValidated=false, contentSafetyValidated=false, initializationAttempted=false and generationEnabled=false. Actual initialization and offline safety validation remain pending.
