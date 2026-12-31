package com.geverna.presentation.ui.chat

import java.io.File
import java.util.Base64

fun main(args: Array<String>) {
    val fixtures = File(args.getOrElse(0) { "app/src/androidTest/assets/artifacts" })
    val output = args.getOrNull(1)?.let(::File)?.apply { mkdirs() }
    var checks = 0
    fun expect(ok: Boolean, message: String) { check(ok) { message }; checks++ }
    fun preview(kind: String, source: String) = validateArtifact(ChatArtifact(kind, source))
    fun save(name: String, result: ArtifactValidation) {
        expect(result.html != null, "$name: ${result.reason}")
        output?.resolve("$name.html")?.writeText(result.html!!)
    }
    val bulb = fixtures.resolve("bulb.svg").readText()
    val full = preview("svg", bulb)
    save("bulb", full)
    expect(full.html!!.contains("stroke-dasharray:3,3"), "CSS lost")
    expect(full.html.contains("Gambarajah Komponen Mentol"), "text lost")
    expect(full.html.contains("xmlns=\"http://www.w3.org/2000/svg\""), "namespace lost")
    expect(answerSlices(bulb).single().artifact?.source == bulb.trim(), "bare SVG detection")
    val rectangle = """<svg width="400" height="200" xmlns="http://www.w3.org/2000/svg"><rect x="50" y="50" width="300" height="100" fill="#007bff"/><text x="200" y="120" font-size="24" fill="#000" text-anchor="middle">Gambar JPEG</text></svg>"""
    save("rectangle", preview("svg", rectangle))
    expect(standaloneArtifact("<svg/>")?.kind == "svg", "self-closing SVG")
    val missing = """<img src="gambar.jpg" alt="Gambar JPEG" width="400" height="200">"""
    val placeholder = preview("html", missing)
    save("placeholder", placeholder)
    expect(placeholder.warnings.size == 1, "missing image warning")
    expect(placeholder.html!!.contains("Gambar JPEG (gambar.jpg)"), "missing image label")
    expect(!placeholder.html.contains("src=\"gambar.jpg\""), "must never fetch filename")
    expect(answerSlices(missing).single().artifact?.source == missing, "bare image detection")
    for (ext in listOf("png", "jpg")) {
        val mime = if (ext == "jpg") "jpeg" else ext
        val bytes = fixtures.resolve("sample.$ext").readBytes()
        val uri = "data:image/$mime;base64," + Base64.getEncoder().encodeToString(bytes)
        val source = """<img src="$uri" alt="Image > preview" width="24" height="16">"""
        val result = preview("html", source)
        save(ext, result)
        expect(result.html!!.contains(uri), "inline $ext missing")
        expect(result.warnings.isEmpty(), "unexpected warning")
        expect(standaloneArtifact(source)?.kind == "html", "bare data image detection")
    }
    expect(answerSlices("<section><h1>Dashboard</h1></section>").single().artifact?.kind == "html", "bare HTML fragment detection")
    expect(standaloneArtifact("Here is <p>some text</p>") == null, "do not swallow normal prose")
    val page = """<!DOCTYPE html><html lang="ms"><head><style>
        .card,
        .diagram { background: linear-gradient(90deg,
            #eee, #fff); display: grid; grid-template-columns: repeat(2, 1fr); }
        .label { text-decoration: underline; transform: translateX(2px); }
        </style></head><body><main class="card"><h1>HTML Preview</h1><p>2<sup>3</sup> &amp; <mark>HTML</mark><br>line</p><table><colgroup><col width="100"></colgroup><tr><th scope="col">Title</th></tr><tr><td>Value</td></tr></table><svg viewBox="0 0 100 50"><circle cx="25" cy="25" r="20" fill="red"/></svg></main></body></html>"""
    save("dashboard", preview("html", page))
    expect(preview("svg", """<svg xmlns="http://www.w3.org/2000/svg"><rect width="10" height="10" bogus="1"/></svg>""").reason?.contains("bogus") == true, "attribute diagnostics")
    expect(preview("html", "<p>broken").reason?.contains("line") == true, "parse location")
    val forbidden = listOf(
        "<script>alert(1)</script>", "<iframe src='https://example.org'/>", "<img src='file:///data/private.jpg'>",
        "<img src='content://private/a.jpg'>", "<img src='../private.jpg'>", "<img src='https://example.org/a.jpg'>",
        "<img src='//example.org/a.jpg'>", "<img src='javascript:alert(1)'>", "<img src='data:image/svg+xml;base64,PHN2Zz4='>",
        "<img src='data:image/png;base64,PHNjcmlwdD4='>", "<img src='gambar.jpg' onerror='alert(1)'>", "<img src='gambar.jpg' srcset='https://example.org/a.jpg'>",
        "<img src='gambar.jpg' style='background:url(https://example.org)'>", "<img src='gambar.jpg' width='9999'>",
        "<style>@import 'https://example.org';</style>", "<style>p{background:url(https://example.org)}</style>",
        "<style>p{transform:expression(alert(1))}</style>", "<svg><image href='https://example.org/a.jpg'/></svg>",
        "<svg><foreignObject/></svg>", "<!DOCTYPE x [<!ENTITY a SYSTEM 'file:///private'>]><p>&a;</p>",
        "<meta http-equiv='refresh' content='0;url=https://example.org'>", "<img src='a.jpg'><script/>",
        "<img src='a.jpg' alt='bad' broken>", "<img src='a.jpg' alt='x'><p>unclosed"
    )
    for (input in forbidden) expect(preview("html", input).html == null, "accepted forbidden markup: $input")
    val png = fixtures.resolve("sample.png").readBytes()
    // Forge huge PNG width in its IHDR; rejected before WebView decode.
    png[16] = 0x7f
    val oversized = Base64.getEncoder().encodeToString(png)
    expect(preview("html", "<img src='data:image/png;base64,$oversized'>").html == null, "oversized PNG accepted")
    val longInvalid = "<img " + "x".repeat(32000) + ">"
    expect(preview("html", longInvalid).html == null, "long malformed tag accepted")
    println("$checks artifact preview checks passed")
}
