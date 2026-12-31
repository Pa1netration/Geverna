# Geverna 1.6.2 Chat Phase C — Static Artifacts Preview

Version code 68; prerelease tag `v1.6.2-chat-phase-c`. Baseline Chat Phase B. Existing signing and databases unchanged.

Assistant HTML/SVG fenced blocks (up to 32,768 characters) are shown as artifact cards, independent of provider. Open the full-screen viewer explicitly. Preview reconstructs a strict XML-compatible allowlisted subset (one root, closed tags, inline CSS only). Scripts, links, images, external resources, events, CSS functions, DTDs, SVG animation and embedded content are unsupported. Invalid markup remains available as source. WebView disables JS, file/content access, network, storage and navigation; CSP is additional defense. Export writes sanitized standalone HTML through Android's document picker; raw source can be copied. Artifacts derive from chat history, not a separate library. No PNG or standalone SVG export, Chart.js or Mermaid in this preview.

Try:

```html
<section style="padding:16px;background-color:#eef2ff"><h2>Project report</h2><div style="display:grid;grid-template-columns:1fr 1fr;gap:8px"><p>Projects: 120</p><p>Completed: 85</p></div></section>
```

```svg
<svg viewBox="0 0 200 100"><rect x="10" y="20" width="70" height="70" fill="#7766cc"/><text x="100" y="50" font-size="14">85</text></svg>
```

Acceptance: build/install over B, both formats, preview/source/copy/export, history reopen, light/dark, airplane mode, malformed and hostile markup rejection, long-answer preservation, cloud and local provider regression. Test on Android before publishing; no claims of security certification or full browser compatibility.
