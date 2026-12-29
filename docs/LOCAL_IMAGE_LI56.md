# Geverna 1.7.0 LI.5.6 — Native APK ABI audit preview

Baseline LI.5.5 (version code 100); preview code 101. This adds a developer-side
read-only static audit, not an external backend or runtime loader. No third-party
source, models, SDK, new native library, or dependency is incorporated. The
existing MNN runtime and all production safety gates are unchanged.

## Test in Termux

Install prerequisites with `pkg install python binutils clang` (Clang/LLD is
needed only for unit tests; GNU readelf or GNU-compatible llvm-readelf for audit).
From the repository root:

```
python -m unittest discover -s scripts/tests -p test_audit_native_apk.py -v
python scripts/tests/audit_native_apk.py ~/storage/downloads/Geverna-arm64-v8a.apk --arm64-only > ~/storage/downloads/geverna-li56-arm64-audit.json
python scripts/tests/audit_native_apk.py ~/storage/downloads/Geverna.apk > ~/storage/downloads/geverna-li56-universal-audit.json
```

Use the APKs corresponding to the current successful build. The audit returns
nonzero for static errors and reports JSON. Keep reports local unless you choose
to share them; they contain native library names, digests, selected symbols and
sizes but no chat data or API keys. It copies one bounded library at a time into
a private temporary directory for readelf, removes it after inspection, and
never loads or executes the library. No API key or network is required. The tool
limits each native member to 128 MiB and total native bytes to 512 MiB; larger
archives require a separate review. Only standard Android ABI directories are
supported. Unit tests compile small, non-model ELF fixtures and do not run them.

## Interpret the output

`STATIC_CHECKS_PASS` means the inspected ELF class/machine matches the ABI
folder, expected ARM64 library names are present, and the selected structural
checks did not find errors. It does not certify the APK is signed, the required
files implement the named engine, Android's linker can load them, or that JNI
signatures are correct. Dependency edges indicate packaged candidate providers;
Android platform and external dependencies remain unverified. SONAME ambiguity
is an error, selected JNI/MNN symbol overlap is advisory, and absence of an
overlap is not proof of ABI compatibility. The selected export heuristic is
not a complete symbol or C++ ABI audit. No model, runtime, license or safety
approval is granted by any result. APK signature verification remains separate
in the existing release workflow. The JSON report is not consumed by the app.

## Remaining release gates

Independent distribution rights and third-party terms, verified input/output
safety classifiers with age-appropriate coverage, actual model provenance and
compatibility, device-side runtime validation, and resource profiling remain
required. No external backend is installed or executed in this preview.
