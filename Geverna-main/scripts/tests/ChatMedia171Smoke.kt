package com.geverna.presentation.ui.chat

import com.geverna.data.network.*
import java.io.File
import java.util.Base64

fun main() {
    var checks = 0
    fun expect(value: Boolean) { check(value) { "Check ${checks + 1} failed" }; checks++ }
    val svg = """<?xml version="1.0" encoding="UTF-8"?><svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 80 80"><!-- drawing --><defs><clipPath id="clip"><circle cx="40" cy="40" r="30"/></clipPath></defs><rect width="80" height="80" fill="#123456" clip-path="url(#clip)"/></svg>"""
    expect(standaloneArtifact(svg)?.kind == "svg")
    expect(answerSlices(svg).single().artifact?.kind == "svg")
    expect(validateArtifact(ChatArtifact("svg", svg)).html?.contains("clip-path=\"url(#clip)\"") == true)
    expect(validateArtifact(ChatArtifact("html", "<p>A&nbsp;B</p><!-- comment --><p>C</p>")).html != null)
    expect(validateArtifact(ChatArtifact("html", "<div style=\"font-family:'Arial', sans-serif\">Hello</div>")).html != null)
    expect(validateArtifact(ChatArtifact("html", "<script>alert(1)</script>")).html == null)
    expect(validateArtifact(ChatArtifact("svg", "<svg><image href='https://example.com/x.png'/></svg>")).html == null)
    val markdown = "Before\n\n![Landscape](https://example.com/picture.png)\n\nAfter"
    expect(answerSlices(markdown).joinToString("") { it.text } == markdown)
    expect(answerSlices(markdown).single { it.outputImage != null }.outputImage?.label == "Landscape")
    expect(answerSlices("```text\n![Example](https://example.com/a.png)\n```").none { it.outputImage != null })
    expect(!safeRemoteImageReference("file:///private.png"))
    expect(!safeRemoteImageReference("http://example.com/x.png"))
    expect(!safeRemoteImageReference("https://user:pass@example.com/x.png"))
    expect(!safeRemoteImageReference("https://example.com:8080/x.png"))
    expect(!safeRemoteImageReference("https://example.com/x.png\n"))
    expect(stripChatOutputImages(markdown).contains("[Image displayed in chat]"))
    val dir = kotlin.io.path.createTempDirectory("geverna-img").toFile()
    try {
        val store = ChatOutputImageStore(dir)
        val png = Base64.getDecoder().decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+jGZkAAAAASUVORK5CYII=")
        val ref = store.accept("data:image/png;base64," + Base64.getEncoder().encodeToString(png))
        expect(ref != null && isStoredImageReference(ref))
        expect(store.read(ref!!)?.contentEquals(png) == true)
        expect(store.accept("data:image/png;base64,PHNjcmlwdD4=") == null)
        expect(store.accept("data:image/svg+xml;base64,PHN2Zz4=") == null)
        expect(store.accept("data:image/png;base64,invalid!") == null)
        expect(store.read("geverna-image://../../private") == null)
        expect(store.accept("https://example.com/a.webp") == "https://example.com/a.webp")
    } finally { dir.deleteRecursively() }
    println("$checks v1.7.1 media checks passed")
}
