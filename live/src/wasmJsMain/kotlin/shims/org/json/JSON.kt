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

// Translated from libcore/json/src/main/java/org/json/JSON.java (android-17.0.0_r2).
package org.json

import java.math.BigDecimal
import java.math.RoundingMode

internal object JSON {
    fun checkDouble(value: Double): Double {
        if (!value.isFinite()) throw JSONException("Forbidden numeric value: " + javaNumberString(value))
        return value
    }

    fun toBoolean(value: Any?): Boolean? = when {
        value is Boolean -> value
        value is String && value.equals("true", ignoreCase = true) -> true
        value is String && value.equals("false", ignoreCase = true) -> false
        else -> null
    }

    fun toDouble(value: Any?): Double? = when (value) {
        is Number -> value.toDouble()
        is String -> parseDouble(value)
        else -> null
    }

    fun toInteger(value: Any?): Int? = when (value) {
        is Number -> value.toInt()
        is String -> parseDouble(value)?.toInt()
        else -> null
    }

    fun toLong(value: Any?): Long? = when (value) {
        is Number -> value.toLong()
        is String -> parseDouble(value)?.toLong()
        else -> null
    }

    fun toString(value: Any?): String? = when (value) {
        is Number -> javaNumberString(value)
        else -> value?.toString()
    }

    fun typeMismatch(indexOrName: Any?, actual: Any?, requiredType: String): JSONException =
        if (actual == null) JSONException("Value at $indexOrName is null.")
        else JSONException("Value ${toString(actual)} at $indexOrName of type ${className(actual)} cannot be converted to $requiredType")

    fun typeMismatch(actual: Any?, requiredType: String): JSONException =
        if (actual == null) JSONException("Value is null.")
        else JSONException("Value ${toString(actual)} of type ${className(actual)} cannot be converted to $requiredType")

    fun className(value: Any): String = when (value) {
        is String -> "java.lang.String"
        is Boolean -> "java.lang.Boolean"
        is Byte -> "java.lang.Byte"
        is Short -> "java.lang.Short"
        is Int -> "java.lang.Integer"
        is Long -> "java.lang.Long"
        is Float -> "java.lang.Float"
        is Double -> "java.lang.Double"
        is Char -> "java.lang.Character"
        JSONObject.NULL -> "org.json.JSONObject\$1"
        else -> value::class.qualifiedName ?: value::class.simpleName.orEmpty()
    }

    private val decimal = Regex("""[+-]?(?:[0-9]+(?:\.[0-9]*)?|\.[0-9]+)(?:[eE][+-]?[0-9]+)?[fFdD]?""")
    private val hexadecimal = Regex("""([+-]?)0[xX]([0-9a-fA-F]*)(?:\.([0-9a-fA-F]*))?[pP]([+-]?[0-9]+)[fFdD]?""")

    fun parseDouble(value: String): Double? {
        val input = value.trim { it <= ' ' }
        when (input) {
            "NaN", "-NaN", "+NaN" -> return Double.NaN
            "Infinity", "+Infinity" -> return Double.POSITIVE_INFINITY
            "-Infinity" -> return Double.NEGATIVE_INFINITY
        }
        if (decimal.matches(input)) return input.trimEnd('f', 'F', 'd', 'D').toDoubleOrNull()
        val match = hexadecimal.matchEntire(input) ?: return null
        val (sign, whole, fraction, exponent) = match.destructured
        if (whole.isEmpty() && fraction.isEmpty()) return null
        val digits = (whole + fraction).trimStart('0')
        val magnitude = if (digits.isEmpty()) 0.0 else hexDouble(digits, exponent.toDouble() - 4.0 * fraction.length)
        return if (sign == "-") -magnitude else magnitude
    }

    // java.lang.Number's wrapper spellings use Java's decimal-point and exponent conventions.
    fun javaNumberString(number: Number): String {
        if (number !is Float && number !is Double) return number.toString()
        val value = number.toDouble()
        if (!value.isFinite()) return value.toString()
        val negative = value.toBits() < 0
        val magnitude = kotlin.math.abs(value)
        if (magnitude == 0.0) return if (negative) "-0.0" else "0.0"

        val exact = BigDecimal(magnitude).stripTrailingZeros()
        val exponent = exact.precision() - 1 - exact.scale()
        val maxDigits = if (number is Float) 9 else 17
        fun roundTrips(candidate: BigDecimal): Boolean = if (number is Float) {
            candidate.toFloat() == magnitude.toFloat()
        } else {
            candidate.toDouble() == magnitude
        }

        // The JDK considers two digits when a one-digit decimal would round-trip.
        var shortest = exact
        for (digits in 2..maxDigits) {
            val scale = digits - 1 - exponent
            val rounded = exact.setScale(scale, RoundingMode.HALF_EVEN)
            if (roundTrips(rounded)) {
                shortest = rounded.stripTrailingZeros()
                break
            }
            // At a power of two the rounding interval can be wider on one side.
            val other = exact.setScale(scale, if (rounded < exact) RoundingMode.UP else RoundingMode.DOWN)
            if (roundTrips(other)) {
                shortest = other.stripTrailingZeros()
                break
            }
        }

        val roundedExponent = shortest.precision() - 1 - shortest.scale()
        val scientific = roundedExponent !in -3..6
        val significand = if (scientific) shortest.movePointLeft(roundedExponent) else shortest
        val plain = significand.toPlainString()
        return buildString {
            if (negative) append('-')
            append(plain)
            if ('.' !in plain) append(".0")
            if (scientific) append('E').append(roundedExponent)
        }
    }
}

private fun hexDouble(digits: String, exponent: Double): Double = js("""{
    const maxExponent = 4 * digits.length + exponent;
    if (maxExponent > 1028) return Infinity;
    if (maxExponent < -1075) return 0;
    const integer = BigInt("0x" + digits);
    if (exponent >= 0) return Number(integer << BigInt(exponent));
    return Number((integer * (5n ** BigInt(-exponent))).toString() + "e" + exponent);
}""")
