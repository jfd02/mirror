package mirror.cli

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import java.math.BigInteger

/** Top-level items and annotation arguments, using Kotlin's usual column-zero declaration layout. */
internal object KotlinScan {
    private val name = Regex("""\b(fun|val|var|class|object|interface|typealias)\s+(?:<[^>]*>\s*)?(?:([\w.<>?, ]+?)\.)?`?(\w+)`?""")
    private val character = Regex("""'(?:\\u[0-9a-fA-F]{4}|\\.|[^'\\])'""")
    private val leadingAnnotation = Regex("""@[\w.:]+""")
    private val annotation = Regex("""@([\w.]+)""")
    private val privateModifier = Regex("""^(?:\w+\s+)*private\b""")
    private val argument = Regex("""^(\w+)\s*=(?!=)\s*(.*)$""", RegexOption.DOT_MATCHES_ALL)

    fun codeMask(text: String, includeTemplates: Boolean = false): String = Mask(text, includeTemplates).result()

    fun hasLineComment(text: String): Boolean {
        val mask = Mask(text)
        mask.result()
        return mask.hasLineComment
    }

    private class Mask(private val text: String, private val includeTemplates: Boolean = false) {
        private val out = text.toCharArray()
        var hasLineComment = false
            private set

        fun result(): String {
            val templates = if (includeTemplates) mutableListOf<IntRange>() else null
            var i = 0
            while (i < text.length) {
                val end = when {
                    text.startsWith("//", i) -> {
                        hasLineComment = true
                        nextLine(i)
                    }
                    text.startsWith("/*", i) -> blockComment(i)
                    text.startsWith("\"\"\"", i) -> string(i + 3, true, templates)
                    text[i] == '"' -> string(i + 1, false, templates)
                    text[i] == '\'' -> character.matchAt(text, i)?.range?.last?.plus(1) ?: i + 1
                    else -> {
                        i++
                        continue
                    }
                }
                for (k in i until end) if (out[k] != '\n') out[k] = ' '
                i = end
            }
            for (range in templates.orEmpty()) {
                val expression = Mask(text.substring(range), includeTemplates = true).result()
                expression.toCharArray().copyInto(out, range.first)
            }
            return out.concatToString()
        }

        private fun nextLine(i: Int) = text.indexOf('\n', i).takeIf { it >= 0 } ?: text.length

        private fun blockComment(start: Int): Int {
            var depth = 1
            var i = start + 2
            while (i < text.length) {
                when {
                    text.startsWith("/*", i) -> {
                        depth++
                        i += 2
                    }
                    text.startsWith("*/", i) -> {
                        depth--
                        i += 2
                        if (depth == 0) return i
                    }
                    else -> i++
                }
            }
            return text.length
        }

        private fun string(start: Int, raw: Boolean, templates: MutableList<IntRange>? = null): Int {
            var i = start
            while (i < text.length) {
                if (raw) {
                    if (text.startsWith("\"\"\"", i)) {
                        i += 3
                        while (text.getOrNull(i) == '"') i++
                        return i
                    }
                } else when (text[i]) {
                    '\\' -> {
                        i += 2
                        continue
                    }
                    '"' -> return i + 1
                    '\n' -> return i
                }
                if (text.startsWith("\${", i)) {
                    val end = template(i + 2)
                    if (end > i + 3) templates?.add(i + 2 until end - 1)
                    i = end
                } else {
                    i++
                }
            }
            return text.length
        }

        private fun template(start: Int): Int {
            var depth = 0
            var i = start
            while (i < text.length) {
                i = when {
                    text.startsWith("//", i) -> nextLine(i)
                    text.startsWith("/*", i) -> blockComment(i)
                    text.startsWith("\"\"\"", i) -> string(i + 3, true)
                    text[i] == '"' -> string(i + 1, false)
                    else -> {
                        if (text[i] == '{') depth++
                        if (text[i] == '}' && depth-- == 0) return i + 1
                        i + 1
                    }
                }
            }
            return text.length
        }
    }

    data class Item(
        val kind: String, val start: Int, val declLine: Int, var end: Int, val header: String,
        val keyword: String = "", val name: String = "", val receiver: String = "",
        val annotations: List<Pair<String, String?>> = emptyList(), val private: Boolean = false, var overload: Int = -1,
    ) {
        val key: String
            get() {
                if (kind != "decl") return header
                val base = "$keyword " + (if (receiver.isEmpty()) "" else "$receiver.") + name
                return if (overload >= 0) "$base#$overload" else base
            }
    }

