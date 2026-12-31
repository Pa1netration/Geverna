package com.geverna.presentation.ui.chat

fun main() {
    var n = 0
    fun expect(ok: Boolean) { check(ok) { "Artifact intelligence check ${n + 1}" }; n++ }
    val svg = "<svg viewBox='0 0 20 20'><rect width='10' height='10'/></svg>"
    val html = "<html><body><p>Demo</p></body></html>"
    val diagram = "flowchart TD\nA --> B"
    val chart = "type: bar\ntitle: Example\nunit: items\nA | 12\nB | 8"
    fun fenced(label: String, body: String) = "```$label\n$body\n```\n"
    for (label in listOf("", "XML", "svg", "geverna-svg")) {
        val text = fenced(label, svg)
        expect(hasArtifactFence(text))
        expect(answerSlices(text).single().artifact?.source == svg)
        expect(answerSlices(text).single().artifact?.let(::sanitizeArtifact) != null)
    }
    for (label in listOf("", "htm", "html", "xml")) expect(answerSlices(fenced(label, html)).single().artifact?.kind == "html")
    for (label in listOf("", "chart")) expect(answerSlices(fenced(label, chart)).single().inferredChart?.points?.size == 2)
    expect(answerSlices(chart).single().inferredChart?.type == "bar")
    expect(hasArtifactFence(chart))
    expect(answerSlices(diagram).single().artifact?.kind == "mermaid")
    expect(answerSlices(fenced("", diagram)).single().artifact?.kind == "mermaid")
    expect(answerSlices(fenced("text", svg)).none { it.artifact != null })
    expect(answerSlices(fenced("kotlin", chart)).none { it.inferredChart != null })
    expect(answerSlices(fenced("xml", "<config><value>1</value></config>")).none { it.artifact != null })
    expect(answerSlices(fenced("chart", chart.replace("12", "NaN"))).none { it.inferredChart != null })
    expect(answerSlices(fenced("", "flowchart TD\nA --> B\nB --> A")).none { it.artifact != null })
    expect(answerSlices(fenced("", "<svg><script/></svg>")).single().artifact?.let(::sanitizeArtifact) == null)
    expect(answerSlices(fenced("xml", "<svg onload='evil()'></svg>")).single().artifact?.let(::sanitizeArtifact) == null)
    expect(answerSlices(fenced("html", "<!DOCTYPE x [<!ENTITY a SYSTEM 'file:///etc/passwd'>]><p>&a;</p>")).single().artifact?.let(::sanitizeArtifact) == null)
    expect(answerSlices(fenced("htm", "<img src='https://example.org/a.png'/>")).single().artifact?.let(::sanitizeArtifact) == null)
    val bom = "\uFEFF$svg"
    expect(standaloneArtifact(bom)?.source == bom)
    expect(standaloneArtifact(bom)?.let(::sanitizeArtifact) != null)
    val partial = "```svg\n$svg"
    expect(answerSlices(partial).first().pendingArtifact)
    expect(answerSlices(partial).none { it.artifact != null })
    expect(answerSlices(partial + "\n```\n").single().artifact?.kind == "svg")
    val longPartial = "```html\n" + "a".repeat(40000)
    val chunks = answerSlices(longPartial)
    expect(chunks.joinToString("") { it.text } == longPartial)
    expect(chunks.all { fitsTextChunk(it.text) && it.sourceCode })
    expect(chunks.count { it.pendingArtifact } == 1)
    val mixed = "Intro\n\n" + fenced("xml", svg) + "\nNext\n\n" + fenced("chart", chart) + fenced("", diagram)
    val slices = answerSlices(mixed)
    expect(slices.joinToString("") { it.text } == mixed)
    expect(slices.mapNotNull { it.artifact?.kind } == listOf("svg", "mermaid"))
    expect(slices.count { it.inferredChart != null } == 1)
    expect(answerSlices("````text\n" + fenced("xml", svg) + "````").none { it.artifact != null })
    expect(answerSlices("```svg\n$svg\n~~~").none { it.artifact != null })
    expect(answerSlices("~~~XML\r\n$svg\r\n~~~\r\n").single().artifact?.source == svg)
    expect(answerSlices(fenced("", "<svg>" + "x".repeat(33000) + "</svg>")).none { it.artifact != null })
    println("$n artifact intelligence v1.7.16 checks passed")
}
