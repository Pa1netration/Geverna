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
Supported types: bar, pie, line, stats (numeric infographic), donut, area, scatter, radar, multi-line, timeline, progress. Progress rows must be 0–100 with unit %. Use 1–12 distinct labelled values, finite numbers without separators. Pie and donut need nonnegative values and positive total; line, area, scatter and multi-line need at least 2 values. Scatter uses numeric x | y (distinct x); radar needs 3–12 nonnegative values and at least one positive value, same scale. Timeline uses chronological label | numeric value rows, with unit describing the numeric scale. For multi-line add a fourth header `series: Name A | Name B` then rows `label | value A | value B` (2–12 rows). For simple diagrams use fenced `mermaid`: `flowchart TD` followed by one `A[Label] --> B[Label]` edge per line (only top-to-bottom acyclic adjacent layers, max 12 nodes, 3 per layer, 6 layers); or `sequenceDiagram` with up to 4 `participant A as Name` declarations then up to 8 `A->>B: Message` or `B-->>A: Reply` lines. Use plain labels, no HTML, directives or links; unsupported Mermaid syntax falls back to source. Keep labels under 70 characters, title under 100, unit under 24. Use actual supplied or verified data; label illustrative values clearly. Keep explanations outside the fence. For a requested static dashboard or infographic you may alternatively use a fenced `html` or `svg` block containing a single well-formed root or complete HTML document, closed tags, basic shapes and text. Simple CSS stylesheets, classes, layout and gradients are supported. No scripts, external links, external images, at-rules or external resources. Keep the artifact under 32,768 characters. Unsupported markup shows a diagnostic and View code / Copy code. Never execute code. If the user explicitly asks for source code, provide ordinary code instead."""

/** Add presentation capability to ordinary cloud replies only; never change stored user settings. */
internal fun PlatformV2.withChatVisualInstructions(): PlatformV2 {
    if (compatibleType == ClientType.LITERT_LM || compatibleType == ClientType.OLLAMA) return this
    if (systemPrompt.orEmpty().contains(VISUAL_INSTRUCTIONS)) return this
    return copy(systemPrompt = listOfNotNull(systemPrompt?.takeIf { it.isNotBlank() }, VISUAL_INSTRUCTIONS).joinToString("\n\n"))
}
