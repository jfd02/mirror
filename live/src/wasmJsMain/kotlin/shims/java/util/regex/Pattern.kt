package java.util.regex

import kotlin.js.JsAny

class Pattern private constructor(
    private val source: String,
    private val flags: Int,
    internal val regex: Regex,
    private val expression: String,
    private val engineFlags: String,
) {
    fun matcher(input: CharSequence): Matcher = Matcher(this, input)
    fun pattern(): String = source
    fun flags(): Int = flags
    override fun toString(): String = source
    internal val groups = captureCount(expression, engineFlags)

    internal fun groupIndices(input: String, start: Int, entire: Boolean): JsAny? =
        indices(expression, engineFlags, input, start, entire)

    companion object {
        const val UNIX_LINES = 0x01
        const val CASE_INSENSITIVE = 0x02
        const val MULTILINE = 0x08
        const val LITERAL = 0x10
        const val DOTALL = 0x20
        const val UNICODE_CASE = 0x40

        fun compile(regex: String): Pattern = compile(regex, 0)

        fun compile(regex: String, flags: Int): Pattern {
            val supported = UNIX_LINES or CASE_INSENSITIVE or MULTILINE or LITERAL or DOTALL or UNICODE_CASE
            require(flags and supported.inv() == 0) { "Unsupported regex flags: ${flags and supported.inv()}" }
            val useUnicodeCase = flags and CASE_INSENSITIVE != 0 && flags and UNICODE_CASE != 0
            val syntax = JavaRegexSyntax(flags)
            val expression = syntax.translate(regex)
            val compiled = try {
                Regex(expression, if (useUnicodeCase) setOf(RegexOption.IGNORE_CASE) else emptySet())
            } catch (error: Throwable) {
                throw PatternSyntaxException(error.message ?: "Invalid regular expression", regex, -1)
            }
            return Pattern(regex, flags, compiled, expression, if (useUnicodeCase) "i" else "")
        }

        fun matches(regex: String, input: CharSequence): Boolean = compile(regex).matcher(input).matches()

        fun quote(input: String): String = "\\Q" + input.replace("\\E", "\\E\\\\E\\Q") + "\\E"
    }
}

class PatternSyntaxException(val description: String, val pattern: String, val index: Int) :
    IllegalArgumentException(
        if (index < 0) "$description\n$pattern" else "$description near index $index\n$pattern\n${" ".repeat(index)}^",
    )

class Matcher internal constructor(private val pattern: Pattern, input: CharSequence) {
    private var input = input.toString()
    private var match: MatchResult? = null
    private var nextIndex = 0
    private var entire = false
    private var positionData: JsAny? = null

    fun pattern(): Pattern = pattern

    fun matches(): Boolean {
        entire = true
        return record(pattern.regex.matchEntire(input))
    }

    fun lookingAt(): Boolean {
        entire = false
        return record(pattern.regex.matchAt(input, 0))
    }

    fun find(): Boolean {
        entire = false
        return record(if (nextIndex <= input.length) pattern.regex.find(input, nextIndex) else null)
    }

    fun find(start: Int): Boolean {
        if (start !in 0..input.length) throw IndexOutOfBoundsException("Illegal start index: $start")
        reset()
        nextIndex = start
        return find()
    }

    fun reset(): Matcher = apply {
        match = null
        positionData = null
        nextIndex = 0
    }

    fun reset(input: CharSequence): Matcher {
        this.input = input.toString()
        return reset()
    }

    fun groupCount(): Int = pattern.groups
    fun group(index: Int = 0): String? = currentMatch().groups[index]?.value
    fun group(name: String): String? = groupValue(positions(), name)
    fun start(): Int = currentMatch().range.first
    fun end(): Int = currentMatch().range.last + 1
    fun start(index: Int): Int = if (index == 0) start() else numberedPosition(positions(), index, false)
    fun end(index: Int): Int = if (index == 0) end() else numberedPosition(positions(), index, true)
    fun start(name: String): Int = namedPosition(positions(), name, false)
    fun end(name: String): Int = namedPosition(positions(), name, true)

    fun replaceAll(replacement: String): String = replace(replacement, firstOnly = false)
    fun replaceFirst(replacement: String): String = replace(replacement, firstOnly = true)

    private fun replace(replacement: String, firstOnly: Boolean): String {
        reset()
        var copied = 0
        return buildString {
            while (find()) {
                append(input, copied, start())
                appendReplacement(replacement)
                copied = end()
                if (firstOnly) break
            }
            append(input, copied, input.length)
        }
    }

