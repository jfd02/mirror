// Translated from frameworks/base/graphics/java/android/graphics/Color.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics

import android.graphics.natives.ColorNatives

open class Color {
    private val mComponents: FloatArray

    private val mColorSpace: ColorSpace

    constructor() : this(0f, 0f, 0f, 1f)

    private constructor(
        r: Float,
        g: Float,
        b: Float,
        a: Float,
    ) : this(r, g, b, a, ColorSpace.`get`(ColorSpace.Named.SRGB))

    private constructor(
        r: Float,
        g: Float,
        b: Float,
        a: Float,
        colorSpace: ColorSpace,
    ) : this(floatArrayOf(r, g, b, a), colorSpace)

    private constructor(components: FloatArray, colorSpace: ColorSpace) {
        mComponents = components
        mColorSpace = colorSpace
    }

    open val colorSpace: ColorSpace
        get() = mColorSpace

    open val model: ColorSpace.Model
        get() = mColorSpace.model

    open val isWideGamut: Boolean
        get() = colorSpace.isWideGamut

    open val isSrgb: Boolean
        get() = colorSpace.isSrgb

    open val componentCount: Int
        get() = mColorSpace.componentCount + 1

    open fun pack(): Long =
        pack(mComponents[0], mComponents[1], mComponents[2], mComponents[3], mColorSpace)

    open fun convert(colorSpace: ColorSpace): Color {
        val connector = ColorSpace.connect(mColorSpace, colorSpace)
        val color = floatArrayOf(mComponents[0], mComponents[1], mComponents[2], mComponents[3])
        connector.transform(color)
        return Color(color, colorSpace)
    }

    open fun toArgb(): Int {
        if (mColorSpace.isSrgb) {
            return ((mComponents[3] * 255.0f + 0.5f).toInt() shl 24) or
                ((mComponents[0] * 255.0f + 0.5f).toInt() shl 16) or
                ((mComponents[1] * 255.0f + 0.5f).toInt() shl 8) or
                (mComponents[2] * 255.0f + 0.5f).toInt()
        }

        val color = floatArrayOf(mComponents[0], mComponents[1], mComponents[2], mComponents[3])
        // The transformation saturates the output
        ColorSpace.connect(mColorSpace).transform(color)

        return ((color[3] * 255.0f + 0.5f).toInt() shl 24) or
            ((color[0] * 255.0f + 0.5f).toInt() shl 16) or
            ((color[1] * 255.0f + 0.5f).toInt() shl 8) or
            (color[2] * 255.0f + 0.5f).toInt()
    }

    open fun red(): Float = mComponents[0]

    open fun green(): Float = mComponents[1]

    open fun blue(): Float = mComponents[2]

    open fun alpha(): Float = mComponents[mComponents.size - 1]

    open val components: FloatArray
        get() = mComponents.copyOf()

    open fun getComponents(components: FloatArray?): FloatArray {
        if (components == null) {
            return mComponents.copyOf()
        }

        if (components.size < mComponents.size) {
            throw IllegalArgumentException(
                "The specified array's length must be at " + "least " + mComponents.size
            )
        }

        mComponents.copyInto(components)
        return components
    }

    open fun getComponent(component: Int): Float = mComponents[component]

    open fun luminance(): Float {
        if (mColorSpace.model != ColorSpace.Model.RGB) {
            throw IllegalArgumentException(
                "The specified color must be encoded in an RGB " +
                    "color space. The supplied color space is " +
                    mColorSpace.model
            )
        }

        val eotf = ((mColorSpace as ColorSpace.Rgb)).eotf
        val r = eotf(mComponents[0].toDouble())
        val g = eotf(mComponents[1].toDouble())
        val b = eotf(mComponents[2].toDouble())

        return saturate(((0.2126 * r) + (0.7152 * g) + (0.0722 * b)).toFloat())
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other == null || this::class != other::class) return false

        val color = (other as Color)

