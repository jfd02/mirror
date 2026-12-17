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

// Translated from libcore/json/src/main/java/org/json/JSONObject.java (android-17.0.0_r2).
package org.json

open class JSONObject private constructor(private val nameValuePairs: MutableMap<String, Any?>) {
    constructor() : this(linkedMapOf())
    constructor(copyFrom: Map<*, *>) : this() {
        for ((key, value) in copyFrom) {
            val name = key as String? ?: throw NullPointerException("key == null")
            nameValuePairs[name] = wrap(value)
        }
    }
    constructor(readFrom: JSONTokener) : this(objectFrom(readFrom).nameValuePairs)
    constructor(json: String) : this(JSONTokener(json))
    constructor(copyFrom: JSONObject, names: Array<String>) : this() {
        for (name in names) copyFrom.opt(name)?.let { nameValuePairs[name] = it }
    }

    open fun length(): Int = nameValuePairs.size

    open fun put(name: String?, value: Boolean): JSONObject = put(name, value as Any)

    open fun put(name: String?, value: Double): JSONObject {
        val key = checkName(name)
        nameValuePairs[key] = JSON.checkDouble(value)
        return this
    }

    open fun put(name: String?, value: Int): JSONObject = put(name, value as Any)
    open fun put(name: String?, value: Long): JSONObject = put(name, value as Any)

    open fun put(name: String?, value: Any?): JSONObject {
        if (value == null) {
            nameValuePairs.remove(name)
            return this
        }
        if (value is Number) JSON.checkDouble(value.toDouble())
        nameValuePairs[checkName(name)] = value
        return this
    }

    open fun putOpt(name: String?, value: Any?): JSONObject =
        if (name == null || value == null) this else put(name, value)

    open fun accumulate(name: String?, value: Any?): JSONObject {
        val key = checkName(name)
        when (val current = nameValuePairs[key]) {
            null -> return put(key, value)
            is JSONArray -> current.checkedPut(value)
            else -> {
                val array = JSONArray()
                array.checkedPut(current)
                array.checkedPut(value)
                nameValuePairs[key] = array
            }
        }
        return this
    }

    open fun append(name: String?, value: Any?): JSONObject {
        val key = checkName(name)
        val array = when (val current = nameValuePairs[key]) {
            null -> JSONArray().also { nameValuePairs[key] = it }
            is JSONArray -> current
            else -> throw JSONException("Key $name is not a JSONArray")
        }
        array.checkedPut(value)
        return this
    }

    private fun checkName(name: String?): String = name ?: throw JSONException("Names must be non-null")

    open fun remove(name: String?): Any? = nameValuePairs.remove(name)
    open fun isNull(name: String?): Boolean = opt(name).let { it == null || it === NULL }
    open fun has(name: String?): Boolean = nameValuePairs.containsKey(name)
    open fun get(name: String?): Any = opt(name) ?: throw JSONException("No value for $name")
    open fun opt(name: String?): Any? = nameValuePairs[name]

    private inline fun <T : Any> getAs(name: String?, type: String, coerce: (Any) -> T?): T {
        val value = get(name)
        return coerce(value) ?: throw JSON.typeMismatch(name, value, type)
    }

    open fun getBoolean(name: String?): Boolean = getAs(name, "boolean", JSON::toBoolean)
    open fun optBoolean(name: String?, fallback: Boolean = false): Boolean = JSON.toBoolean(opt(name)) ?: fallback
    open fun getDouble(name: String?): Double = getAs(name, "double", JSON::toDouble)
    open fun optDouble(name: String?, fallback: Double = Double.NaN): Double = JSON.toDouble(opt(name)) ?: fallback
    open fun getInt(name: String?): Int = getAs(name, "int", JSON::toInteger)
    open fun optInt(name: String?, fallback: Int = 0): Int = JSON.toInteger(opt(name)) ?: fallback
    open fun getLong(name: String?): Long = getAs(name, "long", JSON::toLong)
    open fun optLong(name: String?, fallback: Long = 0): Long = JSON.toLong(opt(name)) ?: fallback
    open fun getString(name: String?): String = getAs(name, "String", JSON::toString)
    open fun optString(name: String?, fallback: String = ""): String = JSON.toString(opt(name)) ?: fallback
    open fun getJSONArray(name: String?): JSONArray = getAs(name, "JSONArray") { it as? JSONArray }
    open fun optJSONArray(name: String?): JSONArray? = opt(name) as? JSONArray
    open fun getJSONObject(name: String?): JSONObject = getAs(name, "JSONObject") { it as? JSONObject }
    open fun optJSONObject(name: String?): JSONObject? = opt(name) as? JSONObject

    open fun toJSONArray(names: JSONArray?): JSONArray? {
        if (names == null || names.length() == 0) return null
        val result = JSONArray()
        for (index in 0 until names.length()) result.put(opt(JSON.toString(names.opt(index))))
        return result
    }

    open fun keys(): MutableIterator<String> = nameValuePairs.keys.iterator()
    open fun keySet(): MutableSet<String> = nameValuePairs.keys
    open fun names(): JSONArray? = if (nameValuePairs.isEmpty()) null else JSONArray(nameValuePairs.keys)

    // Android can return null on an encoding error. Kotlin's toString contract is non-null.
    override fun toString(): String = JSONStringer().also(::writeTo).toString()

    open fun toString(indentSpaces: Int): String = JSONStringer(indentSpaces).also(::writeTo).toString()

    internal fun writeTo(stringer: JSONStringer) {
        stringer.`object`()
        for ((name, value) in nameValuePairs) stringer.key(name).value(value)
        stringer.endObject()
    }

    companion object {
        val NULL: Any = object {
            // Android specifies equality with both the sentinel and the null reference.
            override fun equals(other: Any?): Boolean = other === this || other == null
            override fun hashCode(): Int = 0
            override fun toString(): String = "null"
        }

        private fun objectFrom(tokener: JSONTokener): JSONObject {
            val value = tokener.nextValue()
            return value as? JSONObject ?: throw JSON.typeMismatch(value, "JSONObject")
        }

        fun numberToString(number: Number?): String {
            if (number == null) throw JSONException("Number must be non-null")
            val doubleValue = JSON.checkDouble(number.toDouble())
            if (number is Double && number.toBits() == (-0.0).toBits()) return "-0"
            val longValue = number.toLong()
            return if (doubleValue == longValue.toDouble()) longValue.toString() else JSON.javaNumberString(number)
        }

        fun quote(data: String?): String = JSONStringer()
            .open(JSONStringer.Scope.NULL, "")
            .value(data ?: "")
            .close(JSONStringer.Scope.NULL, JSONStringer.Scope.NULL, "")
            .toString()

        fun wrap(value: Any?): Any? {
            if (value == null) return NULL
            if (value is JSONArray || value is JSONObject || value == NULL) return value
            return try {
                when (value) {
                    is Collection<*> -> JSONArray(value)
                    is Map<*, *> -> JSONObject(value)
                    is Array<*>, is BooleanArray, is ByteArray, is CharArray, is DoubleArray,
                    is FloatArray, is IntArray, is LongArray, is ShortArray -> JSONArray(value)
                    is Boolean, is Byte, is Char, is Double, is Float, is Int, is Long, is Short, is String -> value
                    else -> if (value::class.qualifiedName?.startsWith("java.") == true) value.toString() else null
                }
            } catch (_: Exception) {
                null
            }
        }
    }
}
