## 1.7.10 — Geverna Studio Namespace Migration

- Migrate owned Studio packages, Android components, JNI bindings and build helper to Geverna namespaces.
- Keep the host app ID, signing, shared engine, safety controls, data keys, upstream attribution and downloaded native compatibility ABI.
- Add verified old-path cleanup and CI namespace checks. Android build and device upgrade remain unverified.

## 1.7.9 — Visual Rendering & Local Generation

- Expand static SVG compatibility: local markers, styles, patterns, masks, bounded shadows and blur; keep WebView scripts, network, external resources and active markup blocked.
- Preserve complete Mermaid fences as artifacts and render supported flowcharts natively, with directional layout, branching, chains, labels, basic shapes and non-adjacent edges. Simple static Mermaid styling is normalized to the app theme; complex syntax still offers source.
- Rename Local preview to Local Generation; selecting it opens the Create an image screen directly, without an intermediate button. Returning restores the previous host tab.
- Add Random/Fixed seed, random seed picker and reuse of screened output seed metadata. Keep shared Studio engine and existing content checks.
- Add regression fixtures resembling a component diagram. Actual screenshot source and Android device rendering remain unverified.

## 1.7.8 — Simplified Local Preview

- Replace the old Local preview diagnostic UI with a simplified text-to-image screen using the built-in Studio engine.
- Hide negative prompt, photo colour presets and resolution upscaler in a collapsible Advanced section.
- Reuse models, screened output, progress, save/share and history; preserve the full Studio and Cloud modes.
- Back up dirty active workflows before quick generation. Retain single APK, signing and safety logic.

## 1.7.7 — Studio Brand Completion

- Finish remaining public cutout filename and network client branding.
- Write new PNG workflow metadata under `geverna-studio`; accept the older keyword on import.
- Rename the Studio generation wake-lock diagnostic label.
- Preserve original upstream notices, package/JNI and plugin identifiers, preference keys, model URLs, and native/safety code.
- Preserve one APK, signing and existing Studio header cleanup.

## 1.7.6 — Studio Header Cleanup

- Hide version beneath the Studio wordmark on canvas and drawer.
- Remove upstream support/promotional drawer section, donation links and related strings.
- Keep original attribution and legal notices accessible through Licenses.
- No changes to media engine or content safety logic.

## 1.7.5 — Stability, Media and CI Performance

- Integrate chat image responses, bounded image cache and static HTML/SVG preview patch.
- Cache pinned MNN and Gradle builds; main pushes trigger the single-APK Studio workflow.
- Preserve Geverna Studio branding, native engines, safety controls, existing application ID and signing.
- Legacy draft workflow remains archived; no companion APK.

## 1.7.4 — Aurora Studio redesign preview

- Aurora light/dark palette, shared gradient cards and actions, rounded panel and graph chrome.
- Geverna Studio branding, logo, notifications, share credit and media filenames.
- Preserve native engine, safety gates, legacy data compatibility and single APK architecture.

## 1.7.3 — Built-in Studio integration candidate

- Single-APK ARM64 Studio build target; image, video and music engine module, isolated Studio storage and internal screen.
- Existing Cloud and Local preview preserved; Android build and media inference pending validation.

# Changelog

## 1.6.2 — Chat Phase D (code 72)

- Add native donut, area, scatter, radar, two-series line, numeric timeline and progress charts.
- Bounded Mermaid flowchart and sequence diagram subset; no script execution.
- Select chart data rows and retain Copy Code; unsupported structured visuals use code-on-demand fallback.
- Preserve C.3 static artifacts, existing providers, local readiness and signing.

## 1.6.2 — Chat Phase C (code 68)

- Provider-independent static HTML/SVG artifact viewer with source tab and sanitized HTML export.
- Bounded allowlisted markup; JavaScript, external resources and navigation blocked.
- Retain chat history, native charts and all Phase B capabilities.

## 1.6.2 — Chat Phase B (code 67)

- Official DeepSeek endpoint capability policy: Flash vision, Pro text-only, documented context window and explicit thinking toggle.
- Optional cloud output token budget with documented ceiling, context reserve and cost warning.
- Request streaming usage and surface incomplete or filtered responses without bypassing provider safety.
- Tool-enabled DeepSeek requests use non-thinking mode with notice until exact reasoning replay is supported.
- Retain native charts and full-length responses.


