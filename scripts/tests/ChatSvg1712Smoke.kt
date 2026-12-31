package com.geverna.presentation.ui.chat

fun main() {
    var n = 0
    fun expect(ok: Boolean) { check(ok) { "SVG check ${n + 1}" }; n++ }
    fun svg(s: String) = validateArtifact(ChatArtifact("svg", s))
    val rectangle = """<svg width="400" height="200" xmlns="http://www.w3.org/2000/svg"><rect x="50" y="50" width="300" height="100" fill="#007bff"/><text x="200" y="120" font-size="24" fill="#000" text-anchor="middle">Gambar JPEG</text></svg>"""
    expect(svg(rectangle).html?.contains("viewBox=\"0 0 400 200\"") == true)
    expect(svg(rectangle).html?.contains("Gambar JPEG") == true)
    expect(svg(rectangle.replace("width=\"400\"", "width=\"400px\"")).html?.contains("viewBox=\"0 0 400 200\"") == true)
    expect(svg("""<svg width="100%" height="200"><rect width="30" height="20"/></svg>""").html?.contains("viewBox=") == false)
    expect(svg("""<svg width="400" height="200" viewBox="0 0 20 10"/>""").html?.contains("viewBox=\"0 0 20 10\"") == true)
    val bulb = """<svg viewBox="0 0 500 420" xmlns="http://www.w3.org/2000/svg">
        <style>
        .bulb-glass { fill: #e6f7ff; stroke: #1890ff; stroke-width: 3; opacity: 0.85; }
        .filament { fill: none; stroke: #faad14; stroke-width: 3; }
        .metal { fill: #d9d9d9; stroke: #8c8c8c; stroke-width: 2; }
        .label { font-family: sans-serif; font-size: 13px; fill: #262626; font-weight: 500; }
        .line { stroke: #595959; stroke-width: 1.2; stroke-dasharray: 3,3; }
        .title { font-family: sans-serif; font-size: 16px; font-weight: bold; fill: #262626; text-anchor: middle; }
        </style>
        <text x="250" y="25" class="title">Gambarajah Komponen Mentol</text>
        <path d="M 200 60 C 130 60 130 180 170 220 L 170 260 L 230 260 L 230 220 C 270 180 270 60 200 60 Z" class="bulb-glass" />
        <line x1="185" y1="260" x2="185" y2="170" stroke="#8c8c8c" stroke-width="2" />
        <line x1="215" y1="260" x2="215" y2="170" stroke="#8c8c8c" stroke-width="2" />
        <path d="M 185 170 Q 200 120 215 170" class="filament" />
        <rect x="180" y="260" width="40" height="18" rx="2" class="metal" />
        <rect x="175" y="278" width="50" height="18" rx="2" class="metal" />
        <rect x="180" y="296" width="40" height="18" rx="2" class="metal" />
        <path d="M 190 314 L 190 345 L 210 345 L 210 314" fill="#595959" />
        <line x1="140" y1="110" x2="80" y2="80" class="line" />
        <text x="75" y="75" class="label" text-anchor="end">Kaca Mentol</text>
        <line x1="240" y1="110" x2="310" y2="80" class="line" />
        <text x="315" y="75" class="label">Gas Inert</text>
        <line x1="200" y1="145" x2="310" y2="145" class="line" />
        <text x="315" y="150" class="label">Filamen Tungsten</text>
        <line x1="185" y1="200" x2="80" y2="200" class="line" />
        <text x="75" y="205" class="label" text-anchor="end">Wayar Penyokong</text>
        <line x1="200" y1="280" x2="310" y2="280" class="line" />
        <text x="315" y="285" class="label">Skru Logam</text>
        <line x1="200" y1="330" x2="80" y2="330" class="line" />
        <text x="75" y="335" class="label" text-anchor="end">Sentuhan Asas</text>
    </svg>"""
    expect(svg(bulb).html?.contains("Gambarajah Komponen Mentol") == true)
    expect(svg(bulb).html?.contains("stroke-dasharray:3,3") == true)
    expect(svg(bulb.replace("3,3", "3,\n 3")).html != null)
    expect(svg("<svg><rect unknown='1'/></svg>").reason?.contains("unknown") == true)
    listOf("<svg onload='x()'/>", "<svg><script/></svg>", "<svg><image href='https://example.org/a.png'/></svg>", "<svg><foreignObject/></svg>", "<svg><rect fill='url(https://example.org/a)'/></svg>", "<svg><style>@import 'https://example.org';</style></svg>", "<!DOCTYPE svg [<!ENTITY x SYSTEM 'file:///etc/passwd'>]><svg>&x;</svg>", "<svg xmlns='https://example.org'/>", "<svg><rect style='fill:url(https://example.org)'/></svg>").forEach { expect(svg(it).html == null) }
    println("$n SVG v1.7.12 checks passed")
}
