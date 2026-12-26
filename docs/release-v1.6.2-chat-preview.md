# Geverna 1.6.2 Chat Visualization Preview (66)

Baseline C3.3 plus tokenizer linkage fix. Tag `v1.6.2-chat-preview`. No model-backed initialization or offline image generation. C3.4 is deferred; its future version code must exceed 66.

Long assistant answers use separate bounded lazy-list items between the existing header/details and footer/actions. Paragraphs and bounded code fences keep Markdown; oversized individual blocks fall back to complete bounded plain-text chunks. User messages, the selection sheet and expandable process/tool details retain their existing independent limits. Original transcript, copy, retry and revisions are unchanged. Provider response length/context limits are not removed.

Cloud reply instructions advertise the data-only `geverna-chart` fenced format. Supported types: bar, pie, line, stats. The native Compose renderer does not execute HTML, JavaScript or SVG or make network requests. Malformed or excessive data falls back to code. The model can choose not to emit the format; no automatic conversion of arbitrary existing HTML/SVG is attempted. Data accuracy remains the model's responsibility. No extra API call is made by the renderer. Settings and signing remain unchanged.

Acceptance: build, upgrade over C3.3, long replies scroll from first to last paragraph with no Show more; try short and long charts, malformed data, code copy, streaming, stop, retry, revisions, history reload, multi-provider switching, large fonts and themes. Check all C3.3 native self-tests and existing cloud chat/image and MCP functionality. Run PR validation before publishing prerelease.
