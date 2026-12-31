# Geverna v1.5.1 — Image Studio Enhancement

Version code 57. Follow [v1.5.0](release-v1.5.0.md) for build, signing and validation with tag v1.5.1.

Cloudflare account ID and token are stored in separate encrypted vault records on explicit opt-in at generation confirmation. Existing saved token users can enter their account ID and tick Remember account ID and key securely without re-entering their key. Clear saved configuration removes both records. Other providers retain separate credentials.

FLUX.1 Schnell uses the documented prompt-only schema (2048 characters maximum) and provider default dimensions. https://developers.cloudflare.com/workers-ai/models/flux-1-schnell/ . No automatic model switching or retries. Status-specific errors do not expose raw provider messages. Numeric Retry-After values are shown when available; date-form values and quota response details are not parsed.

New images have local JSON sidecars containing prompt, model, ratio and actual dimensions. Old images remain available without invented metadata. Reuse prompt populates the composer only; generation requires confirmation. Delete removes the sidecar and image; gallery copies remain independent. Do not include credentials in prompts. Custom API remains deferred.

Acceptance: update over 1.5.0, restore account ID after restart using an existing saved key, switch between Phoenix and FLUX, clear configuration, verify Google/OpenAI isolation, generate with Phoenix and FLUX if available, inspect 429 and other status messages, verify history metadata after restart and reuse without a network request, delete, test older images, save/share, and regress chat/vision/local/MCP/themes/build/signing. No live provider or full Android build verified in the development container.
