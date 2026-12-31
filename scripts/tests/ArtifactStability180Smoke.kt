package com.geverna.presentation.ui.chat

fun main() {
    val samples = listOf(
        "<svg width='40' height='20'><rect width='10' height='10'/></svg>",
        "<svg viewBox='0 0 20 20'><style>.a{fill:red}</style><circle class='a' cx='10' cy='10' r='4'/></svg>",
        "<svg><script/></svg>",
        "<svg onload='bad()'></svg>",
        "<svg><rect></svg>"
    )
    var count = 0
    for ((index, source) in samples.withIndex()) {
        val artifact = ChatArtifact("svg", source)
        val result = validateArtifact(artifact)
        val reused = svgFromValidatedDocument(result)
        check(reused == standaloneSanitizedSvg(artifact)); count++
        check((reused != null) == (index < 2)); count++
    }
    check(svgFromValidatedDocument(validateArtifact(ChatArtifact("html", "<p>hello</p>"))) == null); count++
    check(svgFromValidatedDocument(ArtifactValidation(null, "invalid")) == null); count++
    println("$count stability checks passed")
}
