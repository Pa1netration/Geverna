package com.geverna.presentation.ui.chat

fun main() {
    var n = 0
    fun expect(ok: Boolean) { check(ok); n++ }
    fun html(s: String) = sanitizeArtifact(ChatArtifact("html", s))
    fun svg(s: String) = sanitizeArtifact(ChatArtifact("svg", s))
    val sample = "<section style=\"display:grid;grid-template-columns:1fr 1fr;gap:8px\"><h2>Stats &amp; facts</h2><p>85</p></section>"
    expect(html(sample)?.contains("Stats &amp; facts") == true)
    expect(svg("<svg viewBox=\"0 0 100 100\"><rect width=\"50\" height=\"50\" fill=\"#abc\"/></svg>")?.contains("<rect") == true)
    expect(html("<!DOCTYPE html><html><body><p>Hi</p></body></html>") != null)
    expect(html("<p>A<br/>B</p>") != null)
    expect(html("<p>broken") == null)
    expect(svg("<p>not svg</p>") == null)
    listOf("<script>alert(1)</script>", "<iframe src=\"https://example.org\"/>", "<p onclick=\"x()\">Hi</p>", "<img src=\"file:///data/local\"/>", "<a href=\"https://example.org\">link</a>", "<p style=\"background:url(https://example.org)\">x</p>", "<style>p{color:red}</style>", "<!DOCTYPE x [<!ENTITY a SYSTEM 'file:///etc/passwd'>]><p>&a;</p>", "<?xml-stylesheet href='a'?><p>x</p>", "<svg><foreignObject/></svg>", "<svg><use href=\"https://example.org\"/></svg>", "<svg><rect fill=\"url(#x)\"/></svg>", "<svg><animate/></svg>", "<p style=\"color:&#92;75rl\">x</p>").forEach { expect(html(it) == null) }
    expect(html("<p>"+"a".repeat(33000)+"</p>") == null)
    expect(html("<div>".repeat(25)+"x"+"</div>".repeat(25)) == null)
    expect(html("<div>"+"<p/>".repeat(401)+"</div>") == null)
    val fence = "```html\n$sample\n```\n"
    expect(parseArtifactFence(fence)?.source == sample)
    expect(parseArtifactFence("```html\r\n<div>\r\n<p>Hi</p>\r\n</div>\r\n```\r\n")?.source == "<div>\r\n<p>Hi</p>\r\n</div>")
    expect(parseArtifactFence("```html\n$sample") == null)
    expect(parseArtifactFence("```kotlin\n$sample\n```") == null)
    val text = "Intro\n\n" + fence + "\nEnd"
    val slices = answerSlices(text)
    expect(slices.joinToString("") { it.text } == text)
    expect(slices.count { it.artifact != null } == 1)
    expect(answerSlices("```text\n```html\n<p>x</p>\n```\n```").none { it.artifact != null })
    expect(html(sample)?.contains("default-src 'none'") == true)
    expect(slices.filter { it.sourceCode }.joinToString("") { it.text } == fence)
    expect(slices.first { it.artifact != null }.text.isEmpty())
    val badFence = "```html\n<script/>\n```\n"
    expect(answerSlices(badFence).filter { it.sourceCode }.joinToString("") { it.text } == badFence)
    expect(validateArtifact(ChatArtifact("html", "<script/>")).reason == "Unsupported HTML or SVG element.")
    expect(validateArtifact(ChatArtifact("html", "<p onclick='x()'>x</p>")).reason == "Unsupported or unsafe attribute.")
    expect(html("<section id='stats' class='card grid'><p>42</p></section>") != null)
    expect(svg("""<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 900 520" role="img" aria-label="Gunung"><rect width="900" height="520" style="fill:#cfeaf8;"/><circle cx="720" cy="75" r="70" style="fill:#ffd166;opacity:0.18;"/></svg>""") != null)
    expect(html("""<section style="font-family:Arial,Helvetica,sans-serif;background:#f5f7fb;max-width:980px"><p style="letter-spacing:1.2px;text-transform:uppercase">Dashboard</p></section>""") != null)
    expect(slices.filter { it.sourceCode }.joinToString("") { it.displayCode.orEmpty() } == sample)
    expect(answerSlices(badFence).filter { it.sourceCode }.joinToString("") { it.displayCode.orEmpty() } == "<script/>")
    expect(svg("<svg><rect style='fill:url(https://example.org)'/></svg>") == null)
    expect(svg("<svg onload='alert(1)'/>") == null)
    println("$n artifact checks passed")
}
