/*
 * Copyright (C) 2008 The Android Open Source Project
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

package android.content.res

import android.R
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.util.TypedValue

class TypedArray internal constructor(
    private val theme: Resources.Theme,
    private val ownerResources: Resources,
    attributes: IntArray,
    private val values: Array<TypedValue>,
) : AutoCloseable {
    private val attributes = attributes.copyOf()
    private val metrics = ownerResources.displayMetrics
    private val indices = values.indices.filter { i ->
        values[i].type != TypedValue.TYPE_NULL || values[i].data == TypedValue.DATA_NULL_EMPTY
    }.toIntArray()
    private var recycled = false

    private fun checkActive() {
        if (recycled) throw RuntimeException("Cannot make calls to a recycled instance!")
    }

    private fun value(index: Int): TypedValue {
        checkActive()
        return values[index]
    }

    fun length(): Int {
        checkActive()
        return values.size
    }

    fun getIndexCount(): Int {
        checkActive()
        return indices.size
    }

    val indexCount: Int get() = getIndexCount()

    val resources: Resources get() {
        checkActive()
        return ownerResources
    }

    fun getIndex(at: Int): Int {
        checkActive()
        return indices[at]
    }

    fun hasValue(index: Int): Boolean = value(index).type != TypedValue.TYPE_NULL

    fun hasValueOrEmpty(index: Int): Boolean = value(index).let {
        it.type != TypedValue.TYPE_NULL || it.data == TypedValue.DATA_NULL_EMPTY
    }

    fun getType(index: Int): Int = value(index).type

    fun peekValue(index: Int): TypedValue? =
        value(index).takeIf { it.type != TypedValue.TYPE_NULL }?.let { TypedValue().apply { setTo(it) } }

    fun getValue(index: Int, outValue: TypedValue): Boolean {
        val entry = value(index)
        if (entry.type == TypedValue.TYPE_NULL) return false
        outValue.setTo(entry)
        return true
    }

    fun getResourceId(index: Int, defValue: Int): Int =
        value(index).let { if (it.type == TypedValue.TYPE_NULL || it.resourceId == 0) defValue else it.resourceId }

    fun getText(index: Int): CharSequence? = value(index).asStyledText()
    fun getString(index: Int): String? = getText(index)?.toString()

    fun getBoolean(index: Int, defValue: Boolean): Boolean = value(index).let {
        if (it.isInteger) it.data != 0 else when (it.asStyledText()?.toString()) {
            "1", "true", "TRUE" -> true
            "0", "false", "FALSE" -> false
            else -> defValue
        }
    }

    fun getInt(index: Int, defValue: Int): Int = value(index).let {
        if (it.isInteger) it.data else it.asStyledText()?.toString()?.let(::decodeInteger) ?: defValue
    }

    fun getInteger(index: Int, defValue: Int): Int = value(index).let {
        when {
            it.type == TypedValue.TYPE_NULL -> defValue
            it.isInteger -> it.data
            else -> wrongType(index, "integer")
        }
    }

    fun getFloat(index: Int, defValue: Float): Float = value(index).let {
        when {
            it.type == TypedValue.TYPE_NULL -> defValue
            it.type == TypedValue.TYPE_FLOAT -> it.float
            it.isInteger -> it.data.toFloat()
            else -> it.asStyledText()?.toString()?.toFloat() ?: wrongType(index, "float")
        }
    }

    fun getColor(index: Int, defValue: Int): Int = value(index).let {
        when {
            it.type == TypedValue.TYPE_NULL -> defValue
            it.isInteger -> it.data
            it.type == TypedValue.TYPE_STRING -> throw Resources.NotFoundException("Not a color resource at index $index")
            else -> wrongType(index, "color")
        }
    }

    fun getDimension(index: Int, defValue: Float): Float =
        dimension(index)?.let { TypedValue.complexToDimension(it, metrics) } ?: defValue

    fun getDimensionPixelOffset(index: Int, defValue: Int): Int =
        dimension(index)?.let { TypedValue.complexToDimensionPixelOffset(it, metrics) } ?: defValue

    fun getDimensionPixelSize(index: Int, defValue: Int): Int =
        dimension(index)?.let { TypedValue.complexToDimensionPixelSize(it, metrics) } ?: defValue

    private fun dimension(index: Int): Int? = value(index).let {
        when (it.type) {
            TypedValue.TYPE_DIMENSION -> it.data
            TypedValue.TYPE_NULL -> if (attributes[index] == R.attr.scrollbarSize && it.data != TypedValue.DATA_NULL_EMPTY)
                TypedValue.dimensionData(4f, TypedValue.COMPLEX_UNIT_DIP) else null
            else -> wrongType(index, "dimension")
        }
    }

    fun getDrawable(index: Int): Drawable? {
        val entry = value(index)
        if (entry.type in TypedValue.TYPE_INT_COLOR_ARGB8..TypedValue.TYPE_INT_COLOR_RGB4) return ColorDrawable(entry.data)
        if (entry.type == TypedValue.TYPE_ATTRIBUTE) wrongType(index, "drawable")
        if (entry.type != TypedValue.TYPE_NULL) return resources.getDrawable(entry.resourceId, theme)
        if (attributes[index] != R.attr.scrollbarThumbVertical || entry.data == TypedValue.DATA_NULL_EMPTY) return null
        // AOSP scrollbar_handle_material.xml applies 0x84 alpha to colorControlNormal.
        val tintValue = TypedValue()
        val tint = if (theme.resolveAttribute("colorControlNormal", tintValue, true)) tintValue.data
        else if (resources.configuration.isNightModeActive) 0xb3ffffff.toInt() else 0x8a000000.toInt()
        val alpha = ((tint ushr 24) * 0x84 + 127) / 255
        return ColorDrawable((tint and 0x00ffffff) or (alpha shl 24))
    }

    fun recycle() {
        if (recycled) throw RuntimeException("TypedArray recycled twice!")
        recycled = true
    }

    override fun close() = recycle()

    private fun wrongType(index: Int, type: String): Nothing =
        throw UnsupportedOperationException("Can't convert value at index $index to $type")

    private val TypedValue.isInteger get() = type in TypedValue.TYPE_INT_DEC..TypedValue.TYPE_INT_COLOR_RGB4

    private fun decodeInteger(text: String): Int {
        if (text.isEmpty()) throw NumberFormatException("Empty integer")
        val negative = text.startsWith('-')
        val digits = text.removePrefix("-")
        val magnitude = when {
            digits.startsWith("0x", ignoreCase = true) -> digits.drop(2).toInt(16)
            digits.startsWith('#') -> digits.drop(1).toInt(16)
            digits.startsWith('0') && digits.length > 1 -> digits.drop(1).toInt(8)
            else -> digits.toInt()
        }
        return if (negative) -magnitude else magnitude
    }
}
