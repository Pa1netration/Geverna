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

    @Test fun completeFencesPreserveOriginalAnswer() {
        val fence = "```html\n<section><p>42</p></section>\n```\n"
        val answer = "Before\n\n" + fence + "After\n" + "😀".repeat(3000)
        val slices = answerSlices(answer)
        assertEquals(answer, slices.joinToString("") { it.text })
        assertEquals(1, slices.count { it.artifact != null })
        assertNull(parseArtifactFence("```svg\n<svg/>"))
        assertNull(parseArtifactFence("```html\n" + "x".repeat(33000) + "\n```"))
    }
}