    private fun StringBuilder.appendReplacement(replacement: String) {
        var index = 0
        while (index < replacement.length) {
            when (val char = replacement[index++]) {
                '\\' -> {
                    require(index < replacement.length) { "character to be escaped is missing" }
                    append(replacement[index++])
                }
                '$' -> {
                    require(index < replacement.length) { "Illegal group reference: group index is missing" }
                    if (replacement[index] == '{') {
                        val first = ++index
                        index = replacement.indexOf('}', first)
                        require(index >= 0) { "named capturing group is missing trailing '}'" }
                        val name = replacement.substring(first, index++)
                        require(name.isNotEmpty()) { "named capturing group has 0 length name" }
                        append(group(name).orEmpty())
                    } else {
                        require(replacement[index] in '0'..'9') { "Illegal group reference" }
                        var group = replacement[index++] - '0'
                        while (index < replacement.length && replacement[index] in '0'..'9') {
                            val digit = replacement[index] - '0'
                            if (group > (groupCount() - digit) / 10 || group * 10 + digit > groupCount()) break
                            group = group * 10 + digit
                            index++
                        }
                        append(group(group).orEmpty())
                    }
                }
                else -> append(char)
            }
        }
    }

    private fun currentMatch(): MatchResult = checkNotNull(match) { "No match found" }

    private fun positions(): JsAny {
        currentMatch()
        return positionData ?: checkNotNull(pattern.groupIndices(input, start(), entire)).also { positionData = it }
    }

    private fun record(result: MatchResult?): Boolean {
        match = result
        positionData = null
        nextIndex = if (result == null) input.length + 1 else result.range.first + maxOf(1, result.value.length)
        return result != null
    }

    private fun groupValue(match: JsAny, name: String): String? {
        require(hasGroup(match, name)) { "No group with name <$name>" }
        return namedValue(match, name)
    }

    private fun numberedPosition(match: JsAny, index: Int, end: Boolean): Int {
        if (index !in 0..groupCount()) throw IndexOutOfBoundsException("No group $index")
        return numberedIndex(match, index, end)
    }

    private fun namedPosition(match: JsAny, name: String, end: Boolean): Int {
        require(hasGroup(match, name)) { "No group with name <$name>" }
        return namedIndex(match, name, end)
    }

    companion object {
        fun quoteReplacement(text: String): String = buildString {
            for (char in text) {
                if (char == '\\' || char == '$') append('\\')
                append(char)
            }
        }
    }
}

@JsFun("(pattern, flags) => new RegExp('(?:' + pattern + ')|', 'u' + flags).exec('').length - 1")
private external fun captureCount(pattern: String, flags: String): Int

@JsFun("""(pattern, flags, input, start, entire) => {
  const source = entire ? '(?:' + pattern + ')(?![\\s\\S])' : pattern;
  const regex = new RegExp(source, 'duy' + flags);
  regex.lastIndex = start;
  return regex.exec(input);
}""")
private external fun indices(pattern: String, flags: String, input: String, start: Int, entire: Boolean): JsAny?

@JsFun("(match, name) => match.groups != null && Object.prototype.hasOwnProperty.call(match.groups, name)")
private external fun hasGroup(match: JsAny, name: String): Boolean

@JsFun("(match, name) => match.groups[name] ?? null")
private external fun namedValue(match: JsAny, name: String): String?

@JsFun("(match, index, end) => match.indices[index]?.[end ? 1 : 0] ?? -1")
private external fun numberedIndex(match: JsAny, index: Int, end: Boolean): Int

@JsFun("(match, name, end) => match.indices.groups[name]?.[end ? 1 : 0] ?? -1")
private external fun namedIndex(match: JsAny, name: String, end: Boolean): Int

private class JavaRegexSyntax(flags: Int) {
    private val asciiCase = flags and Pattern.CASE_INSENSITIVE != 0 && flags and Pattern.UNICODE_CASE == 0
    private val unicodeCase = flags and Pattern.CASE_INSENSITIVE != 0 && flags and Pattern.UNICODE_CASE != 0
    private val literal = flags and Pattern.LITERAL != 0
    private val multiline = flags and Pattern.MULTILINE != 0
    private val dotAll = flags and Pattern.DOTALL != 0
    private val unixLines = flags and Pattern.UNIX_LINES != 0

    fun translate(source: String): String = buildString {
        if (literal) {
            source.forEach { appendLiteral(it) }
            return@buildString
        }

        var index = 0
        while (index < source.length) {
            when (val char = source[index++]) {
                '\\' -> index = appendEscape(source, index, inClass = false)
                '[' -> index = appendClass(source, index)
                '.' -> append(when {
                    dotAll -> "[\\s\\S]"
                    unixLines -> "[^\\n]"
                    else -> "[^\\n\\r\\u0085\\u2028\\u2029]"
                })
                '^' -> append(startAnchor())
                '$' -> append(endAnchor(multiline))
                '(' -> if (source.startsWith("?<", index) && source.getOrNull(index + 2) !in listOf('=', '!')) {
                    val close = source.indexOf('>', index + 2)
                    if (close < 0) throw PatternSyntaxException("Unclosed named group", source, index)
                    append('(')
                    append(source, index, close + 1)
                    index = close + 1
                } else append(char)
                else -> if (foldLiteral(char)) appendLiteral(char) else append(char)
            }
        }
    }

