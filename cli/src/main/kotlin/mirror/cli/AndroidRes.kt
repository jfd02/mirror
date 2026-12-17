package mirror.cli

import kotlinx.serialization.json.JsonObject
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.SAXParseException
import org.xml.sax.helpers.DefaultHandler
import java.io.StringReader
import java.io.StringWriter
import javax.xml.transform.TransformerFactory
import javax.xml.transform.dom.DOMSource
import javax.xml.transform.stream.StreamResult
import java.nio.file.Path
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory
import org.xml.sax.InputSource
import kotlin.io.path.*

/** Resource selection for the default 411×891 dp portrait phone, keeping night and locale variants. */
internal object AndroidRes {
    private val densities = mapOf("ldpi" to 120, "mdpi" to 160, "tvdpi" to 213, "hdpi" to 240,
        "xhdpi" to 320, "xxhdpi" to 480, "xxxhdpi" to 640, "nodpi" to 0, "anydpi" to 0)
    private val fileTypes = setOf("drawable", "mipmap", "font", "raw", "layout", "xml", "anim", "animator",
        "menu", "navigation", "color", "transition", "interpolator")
    private val valueTypes = listOf("string", "plurals", "array", "color", "dimen", "integer", "bool", "style", "attr", "id", "fraction")
    private val kotlinKeywords = setOf("as", "break", "class", "continue", "do", "else", "false", "for", "fun", "if", "in",
        "interface", "is", "null", "object", "package", "return", "super", "this", "throw", "true", "try", "typealias",
        "typeof", "val", "var", "when", "while")
    private val androidColors = mapOf("white" to "#FFFFFFFF", "black" to "#FF000000", "transparent" to "#00000000", "darker_gray" to "#FFAAAAAA")
    private const val androidNs = "http://schemas.android.com/apk/res/android"
    private const val autoNs = "http://schemas.android.com/apk/res-auto"
    private const val aaptNs = "http://schemas.android.com/aapt"
    private const val SCREEN_W = 411
    private const val SCREEN_H = 891
    private const val API = 37

    private class Qualifiers(parts: List<String>) {
        var locale = ""
        var night = false
        var dpi: Int? = null
        var version = 0
        var ok = true
        val key get() = "$locale|" + if (night) "night" else ""

        init {
            for (part in parts) {
                val q = part.lowercase()
                val size = Regex("""(sw|w|h)(\d+)dp""").matchEntire(q)
                when {
                    q == "night" || q == "notnight" -> night = q == "night"
                    q in densities -> dpi = densities[q]
                    q.matches(Regex("""v\d+""")) -> {
                        version = q.drop(1).toInt()
                        ok = ok && version <= API
                    }
                    part.matches(Regex("[a-z]{2,3}")) -> locale = part
                    part.matches(Regex("r[A-Z]{2}")) && locale.isNotEmpty() -> locale += "-" + part.drop(1)
                    q.startsWith("b+") -> locale = q.drop(2).replace('+', '-')
                    size != null -> ok = ok && size.groupValues[2].toInt() <= if (size.groupValues[1] == "h") SCREEN_H else SCREEN_W
                    q in setOf("port", "normal", "small", "long", "notlong", "finger", "nokeys", "keyshidden", "notround", "ldltr") -> Unit
                    else -> ok = false
                }
            }
        }
    }

    fun unescapeAndroid(value: String, offsets: IntArray? = null): String {
        val trimmed = value.trim()
        val quoted = trimmed.length >= 2 && trimmed.first() == '"' && trimmed.last() == '"'
        val start = value.indexOfFirst { !it.isWhitespace() }.coerceAtLeast(0) + if (quoted) 1 else 0
        val input = if (quoted) trimmed.substring(1, trimmed.lastIndex) else trimmed
        val origins = offsets?.let { ArrayList<Int>(input.length) }
        val s = buildString {
            fun appendRaw(from: Int, to: Int) {
                append(input, from, to)
                if (origins != null) for (i in from until to) origins += start + i
            }
            var from = 0
            if (!quoted) for (gap in Regex("""(?U)\s+""").findAll(input)) {
                appendRaw(from, gap.range.first)
                append(' ')
                origins?.add(start + gap.range.first)
                from = gap.range.last + 1
            }
            appendRaw(from, input.length)
        }
        val outputOrigins = offsets?.let { ArrayList<Int>(s.length) }
        val output = buildString {
            var i = 0
            while (i < s.length) {
                val origin = i
                val lengthBefore = length
                val ch = s[i++]
                if (ch == '\\' && i < s.length) {
                    val next = s[i++]
                    val unicode = if (next == 'u' && i + 4 <= s.length) s.substring(i, i + 4).toIntOrNull(16) else null
                    when {
                        unicode != null -> {
                            append(unicode.toChar())
                            i += 4
                        }
                        next == 'n' -> append('\n')
                        next == 't' -> append('\t')
                        else -> append(next)
                    }
                } else if (ch != '"') append(ch)
                if (length > lengthBefore && origins != null) outputOrigins?.add(origins[origin])
            }
        }
        if (offsets != null && outputOrigins != null) for (i in offsets.indices) {
            val offset = outputOrigins.binarySearch(offsets[i])
            offsets[i] = if (offset >= 0) offset else -offset - 1
        }
        // Preserve paired UTF-16 escapes and replace isolated surrogate halves.
        return buildString {
            output.codePoints().forEach { appendCodePoint(if (it in 0xd800..0xdfff) 0xfffd else it) }
        }
    }