        //noinspection SimplifiableIfStatement
        if (!mComponents.contentEquals(color.mComponents)) return false
        return mColorSpace == color.mColorSpace
    }

    override fun hashCode(): Int {
        var result = mComponents.contentHashCode()
        result = 31 * result + mColorSpace.hashCode()
        return result
    }

    override fun toString(): String {
        val b = StringBuilder("Color(")
        for (c in mComponents) {
            b.append(c).append(", ")
        }
        b.append(mColorSpace.name)
        b.append(')')
        return b.toString()
    }

    companion object {
        private fun saturate(v: Float): Float = if (v <= 0f) 0f else if (v >= 1f) 1f else v

        // Divergence: Kotlin/Wasm has no libcore FP16. Use the IEEE binary16 representation.
        private fun halfToFloat(half: Short): Float {
            val bits = half.toInt() and 0xffff
            val sign = (bits and 0x8000) shl 16
            val exponent = (bits ushr 10) and 0x1f
            val significand = bits and 0x3ff
            if (exponent == 0) {
                if (significand == 0) return Float.fromBits(sign)
                val magnitude = significand / 16777216f
                return if (sign == 0) magnitude else -magnitude
            }
            if (exponent == 0x1f) {
                return Float.fromBits(sign or 0x7f800000 or (significand shl 13))
            }
            return Float.fromBits(sign or ((exponent + 112) shl 23) or (significand shl 13))
        }

        private fun floatToHalf(value: Float): Short {
            val bits = value.toRawBits()
            val sign = (bits ushr 16) and 0x8000
            val exponent = ((bits ushr 23) and 0xff) - 112
            val significand = bits and 0x7fffff
            if (exponent == 143) {
                return (sign or if (significand == 0) 0x7c00 else 0x7e00).toShort()
            }
            if (exponent >= 31) return (sign or 0x7c00).toShort()
            if (exponent < -10) return sign.toShort()
            if (exponent <= 0) {
                val mantissa = significand or 0x800000
                val shift = 14 - exponent
                val half = mantissa ushr shift
                val rounded = (mantissa + (1 shl (shift - 1)) - 1 + (half and 1)) ushr shift
                return (sign or rounded).toShort()
            }
            val half = (exponent shl 10) or (significand ushr 13)
            val rounded =
                half + ((significand + 0xfff + (half and 1)) ushr 13) - (significand ushr 13)
            return (sign or rounded).toShort()
        }

        private fun nativeRGBToHSV(red: Int, greed: Int, blue: Int, hsv: FloatArray) =
            ColorNatives.nativeRGBToHSV(red, greed, blue, hsv)

        private fun nativeHSVToColor(alpha: Int, hsv: FloatArray): Int =
            ColorNatives.nativeHSVToColor(alpha, hsv)

        const val BLACK: Int = -16777216

        const val DKGRAY: Int = -12303292

        const val GRAY: Int = -7829368

        const val LTGRAY: Int = -3355444

        const val WHITE: Int = -1

        const val RED: Int = -65536

        const val GREEN: Int = -16711936

        const val BLUE: Int = -16776961

        const val YELLOW: Int = -256

        const val CYAN: Int = -16711681

        const val MAGENTA: Int = -65281

        const val TRANSPARENT: Int = 0

        fun colorSpace(color: Long): ColorSpace = ColorSpace.`get`((color and 0x3fL).toInt())

        fun red(color: Long): Float {
            if ((color and 0x3fL) == 0L) return ((color shr 48) and 0xffL) / 255.0f
            return halfToFloat(((color shr 48) and 0xffffL).toShort())
        }

        fun green(color: Long): Float {
            if ((color and 0x3fL) == 0L) return ((color shr 40) and 0xffL) / 255.0f
            return halfToFloat(((color shr 32) and 0xffffL).toShort())
        }

        fun blue(color: Long): Float {
            if ((color and 0x3fL) == 0L) return ((color shr 32) and 0xffL) / 255.0f
            return halfToFloat(((color shr 16) and 0xffffL).toShort())
        }

        fun alpha(color: Long): Float {
            if ((color and 0x3fL) == 0L) return ((color shr 56) and 0xffL) / 255.0f
            return ((color shr 6) and 0x3ffL) / 1023.0f
        }

        fun isSrgb(color: Long): Boolean = colorSpace(color).isSrgb

        fun isWideGamut(color: Long): Boolean = colorSpace(color).isWideGamut

        fun isInColorSpace(color: Long, colorSpace: ColorSpace): Boolean =
            (color and 0x3fL).toInt() == colorSpace.id

        fun toArgb(color: Long): Int {
            if ((color and 0x3fL) == 0L) return (color shr 32).toInt()

            val r = red(color)
            val g = green(color)
            val b = blue(color)
            val a = alpha(color)

            // The transformation saturates the output
            val c = ColorSpace.connect(colorSpace(color)).transform(r, g, b)

            return ((a * 255.0f + 0.5f).toInt() shl 24) or
                ((c[0] * 255.0f + 0.5f).toInt() shl 16) or
                ((c[1] * 255.0f + 0.5f).toInt() shl 8) or
                (c[2] * 255.0f + 0.5f).toInt()
        }

        fun valueOf(color: Int): Color {
            val r = ((color shr 16) and 0xff) / 255.0f
            val g = ((color shr 8) and 0xff) / 255.0f
            val b = ((color) and 0xff) / 255.0f
            val a = ((color shr 24) and 0xff) / 255.0f
            return Color(r, g, b, a, ColorSpace.`get`(ColorSpace.Named.SRGB))
        }

        fun valueOf(color: Long): Color =
            Color(red(color), green(color), blue(color), alpha(color), colorSpace(color))

        fun valueOf(r: Float, g: Float, b: Float): Color = Color(r, g, b, 1.0f)

        fun valueOf(r: Float, g: Float, b: Float, a: Float): Color =
            Color(saturate(r), saturate(g), saturate(b), saturate(a))

        fun valueOf(r: Float, g: Float, b: Float, a: Float, colorSpace: ColorSpace): Color {
            if (colorSpace.componentCount > 3) {
                throw IllegalArgumentException(
                    "The specified color space must use a color model " +
                        "with at most 3 color components"
                )
            }
            return Color(r, g, b, a, colorSpace)
        }

        fun valueOf(components: FloatArray, colorSpace: ColorSpace): Color {
            if (components.size < colorSpace.componentCount + 1) {
                throw IllegalArgumentException(
                    "Received a component array of length " +
                        components.size +
                        " but the color model requires " +
                        (colorSpace.componentCount + 1) +
                        " (including alpha)"
                )
            }
            return Color(components.copyOf(colorSpace.componentCount + 1), colorSpace)
        }

        fun pack(color: Int): Long = color.toLong() shl 32

        fun pack(red: Float, green: Float, blue: Float): Long =
            pack(red, green, blue, 1.0f, ColorSpace.`get`(ColorSpace.Named.SRGB))

        fun pack(red: Float, green: Float, blue: Float, alpha: Float): Long =
            pack(red, green, blue, alpha, ColorSpace.`get`(ColorSpace.Named.SRGB))

        fun pack(
            red: Float,
            green: Float,
            blue: Float,
            alpha: Float,
            colorSpace: ColorSpace,
        ): Long {
            if (colorSpace.isSrgb) {
                val argb =
                    ((alpha * 255.0f + 0.5f).toInt() shl 24) or
                        ((red * 255.0f + 0.5f).toInt() shl 16) or
                        ((green * 255.0f + 0.5f).toInt() shl 8) or
                        (blue * 255.0f + 0.5f).toInt()
                return argb.toLong() shl 32
            }

            val id = colorSpace.id
            if (id == ColorSpace.MIN_ID) {
                throw IllegalArgumentException(
                    "Unknown color space, please use a color space returned by ColorSpace.`get`()"
                )
            }
            if (colorSpace.componentCount > 3) {
                throw IllegalArgumentException(
                    "The color space must use a color model with at most 3 components"
                )
            }

            val r = floatToHalf(red)
            val g = floatToHalf(green)
            val b = floatToHalf(blue)

            val a = (maxOf(0.0f, minOf(alpha, 1.0f)) * 1023.0f + 0.5f).toInt()

            // Suppress sign extension
            return ((r.toLong() and 0xffffL) shl 48) or
                ((g.toLong() and 0xffffL) shl 32) or
                ((b.toLong() and 0xffffL) shl 16) or
                (a.toLong() and 0x3ffL) shl
                6 or
                (id.toLong() and 0x3fL)
        }

        fun convert(color: Int, colorSpace: ColorSpace): Long {
            val r = ((color shr 16) and 0xff) / 255.0f
            val g = ((color shr 8) and 0xff) / 255.0f
            val b = ((color) and 0xff) / 255.0f
            val a = ((color shr 24) and 0xff) / 255.0f
            val source = ColorSpace.`get`(ColorSpace.Named.SRGB)
            return convert(r, g, b, a, source, colorSpace)
        }

        fun convert(color: Long, colorSpace: ColorSpace): Long {
            val r = red(color)
            val g = green(color)
            val b = blue(color)
            val a = alpha(color)
            val source = colorSpace(color)
            return convert(r, g, b, a, source, colorSpace)
        }

        fun convert(
            r: Float,
            g: Float,
            b: Float,
            a: Float,
            source: ColorSpace,
            destination: ColorSpace,
        ): Long {
            val c = ColorSpace.connect(source, destination).transform(r, g, b)
            return pack(c[0], c[1], c[2], a, destination)
        }

        fun convert(color: Long, connector: ColorSpace.Connector): Long {
            val r = red(color)
            val g = green(color)
            val b = blue(color)
            val a = alpha(color)
            return convert(r, g, b, a, connector)
        }

        fun convert(r: Float, g: Float, b: Float, a: Float, connector: ColorSpace.Connector): Long {
            val c = connector.transform(r, g, b)
            return pack(c[0], c[1], c[2], a, connector.destination)
        }

        fun luminance(color: Long): Float {
            val colorSpace = colorSpace(color)
            if (colorSpace.model != ColorSpace.Model.RGB) {
                throw IllegalArgumentException(
                    "The specified color must be encoded in an RGB " +
                        "color space. The supplied color space is " +
                        colorSpace.model
                )
            }

            val eotf = ((colorSpace as ColorSpace.Rgb)).eotf
            val r = eotf(red(color).toDouble())
            val g = eotf(green(color).toDouble())
            val b = eotf(blue(color).toDouble())

            return saturate(((0.2126 * r) + (0.7152 * g) + (0.0722 * b)).toFloat())
        }

        fun alpha(color: Int): Int = color ushr 24

        fun red(color: Int): Int = (color shr 16) and 0xFF

        fun green(color: Int): Int = (color shr 8) and 0xFF

        fun blue(color: Int): Int = color and 0xFF

        fun rgb(red: Int, green: Int, blue: Int): Int =
            BLACK or (red shl 16) or (green shl 8) or blue

        fun rgb(red: Float, green: Float, blue: Float): Int =
            BLACK or
                ((red * 255.0f + 0.5f).toInt() shl 16) or
                ((green * 255.0f + 0.5f).toInt() shl 8) or
                (blue * 255.0f + 0.5f).toInt()

        fun argb(alpha: Int, red: Int, green: Int, blue: Int): Int =
            (alpha shl 24) or (red shl 16) or (green shl 8) or blue

        fun argb(alpha: Float, red: Float, green: Float, blue: Float): Int =
            ((alpha * 255.0f + 0.5f).toInt() shl 24) or
                ((red * 255.0f + 0.5f).toInt() shl 16) or
                ((green * 255.0f + 0.5f).toInt() shl 8) or
                (blue * 255.0f + 0.5f).toInt()

        fun luminance(color: Int): Float {
            val cs = (ColorSpace.`get`(ColorSpace.Named.SRGB) as ColorSpace.Rgb)
            val eotf = cs.eotf

            val r = eotf(red(color) / 255.0)
            val g = eotf(green(color) / 255.0)
            val b = eotf(blue(color) / 255.0)

            return ((0.2126 * r) + (0.7152 * g) + (0.0722 * b)).toFloat()
        }

        fun parseColor(colorString: String): Int {
            if (colorString[0] == '#') {
                // Use a Long to avoid overflow when an alpha channel is present.
                var color = colorString.substring(1).toLong(16)
                if (colorString.length == 7) {
                    color = color or 0xff000000L
                } else if (colorString.length != 9) {
                    throw IllegalArgumentException("Unknown color")
                }
                return color.toInt()
            }
            return sColorNameMap[colorString.lowercase()]
                ?: throw IllegalArgumentException("Unknown color")
        }

        fun RGBToHSV(red: Int, green: Int, blue: Int, hsv: FloatArray) {
            if (hsv.size < 3) throw RuntimeException("3 components required for hsv")
            nativeRGBToHSV(red, green, blue, hsv)
        }

        fun colorToHSV(color: Int, hsv: FloatArray) {
            RGBToHSV(red(color), green(color), blue(color), hsv)
        }

        fun HSVToColor(hsv: FloatArray): Int = HSVToColor(0xff, hsv)

        fun HSVToColor(alpha: Int, hsv: FloatArray): Int {
            if (hsv.size < 3) throw RuntimeException("3 components required for hsv")
            return nativeHSVToColor(alpha, hsv)
        }

        private val sColorNameMap =
            mapOf(
                "black" to BLACK,
                "darkgray" to DKGRAY,
                "gray" to GRAY,
                "lightgray" to LTGRAY,
                "white" to WHITE,
                "red" to RED,
                "green" to GREEN,
                "blue" to BLUE,
                "yellow" to YELLOW,
                "cyan" to CYAN,
                "magenta" to MAGENTA,
                "aqua" to 0xFF00FFFF.toInt(),
                "fuchsia" to 0xFFFF00FF.toInt(),
                "darkgrey" to DKGRAY,
                "grey" to GRAY,
                "lightgrey" to LTGRAY,
                "lime" to 0xFF00FF00.toInt(),
                "maroon" to 0xFF800000.toInt(),
                "navy" to 0xFF000080.toInt(),
                "olive" to 0xFF808000.toInt(),
                "purple" to 0xFF800080.toInt(),
                "silver" to 0xFFC0C0C0.toInt(),
                "teal" to 0xFF008080.toInt(),
            )
    }
}
