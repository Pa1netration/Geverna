package com.geverna.presentation.ui.chat

import com.geverna.data.network.ChatOutputImage
import com.geverna.data.network.hasChatOutputImage
import com.geverna.data.network.parseChatOutputImage

internal data class ChatVisual(val type: String, val title: String, val unit: String, val points: List<Pair<String, Double>>, val secondary: List<Double> = emptyList(), val seriesNames: List<String> = emptyList())

/** Strict data-only format. Never interpreted as HTML, SVG, JavaScript or a URL. */
internal fun parseChatVisual(source: String): ChatVisual? {
    if (source.length > 3000) return null
    val lines = source.trim().lines().map { it.trim() }.filter { it.isNotEmpty() }
    if (lines.size !in 4..16) return null
    val type = lines[0].removePrefix("type: ")
    if (!lines[0].startsWith("type: ") || type !in setOf("bar", "pie", "line", "stats", "donut", "area", "scatter", "radar", "multi-line", "timeline", "progress", "xy-line", "grouped-bar")) return null
    fun field(index: Int, prefix: String, max: Int): String? {
        val line = lines[index]
        if (!line.startsWith(prefix)) return null
        return line.removePrefix(prefix).trim().takeIf { it.length <= max && it.none(Char::isISOControl) }
    }
    val title = field(1, "title:", 100)?.takeIf { it.isNotBlank() } ?: return null
    val unit = field(2, "unit:", 24) ?: return null
    val names = if (type in setOf("multi-line", "grouped-bar")) {
        field(3, "series:", 100)?.split('|')?.map { it.trim() }?.takeIf { it.size == 2 && it.all { name -> name.isNotBlank() && name.length <= 45 } && it.distinct().size == 2 } ?: return null
    } else emptyList()
    val secondary = mutableListOf<Double>()
    val points = lines.drop(if (names.isEmpty()) 3 else 4).map { line ->
        val parts = line.split('|')
        if (parts.size != if (names.isEmpty()) 2 else 3) return null
        val label = parts[0].trim()
        val number = parts[1].trim().toDoubleOrNull() ?: return null
        if (label.isEmpty() || label.length > 70 || label.any(Char::isISOControl) || !number.isFinite() || kotlin.math.abs(number) > 1e12) return null
        if (names.isNotEmpty()) {
            val second = parts[2].trim().toDoubleOrNull() ?: return null
            if (!second.isFinite() || kotlin.math.abs(second) > 1e12) return null
            secondary += second
        }
        label to number
    }
    if (points.map { it.first }.distinct().size != points.size) return null
    if (points.isEmpty() || points.size > 12) return null
    if (type in setOf("pie", "donut") && (points.any { it.second < 0 } || points.sumOf { it.second } <= 0)) return null
    if (type in setOf("line", "area", "scatter", "multi-line", "xy-line", "grouped-bar") && points.size < 2) return null
    if (type in setOf("scatter", "xy-line")) {
        val xs = points.map { (label, _) ->
            val x = label.toDoubleOrNull() ?: return null
            if (!x.isFinite() || kotlin.math.abs(x) > 1e12) return null
            if (x == 0.0) 0.0 else x
        }
        if (xs.distinct().size != xs.size) return null
        if (type == "xy-line" && xs.zipWithNext().any { (a, b) -> a >= b }) return null
    }
    if (type == "radar" && (points.size < 3 || points.any { it.second < 0 } || points.none { it.second > 0 })) return null
    if (type == "progress" && points.any { it.second !in 0.0..100.0 }) return null
    return ChatVisual(type, title, unit, points, secondary, names)
}

internal data class AnswerSlice(val text: String, val markdown: Boolean, val artifact: ChatArtifact? = null, val sourceCode: Boolean = false, val displayCode: String? = null, val codeLanguage: String? = null, val outputImage: ChatOutputImage? = null, val inferredChart: ChatVisual? = null, val pendingArtifact: Boolean = false)

/** Keep complete paragraphs and fenced code together when bounded; preserve every character. */
internal fun answerSlices(text: String): List<AnswerSlice> {
    if (text.trimStart().startsWith("type: ")) parseChatVisual(text)?.let { return listOf(AnswerSlice(text, false, inferredChart = it)) }
    standaloneArtifact(text)?.let { return listOf(AnswerSlice(text, false, it)) }
    if (fitsDirectTextField(text) && !hasArtifactFence(text) && !hasChatOutputImage(text)) return listOf(AnswerSlice(text, true))
    val result = mutableListOf<AnswerSlice>()
    val pending = StringBuilder()
    fun flush(incomplete: Boolean = false) {
        if (pending.isEmpty()) return
        val value = pending.toString()
        val artifact = if (incomplete) null else parseArtifactFence(value)
        val chart = if (incomplete || artifact != null) null else inferredChartFence(value)
        val pendingMarkup = incomplete && isArtifactFenceOpening(value.substringBefore('\n'))
        if (chart != null) {
            result += AnswerSlice(value, false, inferredChart = chart)
        } else if (artifact != null) {
            result += AnswerSlice(value, false, artifact)
        } else if (!pendingMarkup && fitsDirectTextField(value)) result += AnswerSlice(value, true)
        else {
            var start = 0
            while (start < value.length) {
                var end = minOf(start + TEXT_CHUNK_MAX_CHARS, value.length)
                var breaks = 0
                for (i in start until end) if (value[i] == '\n' && ++breaks >= TEXT_CHUNK_MAX_NEWLINES) { end = i + 1; break }
                if (end < value.length && Character.isHighSurrogate(value[end - 1]) && Character.isLowSurrogate(value[end])) end--
                result += AnswerSlice(value.substring(start, end), false, sourceCode = pendingMarkup, pendingArtifact = pendingMarkup && start == 0)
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
        if (active == null && match == null) {
            val image = parseChatOutputImage(line)
            if (image != null) {
                flush()
                result += AnswerSlice(line, false, outputImage = image)
                start = end
                continue
            }
        }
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
    flush(incomplete = fence != null)
    return result
}
