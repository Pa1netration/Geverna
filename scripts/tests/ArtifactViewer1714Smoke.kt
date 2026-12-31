package com.geverna.presentation.ui.chat

import java.io.StringReader
import javax.xml.parsers.DocumentBuilderFactory
import org.xml.sax.InputSource

fun main() {
    var checks = 0
    fun expect(ok: Boolean) { check(ok) { "Viewer check ${checks + 1}" }; checks++ }
    fun svg(source: String) = standaloneSanitizedSvg(ChatArtifact("svg", source))
    val exported = svg("""<svg width="400" height="200"><style>.a > rect{fill:#123456}</style><g class="a"><rect width="20" height="20"/><text>A &amp; B</text></g></svg>""")!!
    expect(exported.startsWith("<?xml version="))
    expect(exported.contains("xmlns=\"http://www.w3.org/2000/svg\""))
    expect(exported.contains("viewBox=\"0 0 400 200\""))
    expect(!exported.contains("<html"))
    expect(exported.contains("A &amp; B"))
    val dom = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }.newDocumentBuilder().parse(InputSource(StringReader(exported)))
    expect(dom.documentElement.namespaceURI == "http://www.w3.org/2000/svg")
    expect(dom.documentElement.localName == "svg")
    expect(dom.getElementsByTagName("style").item(0).textContent.contains(".a > rect{fill:#123456}"))
    expect(svg("<svg><rect width='1' height='1'/></svg>")?.contains("<style>") == false)
    expect(standaloneSanitizedSvg(ChatArtifact("html", "<p>test</p>")) == null)
    listOf("<svg onload='alert(1)'/>", "<svg><script/></svg>", "<svg><image href='https://example.org/a.png'/></svg>", "<svg><style>@import 'https://example.org/a.css';</style></svg>", "<svg><rect fill='url(https://example.org/a)'/></svg>", "<svg><rect></svg>", "<!DOCTYPE svg [<!ENTITY x SYSTEM 'file:///etc/passwd'>]><svg><text>&x;</text></svg>").forEach { expect(svg(it) == null) }
    val lines = artifactCodeLines("a\r\n\n" + "b".repeat(159) + "😀" + "c\n")
    expect(lines.map { it.number } == listOf(1, 2, 3, null, 4))
    expect(lines.map { it.text } == listOf("a", "", "b".repeat(159), "😀c", ""))
    expect(lines.all { it.text.length <= 160 })
    expect(artifactCodeLines("") == listOf(ArtifactCodeLine(1, "")))
    expect(artifactCodeLines("a".repeat(32768)).joinToString("") { it.text } == "a".repeat(32768))
    println("$checks Viewer v1.7.14 checks passed")
}
