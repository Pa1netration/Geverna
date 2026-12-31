package com.geverna.presentation.ui.chat

internal data class ArtifactCodeLine(val number: Int?, val text: String)

/** Keep individual layouts bounded, including long embedded image data. */
internal fun artifactCodeLines(source: String): List<ArtifactCodeLine> = buildList {
    source.split('\n').forEachIndexed { index, raw ->
        val line = raw.removeSuffix("\r")
        if (line.isEmpty()) add(ArtifactCodeLine(index + 1, ""))
        var start = 0
        while (start < line.length) {
            var end = minOf(start + 160, line.length)
            if (end < line.length && Character.isHighSurrogate(line[end - 1]) && Character.isLowSurrogate(line[end])) end--
            add(ArtifactCodeLine(if (start == 0) index + 1 else null, line.substring(start, end)))
            start = end
        }
    }
}

/** Accept only the validator's generated document, never raw model markup. */
internal fun standaloneSanitizedSvg(artifact: ChatArtifact): String? {
    if (artifact.kind != "svg") return null
    return svgFromValidatedDocument(validateArtifact(artifact))
}

/** Internal reuse of an existing validator result; never pass model markup here. */
internal fun svgFromValidatedDocument(validation: ArtifactValidation): String? {
    val html = validation.html ?: return null
    val svg = html.substringAfter("</style></head><body>", "").substringBeforeLast("</body></html>", "").trim()
    if (!svg.startsWith("<svg ") || !svg.endsWith("</svg>")) return null
    val css = html.substringAfter("<style>", "").substringBefore("</style>", "")
        .substringAfter("pre{white-space:pre-wrap}", "")
        .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
    val rootEnd = svg.indexOf('>')
    if (rootEnd < 0) return null
    val style = if (css.isNotBlank()) "<style>$css</style>" else ""
    return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" + svg.substring(0, rootEnd + 1) + style + svg.substring(rootEnd + 1)
}
