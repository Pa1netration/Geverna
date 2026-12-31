package com.geverna.presentation.ui.chat

import org.junit.Assert.*
import org.junit.Test

class ChatArtifactTest {
    @Test fun staticHtmlAndSvg() {
        val html = sanitizeArtifact(ChatArtifact("html", "<section style=\"display:grid;grid-template-columns:1fr 1fr\"><h2>Overview</h2><p>42</p></section>"))
        assertNotNull(html)
        assertTrue(html!!.contains("default-src 'none'"))
        assertNotNull(sanitizeArtifact(ChatArtifact("svg", "<svg viewBox=\"0 0 100 100\"><circle cx=\"50\" cy=\"50\" r=\"30\" fill=\"#abc\"/></svg>")))
    }

    @Test fun rejectsActiveExternalAndMalformedMarkup() {
        listOf("<script/>", "<iframe/>", "<img src=\"https://example.org\"/>", "<p onclick=\"x()\">hi</p>", "<p style=\"background:url(x)\">hi</p>", "<svg><foreignObject/></svg>", "<!DOCTYPE a [<!ENTITY x SYSTEM 'file:///a'>]><p>&x;</p>", "<p>unclosed", "<svg><use href=\"x\"/></svg>").forEach {
            assertNull(sanitizeArtifact(ChatArtifact("html", it)))
        }
    }

    @Test fun supportsStaticAccessibilityAndSvgStyles() {
        val svg = """<svg xmlns="http://www.w3.org/2000/svg" role="img" aria-label="Gunung" viewBox="0 0 900 520"><rect width="900" height="520" style="fill:#cfeaf8;"/><circle r="70" style="fill:#ffd166;opacity:0.18;"/></svg>"""
        assertNotNull(sanitizeArtifact(ChatArtifact("svg", svg)))
        assertNotNull(sanitizeArtifact(ChatArtifact("html", "<p style='letter-spacing:1.2px;text-transform:uppercase'>Dashboard</p>")))
        assertNull(sanitizeArtifact(ChatArtifact("svg", "<svg><rect style='fill:url(https://example.org)'/></svg>")))
        assertNull(sanitizeArtifact(ChatArtifact("svg", "<svg onload='alert(1)'/>")))
        val slices = answerSlices("```svg\n$svg\n```\n")
        assertEquals(svg, slices.single().artifact?.source)
        assertFalse(slices.single().sourceCode)
    }

    @Test fun completeFencesPreserveOriginalAnswer() {
        val fence = "```html\n<section><p>42</p></section>\n```\n"
        val answer = "Before\n\n" + fence + "After\n" + "😀".repeat(3000)
        val slices = answerSlices(answer)
        assertEquals(answer, slices.joinToString("") { it.text })
        assertEquals(1, slices.count { it.artifact != null })
        assertNull(parseArtifactFence("```svg\n<svg/>"))
        assertNull(parseArtifactFence("```html\n" + "x".repeat(33000) + "\n```"))
    }
    @Test fun missingImageIsInertAndSafeCssWorks() {
        val source = """<img src="gambar.jpg" alt="Gambar JPEG" width="400" height="200">"""
        val result = validateArtifact(ChatArtifact("html", source))
        assertNotNull(result.html)
        assertEquals(1, result.warnings.size)
        assertTrue(result.html!!.contains("Gambar JPEG (gambar.jpg)"))
        assertFalse(result.html.contains("src=\"gambar.jpg\""))
        assertEquals(source, answerSlices(source).single().artifact?.source)
        val svg = """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 500 420"><style>
            .label,
            .line { stroke: #595959; stroke-dasharray: 3, 3; font-family: sans-serif; }
            </style><text class="label" x="75" y="75" text-anchor="end">Kaca Mentol</text></svg>"""
        assertNotNull(validateArtifact(ChatArtifact("svg", svg)).html)
        assertNull(sanitizeArtifact(ChatArtifact("html", "<img src='a.jpg' onerror='alert(1)'>")))
        assertNull(sanitizeArtifact(ChatArtifact("html", "<img src='data:image/svg+xml;base64,PHN2Zz4='>")))
        assertNull(sanitizeArtifact(ChatArtifact("html", "<img src='file:///private.jpg'>")))
    }

}
