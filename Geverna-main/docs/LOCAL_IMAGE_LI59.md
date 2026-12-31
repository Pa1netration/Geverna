# LI.5.9 — Model bundle evidence consistency preview

Baseline: LI.5.8, version code 103. Preview version code 104.
This is not model integration or diffusion inference. No model weights, backend or new runtime are included. Android UI and production generation gate are unchanged.

The read-only developer utility `scripts/tests/check_model_bundle_evidence.py` checks the exact signed bytes of both existing manifests (LI.5.4 and LI.5.8), cross-checks classifier role, SHA-256 and byte length, then streams the three local artifacts against the review manifest. The public keys are supplied by the reviewer; a valid signature does not establish trust. The tool never imports evidence into the app or authorizes execution. Exit 0 means evidence consistency only, exit 2 means verification failed. Files should be immutable during the audit. A single artifact per role is the existing schema's limitation; a complete multi-file package still needs an independently reviewed component manifest. No datasets are consumed and no network requests occur.

Run tests: `python -B -m unittest discover -s scripts/tests -p 'test_*evidence.py' -v`.
Run `python scripts/tests/check_model_bundle_evidence.py --help` for arguments. Existing review and evaluation scripts must be present in the baseline. Do not create synthetic attestations for production.

Outstanding release blockers: independent review and distribution rights, complete model/tokenizer/preprocessing artifacts, offline input and output safety evaluation including Malay and English, actual Android runtime compatibility, memory/thermal limits, real controlled inference and end-to-end release tests. Generation remains blocked. No claims of actual model validation are made.
