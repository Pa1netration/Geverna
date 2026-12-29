# Geverna 1.7.0 LI.5.5 — Backend architecture and license review

Baseline: LI.5.4 (version code 99). This preview uses version code 100.
The reference source archive remains outside the public repository. No reference
source, SDK, binary, model, downloader or inference interface is incorporated.

## Review boundary

The existing MNN 3.6.1 native probes, LiteRT-LM, app ID, signing, storage,
cloud features and fail-closed generation gate are unchanged. The reference
backend declares MNN 3.2.1 (static build), QAIRT build SDK 2.49.0.260730,
ARM64 and API 31; those declarations are not runtime or ABI test results.
The reference notices declare CC BY-NC 4.0, inherited Local Dream code,
and separate Qualcomm terms. The stated modification permission must be
checked for the intended combined GPL distribution, all relevant copyright
holders, and separate third-party obligations. Do not remove existing notices.
Do not commit the supplied reference ZIP. See https://creativecommons.org/faq/.

## Reproducible local review

From the repository root, with Python installed:

```
python -m unittest discover -s scripts/tests -p test_audit_backend_metadata.py -v
python scripts/tests/audit_backend_metadata.py ~/storage/downloads/nightmare-mobile-main.zip > ~/storage/downloads/geverna-li55-backend-audit.json
```

The reviewer reads five metadata members, records their SHA-256 hashes and
selected declarations, and writes JSON to stdout. It never extracts or runs
archive code. Its parser is deliberately narrow: declarations from other
source layouts may be missing or unrecognized. Successful parsing is not
license clearance, verification of binary compatibility or a security audit.
The output does not attest to the contents of the entire archive. Every
report leaves rights, ABI, safety and integration unverified and generation
blocked. No API key or network access is needed.

## Release gates

1. Obtain independently reviewed distribution rights covering the intended
   source and binary distribution, and review all third-party terms.
2. Review native dependencies and ABI in isolation before merging anything.
   Do not replace the existing runtime or treat a static link as proof of
   symbol isolation. Preserve existing ARM64 and universal build behavior.
3. Validate mandatory age-appropriate input and output content safety with
   professionally reviewed models and tests. Fail closed when unavailable.
4. Only consider production integration after all required evidence exists.

LI.5.5 is an architecture review preview, not native backend integration.