    private fun StringBuilder.appendEscape(source: String, offset: Int, inClass: Boolean): Int {
        val next = source.getOrNull(offset) ?: throw PatternSyntaxException("Trailing backslash", source, offset - 1)
        when (next) {
            'Q' -> {
                val close = source.indexOf("\\E", offset + 1)
                val end = if (close < 0) source.length else close
                for (i in offset + 1 until end) appendLiteral(source[i], inClass)
                return if (close < 0) end else end + 2
            }
            'p', 'P', 'k' -> {
                val close = source.indexOf(if (next == 'k') '>' else '}', offset + 1)
                if (close > offset) {
                    append('\\')
                    append(source, offset, close + 1)
                    return close + 1
                }
            }
            'u', 'x' -> {
                val digits = if (next == 'u') 4 else 2
                if (next == 'x' && source.getOrNull(offset + 1) == '{') {
                    val end = source.indexOf('}', offset + 2)
                    if (end > offset) {
                        val hex = source.substring(offset + 2, end)
                        val code = hex.toIntOrNull(16)
                        if (code != null && code <= Char.MAX_VALUE.code && foldLiteral(code.toChar())) {
                            appendLiteral(code.toChar(), inClass)
                        } else append("\\u{$hex}")
                        return end + 1
                    }
                }
                val end = offset + 1 + digits
                if (end <= source.length) {
                    val code = source.substring(offset + 1, end).toIntOrNull(16)
                    if (code != null) {
                        if (foldLiteral(code.toChar())) {
                            appendLiteral(code.toChar(), inClass)
                        } else {
                            append('\\')
                            append(source, offset, end)
                        }
                        return end
                    }
                }
            }
            's', 'S' -> if (!inClass || next == 's') {
                if (!inClass) append(if (next == 'S') "[^" else "[")
                append(" \\t\\n\\x0b\\f\\r")
                if (!inClass) append(']')
                return offset + 1
            }
            'R' -> if (!inClass) {
                append("(?:\\r\\n|[\\n\\x0b\\f\\r\\u0085\\u2028\\u2029])")
                return offset + 1
            }
            'A', 'Z', 'z' -> if (!inClass) {
                append(when (next) {
                    'A' -> "(?<![\\s\\S])"
                    'Z' -> endAnchor(false)
                    else -> "(?![\\s\\S])"
                })
                return offset + 1
            }
            'e' -> {
                append("\\x1b")
                return offset + 1
            }
        }
        // Java permits quoting any ASCII punctuation, while ECMAScript's unicode mode only
        // permits identity escapes for actual regex metacharacters.
        if (!next.isLetterOrDigit()) appendLiteral(next, inClass)
        else {
            append('\\')
            append(next)
        }
        return offset + 1
    }

    private fun StringBuilder.appendClass(source: String, offset: Int): Int {
        append('[')
        var index = offset
        if (source.getOrNull(index) == '^') {
            append('^')
            index++
        }
        if (source.getOrNull(index) == ']') {
            append("\\]")
            index++
        }
        while (index < source.length) {
            val char = source[index++]
            if (char == ']') {
                append(']')
                return index
            }
            if (char == '\\') {
                index = appendEscape(source, index, inClass = true)
                continue
            }
            val end = source.getOrNull(index + 1)
            if (source.getOrNull(index) == '-' && end != null && end != ']' && end != '\\') {
                append(char).append('-').append(end)
                if (asciiCase && char <= end) {
                    for (letter in 'A'..'Z') {
                        val lower = letter.lowercaseChar()
                        if ((letter in char..end) != (lower in char..end)) {
                            append(if (letter in char..end) lower else letter)
                        }
                    }
                }
                if (unicodeCase && "iI\u0130\u0131".any { it in char..end }) append("iI\u0130\u0131")
                index += 2
            } else if (foldLiteral(char)) appendLiteral(char, inClass = true)
            else append(char)
        }
        throw PatternSyntaxException("Unclosed character class", source, offset - 1)
    }

    private fun StringBuilder.appendLiteral(char: Char, inClass: Boolean = false) {
        if (foldLiteral(char)) {
            if (!inClass) append('[')
            if (unicodeCase) append("iI\u0130\u0131") else append(char.lowercaseChar()).append(char.uppercaseChar())
            if (!inClass) append(']')
        } else {
            if (char in "\\.^$|?*+()[]{}" || inClass && char == '-') append('\\')
            append(char)
        }
    }

    private fun Char.isAsciiLetter() = this in 'a'..'z' || this in 'A'..'Z'
    private fun foldLiteral(char: Char) = asciiCase && char.isAsciiLetter() || unicodeCase && char in "iI\u0130\u0131"

    private fun startAnchor(): String = when {
        !multiline -> "(?<![\\s\\S])"
        unixLines -> "(?=[\\s\\S])(?:(?<![\\s\\S])|(?<=\\n))"
        else -> "(?=[\\s\\S])(?:(?<![\\s\\S])|(?<=[\\n\\u0085\\u2028\\u2029])|(?<=\\r)(?!\\n))"
    }

    private fun endAnchor(multiline: Boolean): String {
        val line = if (unixLines) "\\n" else "\\r\\n?|(?<!\\r)\\n|[\\u0085\\u2028\\u2029]"
        val suffix = if (multiline) "" else "(?![\\s\\S])"
        return "(?:(?![\\s\\S])|(?=(?:$line)$suffix))"
    }
}
