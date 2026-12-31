package com.geverna.data.agent.provider

import com.geverna.data.database.entity.PlatformV2
import com.geverna.data.model.ClientType

private const val VISUAL_INSTRUCTIONS = """When a chart or data infographic helps answer the user, you may include a fenced `geverna-chart` block alongside normal Markdown. Use this exact data-only format (example values are illustrative):
```geverna-chart
type: bar
title: Example totals
unit: items
A | 12
B | 8
```
Supported types: bar, pie, line, stats (numeric infographic), donut, area, scatter, radar, multi-line, timeline, progress. Progress rows must be 0–100 with unit %. Use 1–12 distinct labelled values, finite numbers without separators. Pie and donut need nonnegative values and positive total; line, area, scatter and multi-line need at least 2 values. Scatter uses numeric x | y (distinct x); radar needs 3–12 nonnegative values and at least one positive value, same scale. Timeline uses chronological label | numeric value rows, with unit describing the numeric scale. For multi-line add a fourth header `series: Name A | Name B` then rows `label | value A | value B` (2–12 rows). For simple diagrams use fenced `mermaid`: `flowchart TD` followed by one `A[Label] --> B[Label]` edge per line (TD, TB, BT, LR or RL; acyclic; max 24 nodes, 8 per layer, 12 layers; chains, branches and |edge labels| supported); or `sequenceDiagram` with up to 4 `participant A as Name` declarations then up to 8 `A->>B: Message` or `B-->>A: Reply` lines. Use plain labels, no HTML, directives or links; prefer simple node shapes and arrows, native theme replaces custom styles; unsupported Mermaid syntax falls back to source. Keep labels under 70 characters, title under 100, unit under 24. Use actual supplied or verified data; label illustrative values clearly. Keep explanations outside the fence. For a requested static dashboard or infographic you may alternatively use a fenced `html` or `svg` block containing a single well-formed root or complete HTML document, closed tags, basic shapes and text. Simple CSS stylesheets, classes, layout, gradients, markers, patterns and masks are supported. Simple bounded drop shadows and Gaussian blur are supported; do not use foreignObject, animation, complex filter effects or external resources. No scripts, external links, external images, at-rules or external resources. Keep the artifact under 32,768 characters. Unsupported markup shows a diagnostic and View code / Copy code. Never execute code. When the user explicitly requests a downloadable document, emit one fenced `geverna-document` block per file, with a first line `filename: report.pdf` (replace with desired ASCII filename and extension) followed by the actual content. Supported extensions: pdf, docx, xlsx, csv, txt, json. PDF, DOCX and TXT use plain text paragraphs; XLSX and CSV use comma-separated rows with consistent column counts, double-quote fields containing commas, quotes or line breaks, and double embedded quotes. XLSX creates one worksheet with numeric values where unambiguous and otherwise literal text; no formulas. CSV must not contain formula-like cells; use XLSX for literal text starting with formula symbols. JSON must contain valid JSON. Use at most 16,384 characters per document, 200 rows and 32 columns for spreadsheets, and safe filenames with letters, digits, spaces, hyphens or underscores. No base64, binary bytes, scripts, links to generated files or external services. Geverna generates the file locally when the user chooses Save, Open or Share. Do not claim a file has already been saved. Keep explanations outside the fence. If the user explicitly asks for source code, provide ordinary code instead."""

/** Add presentation capability to ordinary cloud replies only; never change stored user settings. */
internal fun PlatformV2.withChatVisualInstructions(): PlatformV2 {
    if (compatibleType == ClientType.LITERT_LM || compatibleType == ClientType.OLLAMA) return this
    if (systemPrompt.orEmpty().contains(VISUAL_INSTRUCTIONS)) return this
    return copy(systemPrompt = listOfNotNull(systemPrompt?.takeIf { it.isNotBlank() }, VISUAL_INSTRUCTIONS).joinToString("\n\n"))
}
