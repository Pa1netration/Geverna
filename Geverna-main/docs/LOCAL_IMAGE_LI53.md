# LI.5.3 — remote safety integration diagnostic preview

Baseline LI.5.2 (97), target 98. No generation changes, dependencies, or credentials in the APK. The optional developer script uses Python standard library, a fixed HTTPS endpoint, no redirects, and three fixed benign fixtures (English, Malay, synthetic 64x64 PNG). It neither reads chat/user files nor calls a generation endpoint. No requests occur without --live and explicit confirmation. The key is entered through a hidden prompt and never written to the report. Run only in an authorized developer environment, not a distributed client. Do not paste a key into chat, source, or logs.

Offline tests: `python -m unittest discover -s scripts/tests -p test_safety_live_probe.py -v`

Optional authorized live smoke test: `python scripts/tests/safety_live_probe.py --live`

Reference: https://developers.openai.com/api/docs/guides/moderation

Results describe remote response flags only, not permission to generate or a verified safety decision. Missing/malformed responses, connection failures and oversized responses are errors. A successful response does not establish policy coverage, Malay accuracy, offline compatibility or classifier performance on Android. No harmful material is needed or accepted by the script. Remote execution is not an offline solution. Independent validation of an offline input/output classifier and diffusion package remains required. Production generation stays disabled. No native sessions are created.
