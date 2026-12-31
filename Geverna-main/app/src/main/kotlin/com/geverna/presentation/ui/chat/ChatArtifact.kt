package com.geverna.presentation.ui.chat

import java.io.StringReader
import java.util.Base64
import javax.xml.parsers.SAXParserFactory
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import org.xml.sax.helpers.DefaultHandler

internal data class ChatArtifact(val kind: String, val source: String)
private const val MAX_ARTIFACT = 32_768
private val standaloneImage = Regex("""(?is)^<img(?:\s+(?:[^<>"']++|"[^"]*"|'[^']*')*+)?/?>$""")
private val standaloneHtmlFragment = Regex("""(?is)^<(main|section|article|div|figure|table|p|header|footer|aside|nav|ul|ol|blockquote|pre|h[1-6])(?:\s[^<>]*)?>.*?</\1\s*>$""")
private val artifactFence = Regex("^ {0,3}(`{3,}|~{3,})(html|svg|mermaid|geverna-html|geverna-svg|geverna-document)[ \\t]*\\r?$", RegexOption.IGNORE_CASE)
internal fun hasArtifactFence(text: String): Boolean = text.lineSequence().any { artifactFence.matches(it) } || standaloneArtifact(text) != null

internal fun standaloneArtifact(text: String): ChatArtifact? {
    if (text.length > MAX_ARTIFACT) return null
    val body = text.trim()
    val kind = when {
        Regex("""(?is)^(?:<\?xml[^?]*\?>\s*)?<svg(?:\s[^<>]*)?(?:/>|>.*?</svg>)$""").matches(body) -> "svg"
        Regex("""(?is)^(?:<!doctype html>\s*)?<html(?:\s|>).*?</html>$""").matches(body) -> "html"
        standaloneImage.matches(body) || standaloneHtmlFragment.matches(body) -> "html"
        else -> return null
    }
    return ChatArtifact(kind, body)
}
internal fun parseArtifactFence(text: String): ChatArtifact? {
    if (text.length > MAX_ARTIFACT + 128) return null
    val lines = text.trimEnd('\r', '\n').lines()
    val first = artifactFence.matchEntire(lines.firstOrNull() ?: return null) ?: return null
    val fence = first.groupValues[1]
    val close = lines.last().trim()
    if (lines.size < 3 || close.length < fence.length || close.any { it != fence.first() }) return null
    val bodyStart = text.indexOf('\n') + 1
    val closed = text.trimEnd('\r', '\n')
    val bodyEnd = closed.lastIndexOf('\n')
    if (bodyStart <= 0 || bodyEnd < bodyStart) return null
    val source = closed.substring(bodyStart, bodyEnd).removeSuffix("\r")
    if (source.isBlank() || source.length > MAX_ARTIFACT) return null
    return ChatArtifact(first.groupValues[2].lowercase().removePrefix("geverna-"), source)
}