    fun items(text: String): List<Item> {
        val lines = text.split('\n')
        val mask = codeMask(text).split('\n')
        val result = mutableListOf<Item>()
        var depth = 0
        var pending: Int? = null
        var current: Item? = null
        var inPendingAnnotation = false

        fun close(upto: Int) {
            val item = current ?: return
            var end = upto
            while (end > item.declLine && lines[end - 1].isBlank()) end--
            item.end = end
            result += item
            current = null
        }

        for ((index, line) in lines.withIndex()) {
            val idx = index + 1
            val code = mask[index]
            val before = depth
            for (ch in code) depth += bracketDelta(ch)
            if (before > 0 || (line.firstOrNull() in listOf(' ', '\t') && line.isNotBlank())) {
                if (inPendingAnnotation && depth == 0) inPendingAnnotation = false
                continue
            }
            val stripped = line.trim()
            if (stripped.isEmpty()) {
                if (current == null && !inPendingAnnotation) pending = null
                continue
            }
            if (code.isBlank()) {
                if (pending == null) pending = idx
                continue
            }
            val kind = when {
                stripped.startsWith("package ") -> "package"
                stripped.startsWith("import ") -> "import"
                stripped.startsWith("@file:") -> "file-annotation"
                else -> null
            }
            if (kind != null) {
                close((pending ?: idx) - 1)
                result += Item(kind, if (kind == "package") pending ?: idx else idx, idx, idx, stripped)
                pending = null
                continue
            }
            val rest = stripLeadingAnnotations(code.trim())
            if (stripped.startsWith('@') && rest.isEmpty()) {
                close((pending ?: idx) - 1)
                if (pending == null) pending = idx
                inPendingAnnotation = depth > 0
                continue
            }
            val start = pending ?: idx
            close(start - 1)
            pending = null
            val match = name.find(rest)
            val annText = lines.subList(start - 1, idx - 1).joinToString("\n") + "\n" +
                line.takeWhile { it.isWhitespace() } + stripped.take((stripped.length - rest.length).coerceAtLeast(0))
            current = Item("decl", start, idx, idx, stripped, match?.groupValues?.get(1).orEmpty(),
                match?.groupValues?.get(3).orEmpty(), match?.groupValues?.get(2).orEmpty().trim(),
                parseAnnotations(annText), privateModifier.containsMatchIn(rest))
        }
        close(lines.size)
        for (same in result.filter { it.kind == "decl" }.groupBy { it.key }.values) {
            if (same.size > 1) same.forEachIndexed { index, item -> item.overload = index }
        }
        return result
    }

    private fun bracketDelta(ch: Char) = when (ch) {
        '(', '[', '{' -> 1
        ')', ']', '}' -> -1
        else -> 0
    }

    data class Parameter(val text: String, val defaultValue: String?, val end: Int) {
        val defaulted get() = defaultValue != null
    }

    fun parameters(text: String): List<Parameter> = buildList {
        val mask = codeMask(text)
        var depth = 0
        var typeArguments = 0
        var start = 0
        var defaultStart: Int? = null
        fun addParameter(end: Int) {
            val parameter = text.substring(start, end).trimEnd()
            if (parameter.isNotBlank()) {
                add(Parameter(parameter.trimStart(), defaultStart?.let { text.substring(it, end).trim() }, start + parameter.length))
            }
            start = end + 1
            defaultStart = null
        }
        for ((i, ch) in mask.withIndex()) {
            depth += bracketDelta(ch)
            if (depth != 0) continue
            when (ch) {
                '<' -> if (defaultStart == null) typeArguments++
                '>' -> if (typeArguments > 0) typeArguments--
                '=' -> if (typeArguments == 0 && defaultStart == null) defaultStart = i + 1
                ',' -> if (typeArguments == 0) addParameter(i)
            }
        }
        addParameter(text.length)
    }

    fun closingParen(mask: String, start: Int): Int {
        var depth = 0
        for (i in start until mask.length) {
            if (mask[i] == '(') depth++
            if (mask[i] == ')' && --depth == 0) return i
        }
        return mask.length
    }

    fun stripLeadingAnnotations(code: String): String {
        var s = code
        while (s.startsWith('@')) {
            val match = leadingAnnotation.matchAt(s, 0) ?: break
            var j = match.range.last + 1
            if (s.getOrNull(j) == '(') {
                j = closingParen(s, j)
                if (j == s.length) return ""
                j++
            }
            s = s.substring(j).trimStart()
        }
        return s
    }

    fun parseAnnotations(text: String): List<Pair<String, String?>> {
        val mask = codeMask(text)
        val out = mutableListOf<Pair<String, String?>>()
        var i = 0
        while (i < mask.length) {
            val match = if (mask[i] == '@') annotation.matchAt(mask, i) else null
            if (match == null) {
                i++
                continue
            }
            var j = match.range.last + 1
            var args: String? = null
            if (mask.getOrNull(j) == '(') {
                val end = closingParen(mask, j)
                args = text.substring(j + 1, end)
                j = end + 1
            }
            out += match.groupValues[1] to args
            i = j
        }
        return out
    }

    fun splitArgs(args: String?): List<Pair<String?, String>> {
        if (args.isNullOrBlank()) return emptyList()
        val parts = mutableListOf<String>()
        var depth = 0
        var last = 0
        for ((i, ch) in codeMask(args).withIndex()) {
            depth += bracketDelta(ch)
            if (ch == ',' && depth == 0) {
                parts += args.substring(last, i)
                last = i + 1
            }
        }
        parts += args.substring(last)
        return parts.map { it.trim() }.filter { it.isNotEmpty() }.map { part ->
            val match = argument.matchEntire(part)
            if (match == null) null to part else match.groupValues[1] to match.groupValues[2].trim()
        }
    }

