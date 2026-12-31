package com.geverna.presentation.ui.chat

import java.io.StringReader
import javax.xml.parsers.SAXParserFactory
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import org.xml.sax.helpers.DefaultHandler

internal data class ChatArtifact(val kind: String, val source: String)
private const val MAX_ARTIFACT = 32_768
private val artifactFence = Regex("^ {0,3}(`{3,}|~{3,})(html|svg|mermaid|geverna-html|geverna-svg|geverna-document)[ \\t]*\\r?$", RegexOption.IGNORE_CASE)
internal fun hasArtifactFence(text: String): Boolean = text.lineSequence().any { artifactFence.matches(it) } || standaloneArtifact(text) != null

internal fun standaloneArtifact(text: String): ChatArtifact? {
    if (text.length > MAX_ARTIFACT) return null
    val body = text.trim()
    val kind = when {
        Regex("""(?is)^(?:<\?xml[^?]*\?>\s*)?<svg(?:\s|>).*?</svg>$""").matches(body) -> "svg"
        Regex("""(?is)^(?:<!doctype html>\s*)?<html(?:\s|>).*?</html>$""").matches(body) -> "html"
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

private val htmlTags = setOf("html", "head", "title", "body", "main", "section", "article", "header", "footer", "div", "span", "p", "h1", "h2", "h3", "h4", "h5", "h6", "strong", "b", "em", "i", "small", "ul", "ol", "li", "table", "thead", "tbody", "tfoot", "tr", "th", "td", "caption", "br", "hr", "pre", "code", "figure", "figcaption", "blockquote", "nav", "aside", "address", "dl", "dt", "dd", "style", "meta")
private val svgTags = setOf("svg", "g", "rect", "circle", "ellipse", "line", "polyline", "polygon", "path", "text", "tspan", "title", "desc", "defs", "linearGradient", "radialGradient", "stop", "clipPath", "marker", "pattern", "mask", "style", "filter", "feDropShadow", "feGaussianBlur", "feOffset", "feMerge", "feMergeNode", "feFlood")
private val svgAttrs = setOf("viewBox", "width", "height", "x", "y", "x1", "x2", "y1", "y2", "cx", "cy", "r", "rx", "ry", "d", "points", "fill", "stroke", "stroke-width", "stroke-linecap", "stroke-linejoin", "stroke-dasharray", "stroke-dashoffset", "opacity", "fill-opacity", "stroke-opacity", "font-size", "font-weight", "text-anchor", "dominant-baseline", "transform", "preserveAspectRatio", "offset", "stop-color", "stop-opacity", "gradientUnits", "gradientTransform", "fx", "fy", "fill-rule", "clip-rule", "clip-path", "clipPathUnits", "font-family", "font-style", "stroke-miterlimit", "vector-effect", "letter-spacing", "marker-start", "marker-mid", "marker-end", "markerWidth", "markerHeight", "markerUnits", "refX", "refY", "orient", "patternUnits", "patternContentUnits", "patternTransform", "mask", "maskUnits", "maskContentUnits", "textLength", "lengthAdjust", "dx", "dy", "rotate", "alignment-baseline", "paint-order", "visibility", "display", "shape-rendering", "text-rendering", "stroke-dashoffset", "overflow", "spreadMethod", "fr", "filter", "filterUnits", "primitiveUnits", "stdDeviation", "flood-color", "flood-opacity", "in", "result")
private val cssProps = setOf("color", "background", "background-color", "border", "border-color", "border-width", "border-style", "border-radius", "margin", "margin-top", "margin-bottom", "margin-left", "margin-right", "padding", "padding-top", "padding-bottom", "padding-left", "padding-right", "font-size", "font-weight", "font-family", "font-style", "line-height", "text-align", "text-decoration", "display", "flex", "flex-direction", "flex-wrap", "justify-content", "align-items", "gap", "grid-template-columns", "width", "height", "max-width", "min-width", "max-height", "min-height", "box-sizing", "overflow", "opacity", "white-space", "letter-spacing", "text-transform", "align-self", "align-content", "flex-grow", "flex-shrink", "flex-basis", "grid-template-rows", "grid-column", "grid-row", "row-gap", "column-gap", "border-bottom", "border-top", "border-left", "border-right", "vertical-align", "list-style-type", "fill", "stroke", "stroke-width", "fill-opacity", "stroke-opacity", "text-anchor", "dominant-baseline", "background-image", "box-shadow", "text-shadow", "position", "top", "bottom", "left", "right", "font-variant", "object-fit", "aspect-ratio", "box-shadow", "font-variant-numeric", "overflow-x", "overflow-y", "grid-auto-flow", "grid-auto-rows", "justify-self", "z-index", "align-items", "justify-items", "place-items", "border-collapse", "list-style", "text-overflow", "word-break", "overflow-wrap", "marker-start", "marker-mid", "marker-end", "clip-path", "mask", "stroke-dasharray", "stroke-dashoffset", "stroke-linecap", "stroke-linejoin", "stroke-miterlimit", "fill-rule", "clip-rule", "stop-color", "stop-opacity", "paint-order", "alignment-baseline", "visibility", "vector-effect", "font-variant", "font-stretch", "filter", "flood-color", "flood-opacity", "font")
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
    return functions.isNotEmpty() && functions.all { it in setOf("linear-gradient", "radial-gradient", "rgb", "rgba", "hsl", "hsla", "repeat", "minmax", "min", "max", "clamp", "calc") } &&
        value.count { it == '(' } == value.count { it == ')' } && !value.contains("url", true)
}
private val svgValue = Regex("[a-zA-Z0-9 #.,%+\\-()]{1,8192}")
private fun escapeXml(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
private fun safeStyle(value: String, svg: Boolean = false): String? {
    if (value.length > 1500) return null
    val result = mutableListOf<String>()
    for (entry in value.split(';').filter { it.isNotBlank() }) {
        val prop = entry.substringBefore(':').trim().lowercase()
        val v = entry.substringAfter(':', "").trim().let { if (svg) it.replace(Regex("[\\t\\r\\n ]+"), " ") else it }
        if (prop !in cssProps || !safeCssValue(prop, v)) return null
        result += "$prop:$v"
    }
    return result.joinToString(";")
}

// Only simple selectors and declarations; no at-rules, imports, URLs or escaped syntax.
private fun safeStylesheet(raw: String, svg: Boolean = false): String? {
    if (raw.length > 8192) return null
    val input = raw.replace(Regex("""/\*[\s\S]*?\*/"""), " ").trim()
    val rule = Regex("([^{}]+)\\{([^{}]*)}")
    val out = StringBuilder()
    var end = 0
    for (match in rule.findAll(input)) {
        if (input.substring(end, match.range.first).isNotBlank()) return null
        val selector = match.groupValues[1].trim()
        if (!selector.matches(Regex("[A-Za-z0-9_.*# ,>+~:-]{1,180}"))) return null
        val declarations = safeStyle(match.groupValues[2], svg) ?: return null
        out.append(selector).append('{').append(declarations).append('}')
        end = match.range.last + 1
    }
    if (input.substring(end).isNotBlank()) return null
    return out.toString()
}

/** Parse a bounded XML-compatible subset and reconstruct markup, never pass raw model markup to WebView. */
internal data class ArtifactValidation(val html: String?, val reason: String? = null)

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
    if (artifact.kind == "html") source = source.replace(Regex("<(meta|br|hr)(\\s[^<>]*?)?(?<!/)>" , RegexOption.IGNORE_CASE)) { it.value.dropLast(1) + "/>" }
    if (source.contains("<!") || source.contains("<?")) return ArtifactValidation(null, "Declarations and processing instructions are not supported.")
    return try {
        val out = StringBuilder()
        val stack = mutableListOf<Pair<String, Boolean>>()
        var count = 0
        var filters = 0
        var primitives = 0
        var stylesheet: StringBuilder? = null
        val styles = StringBuilder()
        var bodyAttributes = ""
        val parser = SAXParserFactory.newInstance().apply {
            isNamespaceAware = false
            isValidating = false
            // Android and desktop SAX must expose the same qualified attribute names.
            setFeature("http://xml.org/sax/features/namespaces", false)
            setFeature("http://xml.org/sax/features/namespace-prefixes", true)
        }.newSAXParser()
        val handler = object : DefaultHandler() {
            override fun resolveEntity(publicId: String?, systemId: String?): InputSource = throw SAXException("External entity")
            override fun startElement(uri: String?, localName: String?, qName: String, attrs: Attributes) {
                if (++count > (if (artifact.kind == "svg") 1000 else 400) || stack.size >= 24 || attrs.length > 32) throw SAXException("Limit")
                if (stack.isEmpty() && artifact.kind == "svg" && qName != "svg") throw SAXException("SVG root")
                val svg = qName == "svg" || stack.lastOrNull()?.second == true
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
                // Document wrappers are not copied: output always has our own head and body.
                val tag = if (!svg && qName in setOf("html", "head", "title", "body")) "div" else qName
                val wrapper = !svg && qName in setOf("html", "head", "title", "body")
                val start = out.length
                if (!wrapper) out.append('<').append(tag)
                if (qName == "svg") {
                    out.append(" xmlns=\"http://www.w3.org/2000/svg\"")
                    // Preserve the coordinate system when responsive CSS scales a fixed-size SVG.
                    if (attrs.getValue("viewBox") == null) {
                        val dimension = Regex("[0-9]{1,5}(?:\\.[0-9]{1,4})?(?:px)?")
                        val width = attrs.getValue("width")?.trim()?.takeIf(dimension::matches)?.removeSuffix("px")
                        val height = attrs.getValue("height")?.trim()?.takeIf(dimension::matches)?.removeSuffix("px")
                        if (width != null && height != null && width.toDouble() > 0 && height.toDouble() > 0) {
                            out.append(" viewBox=\"0 0 $width $height\"")
                        }
                    }
                }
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
                        name == "style" -> safeStyle(raw, svg) ?: throw SAXException("Style")
                        svg && name == "stdDeviation" -> raw.split(' ').takeIf { it.size in 1..2 && it.all { n -> n.toDoubleOrNull()?.let { v -> v.isFinite() && v in 0.0..24.0 } == true } }?.let { raw } ?: throw SAXException("Limit")
                        svg && qName == "filter" && name in setOf("x", "y", "width", "height") -> raw.takeIf { it.endsWith("%") && it.dropLast(1).toDoubleOrNull()?.let { v -> v.isFinite() && v in -100.0..200.0 && (name !in setOf("width", "height") || v > 0.0) } == true } ?: throw SAXException("Limit")
                        svg && qName == "filter" && name == "primitiveUnits" -> raw.takeIf { it == "userSpaceOnUse" } ?: throw SAXException("Attribute")
                        svg && qName.startsWith("fe") && name in setOf("dx", "dy") -> raw.takeIf { it.toDoubleOrNull()?.let { n -> n.isFinite() && n in -256.0..256.0 } == true } ?: throw SAXException("Limit")
                        svg && qName == "filter" && name == "filterUnits" -> raw.takeIf { it == "objectBoundingBox" } ?: throw SAXException("Attribute")
                        svg && name in setOf("fill", "stroke", "stop-color", "flood-color", "font-family") && safeCssValue(name, raw) -> raw
                        svg && name in svgAttrs && ((svgValue.matches(raw) && !raw.contains("url", true)) || (name in localReferenceAttrs && localPaint.matches(raw))) -> raw
                        !svg && name in setOf("colspan", "rowspan") && (raw.toIntOrNull() ?: 0) in 1..12 -> raw
                        !svg && name == "lang" && raw.matches(Regex("[A-Za-z-]{1,20}")) -> raw
                        else -> throw SAXException(if (svg && name.matches(Regex("[A-Za-z][A-Za-z0-9:_-]{0,39}"))) "SvgAttribute:$name" else "Attribute")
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
                if (stylesheet != null) stylesheet?.append(value)
                else if (stack.none { !it.second && it.first in setOf("head", "title", "meta") }) out.append(escapeXml(value))
            }
            override fun endElement(uri: String?, localName: String?, qName: String?) {
                val (tag, svg) = stack.removeAt(stack.lastIndex)
                if (tag == "style") {
                    styles.append(safeStylesheet(stylesheet.toString(), svg) ?: throw SAXException("Style"))
                    stylesheet = null
                    return
                }
                if (svg || tag !in setOf("br", "hr", "html", "head", "title", "body", "meta")) out.append("</").append(tag).append('>')
            }
        }
        // A static HTML fragment may contain multiple top-level elements. Preserve strict XML syntax within each.
        val document = if (artifact.kind == "html" && !source.startsWith("<html", ignoreCase = true)) "<div>$source</div>" else source
        parser.parse(InputSource(StringReader(document)), handler)
        if (count == 0 || stack.isNotEmpty()) return ArtifactValidation(null, "Missing or incomplete root element.")
        ArtifactValidation("""<!doctype html><html><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><meta http-equiv="Content-Security-Policy" content="default-src 'none'; style-src 'unsafe-inline'; base-uri 'none'; form-action 'none'"><style>body{font:16px sans-serif;margin:16px;color:#202124;background:white;overflow-wrap:anywhere}*{box-sizing:border-box}svg{max-width:100%;height:auto}body>svg{display:block;width:100%;height:auto}table{border-collapse:collapse;max-width:100%}td,th{padding:6px;border:1px solid #ccc}pre{white-space:pre-wrap}$styles</style></head><body$bodyAttributes>$out</body></html>""")
    } catch (e: SAXException) {
        val reason = when (e.message) {
            "Tag" -> "Unsupported HTML or SVG element."
            "Attribute" -> "Unsupported or unsafe attribute."
            "Style" -> "Unsupported or unsafe inline CSS."
            "Limit" -> "Markup complexity limit exceeded."
            "SVG root" -> "SVG requires an svg root element."
            "External entity" -> "External entities are blocked."
            else -> if (e.message?.startsWith("SvgAttribute:") == true) "Unsupported or unsafe SVG attribute: ${e.message?.substringAfter(':')}." else if (e.message?.startsWith("Tag:") == true) "Unsupported SVG element: ${e.message?.substringAfter(':')}." else "Markup is not well-formed XML-compatible HTML or SVG."
        }
        ArtifactValidation(null, reason)
    } catch (_: Exception) { ArtifactValidation(null, "Markup could not be validated.") }
}
