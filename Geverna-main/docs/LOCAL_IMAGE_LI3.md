# LI.3 — Safety provider research and structural preflight

Research references: Google ShieldGemma model cards (v1 and v2), https://gemma.ai/models/shieldgemma/model-card-v1/ and https://gemma.ai/models/shieldgemma/model-card-v2/.

The diagnostics panel lists two unapproved research candidates. No classifier weights, provider adapter, model loading or generation are introduced. Structural text checks are not content classification. All production verdicts remain unavailable. Diagnostic sample text is held in Compose session state, is not sent to a provider, and is not included in reports. The existing synthetic safety suite is unchanged.

Before any production activation: independently verify licenses, provenance and integrity; validate Android runtime, memory, language and age-appropriate policy coverage; measure classifier errors on representative reviewed evaluation data; verify failure handling and output gating. Do not infer validation from structural tests.

Smoke test: compile SafetyProviderResearch.kt, ContentSafetyReadiness.kt and scripts/tests/SafetyProviderResearchSmoke.kt with Kotlin JVM, then run the jar. Android build and UI acceptance remain required.