    /** Constants used in preview annotations, including bitwise mode flags. */
    class Evaluator(private val constants: Map<String, Any>) {
        // Neither alternative consumes the closing quote. A possessive repeat also avoids stack growth on long literals.
        private val token = Regex("""\s*(?:(?<str>"(?:\\.|[^"\\])*+")|(?<num>0[xX][0-9a-fA-F_]+[uU]?[lL]?|\d[\d_]*(?:\.\d+)?(?:[eE][+-]?\d+)?[fFdDlLuU]*|\.\d+[fF]?)|(?<id>[A-Za-z_][\w.]*)|(?<op>\(|\)|\+|-|\|))""")
        private var tokens = emptyList<MatchResult>()
        private var pos = 0

        fun eval(input: String): Any {
            tokens = token.findAll(input).toList()
            pos = 0
            return expr()
        }

        private fun expr(): Any {
            var left = term()
            while (true) {
                val token = tokens.getOrNull(pos) ?: return left
                val word = token.id("id") ?: token.id("op")
                if (word !in listOf("or", "|", "and", "+", "-")) return left
                pos++
                val right = term()
                left = when (word) {
                    "or", "|" -> integer(left).or(integer(right))
                    "and" -> integer(left).and(integer(right))
                    "+" -> when {
                        left is String -> left + spelling(right)
                        left is Double || right is Double -> number(left) + number(right)
                        else -> integer(left) + integer(right)
                    }
                    else -> if (left is Double || right is Double) number(left) - number(right)
                    else integer(left) - integer(right)
                }
            }
        }

        private fun term(): Any {
            val t = tokens.getOrNull(pos++) ?: throw IllegalArgumentException("unexpected end")
            t.id("str")?.let { return unescapeLiteral(it.substring(1, it.length - 1)) }
            t.id("num")?.let { number ->
                val raw = number.replace("_", "")
                if (raw.startsWith("0x", ignoreCase = true)) return raw.drop(2).trimEnd('l', 'L', 'u', 'U').toBigInteger(16)
                if (raw.any { it in ".eE" } || raw.last() in "fFdD") return raw.trimEnd('f', 'F', 'd', 'D').toDouble()
                return raw.trimEnd('l', 'L', 'u', 'U').toBigInteger()
            }
            when (t.id("op")) {
                "(" -> return expr().also { pos++ }
                "-" -> return term().let { if (it is Double) -it else -integer(it) }
            }
            val name = t.id("id") ?: throw IllegalArgumentException("expected a constant")
            if (name == "true" || name == "false") return name == "true"
            for (key in listOf(name, name.substringAfterLast('.'), name.split('.').takeLast(2).joinToString("."))) {
                constants[key]?.let { return it }
            }
            throw IllegalArgumentException("unknown constant $name")
        }

        private fun MatchResult.id(group: String) = (groups as MatchNamedGroupCollection)[group]?.value

        private fun unescapeLiteral(value: String): String = buildString {
            // Annotation literals historically use unicode_escape on their UTF-8 bytes.
            val text = value.toByteArray().toString(Charsets.ISO_8859_1)
            var i = 0
            while (i < text.length) {
                val ch = text[i++]
                if (ch != '\\' || i == text.length) {
                    append(ch)
                    continue
                }
                val escaped = text[i++]
                when (escaped) {
                    'a' -> append('\u0007')
                    'b' -> append('\b')
                    'f' -> append('\u000c')
                    'n' -> append('\n')
                    'r' -> append('\r')
                    't' -> append('\t')
                    'v' -> append('\u000b')
                    '\\', '\'', '"' -> append(escaped)
                    'x', 'u', 'U' -> {
                        val width = when (escaped) { 'x' -> 2; 'u' -> 4; else -> 8 }
                        appendCodePoint(text.substring(i, i + width).toInt(16))
                        i += width
                    }
                    in '0'..'7' -> {
                        val start = i - 1
                        while (i < minOf(text.length, start + 3) && text[i] in '0'..'7') i++
                        append(text.substring(start, i).toInt(8).toChar())
                    }
                    else -> append('\\').append(escaped)
                }
            }
        }
    }

    private fun integer(value: Any): BigInteger = when (value) {
        is BigInteger -> value
        is Number -> BigInteger.valueOf(value.toLong())
        is Boolean -> if (value) BigInteger.ONE else BigInteger.ZERO
        else -> value.toString().toBigInteger()
    }

    internal fun number(value: Any?): Double = when (value) {
        is Number -> value.toDouble()
        is Boolean -> if (value) 1.0 else 0.0
        is JsonElement -> value.str.toDouble()
        else -> value.toString().toDouble()
    }

    internal fun spelling(value: Any?): String = when (value) {
        is Double -> decimal(value)
        is Boolean -> if (value) "True" else "False"
        is JsonPrimitive -> display(value)
        null -> "None"
        else -> value.toString()
    }
}
