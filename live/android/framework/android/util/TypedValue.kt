// Translated from frameworks/base/core/java/android/util/TypedValue.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2007 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.util

import androidx.compose.ui.unit.sp
import mirror.live.AndroidDensity
import kotlin.math.abs
import kotlin.math.roundToInt

class TypedValue {
    var type = TYPE_NULL
    var data = 0
    var string: CharSequence? = null
    var resourceId = 0
    val float: Float get() = Float.fromBits(data)

    fun setTo(other: TypedValue) {
        type = other.type
        data = other.data
        string = other.string
        resourceId = other.resourceId
    }

    companion object {
        const val TYPE_NULL = 0x00
        const val TYPE_REFERENCE = 0x01
        const val TYPE_ATTRIBUTE = 0x02
        const val TYPE_STRING = 0x03
        const val TYPE_FLOAT = 0x04
        const val TYPE_DIMENSION = 0x05
        const val TYPE_INT_DEC = 0x10
        const val TYPE_INT_HEX = 0x11
        const val TYPE_INT_BOOLEAN = 0x12
        const val TYPE_INT_COLOR_ARGB8 = 0x1c
        const val TYPE_INT_COLOR_RGB8 = 0x1d
        const val TYPE_INT_COLOR_ARGB4 = 0x1e
        const val TYPE_INT_COLOR_RGB4 = 0x1f
        const val DATA_NULL_EMPTY = 1

        const val COMPLEX_UNIT_PX = 0
        const val COMPLEX_UNIT_DIP = 1
        const val COMPLEX_UNIT_SP = 2
        const val COMPLEX_UNIT_PT = 3
        const val COMPLEX_UNIT_IN = 4
        const val COMPLEX_UNIT_MM = 5

        private val radix = floatArrayOf(1f, 128f, 32_768f, 8_388_608f)

        internal fun dimensionData(value: Float, unit: Int): Int {
            val magnitude = abs(value)
            val shift = when {
                value == value.toInt().toFloat() -> 0
                magnitude < 1 -> 3
                magnitude < 256 -> 2
                magnitude < 65_536 -> 1
                else -> 0
            }
            return ((value * radix[shift]).roundToInt() shl 8) or (shift shl 4) or unit
        }

        fun complexToFloat(data: Int): Float = (data shr 8) / radix[data ushr 4 and 3]

        fun complexToDimension(data: Int, metrics: DisplayMetrics): Float =
            applyDimension(data and 15, complexToFloat(data), metrics)

        fun complexToDimensionPixelOffset(data: Int, metrics: DisplayMetrics): Int = complexToDimension(data, metrics).toInt()

        fun complexToDimensionPixelSize(data: Int, metrics: DisplayMetrics): Int {
            val value = complexToDimension(data, metrics)
            val rounded = (value + if (value >= 0) 0.5f else -0.5f).toInt()
            if (rounded != 0) return rounded
            val unitValue = complexToFloat(data)
            return if (unitValue > 0) 1 else if (unitValue < 0) -1 else 0
        }

        fun applyDimension(unit: Int, value: Float, metrics: DisplayMetrics): Float = when (unit) {
            COMPLEX_UNIT_PX -> value
            COMPLEX_UNIT_DIP -> value * metrics.density
            COMPLEX_UNIT_SP -> metrics.fontScale?.let { scale ->
                with(AndroidDensity(metrics.density, scale)) { value.sp.toPx() }
            } ?: (value * metrics.scaledDensity)
            COMPLEX_UNIT_PT -> value * metrics.xdpi / 72f
            COMPLEX_UNIT_IN -> value * metrics.xdpi
            COMPLEX_UNIT_MM -> value * metrics.xdpi / 25.4f
            else -> 0f
        }
    }
}
