package com.geverna.presentation.ui.chat

/** Bounded native subset, not a Mermaid interpreter. All labels remain plain text. */
internal sealed interface ChatDiagram {
    data class Flow(val layers: List<List<String>>, val labels: Map<String, String>, val edges: List<Pair<String, String>>) : ChatDiagram
    data class Sequence(val participants: Map<String, String>, val messages: List<Message>) : ChatDiagram
    data class Message(val from: String, val to: String, val text: String, val dashed: Boolean)
}

internal fun parseChatDiagram(source: String): ChatDiagram? {
    if (source.length > 2400) return null
    val lines = source.trim().lines().map(String::trim).filter(String::isNotEmpty)
    if (lines.size !in 2..24) return null
    val id = "[A-Za-z][A-Za-z0-9_]{0,23}"
    fun validLabel(s: String) = s.isNotBlank() && s.length <= 64 && s.none { it.isISOControl() || it in "<>`" }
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
    if (lines.first() !in setOf("flowchart TD", "flowchart TB", "graph TD", "graph TB")) return null
    val endpoint = Regex("^($id)(?:\\[([^\\[\\]]{1,64})\\])?$")
    val labels = linkedMapOf<String, String>()
    val explicit = mutableSetOf<String>()
    val edges = mutableListOf<Pair<String, String>>()
    fun node(raw: String): String? {
        val m = endpoint.matchEntire(raw.trim()) ?: return null
        val key = m.groupValues[1]
        val label = m.groupValues[2]
        if (label.isNotEmpty()) {
            if (!validLabel(label) || (key in explicit && labels[key] != label)) return null
            labels[key] = label; explicit += key
        } else labels.putIfAbsent(key, key)
        return key
    }
    for (line in lines.drop(1)) {
        val pair = line.split("-->")
        if (pair.size != 2) return null
        val from = node(pair[0]) ?: return null
        val to = node(pair[1]) ?: return null
        if (from == to || (from to to) in edges) return null
        edges += from to to
        if (labels.size > 12 || edges.size > 16) return null
    }
    // Kahn layering: reject cycles and oversized layouts rather than drawing incorrect arrows.
    val remaining = labels.keys.toMutableSet()
    val layers = mutableListOf<List<String>>()
    while (remaining.isNotEmpty()) {
        val layer = remaining.filter { key -> edges.none { it.second == key && it.first in remaining } }
        if (layer.isEmpty() || layer.size > 3 || layers.size >= 6) return null
        layers += layer
        remaining.removeAll(layer.toSet())
    }
    val level = layers.flatMapIndexed { i, layer -> layer.map { it to i } }.toMap()
    if (edges.any { level.getValue(it.second) != level.getValue(it.first) + 1 }) return null
    return ChatDiagram.Flow(layers, labels.toMap(), edges.toList())
}
