# Visual Rendering & Local Generation (1.7.9)

## Causes in 1.7.8

The static SVG allowlist lacked marker/style and other common diagram elements. Mermaid was a bounded native parser accepting only top-to-bottom adjacent-layer graphs; long fences could be sliced before rendering. The screenshot shows the failure messages but not original generated markup, so exact rejected tokens cannot be determined.

## Changes

- Static SVG is still reconstructed by the XML allowlist and loaded with scripts/network/file access disabled. New support for local `url(#id)` markers, patterns, masks and limited filter effects, stylesheet rules, multi-line paths and common font properties. Complex/active elements such as foreignObject, scripts, external resource loads and arbitrary animation still fail closed.
- Complete Mermaid fences are passed to the artifact card. Native layout supports TD/TB/BT/LR/RL, standalone nodes, chains, multiple endpoints, edge labels, simple node shapes and non-adjacent DAG edges. Recognized basic style/class declarations are rendered in the app theme with notice. Sequence support is retained. This is not a full Mermaid implementation: cycles, complex subgraphs, other diagram families and directives are not supported. Original source remains available.
- Local Generation opens the existing internal quick-image activity directly; it is in the same APK and `:studio` process. No intermediate Open button. The full Studio and Cloud stay independent. Advanced contains Random/Fixed seed, valid fixed range 1–2147483647, a random-number picker and reuse of actual result seed where available. Zero is the engine random sentinel. Reproducibility depends on model/backend and other parameters.
- No change to native media code, model allowlist or content safety decisions. The only ViewModel addition reads the existing seed metadata for an already screened output.

## Verification on device

1. Build `Build Geverna — Built-in Studio (one APK)` and install the signed 1.7.9 APK over the previous version. Preserve models and settings.
2. In Chat, ask for a component diagram in Mermaid flowchart LR and in SVG. Test previous chat messages as well. Open Preview, View code and Copy code. For SVG test Export HTML. Compare actual original rejected source if a failure persists.
3. In Image Studio tap Local Generation. It should immediately show Create an image. Verify Advanced is collapsed initially, then select Fixed seed 42 and Generate with a compatible installed model. Repeat with same prompt/model/options, then Random. Verify visible result seed and Reuse seed when metadata is present. Verify invalid values cannot start a run.
4. Verify Cloud and full Studio image/video/music navigation and output protections remain unchanged.

The standalone Kotlin tests are in `scripts/tests/ChatVisual179Smoke.kt`; JUnit fixtures also run with the normal app test suite. Android compilation, instrumented WebView/Compose rendering and device inference were not performed in the source editing environment.