## 1.6.2 — Chat Visualization Preview (code 66)

- Render long assistant answers as bounded items in the main conversation list.
- Native data-only charts and numeric infographics, with raw code fallback.
- Retain C3.3 tokenizer linkage fix and offline generation-disabled state.

## 1.6.2 Phase C3.3 — Tokenizer Runtime Preview (code 65)

- Enable MNN tokenizer compilation and fixed synthetic vocabulary encode/decode diagnostics.
- Disable MNN HTTP resource support. Preserve SDK fix and generation-disabled state. 

## 1.6.2 Phase C3.2 — Model Integrity Readiness (code 64)

- Add synthetic SHA-256 positive and negative self-tests.
- Separate manual tokenizer build audit; no model loading or generation.

## 1.6.2 Phase C3.1 — Diffusion Lifecycle Preview (code 63)

- Add fixed native diffusion instance creation and release probe without model loading.
- Preserve Phase C2 CMake fix, creators, signing and generation-disabled state.

## 1.6.2 Phase C2 — Diffusion Linkage Preview (code 62)

- Build MNN with diffusion objects and verify JNI linkage to its factory without invoking it.
- Retain tensor checks, mandatory license and SHA-256 audit, and creators credits.
- No model, engine initialization or offline generation enabled.

## 1.6.2 Phase C1 — MNN Tensor Preview (code 61)

- Add fixed four-element CPU tensor addition with output verification.
- Preserve LICENSE.txt collection and runner JDK fix. No diffusion or image generation.

## 1.6.2 — MNN Core Loading Preview

- Source-pinned optional ARM64 MNN core and fixed JNI version query. No model or diffusion inference.
- Preserve runner JDK fix, strict F-Droid default audit and existing chat/cloud features.

## 1.6.1 — Native Bridge Prototype

- Add a bounded JNI arithmetic and ABI probe with elapsed time and process native heap snapshots.
- Pin CMake and allow the first-party probe library in the existing packaging audit.
- No diffusion engine, model weights or offline generation. Prerelease only.

## 1.6.0 — Local Image Readiness Preview

- Add Cloud / Local preview selector in Image Studio.
- Show on-demand RAM, storage, ARM64, low-memory and thermal snapshots.
- Keep offline generation unavailable pending runtime, model and content safety validation. No new native dependencies or model weights.
- Preserve existing cloud image generation and chat. Draft release is a prerelease.


## 1.5.1 — Image Studio Enhancement

- Remember Cloudflare account ID in the encrypted vault alongside the optional token; restore on entry and clear both together.
- Add FLUX.1 Schnell with provider default dimensions and 2048-character prompt limit.
- Add status-specific diagnostics and numeric Retry-After hints, without raw response bodies or automatic retries.
- Persist prompt, model, requested ratio and actual image dimensions in local sidecars; reuse prompts without sending a request. Older images remain available.
- Keep existing chat, vision, local models and signing.

## 1.5.0 — Cloud Image Generation

- Add standalone Aurora Image Studio with Cloudflare Phoenix, Google Gemini image and OpenAI image adapters.
- Add Home navigation shortcuts for Studio, Local AI and Plugins.
- Add explicit confirmation, bounded image decoding, separate optional encrypted Studio keys, cancellation and local image history.
- Reuse full-screen viewer; export to Android gallery and share via FileProvider.
- Preserve chat, local model catalog, database, signing and R8 settings. Live provider and Android device validation pending.

## 1.4.1 — Cloud Vision Compatibility

- Block known text-only cloud models before image submission and before encoding conversation history.
- Preserve text serialization and existing local vision.
- Remove empty user text bubbles and add larger clickable image previews.

## 1.4.0 — Multimodal Foundation

- Multiple image selection, sampled image previews in drafts and messages, image-only composer sends.
- Local vision capability checks, cloud media notice and bounded attachment copying/cache.
- Existing provider encoders and runtime retained.

## 1.3.1 — MCP Compatibility Hotfix

