package com.geverna.presentation.ui.chat

fun main(args: Array<String>) {
    var count = 0
    fun expect(ok: Boolean) { check(ok) { "v179 check ${count + 1} failed" }; count++ }
    fun svg(s: String) = sanitizeArtifact(ChatArtifact("svg", s))
    val bulb = """<svg xmlns="http://www.w3.org/2000/svg" xmlns:xlink="http://www.w3.org/1999/xlink" viewBox="0 0 600 400"><style type="text/css">.label{font-family:Arial,sans-serif;fill:#222;font-size:14px} .arrow{stroke:#333;marker-end:url(#arrow)}</style><defs><marker id="arrow" markerWidth="8" markerHeight="8" refX="6" refY="3" orient="auto"><path d="M0 0 L6 3 L0 6 Z" fill="#333"/></marker><filter id="shadow" x="-20%" y="-20%" width="140%" height="140%"><feDropShadow dx="2" dy="3" stdDeviation="4" flood-color="#333" flood-opacity="0.3"/></filter></defs><ellipse cx="200" cy="110" rx="70" ry="90" filter="url(#shadow)" fill="#ffe8a3"/><line class="arrow" x1="270" y1="110" x2="370" y2="110"/><text class="label" x="380" y="110"><tspan>Mentol kaca</tspan><tspan x="380" dy="18">Filamen</tspan></text></svg>"""
    val html = svg(bulb)
    expect(html != null)
    expect(html?.contains("marker-end:url(#arrow)") == true)
    expect(html?.contains("<feDropShadow") == true)
    expect(html?.contains("default-src 'none'") == true)
    expect(svg("""<svg><defs><pattern id="p" width="8" height="8" patternUnits="userSpaceOnUse"><rect width="4" height="4"/></pattern></defs><rect fill="url(#p)" width="80" height="80"/></svg>""") != null)
    expect(svg("""<svg><path d="M 0 0 L 10 10
L 20 20"/></svg>""") != null)
    expect(svg("""<svg><text font-family="'Segoe UI', sans-serif" fill="rgb(20, 30, 40)">A</text></svg>""") != null)
    for (s in listOf(
        """<svg><style>@import 'https://example.org';</style></svg>""",
        """<svg><style>.x{marker-end:url(https://example.org/a)}</style></svg>""",
        """<svg><path marker-end="url(https://example.org/a)"/></svg>""",
        """<svg><filter id="f"><feImage href="https://example.org/a"/></filter></svg>""",
        """<svg><filter id="f"><feGaussianBlur stdDeviation="999999"/></filter></svg>""",
        """<svg><filter id="f" filterUnits="userSpaceOnUse"><feGaussianBlur stdDeviation="2"/></filter></svg>""",
        """<svg><foreignObject><script/></foreignObject></svg>""",
        """<svg><path onclick="alert(1)"/></svg>""",
        """<svg><filter id="f" primitiveUnits="objectBoundingBox"><feGaussianBlur stdDeviation="2"/></filter></svg>"""
    )) expect(svg(s) == null)
    val source = """flowchart LR
%% component diagram
A["Mentol (lampu)"] --> B{Komponen utama}
B -->|kaca| C[Kaca] & D((Filamen))
B --> E[Tapak] --> F[Terminal]
A --> F
style A fill:#abc,stroke:#333
"""
    val diagram = parseChatDiagram(source) as? ChatDiagram.Flow
    expect(diagram?.direction == "LR")
    expect(diagram?.labels?.get("A") == "Mentol (lampu)")
    expect(diagram?.edges?.size == 6)
    expect(diagram?.edgeLabels?.get("B" to "C") == "kaca")
    expect(diagram?.shapes?.get("B") == "decision")
    expect(diagram?.themedStyles == true)
    for (dir in listOf("TD", "TB", "BT", "LR", "RL")) expect((parseChatDiagram("graph $dir; A --> B; B --> C") as? ChatDiagram.Flow)?.direction == dir)
    expect((parseChatDiagram("graph TD\nA[First<br/>Second] --> B") as? ChatDiagram.Flow)?.labels?.get("A") == "First Second")
    expect(parseChatDiagram("graph TD\nA --> B\nclick A \"https://example.org\"") == null)
    expect(parseChatDiagram("graph TD\nA --> B\n%%{init: {}}%%") == null)
    expect(parseChatDiagram("graph TD\nA --> B\nB --> A") == null)
    val long = "```mermaid\n" + source + "%%" + "a".repeat(5000) + "\n```\n"
    expect(answerSlices(long).single().artifact?.kind == "mermaid")
    expect(answerSlices(long).single().text == long)
    expect(parseChatDiagram(answerSlices(long).single().artifact!!.source) is ChatDiagram.Flow)
    if (args.size == 1 && html != null) java.io.File(args[0]).writeText(html)
    println("$count v1.7.9 regression checks passed")
}