    private fun parse(input: InputSource): Element? {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "")
            setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "")
            setFeature("http://xml.org/sax/features/external-general-entities", false)
            setFeature("http://xml.org/sax/features/external-parameter-entities", false)
        }
        val builder = factory.newDocumentBuilder()
        builder.setErrorHandler(object : DefaultHandler() {
            override fun error(e: SAXParseException) { throw e }
            override fun fatalError(e: SAXParseException) { throw e }
        })
        return try { builder.parse(input).documentElement } catch (_: SAXParseException) { null }
    }

    private fun parse(path: Path): Element? = path.inputStream().use { parse(InputSource(it)) }

    fun supportsRtl(manifest: Path): Boolean? {
        val application = parse(manifest)?.elements()?.firstOrNull { it.tagName == "application" } ?: return null
        return when (application.getAttributeNS(androidNs, "supportsRtl")) {
            "true" -> true
            "", "false" -> false
            else -> null
        }
    }

    private fun Element.elements() = (0 until childNodes.length).mapNotNull { childNodes.item(it) as? Element }
    private fun Element.attribute(name: String) = getAttribute(name).takeIf { hasAttribute(name) }
    private fun Element.resourceTag() = tagName.takeIf { namespaceURI.isNullOrEmpty() }.orEmpty()

    private fun fileProviderRoots(graph: LiveModules): Map<String, List<Map<String, String>>> {
        val applicationIds = graph.modules.map { it.applicationId }.filter(String::isNotEmpty).distinct()
        return buildMap {
            for (module in graph.modules) {
                val providers = linkedMapOf<String, String>()
                for (path in module.manifests.filter { it.isRegularFile() }) {
                    val app = parse(path)?.elements()?.firstOrNull { it.tagName == "application" } ?: continue
                    for (provider in app.elements().filter { it.tagName == "provider" }) {
                        val authorities = provider.getAttributeNS(androidNs, "authorities")
                        val resource = provider.elements().lastOrNull {
                            it.tagName == "meta-data" && it.getAttributeNS(androidNs, "name") == "android.support.FILE_PROVIDER_PATHS"
                        }?.getAttributeNS(androidNs, "resource") ?: continue
                        for (authority in authorities.split(';').map(String::trim).filter(String::isNotEmpty)) {
                            providers[authority] = resource
                        }
                    }
                }
                for ((authority, reference) in providers) {
                    if (!reference.startsWith("@xml/")) continue
                    val resource = reference.removePrefix("@xml/")
                    val roots = (listOf(module) + graph.dependenciesOf(module)).firstNotNullOfOrNull { source ->
                        source.res.asReversed().firstNotNullOfOrNull { dir ->
                            val paths = dir / "xml/$resource.xml"
                            if (!paths.isRegularFile()) null else parse(paths)?.elements()?.map { element ->
                                mapOf("kind" to element.tagName, "name" to element.getAttribute("name"),
                                    "path" to element.getAttribute("path"))
                            }
                        }
                    } ?: continue
                    val ids = listOf(module.applicationId).filter(String::isNotEmpty).ifEmpty { applicationIds }
                    val resolved = if ("\${applicationId}" in authority) ids.map { authority.replace("\${applicationId}", it) }
                        else listOf(authority)
                    for (name in resolved) put(name, roots)
                }
            }
        }
    }

    private class StringReference(val raw: String)

    private fun resourceText(raw: String): Any =
        if (raw.trimStart().startsWith('@')) StringReference(raw.trim()) else unescapeAndroid(raw)

    private fun resourceText(element: Element): Any {
        if (element.getElementsByTagName("annotation").length == 0) return resourceText(element.textContent)
        val raw = StringBuilder()
        val annotations = mutableListOf<Pair<IntRange, Pair<String, String>>>()
        fun append(node: Node) {
            if (node.nodeType == Node.TEXT_NODE || node.nodeType == Node.CDATA_SECTION_NODE) {
                raw.append(node.nodeValue)
                return
            }
            val start = raw.length
            for (i in 0 until node.childNodes.length) append(node.childNodes.item(i))
            if (node is Element && node.resourceTag() == "annotation") {
                for (i in 0 until node.attributes.length) {
                    val attr = node.attributes.item(i)
                    annotations += (start until raw.length) to (attr.nodeName to attr.nodeValue)
                }
            }
        }
        append(element)
        val offsets = annotations.flatMap { (range, _) -> listOf(range.first, range.last + 1) }.toIntArray()
        val text = unescapeAndroid(raw.toString(), offsets)
        val spans = annotations.mapIndexedNotNull { index, (_, annotation) ->
            val start = offsets[index * 2]
            val end = offsets[index * 2 + 1]
            if (end <= start) null else mapOf("key" to annotation.first, "value" to annotation.second,
                "start" to start, "end" to end)
        }
        return if (spans.isEmpty()) text else mapOf("text" to text, "spans" to spans)
    }

    private val resourceTypes = (fileTypes + valueTypes).sorted()
    private val androidId = Regex("""@\+id/(\w+)""")
    private class Style(val parent: String?, val attributes: Map<String, String>)

    private class ResTable(
        resRoots: List<Path>, resValues: List<JsonObject>, private val prefix: String, nextId: (() -> Int)?,
    ) {
        private val values = valueTypes.associateWith { linkedMapOf<String, MutableMap<String, Any>>() }
        private val versions = mutableMapOf<Triple<String, String, String>, Int>()
        private val files = fileTypes.associateWith { linkedMapOf<String, MutableMap<String, Pair<Path, Qualifiers>>>() }
        private val symbols = resourceTypes.associateWith { sortedSetOf<String>() }
        private val aliases = mutableMapOf<String, MutableMap<String, MutableMap<String, Any>>>()
        private val attributeFormats = mutableMapOf<String, String>()
        private val attributeOptions = mutableMapOf<String, MutableMap<String, Int>>()
        val styleables = linkedMapOf<String, List<String>>()
        val ids: Map<String, Map<String, Int>>
        var dependencies: List<ResTable> = emptyList()
        var resourceLibraries: List<ResTable> = emptyList()
        var namespace = ""

        init {
            for (root in resRoots) for (dir in root.children().sorted()) {
                if (!dir.isDirectory()) continue
                val parts = dir.name.split('-')
                val kind = parts.first()
                val q = Qualifiers(parts.drop(1))
                if (kind == "values") {
                    dir.children().filter { it.extension == "xml" }.sorted().forEach { valuesFile(it, q) }
                } else if (kind in fileTypes) {
                    for (file in dir.children().sorted()) {
                        if (file.isRegularFile() && !file.name.startsWith('.')) {
                            val name = file.name.substringBefore('.')
                            symbols.getValue(kind).add(name)
                            if (kind != "raw" && file.extension == "xml") androidId.findAll(file.readText()).forEach {
                                symbols.getValue("id").add(it.groupValues[1])
                            }
                            if (q.ok) files.getValue(kind).getOrPut(name) { linkedMapOf() }[dir.name] = file to q
                        }
                    }
                }
            }
            for (entry in resValues) {
                val kind = entry.str("type")
                val name = entry.str("name")
                val raw = entry.str("value")
                when (kind) {
                    "string" -> put(kind, name, Qualifiers(emptyList()), resourceText(raw))
                    "bool", "color", "dimen", "integer", "fraction" -> put(kind, name, Qualifiers(emptyList()), raw)
                    in resourceTypes -> symbols.getValue(kind).add(name)
                }
            }
            ids = resourceTypes.filter { symbols.getValue(it).isNotEmpty() }.mapIndexed { index, kind ->
                kind to symbols.getValue(kind).mapIndexed { i, name ->
                    name to (nextId?.invoke() ?: (0x7f000000 or ((index + 1) shl 16) or i))
                }.toMap()
            }.toMap()
        }

        private fun put(kind: String, name: String, q: Qualifiers, value: Any) {
            symbols.getValue(kind).add(name)
            if (!q.ok) return
            storeValue(kind, name, q, value)
        }

        private fun storeValue(kind: String, name: String, q: Qualifiers, value: Any) {
            val identity = Triple(kind, name, q.key)
            if ((versions[identity] ?: -1) > q.version) return
            versions[identity] = q.version
            values.getOrElse(kind) { aliases.getOrPut(kind) { linkedMapOf() } }
                .getOrPut(name) { linkedMapOf() }[q.key] = value
        }

        private fun valuesFile(path: Path, q: Qualifiers) {
            val root = parse(path) ?: return
            for (el in root.elements()) {
                val name = el.getAttribute("name").ifEmpty { continue }
                var tag = el.resourceTag()
                if (tag == "item" && el.getAttribute("type").isNotEmpty()) tag = el.getAttribute("type")
                when (tag) {
                    "string" -> put("string", name, q, resourceText(el))
                    "plurals" -> put("plurals", name, q, el.elements().filter { it.resourceTag() == "item" }.associate {
                        it.attribute("quantity") to resourceText(it)
                    })
                    "string-array", "array", "integer-array" -> put("array", name, q,
                        el.elements().filter { it.resourceTag() == "item" }.map { resourceText(it) })
                    "color", "dimen", "integer", "bool", "fraction" -> {
                        val raw = buildString {
                            for (i in 0 until el.childNodes.length) {
                                val node = el.childNodes.item(i)
                                if (node is Element) break
                                if (node.nodeType == Node.TEXT_NODE || node.nodeType == Node.CDATA_SECTION_NODE) append(node.nodeValue)
                            }
                        }
                        put(tag, name, q, raw.trim())
                    }
                    "style" -> {
                        val parent = el.attribute("parent") ?: name.substringBeforeLast('.', "").takeIf { it.isNotEmpty() }
                        val attributes = el.elements().filter { it.resourceTag() == "item" }.associate {
                            it.getAttribute("name") to it.textContent.trim()
                        }
                        put("style", name.replace('.', '_'), q, Style(parent, attributes))
                    }
                    "attr" -> {
                        readAttribute(el)
                        put(tag, name, q, "")
                    }
                    "id" -> put(tag, name, q, "")
                    "drawable", "mipmap", "font", "raw" -> put(tag, name, q, el.textContent.trim())
                    "declare-styleable" -> {
                        val attrs = el.elements().filter { it.resourceTag() == "attr" }.map { it.getAttribute("name") }
                        el.elements().filter { it.resourceTag() == "attr" }.forEach(::readAttribute)
                        attrs.filter { it.isNotEmpty() && ':' !in it }.forEach { symbols.getValue("attr").add(it) }
                        styleables[name] = attrs.filter { it.isNotEmpty() }
                    }
                    in fileTypes -> symbols.getValue(tag).add(name)
                }
            }
        }

        private fun readAttribute(attribute: Element) {
            val name = attribute.getAttribute("name")
            attribute.attribute("format")?.let { attributeFormats[name] = it }
            for (entry in attribute.elements()) {
                if (entry.resourceTag() != "enum" && entry.resourceTag() != "flag") continue
                attributeOptions.getOrPut(name) { linkedMapOf() }[entry.getAttribute("name")] =
                    parseInteger(entry.getAttribute("value")).toInt()
            }
        }

        fun path(relative: String) = "$prefix$relative"

        fun exportStyles(styles: MutableMap<String, Any>) {
            val visible = listOf(this) + dependencies + resourceLibraries
            for ((name, variants) in values.getValue("style")) {
                val id = ids.getValue("style").getValue(name)
                styles[id.toString()] = variants.mapValues { (_, raw) ->
                    val style = raw as Style
                    val ref = style.parent?.removePrefix("@")?.let { parent ->
                        val type = parent.substringBefore('/', "style")
                        "@$type/${parent.substringAfter('/').replace('.', '_')}"
                    }
                    val parent = ref?.let { resourceId(it, "style") }
                    val attributes = style.attributes.mapValues { (attr, value) ->
                        val id = resourceReference(value)
                        val options = visible.firstNotNullOfOrNull { it.attributeOptions[attr] }
                        val flags = options?.let { names -> value.split('|').map { names[it.trim()] } }
                        val format = visible.firstNotNullOfOrNull { it.attributeFormats[attr] }
                        when {
                            id != null -> id
                            value.startsWith("@android:color/") -> androidColors[value.substringAfter('/')] ?: value
                            flags != null && flags.all { it != null } -> mapOf("int" to flags.filterNotNull().fold(0, Int::or))
                            format == "string" && !value.startsWith('@') && !value.startsWith('?') ->
                                mapOf("string" to unescapeAndroid(value))
                            else -> value
                        }
                    }
                    mapOf("parent" to parent, "attributes" to attributes)
                }
            }
        }

        private fun resourceReference(raw: String): Int? {
            if (!raw.startsWith('@')) return null
            val kind = raw.substringBefore('/').substringAfterLast(':').removePrefix("@")
            return resourceId(raw, kind)
        }

        fun exportValueReferences(references: MutableMap<String, Any>, dimensions: MutableMap<String, Any>) {
            for (byKind in listOf(values, aliases)) for ((kind, names) in byKind) {
                for ((name, variants) in names) {
                    val id = ids[kind]?.get(name)?.toString() ?: continue
                    val links = buildMap {
                        for ((_, qualifier) in files[kind]?.get(name).orEmpty().values) put(qualifier.key, null)
                        for ((key, entry) in variants) {
                            val raw = when (entry) {
                                is String -> entry
                                is StringReference -> entry.raw
                                else -> null
                            }
                            put(key, raw?.let(::resourceReference))
                        }
                    }
                    if (links.values.any { it != null }) references[id] = links
                    if (kind == "dimen") dimensions[id] = variants
                }
            }
        }

        private fun resourceId(input: String, kind: String): Int? =
            reference(input, kind).firstNotNullOfOrNull { (table, name) -> table.ids[kind]?.get(name) }

        private fun reference(input: String, kind: String): List<Pair<ResTable, String>> {
            val ref = Regex("""@(?:(\w[\w.]*):)?${Regex.escape(kind)}/([\w.]+)""").matchEntire(input) ?: return emptyList()
            val (_, pkg, name) = ref.groupValues
            val entry = if (kind == "style") name.replace('.', '_') else name
            return (listOf(this) + dependencies + resourceLibraries)
                .filter { pkg.isEmpty() || it.namespace == pkg }.map { it to entry }
        }

        private fun resolveColor(input: String, night: Boolean, depth: Int = 0): String? {
            val ref = input.trim()
            if (ref.startsWith('#')) return normalizeColor(ref)
            if (depth > 8) return null
            if (ref.startsWith("@android:color/")) {
                val name = ref.substringAfterLast('/')
                return androidColors[name] ?: androidTonalColor(name, night)
            }
            return reference(ref, "color").firstNotNullOfOrNull { (table, name) -> table.color(name, night, depth) }
        }

        private fun color(name: String, night: Boolean, depth: Int): String? {
            val variants = values.getValue("color")[name].orEmpty()
            val raw = (if (night) variants["|night"] as? String else null)?.takeIf { it.isNotEmpty() }
                ?: (variants["|"] as? String)?.takeIf { it.isNotEmpty() } ?: variants.values.firstOrNull() as? String
            if (raw != null) return resolveColor(raw, night, depth + 1)
            val file = files.getValue("color")[name]?.values?.let { candidates ->
                candidates.lastOrNull { it.second.night == night } ?: candidates.firstOrNull()
            }?.first ?: return null
            val color = parse(file)?.elements()?.lastOrNull { it.resourceTag() == "item" }?.getAttributeNS(androidNs, "color")
            return color?.takeIf { it.isNotEmpty() }?.let { resolveColor(it, night, depth + 1) }
        }

        private fun resolveDimen(input: String, depth: Int = 0): Double? {
            val ref = input.trim()
            val match = Regex("""(-?[\d.]+)\s*(dp|dip|sp|px|pt|in|mm)?""").matchEntire(ref)
            if (match != null) {
                val value = match.groupValues[1].toDouble()
                return when (match.groupValues[2]) {
                    "dp", "dip", "sp" -> value
                    "pt" -> value * 160 / 72
                    "in" -> value * 160
                    "mm" -> value * 160 / 25.4
                    else -> value / 2
                }
            }
            if (depth >= 8) return null
            return reference(ref, "dimen").firstNotNullOfOrNull { (table, name) ->
                table.value("dimen", name, "|")?.let { table.resolveDimen(it, depth + 1) }
            }
        }

        private fun value(kind: String, name: String, key: String): String? {
            val variants = values[kind]?.get(name) ?: aliases[kind]?.get(name) ?: return null
            return (variants[key] ?: variants["|"] ?: variants.values.firstOrNull()) as? String
        }

        // The referenced string uses the caller's locale, even when the containing plural or array
        // uses its default variant. Keep resource IDs until lookup selects both variants.
        private fun encodeStringReferences(value: Any?): Any? = when (value) {
            is StringReference -> resourceId(value.raw, "string")?.let { mapOf("ref" to it) } ?: unescapeAndroid(value.raw)
            is Map<*, *> -> value.mapValues { encodeStringReferences(it.value) }
            is List<*> -> value.map(::encodeStringReferences)
            else -> value
        }

        fun export(out: Path, tables: Map<String, MutableMap<String, Any>>) {
            fun id(kind: String, name: String) = ids.getValue(kind).getValue(name).toString()
            for (kind in listOf("string", "plurals", "array")) {
                for ((name, variants) in values.getValue(kind)) {
                    tables.getValue(kind)[id(kind, name)] = variants.mapValues { encodeStringReferences(it.value) }
                }
            }
            for ((name, variants) in values.getValue("color")) {
                val entry = linkedMapOf<String, String>()
                for ((key, raw) in variants) resolveColor(raw as String, key.endsWith("night"))?.let { entry[key] = it }
                val night = resolveColor("@color/$name", true)
                if (night != null && "|night" !in entry && night != entry["|"]) entry["|night"] = night
                tables.getValue("color")[id("color", name)] = entry
            }
            for (name in files.getValue("color").keys - values.getValue("color").keys) {
                val light = color(name, false, 0)
                val night = color(name, true, 0)
                tables.getValue("color")[id("color", name)] = mapOf("|" to light, "|night" to night)
            }
            for ((name, variants) in values.getValue("dimen")) {
                tables.getValue("dimen")[id("dimen", name)] = variants.mapValues { resolveDimen(it.value as String) }
            }
            for (kind in listOf("integer", "bool")) for ((name, variants) in values.getValue(kind)) {
                tables.getValue(kind)[id(kind, name)] = variants.mapValues { (_, raw) ->
                    val value = raw as String
                    if (kind == "bool") value == "true" else parseInteger(value)
                }
            }
            for (kind in listOf("drawable", "mipmap")) for ((name, candidates) in files.getValue(kind)) {
                val variants = candidates.values.flatMap { (file, q) -> exportDrawable(file, q, out) }
                if (variants.isNotEmpty()) tables.getValue("drawable")[id(kind, name)] = variants
                val animations = candidates.values.filter { (file, _) -> file.extension == "xml" }.mapNotNull { (file, q) ->
                    val animation = exportAnimatedVector(file, q, out) ?: return@mapNotNull null
                    q.key to animation
                }
                if (animations.isNotEmpty()) tables.getValue("animatedVector")[id(kind, name)] = animations.toMap()
            }
            for ((name, candidates) in files.getValue("font")) {
                val path = exportFont(candidates.values.toList(), out, setOf(name))
                if (path != null) tables.getValue("font")[id("font", name)] = path
            }
            for ((name, candidates) in files.getValue("raw")) {
                val file = candidates.values.firstOrNull { !it.second.night && it.second.locale.isEmpty() }?.first
                    ?: candidates.values.first().first
                val path = path("raw/${file.name}")
                copy(file, out / path)
                tables.getValue("raw")[id("raw", name)] = path
            }
        }

        fun exportAliases(tables: Map<String, MutableMap<String, Any>>) {
            for ((kind, names) in aliases) for (name in names.keys) {
                val data = tables.getValue(if (kind == "mipmap") "drawable" else kind)
                fun resolve(table: ResTable, entry: String, depth: Int): Any? {
                    val id = table.ids[kind]?.get(entry) ?: return null
                    data[id.toString()]?.let { return it }
                    if (depth >= 8) return null
                    val target = table.value(kind, entry, "|") ?: return null
                    return table.reference(target, kind).firstNotNullOfOrNull { (next, key) -> resolve(next, key, depth + 1) }
                }
                resolve(this, name, 0)?.let { data[ids.getValue(kind).getValue(name).toString()] = it }
            }
        }

        private fun parseInteger(value: String): Number {
            if (!value.matches(Regex("""-?(0x)?[\da-fA-F]+"""))) return 0
            val unsigned = value.removePrefix("-")
            val number = if (unsigned.startsWith("0x")) unsigned.drop(2).toBigIntegerOrNull(16) else unsigned.toBigIntegerOrNull()
            if (number == null) return 0
            return if (value.startsWith('-')) -number else number
        }

        private fun exportDrawable(file: Path, q: Qualifiers, out: Path): List<Map<String, Any>> {
            val relDir = file.parent.name
            val ext = file.extension.lowercase()
            val path = path("$relDir/${file.name}")
            val dest = out / path
            fun variant(path: String, night: Boolean, dpi: Int) = linkedMapOf("path" to path, "night" to night, "dpi" to dpi)
            if (ext in setOf("png", "jpg", "jpeg", "webp", "gif", "bmp")) {
                dest.parent.createDirectories()
                file.copyFile(dest)
                return listOf(variant(path, q.night, q.dpi ?: 160))
            }
            if (ext != "xml") return emptyList()
            val text = file.readText()
            if (parse(InputSource(StringReader(text)))?.resourceTag() != "vector") return emptyList()
            val light = inlineVector(text, q.night)
            dest.parent.createDirectories()
            dest.writeText(light)
            val result = mutableListOf<Map<String, Any>>(variant(path, q.night, 0))
            if (!q.night) {
                val night = inlineVector(text, true)
                if (night != light) {
                    val generated = path("$relDir-night-gen")
                    (out / generated).createDirectories()
                    (out / generated / file.name).writeText(night)
                    result += variant("$generated/${file.name}", true, 0)
                }
            }
            return result
        }

        private fun inlineVector(text: String, night: Boolean): String {
            val color = Regex("""(android:(?:\w*[cC]olor\w*|tint)=)"(@(?:[\w.]+:)?color/\w+)"""")
            val dimen = Regex("""(android:\w+=)"(@(?:[\w.]+:)?dimen/\w+)"""")
            return text.replace(color) { m ->
                val value = resolveColor(m.groupValues[2], night) ?: "#FF000000"
                "${m.groupValues[1]}\"$value\""
            }.replace(dimen) { m ->
                val value = resolveDimen(m.groupValues[2])
                if (value == null) m.value else "${m.groupValues[1]}\"${general(value)}dp\""
            }.replace(Regex("""\s+android:\w+="\?[^"]*""""), "")
        }

        private fun exportAnimatedVector(file: Path, q: Qualifiers, out: Path): Map<String, Any>? {
            val text = file.readText()
            if ("<animated-vector" !in text) return null
            val root = parse(InputSource(StringReader(text)))?.takeIf { it.resourceTag() == "animated-vector" } ?: return null
            fun Element.android(name: String) = getAttributeNS(androidNs, name)
            fun Element.inline(name: String) = elements().firstOrNull {
                it.namespaceURI == aaptNs && it.localName == "attr" && it.getAttribute("name") == "android:$name"
            }?.elements()?.singleOrNull()
            fun findFile(reference: String, kind: String): Element? =
                reference(reference, kind).firstNotNullOfOrNull { (table, name) ->
                    val variants = table.files[kind]?.get(name).orEmpty().values
                    val best = variants.firstOrNull { (_, qualifier) -> qualifier.key == q.key }
                        ?: variants.firstOrNull { (_, qualifier) -> qualifier.key == "|" }
                    best?.first?.let { parse(it) }
                }

            fun animator(element: Element): Map<String, Any>? = when (element.resourceTag()) {
                "set" -> {
                    val children = element.elements().mapNotNull(::animator)
                    mapOf("set" to children, "ordering" to element.android("ordering"))
                }
                "objectAnimator" -> {
                    val attributes = element.attributes
                    (0 until attributes.length).map { attributes.item(it) }.filter { it.namespaceURI == androidNs }
                        .associate { it.localName to it.nodeValue }
                }
                else -> null
            }

            val vector = root.inline("drawable") ?: findFile(root.android("drawable"), "drawable") ?: return null
            if (vector.resourceTag() != "vector") return null
            val targets = root.elements().filter { it.resourceTag() == "target" }.map { target ->
                val animation = target.inline("animation") ?: findFile(target.android("animation"), "animator") ?: return null
                mapOf("name" to target.android("name"), "animator" to (animator(animation) ?: return null))
            }
            val xml = StringWriter()
            TransformerFactory.newInstance().newTransformer().transform(DOMSource(vector), StreamResult(xml))
            val path = path("${file.parent.name}/${file.nameWithoutExtension}.vector.xml")
            val dest = out / path
            dest.parent.createDirectories()
            dest.writeText(inlineVector(xml.toString(), q.night))
            return mapOf("path" to path, "targets" to targets)
        }

        private fun exportFont(candidates: List<Pair<Path, Qualifiers>>, out: Path, seen: Set<String>): String? {
            for ((file, _) in candidates) when (file.extension.lowercase()) {
                "ttf", "otf" -> {
                    val path = path("font/${file.name}")
                    copy(file, out / path)
                    return path
                }
                "xml" -> {
                    val first = parse(file)?.elements()?.firstOrNull { it.resourceTag() == "font" } ?: return null
                    val ref = first.getAttributeNS(androidNs, "font").ifEmpty { first.getAttributeNS(autoNs, "font") }
                    for ((table, target) in reference(ref, "font")) {
                        val key = "${table.prefix}$target"
                        if (key in seen) continue
                        val candidates = table.files.getValue("font")[target]?.values.orEmpty().toList()
                        table.exportFont(candidates, out, seen + key)?.let { return it }
                    }
                }
            }
            return null
        }
    }

    fun export(graph: LiveModules, generated: Path, out: Path, fallbackFonts: List<Path>,
               libraryResources: Map<String, Path> = emptyMap(), previewTheme: String = "", previewThemeNight: String = "") {
        out.removeTree()
        out.createDirectories()
        var nextId = 0x7f010000
        val multiModule = graph.modules.size > 1 || libraryResources.isNotEmpty()
        val tables = graph.modules.mapIndexed { index, module ->
            ResTable(module.res, module.resValues, if (multiModule) "modules/$index/" else "",
                if (multiModule) ({ nextId++ }) else null).apply { namespace = module.namespace }
        }
        val byPath = graph.modules.map { it.path }.zip(tables).toMap()
        for ((module, table) in graph.modules.zip(tables)) {
            table.dependencies = graph.dependenciesOf(module).map { byPath.getValue(it.path) }
        }
        val libraries = libraryResources.entries.mapIndexed { index, (namespace, resources) ->
            val table = ResTable(listOf(resources), emptyList(), "libraries/$index/", { nextId++ })
            table.namespace = namespace
            val directory = generated / namespace.replace('.', '/')
            directory.createDirectories()
            (directory / "R.kt").writeText(kotlinR(namespace, "R", listOf(table)))
            table
        }
        for (table in tables) table.resourceLibraries = libraries
        for (table in libraries) table.resourceLibraries = libraries.filter { it !== table }

        fun writeSymbols(module: LiveModule, suffix: String) {
            val table = byPath.getValue(module.path)
            val visible = listOf(table) + if (module.nonTransitiveRClass) emptyList() else table.dependencies
            val directory = generated / module.namespace.replace('.', '/')
            directory.createDirectories()
            (directory / "R$suffix.kt").writeText(kotlinR(module.namespace, "R$suffix", visible))
            val fields = module.buildConfig
            if (fields.isNotEmpty()) (directory / "BuildConfig$suffix.kt").writeText(buildString {
                appendLine("package ${module.namespace}")
                appendLine()
                appendLine("object BuildConfig$suffix {")
                for ((name, entry) in fields) {
                    val field = entry.obj
                    val (type, value) = buildConfigValue(field.str("type"), field.str("value")) ?: continue
                    val alternate = module.buildConfigByRoot.mapNotNull { (root, config) ->
                        val variant = config.obj(name)
                        val parsed = buildConfigValue(variant.str("type"), variant.str("value"))
                        if (parsed == null || parsed.second == value) null else root to parsed
                    }
                    if (alternate.isNotEmpty()) {
                        val propertyType = if (alternate.any { it.second.first.endsWith('?') }) type.trimEnd('?') + "?" else type
                        appendLine("    val ${identifier(name)}: $propertyType")
                        appendLine("        get() = when (mirror.live.previewModule) {")
                        for ((variantValue, roots) in alternate.groupBy({ it.second.second }, { it.first })) {
                            appendLine("            ${roots.joinToString { json(it).replace("$", "\\$") }} -> $variantValue")
                        }
                        appendLine("            else -> $value")
                        appendLine("        }")
                        continue
                    }
                    val modifier = if (type.endsWith('?') || type.startsWith("Array") || type.endsWith("Array")) "val" else "const val"
                    appendLine("    $modifier ${identifier(name)}: $type = $value")
                }
                appendLine("}")
            })
        }
        // Independent APKs in the same Gradle build can share a namespace with different resources.
        val namespaces = graph.modules.filter { it.namespace.isNotEmpty() }.groupBy { it.namespace }
        for (modules in namespaces.values) {
            writeSymbols(modules.first(), "")
            for (module in modules) graph.sharedNamespaces[module.path]?.let { writeSymbols(module, "_$it") }
        }

        val kinds = listOf("string", "plurals", "array", "color", "dimen", "integer", "bool", "drawable", "font", "raw",
            "animatedVector")
        val data = kinds.associateWith { linkedMapOf<String, Any>() }
        val assets = linkedMapOf<String, Map<String, String>>()
        val names = linkedMapOf<String, String>()
        val styles = linkedMapOf<String, Any>()
        val references = linkedMapOf<String, Any>()
        val dimensions = linkedMapOf<String, Any>()
        for ((module, table) in graph.modules.zip(tables)) {
            table.export(out, data)
            table.exportStyles(styles)
            for ((kind, ids) in table.ids) for ((name, id) in ids) names[id.toString()] = "$kind/$name"
            val files = linkedMapOf<String, Path>()
            for (root in module.assets) for (file in root.walk().filter { it.isRegularFile() }) {
                val relative = file.relativeTo(root).toString()
                if (!relative.startsWith("composeResources/")) files[relative] = file
            }
            if (files.isNotEmpty()) assets[module.path] = files.mapValues { (relative, file) ->
                val path = table.path("assets/$relative")
                copy(file, out / path)
                path
            }
        }
        for (table in libraries) {
            table.export(out, data)
            table.exportStyles(styles)
            for ((kind, ids) in table.ids) for ((name, id) in ids) names[id.toString()] = "$kind/$name"
        }
        for (table in tables + libraries) {
            table.exportAliases(data)
            table.exportValueReferences(references, dimensions)
        }
        val resourcePackages = (tables + libraries).mapNotNull { table ->
            val ids = table.ids.values.flatMap { it.values }
            if (ids.isEmpty() || table.namespace.isEmpty()) null
            else mapOf("first" to ids.min(), "last" to ids.max(), "name" to table.namespace)
        }
        val fallback = fallbackFonts.map { font ->
            val path = "system/${font.name}"
            copy(font, out / path)
            path
        }
        (out / "values.json").writeText(json(data + mapOf(
            "assets" to assets, "fallbackFonts" to fallback, "names" to names, "style" to styles,
            "packages" to resourcePackages, "references" to references, "dimensionValues" to dimensions,
            "previewTheme" to previewTheme, "previewThemeNight" to previewThemeNight,
            "applicationIds" to graph.modules.filter { it.applicationId.isNotEmpty() }.associate { it.path to it.applicationId },
            "fileProviderRoots" to fileProviderRoots(graph)),
            compact = true, ascii = false))
    }

    private fun identifier(name: String) = if (name in kotlinKeywords) "`$name`" else name
    private fun resourceField(name: String) = name.replace(Regex("""[^\p{L}\p{N}_]"""), "_")

    private fun kotlinR(namespace: String, name: String, tables: List<ResTable>): String = buildString {
        appendLine("package $namespace")
        appendLine()
        appendLine("// Generated by mirror live from the selected Android resource sets.")
        appendLine("@Suppress(\"ClassName\", \"ObjectPropertyName\")")
        appendLine("object $name {")
        for (kind in resourceTypes) {
            val names = linkedMapOf<String, Int>()
            for (table in tables) table.ids[kind]?.forEach { (name, id) -> names.putIfAbsent(resourceField(name), id) }
            if (names.isEmpty()) continue
            appendLine("    object $kind {")
            for ((name, id) in names) appendLine("        const val ${identifier(name)}: Int = 0x${id.toString(16)}")
            appendLine("    }")
        }
        val styleables = tables.asReversed().flatMap { it.styleables.entries }.associate { it.toPair() }
        if (styleables.isNotEmpty()) {
            appendLine("    object styleable {")
            for ((raw, attrs) in styleables) {
                val name = resourceField(raw)
                val ids = attrs.map { attr -> tables.firstNotNullOfOrNull { it.ids["attr"]?.get(attr) } ?: 0 }
                appendLine("        val ${identifier(name)} = intArrayOf(${ids.joinToString()})")
                attrs.forEachIndexed { index, attr ->
                    val field = resourceField(attr)
                    appendLine("        const val ${identifier("${name}_$field")} = $index")
                }
            }
            appendLine("    }")
        }
        appendLine("}")
    }

    private fun buildConfigValue(type: String, value: String): Pair<String, String>? = when (type.removePrefix("java.lang.")) {
        "String" -> if (value == "null") "String?" to "null" else "String" to value.replace("$", "\\$")
        "boolean" -> "Boolean" to value
        "char" -> "Char" to value
        "byte" -> "Byte" to value
        "short" -> "Short" to value
        "int" -> "Int" to value
        "long" -> "Long" to (value.removeSuffix("l").removeSuffix("L") + "L")
        "float" -> "Float" to (value.removeSuffix("F").removeSuffix("f") + "f")
        "double" -> "Double" to value.trimEnd('d', 'D').let { if (it.all { c -> c == '-' || c.isDigit() }) "$it.0" else it }
        else -> null
    }

    private fun copy(file: Path, dest: Path) {
        dest.parent.createDirectories()
        file.copyFile(dest)
    }

    private fun normalizeColor(color: String): String {
        var hex = color.trim().trimStart('#')
        if (hex.length in 3..4) hex = hex.map { "$it$it" }.joinToString("")
        if (hex.length == 6) hex = "FF$hex"
        return "#" + hex.uppercase()
    }
}
