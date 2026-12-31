package com.geverna.presentation.ui.chat

/** Bounded native subset, not a Mermaid interpreter. All labels remain plain text. */
internal sealed interface ChatDiagram {
    data class Flow(val layers: List<List<String>>, val labels: Map<String, String>, val edges: List<Pair<String, String>>, val direction: String = "TD", val edgeLabels: Map<Pair<String, String>, String> = emptyMap(), val shapes: Map<String, String> = emptyMap(), val themedStyles: Boolean = false) : ChatDiagram
    data class Sequence(val participants: Map<String, String>, val messages: List<Message>) : ChatDiagram
    data class Message(val from: String, val to: String, val text: String, val dashed: Boolean)
}

internal fun parseChatDiagram(source: String): ChatDiagram? {
    if (source.length > 8192 || source.contains("%%{")) return null
    val inputLines = source.trim().lines().map(String::trim).filter { it.isNotEmpty() && !it.startsWith("%%") }
    val first = inputLines.firstOrNull() ?: return null
    val lines = if (first.startsWith("flowchart ") || first.startsWith("graph ")) {
        val tail = first.substringAfter(';', "").trim()
        if (tail.isEmpty()) inputLines else listOf(first.substringBefore(';').trim(), tail) + inputLines.drop(1)
    } else inputLines
    if (lines.size !in 2..80) return null
    val id = "[A-Za-z][A-Za-z0-9_]{0,23}"
    fun validLabel(s: String) = s.isNotBlank() && s.length <= 100 && s.none { it.isISOControl() || it in "<>`" }
    if (lines.first() == "sequenceDiagram") {
        val declaration = Regex("^participant ($id)(?: as (.{1,64}))?$")
        val arrow = Regex("^($id)\\s*(-->>|->>)\\s*($id)\\s*:\\s*(.{1,64})$")
        val people = linkedMapOf<String, String>()
        val messages = mutableListOf<ChatDiagram.Message>()
        for (line in lines.drop(1)) {
            val p = declaration.matchEntire(line)
            if (p != null) {
                val key = p.groupValues[1]
                val label = p.groupValues[2].ifEmpty { key }
                if (!validLabel(label) || people.containsKey(key) || messages.isNotEmpty()) return null
                people[key] = label
                continue
            }
            val m = arrow.matchEntire(line) ?: return null
            val (from, kind, to, text) = m.destructured
            if (from == to || !validLabel(text)) return null
            people.putIfAbsent(from, from); people.putIfAbsent(to, to)
            messages += ChatDiagram.Message(from, to, text, kind == "-->>")
            if (people.size > 4 || messages.size > 8) return null
        }
        if (people.size !in 2..4 || messages.isEmpty()) return null
        return ChatDiagram.Sequence(people.toMap(), messages.toList())
    }
    val header = Regex("^(?:flowchart|graph)\\s+(TD|TB|BT|LR|RL)\\s*;?$").matchEntire(lines.first()) ?: return null
    val direction = header.groupValues[1]
    val endpoint = Regex("""($id)(?:\[\[([^\[\]]{1,100})\]\]|\[([^\[\]]{1,100})\]|\(\(([^()]{1,100})\)\)|\(([^()]{1,100})\)|\{([^{}]{1,100})\})?""")
    val labels = linkedMapOf<String, String>()
    val shapes = mutableMapOf<String, String>()
    val explicit = mutableSetOf<String>()
    val edges = mutableListOf<Pair<String, String>>()
    val edgeLabels = mutableMapOf<Pair<String, String>, String>()
    fun node(m: MatchResult): String? {
        val key = m.groupValues[1]
        val shapeIndex = (2..6).firstOrNull { m.groupValues[it].isNotEmpty() }
        if (shapeIndex != null) {
            val label = m.groupValues[shapeIndex].trim().removeSurrounding("\"").replace(Regex("(?i)<br\\s*/?>"), " ")
            if (!validLabel(label) || (key in explicit && labels[key] != label)) return null
            labels[key] = label; explicit += key
            shapes[key] = when (shapeIndex) { 4 -> "circle"; 5 -> "round"; 6 -> "decision"; else -> "rect" }
        } else labels.putIfAbsent(key, key)
        return key
    }
    // Accept conventional static styling declarations as inert data only. Native theme is used instead.
    var themedStyles = false
    val styleDecl = Regex("""(?:style|classDef)\s+$id\s+([A-Za-z0-9#.,:% _-]{1,300});?""")
    val classDecl = Regex("""class\s+$id(?:\s*,\s*$id)*\s+$id;?""")
    val styleKeys = setOf("fill", "stroke", "color", "stroke-width", "stroke-dasharray", "font-size", "font-weight", "font-family", "opacity")
    // Tokenize complete endpoints before arrows: parentheses, semicolons and arrows in quoted labels are data.
    for (line in lines.drop(1)) {
        val style = styleDecl.matchEntire(line)
        if (style != null) {
            if (style.groupValues[1].split(',').any { it.substringBefore(':').trim() !in styleKeys || !it.contains(':') }) return null
            themedStyles = true; continue
        }
        if (classDecl.matches(line)) { themedStyles = true; continue }
        var pos = 0
        fun ws() { while (pos < line.length && line[pos].isWhitespace()) pos++ }
        fun group(): List<String>? {
            val out = mutableListOf<String>()
            while (true) {
                ws()
                val m = endpoint.find(line, pos)?.takeIf { it.range.first == pos } ?: return null
                out += node(m) ?: return null
                pos = m.range.last + 1; ws()
                if (pos >= line.length || line[pos] != '&') return out
                pos++
            }
        }
        while (pos < line.length) {
            var from = group() ?: return null
            while (true) {
                ws()
                if (pos == line.length) break
                if (line[pos] == ';') { pos++; ws(); break }
                val arrow = listOf("-->").firstOrNull { line.startsWith(it, pos) } ?: return null
                pos += arrow.length; ws()
                var label = ""
                if (pos < line.length && line[pos] == '|') {
                    val end = line.indexOf('|', pos + 1)
                    if (end < 0) return null
                    label = line.substring(pos + 1, end).trim().removeSurrounding("\"")
                    if (!validLabel(label)) return null
                    pos = end + 1
                }
                val to = group() ?: return null
                for (a in from) for (b in to) {
                    val pair = a to b
                    if (a == b || pair in edges) return null
                    edges += pair
                    if (label.isNotEmpty()) edgeLabels[pair] = label
                }
                if (labels.size > 24 || edges.size > 48) return null
                from = to
            }
        }
        if (labels.size > 24) return null
    }
    if (labels.isEmpty()) return null
    val remaining = labels.keys.toMutableSet()
    val layers = mutableListOf<List<String>>()
    while (remaining.isNotEmpty()) {
        val layer = remaining.filter { key -> edges.none { it.second == key && it.first in remaining } }
        if (layer.isEmpty() || layer.size > 8 || layers.size >= 12) return null
        layers += layer
        remaining.removeAll(layer.toSet())
    }
    return ChatDiagram.Flow(layers, labels.toMap(), edges.toList(), direction, edgeLabels.toMap(), shapes.toMap(), themedStyles)
}
