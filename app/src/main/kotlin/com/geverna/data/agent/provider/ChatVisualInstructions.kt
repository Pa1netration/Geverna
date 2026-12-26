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
Supported types: bar, pie, line, stats (numeric infographic). Use 1–12 distinct labelled values (line needs at least 2), finite numbers without separators, nonnegative pie values and a positive pie total. Keep labels under 70 characters, title under 100, unit under 24. Use actual supplied or verified data; label illustrative values clearly. Keep explanations outside the fence. Do not emit executable HTML, SVG or JavaScript for visual rendering. If the user explicitly asks for source code, provide ordinary code instead."""

/** Add presentation capability to ordinary cloud replies only; never change stored user settings. */
internal fun PlatformV2.withChatVisualInstructions(): PlatformV2 {
    if (compatibleType == ClientType.LITERT_LM || compatibleType == ClientType.OLLAMA) return this
    if (systemPrompt.orEmpty().contains(VISUAL_INSTRUCTIONS)) return this
    return copy(systemPrompt = listOfNotNull(systemPrompt?.takeIf { it.isNotBlank() }, VISUAL_INSTRUCTIONS).joinToString("\n\n"))
}
