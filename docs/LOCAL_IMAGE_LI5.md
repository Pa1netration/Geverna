# LI.5 — Safety receipt contract preview

Baseline: LI.4, versionCode 94. Target: 95.
This is a synthetic contract test, not controlled diffusion inference. It verifies
metadata matching for stage, request, content digest, provider and ALLOW verdict.
No real receipts are accepted by a production path. Metadata matching is not
cryptographic authentication, freshness enforcement or classifier validation.
No model, classifier, network call or native session is added. Generation remains disabled.

In Image Studio > Local preview > Diagnostics, use Run contract checks and save TXT.
The existing diagnostic export picker writes the synthetic report. Cancel is supported
by the existing picker. Check 16/16 and regress the existing four diagnostic modules.
Android build, picker and Compose integration require device acceptance testing.
