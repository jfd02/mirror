/*
 * Copyright (C) 2010 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

// Translated from libcore/json/src/main/java/org/json/JSONTokener.java (android-17.0.0_r2).
package org.json

open class JSONTokener(input: String?) {
    private val source = input?.removePrefix("\ufeff")
    private val input: String get() = source ?: throw NullPointerException()
    private var pos = 0

    open fun nextValue(): Any = when (val c = nextCleanInternal()) {
        -1 -> throw syntaxError("End of input")
        '{'.code -> readObject()
        '['.code -> readArray()
        '\''.code, '"'.code -> nextString(c.toChar())
        else -> {
            pos--
            readLiteral()
        }
    }

    private fun nextCleanInternal(): Int {
        while (pos < input.length) {
            when (val c = input[pos++]) {
                '\t', ' ', '\n', '\r' -> continue
                '/' -> {
                    when (input.getOrNull(pos)) {
                        '*' -> {
                            val end = input.indexOf("*/", ++pos)
                            if (end < 0) throw syntaxError("Unterminated comment")
                            pos = end + 2
                        }
                        '/' -> {
                            pos++
                            skipToEndOfLine()
                        }
                        else -> return c.code
                    }
                }
                '#' -> skipToEndOfLine()
                else -> return c.code
            }
        }
        return -1
    }

    private fun skipToEndOfLine() {
        while (pos < input.length) {
            val c = input[pos++]
            if (c == '\r' || c == '\n') break
        }
    }

    open fun nextString(quote: Char): String {
        var builder: StringBuilder? = null
        var start = pos
        while (pos < input.length) {
            val c = input[pos++]
            if (c == quote) {
                val end = input.substring(start, pos - 1)
                return builder?.append(end)?.toString() ?: end
            }
            if (c == '\\') {
                if (pos == input.length) throw syntaxError("Unterminated escape sequence")
                if (builder == null) builder = StringBuilder()
                builder.append(input, start, pos - 1)
                builder.append(readEscapeCharacter())
                start = pos
            }
        }
        throw syntaxError("Unterminated string")
    }

    private fun readEscapeCharacter(): Char = when (val escaped = input[pos++]) {
        'u' -> {
            if (pos + 4 > input.length) throw syntaxError("Unterminated escape sequence")
            val hex = input.substring(pos, pos + 4)
            pos += 4
            hex.toIntOrNull(16)?.toChar() ?: throw syntaxError("Invalid escape sequence: $hex")
        }
        't' -> '\t'
        'b' -> '\b'
        'n' -> '\n'
        'r' -> '\r'
        'f' -> '\u000c'
        else -> escaped
    }

    private fun readLiteral(): Any {
        val literal = nextToInternal("{}[]/\\:,=;# \t\u000c")
        when {
            literal.isEmpty() -> throw syntaxError("Expected literal value")
            literal.equals("null", ignoreCase = true) -> return JSONObject.NULL
            literal.equals("true", ignoreCase = true) -> return true
            literal.equals("false", ignoreCase = true) -> return false
        }
        if ('.' !in literal) {
            val integral = when {
                literal.startsWith("0x", ignoreCase = true) -> literal.substring(2).toLongOrNull(16)
                literal.startsWith('0') && literal.length > 1 -> literal.substring(1).toLongOrNull(8)
                else -> literal.toLongOrNull()
            }
            if (integral != null) {
                if (integral in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong()) return integral.toInt()
                return integral
            }
        }
        return JSON.parseDouble(literal) ?: literal
    }

    private fun nextToInternal(excluded: String): String {
        val start = pos
        while (pos < input.length) {
            val c = input[pos]
            if (c == '\r' || c == '\n' || c in excluded) break
            pos++
        }
        return input.substring(start, pos)
    }

    private fun readObject(): JSONObject {
        val result = JSONObject()
        val first = nextCleanInternal()
        if (first == '}'.code) return result
        if (first != -1) pos--
        while (true) {
            val name = nextValue()
            if (name !is String) {
                throw syntaxError("Names must be strings, but ${JSON.toString(name)} is of type ${JSON.className(name)}")
            }
            val separator = nextCleanInternal()
            if (separator != ':'.code && separator != '='.code) throw syntaxError("Expected ':' after $name")
            if (input.getOrNull(pos) == '>') pos++
            result.put(name, nextValue())
            when (nextCleanInternal()) {
                '}'.code -> return result
                ';'.code, ','.code -> continue
                else -> throw syntaxError("Unterminated object")
            }
        }
    }

    private fun readArray(): JSONArray {
        val result = JSONArray()
        var hasTrailingSeparator = false
        while (true) {
            when (nextCleanInternal()) {
                -1 -> throw syntaxError("Unterminated array")
                ']'.code -> {
                    if (hasTrailingSeparator) result.put(null)
                    return result
                }
                ','.code, ';'.code -> {
                    result.put(null)
                    hasTrailingSeparator = true
                    continue
                }
                else -> pos--
            }
            result.put(nextValue())
            when (nextCleanInternal()) {
                ']'.code -> return result
                ','.code, ';'.code -> hasTrailingSeparator = true
                else -> throw syntaxError("Unterminated array")
            }
        }
    }

    open fun syntaxError(message: String): JSONException = JSONException(message + this)
    override fun toString(): String = " at character $pos of $source"

    open fun more(): Boolean = pos < input.length
    open fun next(): Char = if (pos < input.length) input[pos++] else '\u0000'
    open fun next(c: Char): Char {
        val result = next()
        if (result != c) throw syntaxError("Expected $c but was $result")
        return result
    }

    open fun nextClean(): Char = nextCleanInternal().let { if (it == -1) '\u0000' else it.toChar() }

    open fun next(length: Int): String {
        if (pos + length > input.length) throw syntaxError("$length is out of bounds")
        val result = input.substring(pos, pos + length)
        pos += length
        return result
    }

    open fun nextTo(excluded: String?): String =
        nextToInternal(excluded ?: throw NullPointerException("excluded == null")).trim { it <= ' ' }

    open fun nextTo(excluded: Char): String = nextToInternal(excluded.toString()).trim { it <= ' ' }

    open fun skipPast(thru: String) {
        val start = input.indexOf(thru, pos)
        pos = if (start < 0) input.length else start + thru.length
    }

    open fun skipTo(to: Char): Char {
        val index = input.indexOf(to, pos)
        if (index < 0) return '\u0000'
        pos = index
        return to
    }

    open fun back() {
        if (--pos == -1) pos = 0
    }

    companion object {
        fun dehexchar(hex: Char): Int = when (hex) {
            in '0'..'9' -> hex - '0'
            in 'A'..'F' -> hex - 'A' + 10
            in 'a'..'f' -> hex - 'a' + 10
            else -> -1
        }
    }
}
