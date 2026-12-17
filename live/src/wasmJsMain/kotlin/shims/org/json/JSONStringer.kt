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

// Translated from libcore/json/src/main/java/org/json/JSONStringer.java (android-17.0.0_r2).
package org.json

import java.lang.NegativeArraySizeException

open class JSONStringer private constructor(private val indent: String?) {
    constructor() : this(null)
    internal constructor(indentSpaces: Int) : this(indentFor(indentSpaces))

    internal enum class Scope {
        EMPTY_ARRAY, NONEMPTY_ARRAY, EMPTY_OBJECT, DANGLING_KEY, NONEMPTY_OBJECT, NULL,
    }

    internal val out = StringBuilder()
    private val stack = mutableListOf<Scope>()

    open fun array(): JSONStringer = open(Scope.EMPTY_ARRAY, "[")
    open fun endArray(): JSONStringer = close(Scope.EMPTY_ARRAY, Scope.NONEMPTY_ARRAY, "]")
    open fun `object`(): JSONStringer = open(Scope.EMPTY_OBJECT, "{")
    open fun endObject(): JSONStringer = close(Scope.EMPTY_OBJECT, Scope.NONEMPTY_OBJECT, "}")

    internal fun open(empty: Scope, openBracket: String): JSONStringer {
        if (stack.isEmpty() && out.isNotEmpty()) throw JSONException("Nesting problem: multiple top-level roots")
        beforeValue()
        stack.add(empty)
        out.append(openBracket)
        return this
    }

    internal fun close(empty: Scope, nonempty: Scope, closeBracket: String): JSONStringer {
        val context = peek()
        if (context != nonempty && context != empty) throw JSONException("Nesting problem")
        stack.removeAt(stack.lastIndex)
        if (context == nonempty) newline()
        out.append(closeBracket)
        return this
    }

    private fun peek(): Scope = stack.lastOrNull() ?: throw JSONException("Nesting problem")
    private fun replaceTop(scope: Scope) { stack[stack.lastIndex] = scope }

    open fun value(value: Any?): JSONStringer {
        if (stack.isEmpty()) throw JSONException("Nesting problem")
        when (value) {
            is JSONArray -> value.writeTo(this)
            is JSONObject -> value.writeTo(this)
            else -> {
                beforeValue()
                when {
                    value == null || value is Boolean || value === JSONObject.NULL -> out.append(value)
                    value is Number -> out.append(JSONObject.numberToString(value))
                    else -> string(value.toString())
                }
            }
        }
        return this
    }

    open fun value(value: Boolean): JSONStringer = value(value as Any)
    open fun value(value: Double): JSONStringer = value(value as Any)
    open fun value(value: Long): JSONStringer {
        if (stack.isEmpty()) throw JSONException("Nesting problem")
        beforeValue()
        out.append(value)
        return this
    }

    private fun string(value: String) {
        out.append('"')
        for (c in value) {
            when (c) {
                '"', '\\', '/' -> out.append('\\').append(c)
                '\t' -> out.append("\\t")
                '\b' -> out.append("\\b")
                '\n' -> out.append("\\n")
                '\r' -> out.append("\\r")
                '\u000c' -> out.append("\\f")
                else -> if (c.code <= 0x1f) out.append("\\u").append(c.code.toString(16).padStart(4, '0')) else out.append(c)
            }
        }
        out.append('"')
    }

    private fun newline() {
        if (indent == null) return
        out.append('\n')
        repeat(stack.size) { out.append(indent) }
    }

    open fun key(name: String?): JSONStringer {
        if (name == null) throw JSONException("Names must be non-null")
        beforeKey()
        string(name)
        return this
    }

    private fun beforeKey() {
        when (peek()) {
            Scope.NONEMPTY_OBJECT -> out.append(',')
            Scope.EMPTY_OBJECT -> Unit
            else -> throw JSONException("Nesting problem")
        }
        newline()
        replaceTop(Scope.DANGLING_KEY)
    }

    private fun beforeValue() {
        when (stack.lastOrNull()) {
            null, Scope.NULL -> Unit
            Scope.EMPTY_ARRAY -> {
                replaceTop(Scope.NONEMPTY_ARRAY)
                newline()
            }
            Scope.NONEMPTY_ARRAY -> {
                out.append(',')
                newline()
            }
            Scope.DANGLING_KEY -> {
                out.append(if (indent == null) ":" else ": ")
                replaceTop(Scope.NONEMPTY_OBJECT)
            }
            else -> throw JSONException("Nesting problem")
        }
    }

    override fun toString(): String = out.toString()

    companion object {
        private fun indentFor(spaces: Int): String {
            if (spaces < 0) throw NegativeArraySizeException(spaces.toString())
            return " ".repeat(spaces)
        }
    }
}
