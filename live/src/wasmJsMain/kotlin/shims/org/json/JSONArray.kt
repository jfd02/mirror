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

// Translated from libcore/json/src/main/java/org/json/JSONArray.java (android-17.0.0_r2).
package org.json

open class JSONArray private constructor(private val values: MutableList<Any?>) {
    constructor() : this(mutableListOf<Any?>())
    constructor(copyFrom: Collection<*>?) : this() {
        copyFrom?.forEach { put(JSONObject.wrap(it)) }
    }
    constructor(readFrom: JSONTokener) : this(arrayFrom(readFrom).values)
    constructor(json: String) : this(JSONTokener(json))
    constructor(array: Any?) : this(elements(array ?: throw NullPointerException()))

    open fun length(): Int = values.size

    open fun put(value: Boolean): JSONArray = put(value as Any)
    open fun put(value: Double): JSONArray = put(JSON.checkDouble(value) as Any)
    open fun put(value: Int): JSONArray = put(value as Any)
    open fun put(value: Long): JSONArray = put(value as Any)

    open fun put(value: Any?): JSONArray {
        values.add(value)
        return this
    }

    internal fun checkedPut(value: Any?) {
        if (value is Number) JSON.checkDouble(value.toDouble())
        put(value)
    }

    open fun put(index: Int, value: Boolean): JSONArray = put(index, value as Any)
    open fun put(index: Int, value: Double): JSONArray = put(index, value as Any)
    open fun put(index: Int, value: Int): JSONArray = put(index, value as Any)
    open fun put(index: Int, value: Long): JSONArray = put(index, value as Any)

    open fun put(index: Int, value: Any?): JSONArray {
        if (value is Number) JSON.checkDouble(value.toDouble())
        while (values.size <= index) values.add(null)
        values[index] = value
        return this
    }

    open fun isNull(index: Int): Boolean = opt(index).let { it == null || it === JSONObject.NULL }

    open fun get(index: Int): Any = try {
        values[index] ?: throw JSONException("Value at $index is null.")
    } catch (error: IndexOutOfBoundsException) {
        throw JSONException("Index $index out of range [0..${values.size})", error)
    }

    open fun opt(index: Int): Any? = values.getOrNull(index)
    open fun remove(index: Int): Any? = if (index in values.indices) values.removeAt(index) else null

    private inline fun <T : Any> getAs(index: Int, type: String, coerce: (Any) -> T?): T {
        val value = get(index)
        return coerce(value) ?: throw JSON.typeMismatch(index, value, type)
    }

    open fun getBoolean(index: Int): Boolean = getAs(index, "boolean", JSON::toBoolean)
    open fun optBoolean(index: Int, fallback: Boolean = false): Boolean = JSON.toBoolean(opt(index)) ?: fallback
    open fun getDouble(index: Int): Double = getAs(index, "double", JSON::toDouble)
    open fun optDouble(index: Int, fallback: Double = Double.NaN): Double = JSON.toDouble(opt(index)) ?: fallback
    open fun getInt(index: Int): Int = getAs(index, "int", JSON::toInteger)
    open fun optInt(index: Int, fallback: Int = 0): Int = JSON.toInteger(opt(index)) ?: fallback
    open fun getLong(index: Int): Long = getAs(index, "long", JSON::toLong)
    open fun optLong(index: Int, fallback: Long = 0): Long = JSON.toLong(opt(index)) ?: fallback
    open fun getString(index: Int): String = getAs(index, "String", JSON::toString)
    open fun optString(index: Int, fallback: String = ""): String = JSON.toString(opt(index)) ?: fallback
    open fun optString(index: Int, fallback: CharSequence?): String? = JSON.toString(opt(index)) ?: fallback?.toString()
    open fun getJSONArray(index: Int): JSONArray = getAs(index, "JSONArray") { it as? JSONArray }
    open fun optJSONArray(index: Int): JSONArray? = opt(index) as? JSONArray
    open fun getJSONObject(index: Int): JSONObject = getAs(index, "JSONObject") { it as? JSONObject }
    open fun optJSONObject(index: Int): JSONObject? = opt(index) as? JSONObject

    open fun toJSONObject(names: JSONArray?): JSONObject? {
        if (names == null) throw NullPointerException()
        val length = minOf(names.length(), values.size)
        if (length == 0) return null
        val result = JSONObject()
        for (index in 0 until length) result.put(JSON.toString(names.opt(index)), opt(index))
        return result
    }

    open fun join(separator: String?): String {
        val stringer = JSONStringer().open(JSONStringer.Scope.NULL, "")
        for ((index, value) in values.withIndex()) {
            if (index > 0) stringer.out.append(separator)
            stringer.value(value)
        }
        stringer.close(JSONStringer.Scope.NULL, JSONStringer.Scope.NULL, "")
        return stringer.out.toString()
    }

    // Android can return null on an encoding error. Kotlin's toString contract is non-null.
    override fun toString(): String = JSONStringer().also(::writeTo).toString()

    open fun toString(indentSpaces: Int): String = JSONStringer(indentSpaces).also(::writeTo).toString()

    internal fun writeTo(stringer: JSONStringer) {
        stringer.array()
        for (value in values) stringer.value(value)
        stringer.endArray()
    }

    override fun equals(other: Any?): Boolean = other is JSONArray && values == other.values
    override fun hashCode(): Int = values.hashCode()

    companion object {
        private fun arrayFrom(tokener: JSONTokener): JSONArray {
            val value = tokener.nextValue()
            return value as? JSONArray ?: throw JSON.typeMismatch(value, "JSONArray")
        }

        private fun elements(array: Any): Collection<*> = when (array) {
            is Array<*> -> array.asList()
            is BooleanArray -> array.asList()
            is ByteArray -> array.asList()
            is CharArray -> array.asList()
            is DoubleArray -> array.asList()
            is FloatArray -> array.asList()
            is IntArray -> array.asList()
            is LongArray -> array.asList()
            is ShortArray -> array.asList()
            else -> throw JSONException("Not a primitive array: class ${JSON.className(array)}")
        }
    }
}
