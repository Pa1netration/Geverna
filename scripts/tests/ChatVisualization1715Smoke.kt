package com.geverna.presentation.ui.chat

fun main() {
    var n = 0
    fun expect(ok: Boolean) { check(ok) { "Visualization check ${n + 1}" }; n++ }
    fun chart(type: String, rows: String) = parseChatVisual("type: $type\ntitle: Example\nunit: units\n$rows")
    val xy = chart("xy-line", "-3 | 9\n-1 | 1\n0 | 0\n2 | 4")
    expect(xy?.points?.map { it.first.toDouble() } == listOf(-3.0, -1.0, 0.0, 2.0))
    expect(xy?.points?.map { it.second } == listOf(9.0, 1.0, 0.0, 4.0))
    for (bad in listOf("1 | 1", "2 | 4\n1 | 1", "1 | 1\n1.0 | 2", "-0 | 1\n0 | 2", "NaN | 1\n2 | 4", "1 | Infinity\n2 | 4", "x | 1\n2 | 4", "1e13 | 1\n2 | 4", "1 | sin(x)\n2 | 4")) expect(chart("xy-line", bad) == null)
    expect(chart("scatter", "1 | 1\n1.0 | 2") == null)
    expect(chart("scatter", "2 | 4\n1 | 1") != null)
    val group = chart("grouped-bar", "series: A | B\nJan | -3 | 5\nFeb | 0 | 7")
    expect(group?.secondary == listOf(5.0, 7.0))
    expect(group?.seriesNames == listOf("A", "B"))
    expect(group?.points == listOf("Jan" to -3.0, "Feb" to 0.0))
    expect(chart("grouped-bar", "series: A | A\nJan | 1 | 2\nFeb | 3 | 4") == null)
    expect(chart("grouped-bar", "Jan | 1 | 2\nFeb | 3 | 4") == null)
    expect(chart("grouped-bar", "series: A | B\nJan | 1 | 2") == null)
    expect(chart("grouped-bar", "series: A | B\nJan | 1 | NaN\nFeb | 3 | 4") == null)
    expect(chart("grouped-bar", "series: A | B\n" + (1..12).joinToString("\n") { "$it | 1 | 2" }) != null)
    expect(chart("grouped-bar", "series: A | B\n" + (1..13).joinToString("\n") { "$it | 1 | 2" }) == null)
    val fence = "```geverna-chart\ntype: xy-line\ntitle: Function\nunit: y\n-1 | 1\n0 | 0\n2 | 4\n```\n"
    val text = "Intro\n\n".repeat(600) + fence
    expect(answerSlices(text).joinToString("") { it.text } == text)
    expect(answerSlices(text).any { it.markdown && it.text == fence })
    val atom = """<svg viewBox="0 0 320 200" xmlns="http://www.w3.org/2000/svg"><title>Atom diagram</title><ellipse cx="160" cy="100" rx="100" ry="50" fill="none" stroke="#123456"/><circle cx="160" cy="100" r="20" fill="#345678"/><circle cx="260" cy="100" r="7" fill="#123456"/><text x="160" y="145" text-anchor="middle">Nucleus</text></svg>"""
    expect(validateArtifact(ChatArtifact("svg", atom)).html != null)
    expect(standaloneSanitizedSvg(ChatArtifact("svg", atom))?.contains("Nucleus") == true)
    expect(validateArtifact(ChatArtifact("svg", atom.replace("<title>", "<script/> <title>"))).html == null)
    val dashboard = """<section style="display:grid;grid-template-columns:1fr 1fr;gap:8px"><h2>Example KPIs</h2><div>42</div><table><tr><th>Month</th><th>Total</th></tr><tr><td>Jan</td><td>42</td></tr></table></section>"""
    expect(validateArtifact(ChatArtifact("html", dashboard)).html != null)
    expect(parseChatDiagram("flowchart TD\nA[Start] --> B{Ready}\nB -->|Yes| C[Done]\nB -->|No| D[Review]") is ChatDiagram.Flow)
    expect(parseChatDiagram("flowchart TD\nA --> B\nB --> A") == null)
    println("$n visualization v1.7.15 checks passed")
}
