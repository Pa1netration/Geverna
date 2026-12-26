package com.geverna.presentation.ui.chat

internal data class ChatVisual(val type: String, val title: String, val unit: String, val points: List<Pair<String, Double>>)

/** Strict data-only format. Never interpreted as HTML, SVG, JavaScript or a URL. */
internal fun parseChatVisual(source: String): ChatVisual? {
    if (source.length > 3000) return null
    val lines = source.trim().lines().map { it.trim() }.filter { it.isNotEmpty() }
    if (lines.size !in 4..15) return null
    val type = lines[0].removePrefix("type: ")
    if (!lines[0].startsWith("type: ") || type !in setOf("bar", "pie", "line", "stats")) return null
    fun field(index: Int, prefix: String, max: Int): String? {
        val line = lines[index]
        if (!line.startsWith(prefix)) return null
        return line.removePrefix(prefix).trim().takeIf { it.length <= max && it.none(Char::isISOControl) }
    }
    val title = field(1, "title:", 100)?.takeIf { it.isNotBlank() } ?: return null
    val unit = field(2, "unit:", 24) ?: return null
    val points = lines.drop(3).map { line ->
        val parts = line.split('|')
        if (parts.size != 2) return null
        val label = parts[0].trim()
        val number = parts[1].trim().toDoubleOrNull() ?: return null
        if (label.isEmpty() || label.length > 70 || label.any(Char::isISOControl) || !number.isFinite() || kotlin.math.abs(number) > 1e12) return null
        label to number
    }
    if (points.map { it.first }.distinct().size != points.size) return null
    if (type == "pie" && (points.any { it.second < 0 } || points.sumOf { it.second } <= 0)) return null
    if (type == "line" && points.size < 2) return null
    return ChatVisual(type, title, unit, points)
}

internal data class AnswerSlice(val text: String, val markdown: Boolean, val artifact: ChatArtifact? = null, val sourceCode: Boolean = false, val displayCode: String? = null, val codeLanguage: String? = null)

/** Keep complete paragraphs and fenced code together when bounded; preserve every character. */
internal fun answerSlices(text: String): List<AnswerSlice> {
    if (fitsDirectTextField(text) && !hasArtifactFence(text)) return listOf(AnswerSlice(text, true))
    val result = mutableListOf<AnswerSlice>()
    val pending = StringBuilder()
    fun flush() {
        if (pending.isEmpty()) return
        val value = pending.toString()
        val artifact = parseArtifactFence(value)
        if (artifact != null) result += AnswerSlice("", false, artifact)
        if (artifact == null && fitsDirectTextField(value)) result += AnswerSlice(value, true)
        else {
            var start = 0
            while (start < value.length) {
                var end = minOf(start + TEXT_CHUNK_MAX_CHARS, value.length)
                var breaks = 0
                for (i in start until end) if (value[i] == '\n' && ++breaks >= TEXT_CHUNK_MAX_NEWLINES) { end = i + 1; break }
                // Prefer whole source lines where possible; oversized lines remain bounded.
                if (artifact != null && end < value.length && value[end - 1] != '\n') {
                    val newline = value.lastIndexOf('\n', end - 1)
                    if (newline > start) end = newline + 1
                }
                if (end < value.length && Character.isHighSurrogate(value[end - 1]) && Character.isLowSurrogate(value[end])) end--
                val raw = value.substring(start, end)
                val display = artifact?.let {
                    val bodyStart = value.indexOf('\n') + 1
                    val bodyEnd = bodyStart + it.source.length
                    val from = maxOf(start, bodyStart)
                    val to = minOf(end, bodyEnd)
                    if (from < to) value.substring(from, to) else ""
                }
                result += AnswerSlice(raw, false, sourceCode = artifact != null, displayCode = display, codeLanguage = artifact?.kind)
                start = end
            }
        }
        pending.clear()
    }
    var fence: String? = null
    val marker = Regex("^ {0,3}(`{3,}|~{3,})(.*)$")
    var start = 0
    while (start < text.length) {
        val end = text.indexOf('\n', start).let { if (it < 0) text.length else it + 1 }
        val line = text.substring(start, end)
        val match = marker.matchEntire(line.trimEnd('\r', '\n'))
        val active = fence
        if (active == null && match != null) {
            flush()
            fence = match.groupValues[1]
        }
        pending.append(line)
        if (active != null && match != null && match.groupValues[1].first() == active.first() && match.groupValues[1].length >= active.length && match.groupValues[2].isBlank()) {
            fence = null
            flush()
        } else if (fence == null && line.isBlank()) flush()
        start = end
    }
    flush()
    return result
}