private val htmlTags = setOf("html", "head", "title", "body", "main", "section", "article", "header", "footer", "div", "span", "p", "h1", "h2", "h3", "h4", "h5", "h6", "strong", "b", "em", "i", "small", "ul", "ol", "li", "table", "thead", "tbody", "tfoot", "tr", "th", "td", "caption", "br", "hr", "pre", "code", "figure", "figcaption", "blockquote", "nav", "aside", "address", "dl", "dt", "dd", "style", "meta", "img", "mark", "s", "del", "ins", "sub", "sup", "kbd", "samp", "var", "abbr", "time", "wbr", "colgroup", "col")
private val svgTags = setOf("svg", "g", "rect", "circle", "ellipse", "line", "polyline", "polygon", "path", "text", "tspan", "title", "desc", "defs", "linearGradient", "radialGradient", "stop", "clipPath", "marker", "pattern", "mask", "style", "filter", "feDropShadow", "feGaussianBlur", "feOffset", "feMerge", "feMergeNode", "feFlood")
private val svgAttrs = setOf("viewBox", "width", "height", "x", "y", "x1", "x2", "y1", "y2", "cx", "cy", "r", "rx", "ry", "d", "points", "fill", "stroke", "stroke-width", "stroke-linecap", "stroke-linejoin", "stroke-dasharray", "stroke-dashoffset", "opacity", "fill-opacity", "stroke-opacity", "font-size", "font-weight", "text-anchor", "dominant-baseline", "transform", "preserveAspectRatio", "offset", "stop-color", "stop-opacity", "gradientUnits", "gradientTransform", "fx", "fy", "fill-rule", "clip-rule", "clip-path", "clipPathUnits", "font-family", "font-style", "stroke-miterlimit", "vector-effect", "letter-spacing", "marker-start", "marker-mid", "marker-end", "markerWidth", "markerHeight", "markerUnits", "refX", "refY", "orient", "patternUnits", "patternContentUnits", "patternTransform", "mask", "maskUnits", "maskContentUnits", "textLength", "lengthAdjust", "dx", "dy", "rotate", "alignment-baseline", "paint-order", "visibility", "display", "shape-rendering", "text-rendering", "stroke-dashoffset", "overflow", "spreadMethod", "fr", "filter", "filterUnits", "primitiveUnits", "stdDeviation", "flood-color", "flood-opacity", "in", "result")
private val cssProps = setOf("color", "background", "background-color", "border", "border-color", "border-width", "border-style", "border-radius", "margin", "margin-top", "margin-bottom", "margin-left", "margin-right", "padding", "padding-top", "padding-bottom", "padding-left", "padding-right", "font-size", "font-weight", "font-family", "font-style", "line-height", "text-align", "text-decoration", "display", "flex", "flex-direction", "flex-wrap", "justify-content", "align-items", "gap", "grid-template-columns", "width", "height", "max-width", "min-width", "max-height", "min-height", "box-sizing", "overflow", "opacity", "white-space", "letter-spacing", "text-transform", "align-self", "align-content", "flex-grow", "flex-shrink", "flex-basis", "grid-template-rows", "grid-column", "grid-row", "row-gap", "column-gap", "border-bottom", "border-top", "border-left", "border-right", "vertical-align", "list-style-type", "fill", "stroke", "stroke-width", "fill-opacity", "stroke-opacity", "text-anchor", "dominant-baseline", "background-image", "box-shadow", "text-shadow", "position", "top", "bottom", "left", "right", "font-variant", "object-fit", "aspect-ratio", "box-shadow", "font-variant-numeric", "overflow-x", "overflow-y", "grid-auto-flow", "grid-auto-rows", "justify-self", "z-index", "align-items", "justify-items", "place-items", "border-collapse", "list-style", "text-overflow", "word-break", "overflow-wrap", "marker-start", "marker-mid", "marker-end", "clip-path", "mask", "stroke-dasharray", "stroke-dashoffset", "stroke-linecap", "stroke-linejoin", "stroke-miterlimit", "fill-rule", "clip-rule", "stop-color", "stop-opacity", "paint-order", "alignment-baseline", "visibility", "vector-effect", "font-variant", "font-stretch", "filter", "flood-color", "flood-opacity", "font", "text-decoration-color", "text-decoration-line", "text-decoration-style", "text-indent", "border-spacing", "table-layout", "caption-side", "max-inline-size", "min-inline-size", "overflow-wrap", "object-position", "align-self", "justify-content", "transform", "transform-origin")
private val cssValue = Regex("[a-zA-Z0-9 #.,%+\\-/]{1,100}")
private val safeCssFunction = Regex("[a-zA-Z][a-zA-Z0-9-]*\\(")
private val localPaint = Regex("url\\(#[A-Za-z_][A-Za-z0-9_-]{0,79}\\)")
private val localReferenceAttrs = setOf("fill", "stroke", "clip-path", "mask", "marker-start", "marker-mid", "marker-end", "filter")
private fun safeCssValue(prop: String, value: String): Boolean {
    if (cssValue.matches(value)) return true
    if (prop in localReferenceAttrs && localPaint.matches(value)) return true
    if (prop == "font-family" && value.matches(Regex("""[A-Za-z0-9 ,'"_-]{1,150}"""))) return true
    if (value.length > 400 || !value.matches(Regex("[a-zA-Z0-9 #.,%+\\-/()]{1,400}"))) return false
    val functions = safeCssFunction.findAll(value).map { it.value.dropLast(1).lowercase() }.toList()
    return functions.isNotEmpty() && functions.all { it in setOf("linear-gradient", "radial-gradient", "rgb", "rgba", "hsl", "hsla", "repeat", "minmax", "min", "max", "clamp", "calc", "translate", "translatex", "translatey", "scale", "scalex", "scaley", "rotate", "skew", "skewx", "skewy") } &&
        value.count { it == '(' } == value.count { it == ')' } && !value.contains("url", true)
}
private val svgValue = Regex("[a-zA-Z0-9 #.,%+\\-()]{1,8192}")
private fun escapeXml(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
private fun safeStyle(value: String): String? {
    if (value.length > 1500) return null
    val result = mutableListOf<String>()
    for (entry in value.split(';').filter { it.isNotBlank() }) {
        val prop = entry.substringBefore(':').trim().lowercase()
        val v = entry.substringAfter(':', "").replace(Regex("[\\t\\r\\n ]+"), " ").trim()
        if (prop !in cssProps || !safeCssValue(prop, v)) return null
        result += "$prop:$v"
    }
    return result.joinToString(";")
}

// Only simple selectors and declarations; no at-rules, imports, URLs or escaped syntax.
private fun safeStylesheet(raw: String): String? {
    if (raw.length > 8192) return null
    val input = raw.replace(Regex("""/\*[\s\S]*?\*/"""), " ").trim()
    val rule = Regex("([^{}]+)\\{([^{}]*)}")
    val out = StringBuilder()
    var end = 0
    for (match in rule.findAll(input)) {
        if (input.substring(end, match.range.first).isNotBlank()) return null
        val selector = match.groupValues[1].replace(Regex("[\\t\\r\\n ]+"), " ").trim()
        if (!selector.matches(Regex("[A-Za-z0-9_.*# ,>+~:-]{1,180}"))) return null
        val declarations = safeStyle(match.groupValues[2]) ?: return null
        out.append(selector).append('{').append(declarations).append('}')
        end = match.range.last + 1
    }
    if (input.substring(end).isNotBlank()) return null
    return out.toString()
}

/** Parse a bounded XML-compatible subset and reconstruct markup, never pass raw model markup to WebView. */
internal data class ArtifactValidation(val html: String?, val reason: String? = null, val warnings: List<String> = emptyList())

private val htmlVoidTags = setOf("meta", "br", "hr", "img", "wbr", "col")
// Quoted attributes can contain '>'; never split a tag inside a quoted value.
private val htmlVoidTag = Regex("""(?i)<(meta|br|hr|img|wbr|col)(?=[\s/>])(?:[^<>"']++|"[^"]*"|'[^']*')*+>""")
private val relativeImageName = Regex("[A-Za-z0-9][A-Za-z0-9 _.-]{0,119}\\.(?:png|jpe?g|gif|webp|bmp|avif)", RegexOption.IGNORE_CASE)
private val inlineRaster = Regex("data:image/(png|jpeg);base64,([A-Za-z0-9+/]+={0,2})")

// Only self-contained, small raster images. Never pass arbitrary data: URLs through.
// Bound decoded pixel count before WebView's image decoder sees the bytes.
private fun safeInlineRaster(value: String): Boolean {
    val match = inlineRaster.matchEntire(value) ?: return false
    val bytes = try { Base64.getDecoder().decode(match.groupValues[2]) } catch (_: IllegalArgumentException) { return false }
    if (bytes.size !in 24..24_576) return false
    fun u(i: Int) = bytes[i].toInt() and 255
    fun u16(i: Int) = (u(i) shl 8) or u(i + 1)
    fun u32(i: Int) = (u16(i).toLong() shl 16) or u16(i + 2).toLong()
    fun dimensions(w: Long, h: Long) = w in 1..2048 && h in 1..2048 && w * h <= 4_194_304
    if (match.groupValues[1] == "png") {
        val signature = listOf(137, 80, 78, 71, 13, 10, 26, 10)
        if (!signature.indices.all { u(it) == signature[it] } || u32(8) != 13L || String(bytes, 12, 4, Charsets.US_ASCII) != "IHDR") return false
        if (!dimensions(u32(16), u32(20))) return false
        // No animation, compressed metadata or unknown chunks; require a complete PNG container.
        var position = 8
        var chunks = 0
        var hasData = false
        while (position + 12 <= bytes.size && ++chunks <= 128) {
            val length = u32(position)
            if (length > bytes.size - position - 12) return false
            val type = String(bytes, position + 4, 4, Charsets.US_ASCII)
            if (type !in setOf("IHDR", "PLTE", "IDAT", "IEND", "tRNS", "gAMA", "cHRM", "sRGB", "pHYs", "bKGD", "sBIT")) return false
            if (type == "IHDR" && position != 8) return false
            if (type == "IDAT") hasData = true
            position += 12 + length.toInt()
            if (type == "IEND") return length == 0L && hasData && position == bytes.size
        }
        return false
    }
    if (u16(0) != 0xffd8 || u16(bytes.size - 2) != 0xffd9) return false
    var i = 2
    while (i + 4 <= bytes.size) {
        if (u(i++) != 0xff) return false
        while (i < bytes.size && u(i) == 0xff) i++
        if (i + 2 >= bytes.size) return false
        val marker = u(i++)
        if (marker == 0xda || marker == 0xd9) return false
        val length = u16(i)
        if (length < 2 || i + length > bytes.size) return false
        if (marker in setOf(0xc0, 0xc1, 0xc2)) {
            return length >= 8 && dimensions(u16(i + 5).toLong(), u16(i + 3).toLong())
        }
        i += length
    }
    return false
}

internal fun sanitizeArtifact(artifact: ChatArtifact): String? = validateArtifact(artifact).html

internal fun validateArtifact(artifact: ChatArtifact): ArtifactValidation {
    if (artifact.kind !in setOf("html", "svg") || artifact.source.length > MAX_ARTIFACT) return ArtifactValidation(null, "Unsupported format or size limit exceeded.")
    var source = artifact.source.trim().replaceFirst(Regex("^<!doctype html>\\s*", RegexOption.IGNORE_CASE), "")
    // Only the ordinary XML declaration and inert comments may be removed. DTDs remain forbidden.
    if (artifact.kind == "svg") source = source.replaceFirst(Regex("""^<\?xml\s+version=["']1\.0["'](?:\s+encoding=["']UTF-8["'])?(?:\s+standalone=["'](?:yes|no)["'])?\s*\?>\s*""", RegexOption.IGNORE_CASE), "")
    source = source.replace(Regex("""<!--[\s\S]*?-->"""), "")
    val entities = mapOf("nbsp" to "160", "copy" to "169", "reg" to "174", "mdash" to "8212", "ndash" to "8211", "hellip" to "8230", "bull" to "8226", "times" to "215", "euro" to "8364")
    source = Regex("&([A-Za-z]+);").replace(source) { match -> entities[match.groupValues[1]]?.let { "&#$it;" } ?: match.value }
    // Normalize common HTML void elements to XML syntax. Other malformed input fails closed.
    if (artifact.kind == "html") source = htmlVoidTag.replace(source) { if (it.value.endsWith("/>")) it.value else it.value.dropLast(1) + "/>" }
    if (source.contains("<!") || source.contains("<?")) return ArtifactValidation(null, "Declarations and processing instructions are not supported.")
    return try {
        val out = StringBuilder()
        val stack = mutableListOf<Pair<String, Boolean>>()
        var count = 0
        var filters = 0
        var primitives = 0
        var inlineImages = 0
        var stylesheet: StringBuilder? = null
        val styles = StringBuilder()
        var bodyAttributes = ""
        val warnings = linkedSetOf<String>()
        val parser = SAXParserFactory.newInstance().apply { isNamespaceAware = false; isValidating = false }.newSAXParser()
        // Android and desktop SAX implementations differ in optional feature support.
        // Declarations are rejected above; these are additional defense in depth.
        val reader = parser.xmlReader
        reader.setFeature("http://xml.org/sax/features/namespaces", false)
        runCatching { reader.setFeature("http://xml.org/sax/features/namespace-prefixes", true) }
        for (feature in listOf("http://xml.org/sax/features/external-general-entities", "http://xml.org/sax/features/external-parameter-entities", "http://apache.org/xml/features/nonvalidating/load-external-dtd")) {
            runCatching { reader.setFeature(feature, false) }
        }
        val handler = object : DefaultHandler() {
            override fun resolveEntity(publicId: String?, systemId: String?): InputSource = throw SAXException("External entity")
            override fun error(e: org.xml.sax.SAXParseException) { throw e }
            override fun fatalError(e: org.xml.sax.SAXParseException) { throw e }
            override fun processingInstruction(target: String?, data: String?) { throw SAXException("External entity") }
            override fun startElement(uri: String?, localName: String?, originalName: String, attrs: Attributes) {
                val qName = if (stack.lastOrNull()?.second == true || originalName == "svg") originalName else originalName.lowercase()
                if (++count > (if (artifact.kind == "svg") 1000 else 400) || stack.size >= 24 || attrs.length > 32) throw SAXException("Limit")
                if (stack.isEmpty() && artifact.kind == "svg" && originalName != "svg") throw SAXException("SVG root")
                val svg = qName == "svg" || stack.lastOrNull()?.second == true
                if (stack.lastOrNull()?.let { !it.second && it.first in htmlVoidTags } == true) throw SAXException("Void element")
                if (stylesheet != null) throw SAXException("Style")
                if (qName !in (if (svg) svgTags else htmlTags)) throw SAXException(if (qName.matches(Regex("[A-Za-z][A-Za-z0-9_-]{0,39}")) && svg && qName !in setOf("script", "foreignObject", "animate", "set", "a", "image", "use")) "Tag:$qName" else "Tag")
                if (svg && qName == "filter" && ++filters > 8) throw SAXException("Limit")
                if (svg && qName.startsWith("fe")) {
                    if (stack.none { it.first == "filter" } || ++primitives > 24) throw SAXException("Limit")
                }
                if (qName == "style") {
                    if (attrs.length != 0 && !(attrs.length == 1 && attrs.getQName(0) == "type" && attrs.getValue(0) == "text/css")) throw SAXException("Style")
                    stylesheet = StringBuilder()
                    stack += "style" to svg
                    return
                }
                if (!svg && qName == "meta") {
                    for (i in 0 until attrs.length) {
                        val name = attrs.getQName(i)
                        val raw = attrs.getValue(i)
                        if (!(name == "charset" && raw.equals("utf-8", true) || name == "name" && raw == "viewport" || name == "content" && raw.matches(Regex("[A-Za-z0-9=., -]{1,150}")))) throw SAXException("Attribute")
                    }
                    stack += "meta" to false
                    return
                }
                if (!svg && qName == "img") {
                    val src = attrs.getValue("src")
                    val missing = src == null || relativeImageName.matches(src)
                    if (!missing && (++inlineImages > 4 || !safeInlineRaster(src!!))) throw SAXException("Image source")
                    val alt = attrs.getValue("alt") ?: "Image"
                    if (alt.length > 512 || alt.any(Char::isISOControl)) throw SAXException("Attribute")
                    val imageAttrs = StringBuilder()
                    for (i in 0 until attrs.length) {
                        val name = attrs.getQName(i)
                        val raw = attrs.getValue(i)
                        val safe = when (name) {
                            "src", "alt" -> continue
                            "width", "height" -> raw.takeIf { it.matches(Regex("[0-9]{1,4}")) && (it.toIntOrNull() ?: 0) in 1..2048 }
                            "class", "id" -> raw.takeIf { it.matches(Regex("[A-Za-z0-9_ -]{1,120}")) }
                            "style" -> safeStyle(raw)
                            "title" -> raw.takeIf { it.length <= 512 && it.none(Char::isISOControl) }
                            else -> null
                        } ?: throw SAXException("Attribute")
                        imageAttrs.append(' ').append(name).append("=\"").append(escapeXml(safe)).append('"')
                    }
                    if (missing) {
                        warnings += "Image file not embedded; showing a placeholder."
                        val label = if (src == null) alt else "$alt ($src)"
                        out.append("<span class=\"geverna-missing-image\" role=\"img\" aria-label=\"").append(escapeXml(label)).append("\">")
                            .append(escapeXml(label)).append(" — image not embedded</span>")
                    } else {
                        out.append("<img src=\"").append(escapeXml(src!!)).append("\" alt=\"").append(escapeXml(alt)).append('"').append(imageAttrs).append('>')
                    }
                    stack += "img" to false
                    return
                }
                // Document wrappers are not copied: output always has our own head and body.
                val tag = if (!svg && qName in setOf("html", "head", "title", "body")) "div" else qName
                val wrapper = !svg && qName in setOf("html", "head", "title", "body")
                val start = out.length
                if (!wrapper) out.append('<').append(tag)
                if (qName == "svg") out.append(" xmlns=\"http://www.w3.org/2000/svg\"")
                for (i in 0 until attrs.length) {
                    val name = attrs.getQName(i)
                    val raw = attrs.getValue(i).let { if (svg && name in svgAttrs) it.replace(Regex("\\s+"), " ").trim() else it }
                    val value = when {
                        name == "xmlns" && qName == "svg" && raw == "http://www.w3.org/2000/svg" -> continue
                        name == "xmlns:xlink" && qName == "svg" && raw == "http://www.w3.org/1999/xlink" -> continue
                        name == "xmlns" && qName == "html" && raw == "http://www.w3.org/1999/xhtml" -> continue
                        name in setOf("class", "id") && raw.matches(Regex("[A-Za-z0-9_ -]{1,120}")) -> raw
                        name == "role" && raw.matches(Regex("[A-Za-z -]{1,40}")) -> raw
                        name in setOf("aria-label", "aria-description", "title") && raw.length <= 512 && raw.none(Char::isISOControl) -> raw
                        name == "aria-hidden" && raw in setOf("true", "false") -> raw
                        name == "style" -> safeStyle(raw) ?: throw SAXException("Style")
                        svg && name == "stdDeviation" -> raw.split(' ').takeIf { it.size in 1..2 && it.all { n -> n.toDoubleOrNull()?.let { v -> v.isFinite() && v in 0.0..24.0 } == true } }?.let { raw } ?: throw SAXException("Limit")
                        svg && qName == "filter" && name in setOf("x", "y", "width", "height") -> raw.takeIf { it.endsWith("%") && it.dropLast(1).toDoubleOrNull()?.let { v -> v.isFinite() && v in -100.0..200.0 && (name !in setOf("width", "height") || v > 0.0) } == true } ?: throw SAXException("Limit")
                        svg && qName == "filter" && name == "primitiveUnits" -> raw.takeIf { it == "userSpaceOnUse" } ?: throw SAXException("Attribute")
                        svg && qName.startsWith("fe") && name in setOf("dx", "dy") -> raw.takeIf { it.toDoubleOrNull()?.let { n -> n.isFinite() && n in -256.0..256.0 } == true } ?: throw SAXException("Limit")
                        svg && qName == "filter" && name == "filterUnits" -> raw.takeIf { it == "objectBoundingBox" } ?: throw SAXException("Attribute")
                        svg && name in setOf("fill", "stroke", "stop-color", "flood-color", "font-family") && safeCssValue(name, raw) -> raw
                        svg && name in svgAttrs && ((svgValue.matches(raw) && !raw.contains("url", true)) || (name in localReferenceAttrs && localPaint.matches(raw))) -> raw
                        !svg && name in setOf("colspan", "rowspan") && (raw.toIntOrNull() ?: 0) in 1..12 -> raw
                        !svg && name in setOf("width", "height") && qName in setOf("table", "col", "td", "th", "hr") && raw.matches(Regex("[0-9]{1,4}%?")) -> raw
                        !svg && name == "span" && qName == "col" && (raw.toIntOrNull() ?: 0) in 1..12 -> raw
                        !svg && name == "scope" && qName == "th" && raw in setOf("row", "col", "rowgroup", "colgroup") -> raw
                        !svg && name == "dir" && raw in setOf("ltr", "rtl", "auto") -> raw
                        !svg && name == "lang" && raw.matches(Regex("[A-Za-z-]{1,20}")) -> raw
                        else -> if (name.matches(Regex("[A-Za-z][A-Za-z0-9_-]{0,39}")) && !name.startsWith("on", true)) throw SAXException("Attribute:$name") else throw SAXException("Attribute")
                    }
                    out.append(' ').append(name).append("=\"").append(escapeXml(value)).append('"')
                }
                if (wrapper) {
                    if (qName == "body") bodyAttributes = out.substring(start)
                    out.setLength(start)
                    stack += qName to false
                } else {
                    out.append('>')
                    stack += tag to svg
                }
            }
            override fun characters(ch: CharArray, start: Int, length: Int) {
                val value = String(ch, start, length)
                if (stack.lastOrNull()?.let { !it.second && it.first in htmlVoidTags } == true && value.isNotBlank()) throw SAXException("Void element")
                if (stylesheet != null) stylesheet?.append(value)
                else if (stack.none { !it.second && it.first in setOf("head", "title", "meta") }) out.append(escapeXml(value))
            }
            override fun endElement(uri: String?, localName: String?, qName: String?) {
                val (tag, svg) = stack.removeAt(stack.lastIndex)
                if (tag == "style") {
                    styles.append(safeStylesheet(stylesheet.toString()) ?: throw SAXException("Style"))
                    stylesheet = null
                    return
                }
                if (svg || tag !in htmlVoidTags + setOf("html", "head", "title", "body")) out.append("</").append(tag).append('>')
            }
        }
        // A static HTML fragment may contain multiple top-level elements. Preserve strict XML syntax within each.
        val document = if (artifact.kind == "html" && !source.startsWith("<html", ignoreCase = true)) "<div>$source</div>" else source
        reader.contentHandler = handler
        reader.entityResolver = handler
        reader.errorHandler = handler
        reader.parse(InputSource(StringReader(document)))
        if (count == 0 || stack.isNotEmpty()) return ArtifactValidation(null, "Missing or incomplete root element.")
        ArtifactValidation("""<!doctype html><html><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><meta http-equiv="Content-Security-Policy" content="default-src 'none'; img-src data:; style-src 'unsafe-inline'; base-uri 'none'; form-action 'none'; object-src 'none'"><style>body{font:16px sans-serif;margin:16px;color:#202124;background:white;overflow-wrap:anywhere}*{box-sizing:border-box}svg{display:block;max-width:100%;height:auto}svg:not([width]){width:100%}img{max-width:100%;height:auto}.geverna-missing-image{display:inline-block;border:1px dashed #888;padding:12px;color:#555}table{border-collapse:collapse;max-width:100%}td,th{padding:6px;border:1px solid #ccc}pre{white-space:pre-wrap}$styles</style></head><body$bodyAttributes>$out</body></html>""", warnings = warnings.toList())
    } catch (e: SAXException) {
        val reason = when (e.message) {
            "Tag" -> "Unsupported HTML or SVG element."
            "Attribute" -> "Unsupported or unsafe attribute."
            "Style" -> "Unsupported or unsafe inline CSS."
            "Limit" -> "Markup complexity limit exceeded."
            "SVG root" -> "SVG requires an svg root element."
            "External entity" -> "External entities are blocked."
            "Image source" -> "Image source is unsupported or unsafe. Use an embedded PNG/JPEG or a filename placeholder."
            "Void element" -> "HTML void elements cannot contain child markup."
            else -> when {
                e.message?.startsWith("Tag:") == true -> "Unsupported SVG element: ${e.message?.substringAfter(':')}."
                e.message?.startsWith("Attribute:") == true -> "Unsupported or unsafe attribute: ${e.message?.substringAfter(':')}."
                e is org.xml.sax.SAXParseException -> "Markup is not well-formed XML-compatible HTML or SVG (line ${e.lineNumber}, column ${e.columnNumber})."
                else -> "Markup is not well-formed XML-compatible HTML or SVG."
            }
        }
        ArtifactValidation(null, reason)
    } catch (_: Exception) { ArtifactValidation(null, "Markup could not be validated.") }
}