- Add separate Context7 Bearer API key preset; preserve existing OAuth connections.
- Show diagnostic results per connection with fixed stage labels and HTTP status when available.
- Preserve OAuth refresh on HTTP 401; no automatic tool execution or permission grants.
- Bearer manifests contain configuration only, never credentials.

## 1.3.0 — Expanded Plugin Ecosystem

- Add Microsoft Learn and Context7 OAuth presets; retain Daash and Custom MCP.
- Search preset metadata, filter installed presets and show endpoint/authentication before install.
- Report discovery duration and direct execution session status/duration without recording arguments or outputs in activity entries.
- Preserve explicit AI Chat consent, direct execution confirmation, local models and runtime. Remote compatibility requires device testing.

## 1.2.0 — Advanced Local Intelligence

- Add Local Models dashboard, memory and storage snapshot, estimated device-fit and downloaded-only filters.
- Record local engine load and visible text timing; approximate text-only context counts.
- Manual CPU benchmark (fixed prompt, serialized runtime, no tools); release idle engine.
- Restore three catalog entries missing in the uploaded 1.1.2 archive and add Qwen3 4B Instruct as an experimental CPU candidate (16 choices, 15 public). Runtime remains 0.17.0.

## 1.1.2 — Aurora loading ring

- Draw a full circular animated loading ring with a separate 52 dp avatar container and inset stroke.
- Use a smaller ring instead of the streaming dot for replies, tool activity and thinking.
- Preserve existing loading state, catalog, data, signing and optimized APK packaging. Device validation required.

## 1.1.1 — Aurora UI polish

- Unify local model selection and download information in Aurora cards, with search and a no-token filter in the platform picker.
- Refresh provider selection, save/download actions, Plugin Hub, Plugin Store and About.
- Move favorite controls into their connection cards and retain all existing plugin actions.
- Preserve model catalog, inference, signing, data and optimized APK packaging. Device regression testing required.

## 1.1.0 — Local model expansion

- Expand to 12 catalog options, including 11 public configurations and the existing gated Gemma 4.
- Preserve manual downloads, existing IDs, authentication and signing. Add model search and no-token filter.
- Use conservative context ceilings for new artifacts and pin their revisions. Device testing required.

## 1.0.0 — Stable release

- Promote the accepted v0.18.1 Aurora logo hotfix baseline without changing runtime features, database, signing or APK optimization.
- Prepare a stable GitHub Release draft with the exact device-tested ARM64 and universal APKs, SHA-256 checksums, certificate information and APK size report.
- Require successful build and validation runs from the same main-branch commit before preparing the release. Publication remains manual.

## 0.18.1 — Logo polish

- Correct the shared in-app Aurora logo: opaque deep-black background, antialiased rounded corners and no translucent interior artifacts in light or dark themes.
- Remove the assistant avatar’s redundant circular clipping and background while retaining the loading indicator.
- Keep launcher, signing, runtime, database and release packaging unchanged.

## 0.18.0 — Release Candidate

- Add signed APK SHA-256 verification artifact and compare package identity and signing certificates.
- Add manually triggered draft prerelease preparation from the exact successful main-branch build, after device acceptance confirmation.
- Retain optimized universal/ARM64 APKs and AAB build path. Replace legacy MD5 release reporting with SHA-256.
- Bound credential record and manifest reads; reject invalid UTF-8 manifests, enforce a byte-size limit and move manifest file IO off the UI dispatcher.
- Add bounded-input tests and manual Android unit-test/lint workflow entry point.
- Consolidate documentation and archive pre-Geverna validation records.

## 0.17.0 — Optimization

- R8/resource shrinking, optimized ARM64/universal APKs and size analysis.
- Context-length settings, model-dependent limits and local MCP result budgeting.
- Isolated signing and reduced network logging.
- User-reported APK sizes: 14 MB ARM64, 24 MB universal, compared with 106 MB previously. User accepted this phase.

## 0.16.x — Identity, Aurora and Plugin Ecosystem

- Full Geverna identity, cloud reliability fixes, Aurora redesign and plugin store/manifest support.

## 0.15.x — Plugin experience

- Favorites, dynamic forms, session activity, structured results and chat composer plugin modes.

## 0.14.x and earlier — Core development

- Curated local model catalog, manual downloads, adaptive OAuth, global plugin permissions, independent application ID and permanent signing.
