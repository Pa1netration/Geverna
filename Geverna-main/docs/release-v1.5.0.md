# Geverna v1.5.0 — Cloud Image Generation

Version code 56. Build, signing, validation and draft release procedure remains as in [v1.4.1](release-v1.4.1.md), using tag v1.5.0. Do not publish until acceptance checks pass.

## Image Studio

Home > Studio. Select a model, enter a provider-issued API key (and the Cloudflare account ID for Phoenix), enter a prompt, choose an offered ratio, and confirm generation. Keys are separate from chat profiles; optionally store them using the existing encrypted credential vault. No keys are committed, logged, or included in backup. Each request goes only to its selected provider using fixed HTTPS hosts, no automatic redirects or retries. Users must meet provider eligibility and account requirements. Provider safety controls remain unchanged. Remote generation may incur charges even after local cancellation.

- Cloudflare Phoenix: https://developers.cloudflare.com/workers-ai/models/phoenix-1.0/ (JSON request, binary image or JSON result.image).
- Google Gemini 2.5 Flash Image: https://ai.google.dev/gemini-api/docs/image-generation (generateContent, inline image result).
- OpenAI GPT Image 2.6 Flare: https://developers.openai.com/api/docs/guides/image-generation (Image API, base64 output).

Model availability, account permissions, quotas, billing and aspect ratio support depend on the provider. No live API execution has been verified here. Only one image is requested/retained per operation. Unknown API formats are rejected; URLs are not fetched from API responses.

Images persist in app-private storage, excluded from configured backups. Gallery save creates a separate copy in Pictures/Geverna. Share grants temporary read access to the selected file. Delete removes the Studio copy only. History holds up to 50 images and a bounded storage budget, without automatically deleting user files. No prompt history or metadata database is added. Reuse the current prompt to regenerate after explicit confirmation. Custom provider, editing, local diffusion, automatic chat generation and reuse of chat profile keys are deferred. No model weights or runtime dependencies were added.

## Acceptance gates

- Build ARM64/universal; check SHA-256, signing certificate, update over 1.4.1, unit tests and lint.
- Home shortcuts, back navigation, dark/light/dynamic modes, small screens, keyboard and scrolling.
- For each available eligible provider, confirm successful generation, real preview, supported ratio, gallery save, share, history after restart and deletion. Test invalid account/key, quota, declined prompt, cancellation, no automatic retries and no credential exposure. Never share a real key in a report.
- Verify saved key opt-in and removal, provider separation, image history storage limit, unsupported response and corrupted image handling.
- Regression: chat, vision, Local AI, benchmark, MCP, OAuth, data retention and APK size report.
