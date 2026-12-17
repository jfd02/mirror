// Translated from frameworks/base/graphics/java/android/graphics/ColorSpace.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2016 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics

import libcore.util.NativeAllocationRegistry
import android.graphics.natives.ColorSpaceRgbNativeNatives
import android.util.SparseIntArray
import kotlin.math.abs
import kotlin.math.cbrt
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.withSign

abstract class ColorSpace {
    private val mName: String

    private val mModel: Model

    private val mId: Int

    enum class Named {
        SRGB,
        LINEAR_SRGB,
        EXTENDED_SRGB,
        LINEAR_EXTENDED_SRGB,
        BT709,
        BT2020,
        DCI_P3,
        DISPLAY_P3,
        NTSC_1953,
        SMPTE_C,
        ADOBE_RGB,
        PRO_PHOTO_RGB,
        ACES,
        ACESCG,
        CIE_XYZ,
        CIE_LAB,
        BT2020_HLG,
        BT2020_PQ,
        OK_LAB,
        DISPLAY_BT2020,
    }

    enum class RenderIntent {
        PERCEPTUAL,
        RELATIVE,
        SATURATION,
        ABSOLUTE,
    }

    enum class Adaptation(internal val mTransform: FloatArray) {
        BRADFORD(
            floatArrayOf(
                0.8951f,
                -0.7502f,
                0.0389f,
                0.2664f,
                1.7135f,
                -0.0685f,
                -0.1614f,
                0.0367f,
                1.0296f,
            )
        ),
        VON_KRIES(
            floatArrayOf(
                0.40024f,
                -0.2263f,
                0.0f,
                0.7076f,
                1.16532f,
                0.0f,
                -0.08081f,
                0.0457f,
                0.91822f,
            )
        ),
        CIECAT02(
            floatArrayOf(
                0.7328f,
                -0.7036f,
                0.003f,
                0.4296f,
                1.6975f,
                0.0136f,
                -0.1624f,
                0.0061f,
                0.9834f,
            )
        ),
    }

    enum class Model(val componentCount: Int) {
        RGB(3),
        XYZ(3),
        LAB(3),
        CMYK(4),
    }

    constructor(name: String, model: Model, id: Int) {

        if (name == null || name.length < 1) {
            throw IllegalArgumentException(
                "The name of a color space cannot be null and " +
                    "must contain at least 1 character"
            )
        }

        if (model == null) {
            throw IllegalArgumentException("A color space must have a model")
        }

        if (id < MIN_ID || id > MAX_ID) {
            throw IllegalArgumentException("The id must be between " + MIN_ID + " and " + MAX_ID)
        }

        mName = name
        mModel = model
        mId = id
    }

    open val name: String
        get() = mName

    open val id: Int
        get() = mId

    open val model: Model
        get() = mModel

    open val componentCount: Int
        get() = mModel.componentCount

    abstract val isWideGamut: Boolean

    open val isSrgb: Boolean
        get() = false

    abstract fun getMinValue(component: Int): Float

    abstract fun getMaxValue(component: Int): Float

    open fun toXyz(r: Float, g: Float, b: Float): FloatArray = toXyz(floatArrayOf(r, g, b))

    abstract fun toXyz(v: FloatArray): FloatArray

    open fun fromXyz(x: Float, y: Float, z: Float): FloatArray {
        val xyz = FloatArray(mModel.componentCount)
        xyz[0] = x
        xyz[1] = y
        xyz[2] = z
        return fromXyz(xyz)
    }

    abstract fun fromXyz(v: FloatArray): FloatArray

    override fun toString(): String = mName + " (id=" + mId + ", model=" + mModel + ")"

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other == null || this::class != other::class) return false

        val that = (other as ColorSpace)

        if (mId != that.mId) return false
        //noinspection SimplifiableIfStatement
        if ((mName != that.mName)) return false
        return mModel == that.mModel
    }

    override fun hashCode(): Int {
        var result = mName.hashCode()
        result = 31 * result + mModel.hashCode()
        result = 31 * result + mId
        return result
    }

    open val dataSpace: Int
        get() {
            val index = sDataToColorSpaces.indexOfValue(id)
            if (index != -1) {
                return sDataToColorSpaces.keyAt(index)
            } else {
                return DataSpace.DATASPACE_UNKNOWN
            }
        }

    private class Xyz : ColorSpace {
        internal constructor(name: String, id: Int) : super(name, Model.XYZ, id)

        override val isWideGamut: Boolean
            get() = true

        override fun getMinValue(component: Int): Float = -2.0f

        override fun getMaxValue(component: Int): Float = 2.0f

        override fun toXyz(v: FloatArray): FloatArray {
            v[0] = clamp(v[0])
            v[1] = clamp(v[1])
            v[2] = clamp(v[2])
            return v
        }

        override fun fromXyz(v: FloatArray): FloatArray {
            v[0] = clamp(v[0])
            v[1] = clamp(v[1])
            v[2] = clamp(v[2])
            return v
        }

        companion object {

            private fun clamp(x: Float): Float =
                (if (x < -2.0f) -2.0f else (if (x > 2.0f) 2.0f else x))
        }
    }

    private class Lab : ColorSpace {
        internal constructor(name: String, id: Int) : super(name, Model.LAB, id)

        override val isWideGamut: Boolean
            get() = true

        override fun getMinValue(component: Int): Float = (if (component == 0) 0.0f else -128.0f)

        override fun getMaxValue(component: Int): Float = (if (component == 0) 100.0f else 128.0f)

        override fun toXyz(v: FloatArray): FloatArray {
            v[0] = clamp(v[0], 0.0f, 100.0f)
            v[1] = clamp(v[1], -128.0f, 128.0f)
            v[2] = clamp(v[2], -128.0f, 128.0f)

            val fy = (v[0] + 16.0f) / 116.0f
            val fx = fy + (v[1] * 0.002f)
            val fz = fy - (v[2] * 0.005f)
            val X = (if (fx > D) fx * fx * fx else (1.0f / B) * (fx - C))
            val Y = (if (fy > D) fy * fy * fy else (1.0f / B) * (fy - C))
            val Z = (if (fz > D) fz * fz * fz else (1.0f / B) * (fz - C))

            v[0] = X * ILLUMINANT_D50_XYZ[0]
            v[1] = Y * ILLUMINANT_D50_XYZ[1]
            v[2] = Z * ILLUMINANT_D50_XYZ[2]

            return v
        }

        override fun fromXyz(v: FloatArray): FloatArray {
            val X = v[0] / ILLUMINANT_D50_XYZ[0]
            val Y = v[1] / ILLUMINANT_D50_XYZ[1]
            val Z = v[2] / ILLUMINANT_D50_XYZ[2]

            val fx = (if (X > A) X.toDouble().pow(1.0 / 3.0).toFloat() else B * X + C)
            val fy = (if (Y > A) Y.toDouble().pow(1.0 / 3.0).toFloat() else B * Y + C)
            val fz = (if (Z > A) Z.toDouble().pow(1.0 / 3.0).toFloat() else B * Z + C)

            val L = 116.0f * fy - 16.0f
            val a = 500.0f * (fx - fy)
            val b = 200.0f * (fy - fz)

            v[0] = clamp(L, 0.0f, 100.0f)
            v[1] = clamp(a, -128.0f, 128.0f)
            v[2] = clamp(b, -128.0f, 128.0f)

            return v
        }

        companion object {

            private const val A: Float = 216.0f / 24389.0f

            private const val B: Float = 841.0f / 108.0f

            private const val C: Float = 4.0f / 29.0f

            private const val D: Float = 6.0f / 29.0f
        }
    }

    private class OkLab : ColorSpace {
        internal constructor(name: String, id: Int) : super(name, Model.LAB, id)

        override val isWideGamut: Boolean
            get() = true

        override fun getMinValue(component: Int): Float = (if (component == 0) 0.0f else -0.5f)

        override fun getMaxValue(component: Int): Float = (if (component == 0) 1.0f else 0.5f)

        override fun toXyz(v: FloatArray): FloatArray {
            v[0] = clamp(v[0], 0.0f, 1.0f)
            v[1] = clamp(v[1], -0.5f, 0.5f)
            v[2] = clamp(v[2], -0.5f, 0.5f)

            mul3x3Float3(INVERSE_M2, v)
            v[0] = v[0] * v[0] * v[0]
            v[1] = v[1] * v[1] * v[1]
            v[2] = v[2] * v[2] * v[2]

            mul3x3Float3(INVERSE_M1, v)

            return v
        }

        override fun fromXyz(v: FloatArray): FloatArray {
            mul3x3Float3(M1, v)

            v[0] = cbrt(v[0]).toFloat()
            v[1] = cbrt(v[1]).toFloat()
            v[2] = cbrt(v[2]).toFloat()

            mul3x3Float3(M2, v)
            return v
        }

        companion object {

            private val M1TMP: FloatArray =
                floatArrayOf(
                    0.8189330101f,
                    0.0329845436f,
                    0.0482003018f,
                    0.3618667424f,
                    0.9293118715f,
                    0.2643662691f,
                    -0.1288597137f,
                    0.0361456387f,
                    0.6338517070f,
                )

            private val M1: FloatArray =
                mul3x3(
                    M1TMP,
                    chromaticAdaptation(Adaptation.BRADFORD, ILLUMINANT_D50, ILLUMINANT_D65),
                )

            private val M2: FloatArray =
                floatArrayOf(
                    0.2104542553f,
                    1.9779984951f,
                    0.0259040371f,
                    0.7936177850f,
                    -2.4285922050f,
                    0.7827717662f,
                    -0.0040720468f,
                    0.4505937099f,
                    -0.8086757660f,
                )

            private val INVERSE_M1: FloatArray = inverse3x3(M1)

            private val INVERSE_M2: FloatArray = inverse3x3(M2)
        }
    }

    open val nativeInstance: Long
        get() = throw IllegalArgumentException("colorSpace must be an RGB color space")

    open class Rgb : ColorSpace {
        open class TransferParameters {
            val a: Double

            val b: Double

            val c: Double

            val d: Double

            val e: Double

            val f: Double

            val g: Double

            constructor(
                a: Double,
                b: Double,
                c: Double,
                d: Double,
                g: Double,
            ) : this(a, b, c, d, 0.0, 0.0, g)

            constructor(
                a: Double,
                b: Double,
                c: Double,
                d: Double,
                e: Double,
                f: Double,
                g: Double,
            ) {
                if (
                    a.isNaN() ||
                        b.isNaN() ||
                        c.isNaN() ||
                        d.isNaN() ||
                        e.isNaN() ||
                        f.isNaN() ||
                        g.isNaN()
                ) {
                    throw IllegalArgumentException("Parameters cannot be NaN")
                }
                if (!isSpecialG(g)) {
                    // Next representable float after 1.0
                    // We use doubles here but the representation inside our native code
                    // is often floats
                    if (!(d >= 0.0 && d <= 1.0f + Float.fromBits(0x34000000))) {
                        throw IllegalArgumentException(
                            "Parameter d must be in the range [0..1], " + "was " + d
                        )
                    }

                    if (d == 0.0 && (a == 0.0 || g == 0.0)) {
                        throw IllegalArgumentException(
                            "Parameter a or g is zero, the transfer function is constant"
                        )
                    }

                    if (d >= 1.0 && c == 0.0) {
                        throw IllegalArgumentException(
                            "Parameter c is zero, the transfer function is constant"
                        )
                    }

                    if ((a == 0.0 || g == 0.0) && c == 0.0) {
                        throw IllegalArgumentException(
                            "Parameter a or g is zero," +
                                " and c is zero, the transfer function is constant"
                        )
                    }

                    if (c < 0.0) {
                        throw IllegalArgumentException("The transfer function must be increasing")
                    }

                    if (a < 0.0 || g < 0.0) {
                        throw IllegalArgumentException(
                            "The transfer function must be positive or increasing"
                        )
                    }
                }
                this.a = a
                this.b = b
                this.c = c
                this.d = d
                this.e = e
                this.f = f
                this.g = g
            }

            override fun equals(other: Any?): Boolean {
                if (this === other) return true
                if (other == null || this::class != other::class) return false

                val that = (other as TransferParameters)

                if (that.a.compareTo(a) != 0) return false
                if (that.b.compareTo(b) != 0) return false
                if (that.c.compareTo(c) != 0) return false
                if (that.d.compareTo(d) != 0) return false
                if (that.e.compareTo(e) != 0) return false
                if (that.f.compareTo(f) != 0) return false
                return that.g.compareTo(g) == 0
            }

            override fun hashCode(): Int {
                var result: Int
                var temp: Long
                temp = a.toBits()
                result = (temp xor (temp ushr 32)).toInt()
                temp = b.toBits()
                result = 31 * result + (temp xor (temp ushr 32)).toInt()
                temp = c.toBits()
                result = 31 * result + (temp xor (temp ushr 32)).toInt()
                temp = d.toBits()
                result = 31 * result + (temp xor (temp ushr 32)).toInt()
                temp = e.toBits()
                result = 31 * result + (temp xor (temp ushr 32)).toInt()
                temp = f.toBits()
                result = 31 * result + (temp xor (temp ushr 32)).toInt()
                temp = g.toBits()
                result = 31 * result + (temp xor (temp ushr 32)).toInt()
                return result
            }

            internal fun isHLGish(): Boolean = g == TYPE_HLGish

            internal fun isPQish(): Boolean = g == TYPE_PQish

            companion object {

                internal const val TYPE_PQish: Double = -2.0

                internal const val TYPE_HLGish: Double = -3.0

                private fun isSpecialG(g: Double): Boolean = g == TYPE_PQish || g == TYPE_HLGish
            }
        }

        internal val mWhitePoint: FloatArray

        internal val mPrimaries: FloatArray

        internal val mTransform: FloatArray

        internal val mInverseTransform: FloatArray

        internal val mOetf: (Double) -> Double

        internal val mEotf: (Double) -> Double

        internal val mClampedOetf: (Double) -> Double

        internal val mClampedEotf: (Double) -> Double

        internal val mMin: Float

        internal val mMax: Float

        private val mIsWideGamut: Boolean

        private val mIsSrgb: Boolean

        internal val mTransferParameters: TransferParameters?

        private var mNativePtr: Long = 0L

        override val nativeInstance: Long
            get() {
                val transfer =
                    mTransferParameters
                        ?: throw IllegalArgumentException(
                            "ColorSpace must use an ICC parametric transfer function! used $this"
                        )
                // Divergence: defer native allocation until the color space is passed to JNI.
                if (mNativePtr == 0L) {
                    val nativeTransform = adaptToIlluminantD50(mWhitePoint, mTransform)
                    mNativePtr =
                        Native.nativeCreate(
                            transfer.a.toFloat(),
                            transfer.b.toFloat(),
                            transfer.c.toFloat(),
                            transfer.d.toFloat(),
                            transfer.e.toFloat(),
                            transfer.f.toFloat(),
                            transfer.g.toFloat(),
                            nativeTransform,
                        )
                    NativeAllocationRegistry.register(this, mNativePtr, Native.nativeGetNativeFinalizer())
                }
                return mNativePtr
            }

        private object Native {
            fun nativeCreate(
                a: Float,
                b: Float,
                c: Float,
                d: Float,
                e: Float,
                f: Float,
                g: Float,
                xyz: FloatArray,
            ): Long = ColorSpaceRgbNativeNatives.nativeCreate(a, b, c, d, e, f, g, xyz)

            fun nativeGetNativeFinalizer(): Long =
                ColorSpaceRgbNativeNatives.nativeGetNativeFinalizer()
        }

        constructor(
            name: String,
            toXYZ: FloatArray,
            oetf: (Double) -> Double,
            eotf: (Double) -> Double,
        ) : this(
            name,
            computePrimaries(toXYZ),
            computeWhitePoint(toXYZ),
            null,
            oetf,
            eotf,
            0.0f,
            1.0f,
            null,
            MIN_ID,
        )

        constructor(
            name: String,
            primaries: FloatArray,
            whitePoint: FloatArray,
            oetf: (Double) -> Double,
            eotf: (Double) -> Double,
            min: Float,
            max: Float,
        ) : this(name, primaries, whitePoint, null, oetf, eotf, min, max, null, MIN_ID)

        // Gray transforms are preserved because their synthetic primaries cannot regenerate the
        // matrix.
        constructor(
            name: String,
            toXYZ: FloatArray,
            function: TransferParameters,
        ) : this(
            name,
            if (isGray(toXYZ)) GRAY_PRIMARIES else computePrimaries(toXYZ),
            computeWhitePoint(toXYZ),
            if (isGray(toXYZ)) toXYZ else null,
            function,
            MIN_ID,
        )

        constructor(
            name: String,
            primaries: FloatArray,
            whitePoint: FloatArray,
            function: TransferParameters,
        ) : this(name, primaries, whitePoint, null, function, MIN_ID)

        internal constructor(
            name: String,
            primaries: FloatArray,
            whitePoint: FloatArray,
            transform: FloatArray?,
            function: TransferParameters,
            id: Int,
        ) : this(
            name,
            primaries,
            whitePoint,
            transform,
            generateOETF(function),
            generateEOTF(function),
            0.0f,
            1.0f,
            function,
            id,
        )

        constructor(
            name: String,
            toXYZ: FloatArray,
            gamma: Double,
        ) : this(name, computePrimaries(toXYZ), computeWhitePoint(toXYZ), gamma, 0.0f, 1.0f, MIN_ID)

        constructor(
            name: String,
            primaries: FloatArray,
            whitePoint: FloatArray,
            gamma: Double,
        ) : this(name, primaries, whitePoint, gamma, 0.0f, 1.0f, MIN_ID)

        internal constructor(
            name: String,
            primaries: FloatArray,
            whitePoint: FloatArray,
            gamma: Double,
            min: Float,
            max: Float,
            id: Int,
        ) : this(
            name,
            primaries,
            whitePoint,
            null,
            (if (gamma == 1.0) { x: Double -> x }
            else { x -> (if (x < 0.0) 0.0 else x).pow(1.0 / gamma) }),
            (if (gamma == 1.0) { x: Double -> x }
            else { x -> (if (x < 0.0) 0.0 else x).pow(gamma) }),
            min,
            max,
            TransferParameters(1.0, 0.0, 0.0, 0.0, gamma),
            id,
        )

        internal constructor(
            name: String,
            primaries: FloatArray,
            whitePoint: FloatArray,
            transform: FloatArray?,
            oetf: (Double) -> Double,
            eotf: (Double) -> Double,
            min: Float,
            max: Float,
            transferParameters: TransferParameters?,
            id: Int,
        ) : super(name, Model.RGB, id) {

            if (primaries == null || (primaries.size != 6 && primaries.size != 9)) {
                throw IllegalArgumentException(
                    "The color space's primaries must be " +
                        "defined as an array of 6 floats in xyY or 9 floats in XYZ"
                )
            }

            if (whitePoint == null || (whitePoint.size != 2 && whitePoint.size != 3)) {
                throw IllegalArgumentException(
                    "The color space's white point must be " +
                        "defined as an array of 2 floats in xyY or 3 float in XYZ"
                )
            }

            if (oetf == null || eotf == null) {
                throw IllegalArgumentException(
                    "The transfer functions of a color space " + "cannot be null"
                )
            }

            if (min >= max) {
                throw IllegalArgumentException(
                    "Invalid range: min=" + min + ", max=" + max + "; min must be strictly < max"
                )
            }

            mWhitePoint = xyWhitePoint(whitePoint)
            mPrimaries = xyPrimaries(primaries)

            if (transform == null) {
                mTransform = computeXYZMatrix(mPrimaries, mWhitePoint)
            } else {
                if (transform.size != 9) {
                    throw IllegalArgumentException(
                        "Transform must have 9 entries! Has " + transform.size
                    )
                }
                mTransform = transform
            }
            mInverseTransform = inverse3x3(mTransform)

            mOetf = oetf
            mEotf = eotf

            mMin = min
            mMax = max

            val clamp: (Double) -> Double = this::clamp
            mClampedOetf = { x -> clamp(oetf(x)) }
            mClampedEotf = { x -> eotf(clamp(x)) }

            mTransferParameters = transferParameters

            // A color space is wide-gamut if its area is >90% of NTSC 1953 and
            // if it entirely contains the Color space definition in xyY
            mIsWideGamut = isWideGamut(mPrimaries, min, max)
            mIsSrgb = isSrgb(mPrimaries, mWhitePoint, oetf, eotf, min, max, id)
        }

        internal constructor(
            colorSpace: Rgb,
            transform: FloatArray?,
            whitePoint: FloatArray,
        ) : this(
            colorSpace.name,
            colorSpace.mPrimaries,
            whitePoint,
            transform,
            colorSpace.mOetf,
            colorSpace.mEotf,
            colorSpace.mMin,
            colorSpace.mMax,
            colorSpace.mTransferParameters,
            MIN_ID,
        )

        open fun getWhitePoint(whitePoint: FloatArray): FloatArray {
            whitePoint[0] = mWhitePoint[0]
            whitePoint[1] = mWhitePoint[1]
            return whitePoint
        }

        open val whitePoint: FloatArray
            get() = mWhitePoint.copyOf(mWhitePoint.size)

        open fun getPrimaries(primaries: FloatArray): FloatArray {
            mPrimaries.copyInto(primaries, 0, 0, 0 + mPrimaries.size)
            return primaries
        }

        open val primaries: FloatArray
            get() = mPrimaries.copyOf(mPrimaries.size)

        open fun getTransform(transform: FloatArray): FloatArray {
            mTransform.copyInto(transform, 0, 0, 0 + mTransform.size)
            return transform
        }

        open val transform: FloatArray
            get() = mTransform.copyOf(mTransform.size)

        open fun getInverseTransform(inverseTransform: FloatArray): FloatArray {
            mInverseTransform.copyInto(inverseTransform, 0, 0, 0 + mInverseTransform.size)
            return inverseTransform
        }

        open val inverseTransform: FloatArray
            get() = mInverseTransform.copyOf(mInverseTransform.size)

        open val oetf: (Double) -> Double
            get() = mClampedOetf

        open val eotf: (Double) -> Double
            get() = mClampedEotf

        open val transferParameters: TransferParameters?
            get() {
                if (
                    mTransferParameters != null &&
                        (mTransferParameters != BT2020_PQ_TRANSFER_PARAMETERS) &&
                        (mTransferParameters != BT2020_HLG_TRANSFER_PARAMETERS)
                ) {
                    return mTransferParameters
                }
                return null
            }

        override val isSrgb: Boolean
            get() = mIsSrgb

        override val isWideGamut: Boolean
            get() = mIsWideGamut

        override fun getMinValue(component: Int): Float = mMin

        override fun getMaxValue(component: Int): Float = mMax

        open fun toLinear(r: Float, g: Float, b: Float): FloatArray =
            toLinear(floatArrayOf(r, g, b))

        open fun toLinear(v: FloatArray): FloatArray {
            v[0] = mClampedEotf(v[0].toDouble()).toFloat()
            v[1] = mClampedEotf(v[1].toDouble()).toFloat()
            v[2] = mClampedEotf(v[2].toDouble()).toFloat()
            return v
        }

        open fun fromLinear(r: Float, g: Float, b: Float): FloatArray =
            fromLinear(floatArrayOf(r, g, b))

        open fun fromLinear(v: FloatArray): FloatArray {
            v[0] = mClampedOetf(v[0].toDouble()).toFloat()
            v[1] = mClampedOetf(v[1].toDouble()).toFloat()
            v[2] = mClampedOetf(v[2].toDouble()).toFloat()
            return v
        }

        override fun toXyz(v: FloatArray): FloatArray {
            v[0] = mClampedEotf(v[0].toDouble()).toFloat()
            v[1] = mClampedEotf(v[1].toDouble()).toFloat()
            v[2] = mClampedEotf(v[2].toDouble()).toFloat()
            return mul3x3Float3(mTransform, v)
        }

        override fun fromXyz(v: FloatArray): FloatArray {
            mul3x3Float3(mInverseTransform, v)
            v[0] = mClampedOetf(v[0].toDouble()).toFloat()
            v[1] = mClampedOetf(v[1].toDouble()).toFloat()
            v[2] = mClampedOetf(v[2].toDouble()).toFloat()
            return v
        }

        private fun clamp(x: Double): Double =
            if (x < mMin) mMin.toDouble() else if (x > mMax) mMax.toDouble() else x

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other == null || this::class != other::class) return false
            if (!super.equals(other)) return false

            val rgb = (other as Rgb)

            if (rgb.mMin.compareTo(mMin) != 0) return false
            if (rgb.mMax.compareTo(mMax) != 0) return false
            if ((mWhitePoint.contentEquals(rgb.mWhitePoint))) return false
            if ((mPrimaries.contentEquals(rgb.mPrimaries))) return false
            if (mTransferParameters != null) {
                return mTransferParameters == rgb.mTransferParameters
            } else if (rgb.mTransferParameters == null) {
                return true
            }
            //noinspection SimplifiableIfStatement
            if ((mOetf != rgb.mOetf)) return false
            return mEotf == rgb.mEotf
        }

        override fun hashCode(): Int {
            var result = super.hashCode()
            result = 31 * result + mWhitePoint.contentHashCode()
            result = 31 * result + mPrimaries.contentHashCode()
            result = 31 * result + ((if (mMin != +0.0f) mMin.toBits() else 0))
            result = 31 * result + ((if (mMax != +0.0f) mMax.toBits() else 0))
            result =
                31 * result +
                    ((if (mTransferParameters != null) mTransferParameters.hashCode() else 0))
            if (mTransferParameters == null) {
                result = 31 * result + mOetf.hashCode()
                result = 31 * result + mEotf.hashCode()
            }
            return result
        }

        companion object {

            private fun generateOETF(function: TransferParameters): (Double) -> Double {
                if (function.isHLGish()) {
                    return { x -> transferHLGOETF(function, x) }
                } else if (function.isPQish()) {
                    return { x -> transferST2048OETF(function, x) }
                } else {
                    return (if (function.e == 0.0 && function.f == 0.0)
                        { x ->
                            rcpResponse(
                                x,
                                function.a,
                                function.b,
                                function.c,
                                function.d,
                                function.g,
                            )
                        }
                    else
                        { x ->
                            rcpResponse(
                                x,
                                function.a,
                                function.b,
                                function.c,
                                function.d,
                                function.e,
                                function.f,
                                function.g,
                            )
                        })
                }
            }

            private fun generateEOTF(function: TransferParameters): (Double) -> Double {
                if (function.isHLGish()) {
                    return { x -> transferHLGEOTF(function, x) }
                } else if (function.isPQish()) {
                    return { x -> transferST2048OETF(function, x) }
                } else {
                    return (if (function.e == 0.0 && function.f == 0.0)
                        { x ->
                            response(x, function.a, function.b, function.c, function.d, function.g)
                        }
                    else
                        { x ->
                            response(
                                x,
                                function.a,
                                function.b,
                                function.c,
                                function.d,
                                function.e,
                                function.f,
                                function.g,
                            )
                        })
                }
            }

            private fun isSrgb(
                primaries: FloatArray,
                whitePoint: FloatArray,
                OETF: (Double) -> Double,
                EOTF: (Double) -> Double,
                min: Float,
                max: Float,
                id: Int,
            ): Boolean {
                if (id == 0) return true
                if (!ColorSpace.compare(primaries, SRGB_PRIMARIES)) {
                    return false
                }
                if (!ColorSpace.compare(whitePoint, ILLUMINANT_D65)) {
                    return false
                }

                if (min != 0.0f) return false
                if (max != 1.0f) return false

                // We would have already returned true if this was SRGB itself, so
                // it is safe to reference it here.
                val srgb = (`get`(Named.SRGB) as ColorSpace.Rgb)

                var x = 0.0
                while (x <= 1.0) {
                    if (!compare(x, OETF, srgb.mOetf)) return false
                    if (!compare(x, EOTF, srgb.mEotf)) return false
                    x += 1.0 / 255.0
                }

                return true
            }

            private fun isGray(toXYZ: FloatArray): Boolean {
                return toXYZ.size == 9 &&
                    toXYZ[1] == 0f &&
                    toXYZ[2] == 0f &&
                    toXYZ[3] == 0f &&
                    toXYZ[5] == 0f &&
                    toXYZ[6] == 0f &&
                    toXYZ[7] == 0f
            }

            private fun compare(
                point: Double,
                a: (Double) -> Double,
                b: (Double) -> Double,
            ): Boolean {
                val rA = a(point)
                val rB = b(point)
                return abs(rA - rB) <= 1e-3
            }

            private fun isWideGamut(primaries: FloatArray, min: Float, max: Float): Boolean {
                return (area(primaries) / area(NTSC_1953_PRIMARIES) > 0.9f &&
                    contains(primaries, SRGB_PRIMARIES)) || (min < 0.0f && max > 1.0f)
            }

            private fun area(primaries: FloatArray): Float {
                val Rx = primaries[0]
                val Ry = primaries[1]
                val Gx = primaries[2]
                val Gy = primaries[3]
                val Bx = primaries[4]
                val By = primaries[5]
                val det = Rx * Gy + Ry * Bx + Gx * By - Gy * Bx - Ry * Gx - Rx * By
                val r = 0.5f * det
                return (if (r < 0.0f) -r else r)
            }

            private fun cross(ax: Float, ay: Float, bx: Float, by: Float): Float = ax * by - ay * bx

            private fun contains(p1: FloatArray, p2: FloatArray): Boolean {
                // Translate the vertices p1 in the coordinates system
                // with the vertices p2 as the origin
                val p0 =
                    floatArrayOf(
                        p1[0] - p2[0],
                        p1[1] - p2[1],
                        p1[2] - p2[2],
                        p1[3] - p2[3],
                        p1[4] - p2[4],
                        p1[5] - p2[5],
                    )
                // Check the first vertex of p1
                if (
                    cross(p0[0], p0[1], p2[0] - p2[4], p2[1] - p2[5]) < 0 ||
                        cross(p2[0] - p2[2], p2[1] - p2[3], p0[0], p0[1]) < 0
                ) {
                    return false
                }
                // Check the second vertex of p1
                if (
                    cross(p0[2], p0[3], p2[2] - p2[0], p2[3] - p2[1]) < 0 ||
                        cross(p2[2] - p2[4], p2[3] - p2[5], p0[2], p0[3]) < 0
                ) {
                    return false
                }
                // Check the third vertex of p1
                if (
                    cross(p0[4], p0[5], p2[4] - p2[2], p2[5] - p2[3]) < 0 ||
                        cross(p2[4] - p2[0], p2[5] - p2[1], p0[4], p0[5]) < 0
                ) {
                    return false
                }
                return true
            }

            private fun computePrimaries(toXYZ: FloatArray): FloatArray {
                val r = mul3x3Float3(toXYZ, floatArrayOf(1.0f, 0.0f, 0.0f))
                val g = mul3x3Float3(toXYZ, floatArrayOf(0.0f, 1.0f, 0.0f))
                val b = mul3x3Float3(toXYZ, floatArrayOf(0.0f, 0.0f, 1.0f))

                val rSum = r[0] + r[1] + r[2]
                val gSum = g[0] + g[1] + g[2]
                val bSum = b[0] + b[1] + b[2]

                return floatArrayOf(
                    r[0] / rSum,
                    r[1] / rSum,
                    g[0] / gSum,
                    g[1] / gSum,
                    b[0] / bSum,
                    b[1] / bSum,
                )
            }

            private fun computeWhitePoint(toXYZ: FloatArray): FloatArray {
                val w = mul3x3Float3(toXYZ, floatArrayOf(1.0f, 1.0f, 1.0f))
                val sum = w[0] + w[1] + w[2]
                return floatArrayOf(w[0] / sum, w[1] / sum)
            }

            private fun xyPrimaries(primaries: FloatArray): FloatArray {
                val xyPrimaries = FloatArray(6)

                // XYZ to xyY
                if (primaries.size == 9) {
                    var sum: Float

                    sum = primaries[0] + primaries[1] + primaries[2]
                    xyPrimaries[0] = primaries[0] / sum
                    xyPrimaries[1] = primaries[1] / sum

                    sum = primaries[3] + primaries[4] + primaries[5]
                    xyPrimaries[2] = primaries[3] / sum
                    xyPrimaries[3] = primaries[4] / sum

                    sum = primaries[6] + primaries[7] + primaries[8]
                    xyPrimaries[4] = primaries[6] / sum
                    xyPrimaries[5] = primaries[7] / sum
                } else {
                    primaries.copyInto(xyPrimaries, 0, 0, 0 + 6)
                }

                return xyPrimaries
            }

            private fun xyWhitePoint(whitePoint: FloatArray): FloatArray {
                val xyWhitePoint = FloatArray(2)

                // XYZ to xyY
                if (whitePoint.size == 3) {
                    val sum = whitePoint[0] + whitePoint[1] + whitePoint[2]
                    xyWhitePoint[0] = whitePoint[0] / sum
                    xyWhitePoint[1] = whitePoint[1] / sum
                } else {
                    whitePoint.copyInto(xyWhitePoint, 0, 0, 0 + 2)
                }

                return xyWhitePoint
            }

            private fun computeXYZMatrix(
                primaries: FloatArray,
                whitePoint: FloatArray,
            ): FloatArray {
                val Rx = primaries[0]
                val Ry = primaries[1]
                val Gx = primaries[2]
                val Gy = primaries[3]
                val Bx = primaries[4]
                val By = primaries[5]
                val Wx = whitePoint[0]
                val Wy = whitePoint[1]

                val oneRxRy = (1 - Rx) / Ry
                val oneGxGy = (1 - Gx) / Gy
                val oneBxBy = (1 - Bx) / By
                val oneWxWy = (1 - Wx) / Wy

                val RxRy = Rx / Ry
                val GxGy = Gx / Gy
                val BxBy = Bx / By
                val WxWy = Wx / Wy

                val BY =
                    ((oneWxWy - oneRxRy) * (GxGy - RxRy) - (WxWy - RxRy) * (oneGxGy - oneRxRy)) /
                        ((oneBxBy - oneRxRy) * (GxGy - RxRy) - (BxBy - RxRy) * (oneGxGy - oneRxRy))
                val GY = (WxWy - RxRy - BY * (BxBy - RxRy)) / (GxGy - RxRy)
                val RY = 1 - GY - BY

                val RYRy = RY / Ry
                val GYGy = GY / Gy
                val BYBy = BY / By

                return floatArrayOf(
                    RYRy * Rx,
                    RY,
                    RYRy * (1 - Rx - Ry),
                    GYGy * Gx,
                    GY,
                    GYGy * (1 - Gx - Gy),
                    BYBy * Bx,
                    BY,
                    BYBy * (1 - Bx - By),
                )
            }
        }
    }

    open class Connector {
        private val mSource: ColorSpace

        private val mDestination: ColorSpace

        private val mTransformSource: ColorSpace

        private val mTransformDestination: ColorSpace

        private val mIntent: RenderIntent

        private val mTransform: FloatArray?

        constructor(
            source: ColorSpace,
            destination: ColorSpace,
            intent: RenderIntent,
        ) : this(
            source,
            destination,
            (if (source.model == Model.RGB) adapt(source, ILLUMINANT_D50_XYZ) else source),
            (if (destination.model == Model.RGB) adapt(destination, ILLUMINANT_D50_XYZ)
            else destination),
            intent,
            computeTransform(source, destination, intent),
        )

        internal constructor(
            source: ColorSpace,
            destination: ColorSpace,
            transformSource: ColorSpace,
            transformDestination: ColorSpace,
            intent: RenderIntent,
            transform: FloatArray?,
        ) {
            mSource = source
            mDestination = destination
            mTransformSource = transformSource
            mTransformDestination = transformDestination
            mIntent = intent
            mTransform = transform
        }

        open val source: ColorSpace
            get() = mSource

        open val destination: ColorSpace
            get() = mDestination

        open val renderIntent: RenderIntent
            get() = mIntent

        open fun transform(r: Float, g: Float, b: Float): FloatArray =
            transform(floatArrayOf(r, g, b))

        open fun transform(v: FloatArray): FloatArray {
            val xyz = mTransformSource.toXyz(v)
            if (mTransform != null) {
                xyz[0] *= mTransform[0]
                xyz[1] *= mTransform[1]
                xyz[2] *= mTransform[2]
            }
            return mTransformDestination.fromXyz(xyz)
        }

        internal class Rgb : Connector {
            private val mSource: ColorSpace.Rgb

            private val mDestination: ColorSpace.Rgb

            private val mTransform: FloatArray

            constructor(
                source: ColorSpace.Rgb,
                destination: ColorSpace.Rgb,
                intent: RenderIntent,
            ) : super(source, destination, source, destination, intent, null) {
                mSource = source
                mDestination = destination
                mTransform = computeTransform(source, destination, intent)
            }

            override fun transform(rgb: FloatArray): FloatArray {
                rgb[0] = mSource.mClampedEotf(rgb[0].toDouble()).toFloat()
                rgb[1] = mSource.mClampedEotf(rgb[1].toDouble()).toFloat()
                rgb[2] = mSource.mClampedEotf(rgb[2].toDouble()).toFloat()
                mul3x3Float3(mTransform, rgb)
                rgb[0] = mDestination.mClampedOetf(rgb[0].toDouble()).toFloat()
                rgb[1] = mDestination.mClampedOetf(rgb[1].toDouble()).toFloat()
                rgb[2] = mDestination.mClampedOetf(rgb[2].toDouble()).toFloat()
                return rgb
            }

            companion object {

                private fun computeTransform(
                    source: ColorSpace.Rgb,
                    destination: ColorSpace.Rgb,
                    intent: RenderIntent,
                ): FloatArray {
                    if (compare(source.mWhitePoint, destination.mWhitePoint)) {
                        // RGB->RGB using the PCS of both color spaces since they have the same
                        return mul3x3(destination.mInverseTransform, source.mTransform)
                    } else {
                        // RGB->RGB using CIE XYZ D50 as the PCS
                        var transform = source.mTransform
                        var inverseTransform = destination.mInverseTransform

                        val srcXYZ = xyYToXyz(source.mWhitePoint)
                        val dstXYZ = xyYToXyz(destination.mWhitePoint)

                        if (!compare(source.mWhitePoint, ILLUMINANT_D50)) {
                            val srcAdaptation =
                                chromaticAdaptation(
                                    Adaptation.BRADFORD.mTransform,
                                    srcXYZ,
                                    ILLUMINANT_D50_XYZ.copyOf(3),
                                )
                            transform = mul3x3(srcAdaptation, source.mTransform)
                        }

                        if (!compare(destination.mWhitePoint, ILLUMINANT_D50)) {
                            val dstAdaptation =
                                chromaticAdaptation(
                                    Adaptation.BRADFORD.mTransform,
                                    dstXYZ,
                                    ILLUMINANT_D50_XYZ.copyOf(3),
                                )
                            inverseTransform =
                                inverse3x3(mul3x3(dstAdaptation, destination.mTransform))
                        }

                        if (intent == RenderIntent.ABSOLUTE) {
                            transform =
                                mul3x3Diag(
                                    floatArrayOf(
                                        srcXYZ[0] / dstXYZ[0],
                                        srcXYZ[1] / dstXYZ[1],
                                        srcXYZ[2] / dstXYZ[2],
                                    ),
                                    transform,
                                )
                        }

                        return mul3x3(inverseTransform, transform)
                    }
                }
            }
        }

        companion object {

            private fun computeTransform(
                source: ColorSpace,
                destination: ColorSpace,
                intent: RenderIntent,
            ): FloatArray? {
                if (intent != RenderIntent.ABSOLUTE) return null

                val srcRGB = source.model == Model.RGB
                val dstRGB = destination.model == Model.RGB

                if (srcRGB && dstRGB) return null

                if (srcRGB || dstRGB) {
                    val rgb = (((if (srcRGB) source else destination)) as ColorSpace.Rgb)
                    val srcXYZ = (if (srcRGB) xyYToXyz(rgb.mWhitePoint) else ILLUMINANT_D50_XYZ)
                    val dstXYZ = (if (dstRGB) xyYToXyz(rgb.mWhitePoint) else ILLUMINANT_D50_XYZ)
                    return floatArrayOf(
                        srcXYZ[0] / dstXYZ[0],
                        srcXYZ[1] / dstXYZ[1],
                        srcXYZ[2] / dstXYZ[2],
                    )
                }

                return null
            }

            internal fun identity(source: ColorSpace): Connector =
                object : Connector(source, source, RenderIntent.RELATIVE) {
                    override fun transform(v: FloatArray): FloatArray = v
                }
        }
    }

    companion object {

        val ILLUMINANT_A: FloatArray = floatArrayOf(0.44757f, 0.40745f)

        val ILLUMINANT_B: FloatArray = floatArrayOf(0.34842f, 0.35161f)

        val ILLUMINANT_C: FloatArray = floatArrayOf(0.31006f, 0.31616f)

        val ILLUMINANT_D50: FloatArray = floatArrayOf(0.34567f, 0.35850f)

        val ILLUMINANT_D55: FloatArray = floatArrayOf(0.33242f, 0.34743f)

        val ILLUMINANT_D60: FloatArray = floatArrayOf(0.32168f, 0.33767f)

        val ILLUMINANT_D65: FloatArray = floatArrayOf(0.31271f, 0.32902f)

        val ILLUMINANT_D75: FloatArray = floatArrayOf(0.29902f, 0.31485f)

        val ILLUMINANT_E: FloatArray = floatArrayOf(0.33333f, 0.33333f)

        const val MIN_ID: Int = -1

        const val MAX_ID: Int = 63

        private val SRGB_PRIMARIES: FloatArray =
            floatArrayOf(0.640f, 0.330f, 0.300f, 0.600f, 0.150f, 0.060f)

        private val NTSC_1953_PRIMARIES: FloatArray =
            floatArrayOf(0.67f, 0.33f, 0.21f, 0.71f, 0.14f, 0.08f)

        private val DCI_P3_PRIMARIES: FloatArray =
            floatArrayOf(0.680f, 0.320f, 0.265f, 0.690f, 0.150f, 0.060f)

        private val BT2020_PRIMARIES: FloatArray =
            floatArrayOf(0.708f, 0.292f, 0.170f, 0.797f, 0.131f, 0.046f)

        private val GRAY_PRIMARIES: FloatArray = floatArrayOf(1.0f, 1.0f, 1.0f, 1.0f, 1.0f, 1.0f)

        private val ILLUMINANT_D50_XYZ: FloatArray = floatArrayOf(0.964212f, 1.0f, 0.825188f)

        private val SRGB_TRANSFER_PARAMETERS: Rgb.TransferParameters =
            Rgb.TransferParameters(1.0 / 1.055, 0.055 / 1.055, 1.0 / 12.92, 0.04045, 2.4)

        private val SMPTE_170M_TRANSFER_PARAMETERS: Rgb.TransferParameters =
            Rgb.TransferParameters(1.0 / 1.099, 0.099 / 1.099, 1.0 / 4.5, 0.081, 1.0 / 0.45)

        private val BT2020_HLG_TRANSFER_PARAMETERS: Rgb.TransferParameters =
            Rgb.TransferParameters(
                2.0,
                2.0,
                1.0 / 0.17883277,
                0.28466892,
                0.55991073,
                -0.685490157,
                Rgb.TransferParameters.TYPE_HLGish,
            )

        private val BT2020_PQ_TRANSFER_PARAMETERS: Rgb.TransferParameters =
            Rgb.TransferParameters(
                -1.555223,
                1.860454,
                32.0 / 2523.0,
                2413.0 / 128.0,
                -2392.0 / 128.0,
                8192.0 / 1305.0,
                Rgb.TransferParameters.TYPE_PQish,
            )

        private val sNamedColorSpaceMap: MutableMap<Int, ColorSpace> = linkedMapOf()

        private val sDataToColorSpaces: SparseIntArray = SparseIntArray()

        fun connect(source: ColorSpace, destination: ColorSpace): Connector =
            connect(source, destination, RenderIntent.PERCEPTUAL)

        fun connect(source: ColorSpace, destination: ColorSpace, intent: RenderIntent): Connector {
            if (source == destination) return Connector.identity(source)

            if (source.model == Model.RGB && destination.model == Model.RGB) {
                return Connector.Rgb((source as Rgb), (destination as Rgb), intent)
            }

            return Connector(source, destination, intent)
        }

        fun connect(source: ColorSpace): Connector = connect(source, RenderIntent.PERCEPTUAL)

        fun connect(source: ColorSpace, intent: RenderIntent): Connector {
            if (source.isSrgb) return Connector.identity(source)

            if (source.model == Model.RGB) {
                return Connector.Rgb((source as Rgb), (`get`(Named.SRGB) as Rgb), intent)
            }

            return Connector(source, `get`(Named.SRGB), intent)
        }

        fun adapt(colorSpace: ColorSpace, whitePoint: FloatArray): ColorSpace =
            adapt(colorSpace, whitePoint, Adaptation.BRADFORD)

        fun adapt(
            colorSpace: ColorSpace,
            whitePoint: FloatArray,
            adaptation: Adaptation,
        ): ColorSpace {
            if (colorSpace.model == Model.RGB) {
                val rgb = (colorSpace as ColorSpace.Rgb)
                if (compare(rgb.mWhitePoint, whitePoint)) return colorSpace

                val xyz = (if (whitePoint.size == 3) whitePoint.copyOf(3) else xyYToXyz(whitePoint))
                val adaptationTransform =
                    chromaticAdaptation(adaptation.mTransform, xyYToXyz(rgb.whitePoint), xyz)
                val transform = mul3x3(adaptationTransform, rgb.mTransform)

                return ColorSpace.Rgb(rgb, transform, whitePoint)
            }
            return colorSpace
        }

        private fun adaptToIlluminantD50(
            origWhitePoint: FloatArray,
            origTransform: FloatArray,
        ): FloatArray {
            val desired = ILLUMINANT_D50
            if (compare(origWhitePoint, desired)) return origTransform

            val xyz = xyYToXyz(desired)
            val adaptationTransform =
                chromaticAdaptation(Adaptation.BRADFORD.mTransform, xyYToXyz(origWhitePoint), xyz)
            return mul3x3(adaptationTransform, origTransform)
        }

        fun `get`(index: Int): ColorSpace {
            val colorspace = sNamedColorSpaceMap[index]
            if (colorspace == null) {
                throw IllegalArgumentException("Invalid ID: " + index)
            }
            return colorspace
        }

        fun getFromDataSpace(dataSpace: Int): ColorSpace? {
            val index = sDataToColorSpaces.`get`(dataSpace, -1)
            if (index != -1) {
                return ColorSpace.`get`(index)
            } else {
                return null
            }
        }

        fun `get`(name: Named): ColorSpace {
            val colorSpace = sNamedColorSpaceMap[name.ordinal]
            if (colorSpace == null) {
                return checkNotNull(sNamedColorSpaceMap[Named.SRGB.ordinal])
            }
            return colorSpace
        }

        fun match(toXYZD50: FloatArray, function: Rgb.TransferParameters): ColorSpace? {

            val colorspaces = sNamedColorSpaceMap.values
            for (colorSpace in colorspaces) {
                if (colorSpace.model == Model.RGB) {
                    val rgb = (adapt(colorSpace, ILLUMINANT_D50_XYZ) as ColorSpace.Rgb)
                    if (
                        compare(toXYZD50, rgb.mTransform) &&
                            compare(function, rgb.mTransferParameters)
                    ) {
                        return colorSpace
                    }
                }
            }

            return null
        }

        init {
            sNamedColorSpaceMap[Named.SRGB.ordinal] =
                ColorSpace.Rgb(
                    "sRGB IEC61966-2.1",
                    SRGB_PRIMARIES,
                    ILLUMINANT_D65,
                    null,
                    SRGB_TRANSFER_PARAMETERS,
                    Named.SRGB.ordinal,
                )
            sDataToColorSpaces.put(DataSpace.DATASPACE_SRGB, Named.SRGB.ordinal)
            sNamedColorSpaceMap[Named.LINEAR_SRGB.ordinal] =
                ColorSpace.Rgb(
                    "sRGB IEC61966-2.1 (Linear)",
                    SRGB_PRIMARIES,
                    ILLUMINANT_D65,
                    1.0,
                    0.0f,
                    1.0f,
                    Named.LINEAR_SRGB.ordinal,
                )
            sDataToColorSpaces.put(DataSpace.DATASPACE_SRGB_LINEAR, Named.LINEAR_SRGB.ordinal)
            sNamedColorSpaceMap[Named.EXTENDED_SRGB.ordinal] =
                ColorSpace.Rgb(
                    "scRGB-nl IEC 61966-2-2:2003",
                    SRGB_PRIMARIES,
                    ILLUMINANT_D65,
                    null,
                    { x ->
                        absRcpResponse(x, 1.0 / 1.055, 0.055 / 1.055, 1.0 / 12.92, 0.04045, 2.4)
                    },
                    { x -> absResponse(x, 1.0 / 1.055, 0.055 / 1.055, 1.0 / 12.92, 0.04045, 2.4) },
                    -0.799f,
                    2.399f,
                    SRGB_TRANSFER_PARAMETERS,
                    Named.EXTENDED_SRGB.ordinal,
                )
            sDataToColorSpaces.put(DataSpace.DATASPACE_SCRGB, Named.EXTENDED_SRGB.ordinal)
            sNamedColorSpaceMap[Named.LINEAR_EXTENDED_SRGB.ordinal] =
                ColorSpace.Rgb(
                    "scRGB IEC 61966-2-2:2003",
                    SRGB_PRIMARIES,
                    ILLUMINANT_D65,
                    1.0,
                    -0.5f,
                    7.499f,
                    Named.LINEAR_EXTENDED_SRGB.ordinal,
                )
            sDataToColorSpaces.put(
                DataSpace.DATASPACE_SCRGB_LINEAR,
                Named.LINEAR_EXTENDED_SRGB.ordinal,
            )
            sNamedColorSpaceMap[Named.BT709.ordinal] =
                ColorSpace.Rgb(
                    "Rec. ITU-R BT.709-5",
                    SRGB_PRIMARIES,
                    ILLUMINANT_D65,
                    null,
                    SMPTE_170M_TRANSFER_PARAMETERS,
                    Named.BT709.ordinal,
                )
            sDataToColorSpaces.put(DataSpace.DATASPACE_BT709, Named.BT709.ordinal)
            sNamedColorSpaceMap[Named.BT2020.ordinal] =
                ColorSpace.Rgb(
                    "Rec. ITU-R BT.2020-1",
                    BT2020_PRIMARIES,
                    ILLUMINANT_D65,
                    null,
                    Rgb.TransferParameters(
                        1.0 / 1.0993,
                        0.0993 / 1.0993,
                        1.0 / 4.5,
                        0.08145,
                        1.0 / 0.45,
                    ),
                    Named.BT2020.ordinal,
                )

            sDataToColorSpaces.put(DataSpace.DATASPACE_BT2020, Named.BT2020.ordinal)
            sNamedColorSpaceMap[Named.DCI_P3.ordinal] =
                ColorSpace.Rgb(
                    "SMPTE RP 431-2-2007 DCI (P3)",
                    DCI_P3_PRIMARIES,
                    floatArrayOf(0.314f, 0.351f),
                    2.6,
                    0.0f,
                    1.0f,
                    Named.DCI_P3.ordinal,
                )
            sDataToColorSpaces.put(DataSpace.DATASPACE_DCI_P3, Named.DCI_P3.ordinal)
            sNamedColorSpaceMap[Named.DISPLAY_P3.ordinal] =
                ColorSpace.Rgb(
                    "Display P3",
                    DCI_P3_PRIMARIES,
                    ILLUMINANT_D65,
                    null,
                    SRGB_TRANSFER_PARAMETERS,
                    Named.DISPLAY_P3.ordinal,
                )
            sDataToColorSpaces.put(DataSpace.DATASPACE_DISPLAY_P3, Named.DISPLAY_P3.ordinal)
            sNamedColorSpaceMap[Named.NTSC_1953.ordinal] =
                ColorSpace.Rgb(
                    "NTSC (1953)",
                    NTSC_1953_PRIMARIES,
                    ILLUMINANT_C,
                    null,
                    SMPTE_170M_TRANSFER_PARAMETERS,
                    Named.NTSC_1953.ordinal,
                )
            sNamedColorSpaceMap[Named.SMPTE_C.ordinal] =
                ColorSpace.Rgb(
                    "SMPTE-C RGB",
                    floatArrayOf(0.630f, 0.340f, 0.310f, 0.595f, 0.155f, 0.070f),
                    ILLUMINANT_D65,
                    null,
                    SMPTE_170M_TRANSFER_PARAMETERS,
                    Named.SMPTE_C.ordinal,
                )
            sNamedColorSpaceMap[Named.ADOBE_RGB.ordinal] =
                ColorSpace.Rgb(
                    "Adobe RGB (1998)",
                    floatArrayOf(0.64f, 0.33f, 0.21f, 0.71f, 0.15f, 0.06f),
                    ILLUMINANT_D65,
                    2.2,
                    0.0f,
                    1.0f,
                    Named.ADOBE_RGB.ordinal,
                )
            sDataToColorSpaces.put(DataSpace.DATASPACE_ADOBE_RGB, Named.ADOBE_RGB.ordinal)
            sNamedColorSpaceMap[Named.PRO_PHOTO_RGB.ordinal] =
                ColorSpace.Rgb(
                    "ROMM RGB ISO 22028-2:2013",
                    floatArrayOf(0.7347f, 0.2653f, 0.1596f, 0.8404f, 0.0366f, 0.0001f),
                    ILLUMINANT_D50,
                    null,
                    Rgb.TransferParameters(1.0, 0.0, 1.0 / 16.0, 0.031248, 1.8),
                    Named.PRO_PHOTO_RGB.ordinal,
                )
            sNamedColorSpaceMap[Named.ACES.ordinal] =
                ColorSpace.Rgb(
                    "SMPTE ST 2065-1:2012 ACES",
                    floatArrayOf(0.73470f, 0.26530f, 0.0f, 1.0f, 0.00010f, -0.0770f),
                    ILLUMINANT_D60,
                    1.0,
                    -65504.0f,
                    65504.0f,
                    Named.ACES.ordinal,
                )
            sNamedColorSpaceMap[Named.ACESCG.ordinal] =
                ColorSpace.Rgb(
                    "Academy S-2014-004 ACEScg",
                    floatArrayOf(0.713f, 0.293f, 0.165f, 0.830f, 0.128f, 0.044f),
                    ILLUMINANT_D60,
                    1.0,
                    -65504.0f,
                    65504.0f,
                    Named.ACESCG.ordinal,
                )
            sNamedColorSpaceMap[Named.CIE_XYZ.ordinal] = Xyz("Generic XYZ", Named.CIE_XYZ.ordinal)
            sNamedColorSpaceMap[Named.CIE_LAB.ordinal] =
                ColorSpace.Lab("Generic L*a*b*", Named.CIE_LAB.ordinal)
            sNamedColorSpaceMap[Named.BT2020_HLG.ordinal] =
                ColorSpace.Rgb(
                    "Hybrid Log Gamma encoding",
                    BT2020_PRIMARIES,
                    ILLUMINANT_D65,
                    null,
                    { x -> transferHLGOETF(BT2020_HLG_TRANSFER_PARAMETERS, x) },
                    { x -> transferHLGEOTF(BT2020_HLG_TRANSFER_PARAMETERS, x) },
                    0.0f,
                    1.0f,
                    BT2020_HLG_TRANSFER_PARAMETERS,
                    Named.BT2020_HLG.ordinal,
                )
            sDataToColorSpaces.put(DataSpace.DATASPACE_BT2020_HLG, Named.BT2020_HLG.ordinal)
            sNamedColorSpaceMap[Named.BT2020_PQ.ordinal] =
                ColorSpace.Rgb(
                    "Perceptual Quantizer encoding",
                    BT2020_PRIMARIES,
                    ILLUMINANT_D65,
                    null,
                    { x -> transferST2048OETF(BT2020_PQ_TRANSFER_PARAMETERS, x) },
                    { x -> transferST2048EOTF(BT2020_PQ_TRANSFER_PARAMETERS, x) },
                    0.0f,
                    1.0f,
                    BT2020_PQ_TRANSFER_PARAMETERS,
                    Named.BT2020_PQ.ordinal,
                )
            sDataToColorSpaces.put(DataSpace.DATASPACE_BT2020_PQ, Named.BT2020_PQ.ordinal)
            sNamedColorSpaceMap[Named.OK_LAB.ordinal] =
                ColorSpace.OkLab("Oklab", Named.OK_LAB.ordinal)

            sNamedColorSpaceMap[Named.DISPLAY_BT2020.ordinal] =
                ColorSpace.Rgb(
                    "Display BT. 2020",
                    BT2020_PRIMARIES,
                    ILLUMINANT_D65,
                    null,
                    SRGB_TRANSFER_PARAMETERS,
                    Named.DISPLAY_BT2020.ordinal,
                )
            sDataToColorSpaces.put(DataSpace.DATASPACE_DISPLAY_BT2020, Named.DISPLAY_BT2020.ordinal)
        }

        private fun transferHLGOETF(params: Rgb.TransferParameters, input: Double): Double {
            var x = input
            val sign = (if (x < 0) -1.0 else 1.0)
            x *= sign

            // Unpack the transfer params matching skia's packing & invert R, G, and a
            val R = 1.0 / params.a
            val G = 1.0 / params.b
            val a = 1.0 / params.c
            val b = params.d
            val c = params.e
            val K = params.f + 1.0

            x /= K
            return sign * ((if (x <= 1) R * (x).pow(G) else a * ln(x - b) + c))
        }

        private fun transferHLGEOTF(params: Rgb.TransferParameters, input: Double): Double {
            var x = input
            val sign = (if (x < 0) -1.0 else 1.0)
            x *= sign

            // Unpack the transfer params matching skia's packing
            val R = params.a
            val G = params.b
            val a = params.c
            val b = params.d
            val c = params.e
            val K = params.f + 1.0

            return K * sign * ((if (x * R <= 1) (x * R).pow(G) else exp((x - c) * a) + b))
        }

        private fun transferST2048OETF(params: Rgb.TransferParameters, input: Double): Double {
            var x = input
            val sign = (if (x < 0) -1.0 else 1.0)
            x *= sign

            val a = -params.a
            val b = params.d
            val c = 1.0 / params.f
            val d = params.b
            val e = -params.e
            val f = 1.0 / params.c

            val tmp = maxOf(a + b * (x).pow(c), 0.0)
            return sign * (tmp / (d + e * (x).pow(c))).pow(f)
        }

        private fun transferST2048EOTF(pq: Rgb.TransferParameters, input: Double): Double {
            var x = input
            val sign = (if (x < 0) -1.0 else 1.0)
            x *= sign

            val tmp = maxOf(pq.a + pq.b * (x).pow(pq.c), 0.0)
            return sign * (tmp / (pq.d + pq.e * (x).pow(pq.c))).pow(pq.f)
        }

        private fun rcpResponse(
            x: Double,
            a: Double,
            b: Double,
            c: Double,
            d: Double,
            g: Double,
        ): Double = (if (x >= d * c) ((x).pow(1.0 / g) - b) / a else x / c)

        private fun response(
            x: Double,
            a: Double,
            b: Double,
            c: Double,
            d: Double,
            g: Double,
        ): Double = (if (x >= d) (a * x + b).pow(g) else c * x)

        private fun rcpResponse(
            x: Double,
            a: Double,
            b: Double,
            c: Double,
            d: Double,
            e: Double,
            f: Double,
            g: Double,
        ): Double = (if (x >= d * c) ((x - e).pow(1.0 / g) - b) / a else (x - f) / c)

        private fun response(
            x: Double,
            a: Double,
            b: Double,
            c: Double,
            d: Double,
            e: Double,
            f: Double,
            g: Double,
        ): Double = (if (x >= d) (a * x + b).pow(g) + e else c * x + f)

        private fun absRcpResponse(
            x: Double,
            a: Double,
            b: Double,
            c: Double,
            d: Double,
            g: Double,
        ): Double = (rcpResponse((if (x < 0.0) -x else x), a, b, c, d, g)).withSign(x)

        private fun absResponse(
            x: Double,
            a: Double,
            b: Double,
            c: Double,
            d: Double,
            g: Double,
        ): Double = (response((if (x < 0.0) -x else x), a, b, c, d, g)).withSign(x)

        private fun compare(a: Rgb.TransferParameters?, b: Rgb.TransferParameters?): Boolean {
            //noinspection SimplifiableIfStatement
            if (a == null && b == null) return true
            return a != null &&
                b != null &&
                abs(a.a - b.a) < 1e-3 &&
                abs(a.b - b.b) < 1e-3 &&
                abs(a.c - b.c) < 1e-3 &&
                abs(a.d - b.d) < 2e-3 && // Special case for variations in sRGB OETF/EOTF
                abs(a.e - b.e) < 1e-3 &&
                abs(a.f - b.f) < 1e-3 &&
                abs(a.g - b.g) < 1e-3
        }

        private fun compare(a: FloatArray, b: FloatArray): Boolean {
            if (a == b) return true
            for (i in 0 until a.size) {
                if (a[i].compareTo(b[i]) != 0 && abs(a[i] - b[i]) > 1e-3f) return false
            }
            return true
        }

        private fun inverse3x3(m: FloatArray): FloatArray {
            val a = m[0]
            val b = m[3]
            val c = m[6]
            val d = m[1]
            val e = m[4]
            val f = m[7]
            val g = m[2]
            val h = m[5]
            val i = m[8]

            val A = e * i - f * h
            val B = f * g - d * i
            val C = d * h - e * g

            val det = a * A + b * B + c * C

            val inverted = FloatArray(m.size)
            inverted[0] = A / det
            inverted[1] = B / det
            inverted[2] = C / det
            inverted[3] = (c * h - b * i) / det
            inverted[4] = (a * i - c * g) / det
            inverted[5] = (b * g - a * h) / det
            inverted[6] = (b * f - c * e) / det
            inverted[7] = (c * d - a * f) / det
            inverted[8] = (a * e - b * d) / det
            return inverted
        }

        private fun mul3x3(lhs: FloatArray, rhs: FloatArray): FloatArray {
            val r = FloatArray(9)
            r[0] = lhs[0] * rhs[0] + lhs[3] * rhs[1] + lhs[6] * rhs[2]
            r[1] = lhs[1] * rhs[0] + lhs[4] * rhs[1] + lhs[7] * rhs[2]
            r[2] = lhs[2] * rhs[0] + lhs[5] * rhs[1] + lhs[8] * rhs[2]
            r[3] = lhs[0] * rhs[3] + lhs[3] * rhs[4] + lhs[6] * rhs[5]
            r[4] = lhs[1] * rhs[3] + lhs[4] * rhs[4] + lhs[7] * rhs[5]
            r[5] = lhs[2] * rhs[3] + lhs[5] * rhs[4] + lhs[8] * rhs[5]
            r[6] = lhs[0] * rhs[6] + lhs[3] * rhs[7] + lhs[6] * rhs[8]
            r[7] = lhs[1] * rhs[6] + lhs[4] * rhs[7] + lhs[7] * rhs[8]
            r[8] = lhs[2] * rhs[6] + lhs[5] * rhs[7] + lhs[8] * rhs[8]
            return r
        }

        private fun mul3x3Float3(lhs: FloatArray, rhs: FloatArray): FloatArray {
            val r0 = rhs[0]
            val r1 = rhs[1]
            val r2 = rhs[2]
            rhs[0] = lhs[0] * r0 + lhs[3] * r1 + lhs[6] * r2
            rhs[1] = lhs[1] * r0 + lhs[4] * r1 + lhs[7] * r2
            rhs[2] = lhs[2] * r0 + lhs[5] * r1 + lhs[8] * r2
            return rhs
        }

        private fun mul3x3Diag(lhs: FloatArray, rhs: FloatArray): FloatArray =
            floatArrayOf(
                lhs[0] * rhs[0],
                lhs[1] * rhs[1],
                lhs[2] * rhs[2],
                lhs[0] * rhs[3],
                lhs[1] * rhs[4],
                lhs[2] * rhs[5],
                lhs[0] * rhs[6],
                lhs[1] * rhs[7],
                lhs[2] * rhs[8],
            )

        private fun xyYToXyz(xyY: FloatArray): FloatArray =
            floatArrayOf(xyY[0] / xyY[1], 1.0f, (1 - xyY[0] - xyY[1]) / xyY[1])

        private fun chromaticAdaptation(
            matrix: FloatArray,
            srcWhitePoint: FloatArray,
            dstWhitePoint: FloatArray,
        ): FloatArray {
            val srcLMS = mul3x3Float3(matrix, srcWhitePoint)
            val dstLMS = mul3x3Float3(matrix, dstWhitePoint)
            // LMS is a diagonal matrix stored as a float[3]
            val LMS =
                floatArrayOf(dstLMS[0] / srcLMS[0], dstLMS[1] / srcLMS[1], dstLMS[2] / srcLMS[2])
            return mul3x3(inverse3x3(matrix), mul3x3Diag(LMS, matrix))
        }

        fun cctToXyz(cct: Int): FloatArray {
            if (cct < 1) {
                throw IllegalArgumentException("Temperature must be greater than 0")
            }

            val icct = 1e3f / cct
            val icct2 = icct * icct
            val x =
                (if (cct <= 4000.0f)
                    0.179910f + 0.8776956f * icct - 0.2343589f * icct2 - 0.2661239f * icct2 * icct
                else 0.240390f + 0.2226347f * icct + 2.1070379f * icct2 - 3.0258469f * icct2 * icct)

            val x2 = x * x
            val y =
                (if (cct <= 2222.0f)
                    -0.20219683f + 2.18555832f * x - 1.34811020f * x2 - 1.1063814f * x2 * x
                else
                    (if (cct <= 4000.0f)
                        -0.16748867f + 2.09137015f * x - 1.37418593f * x2 - 0.9549476f * x2 * x
                    else -0.37001483f + 3.75112997f * x - 5.8733867f * x2 + 3.0817580f * x2 * x))

            return xyYToXyz(floatArrayOf(x, y))
        }

        fun chromaticAdaptation(
            adaptation: Adaptation,
            srcWhitePoint: FloatArray,
            dstWhitePoint: FloatArray,
        ): FloatArray {
            if (
                (srcWhitePoint.size != 2 && srcWhitePoint.size != 3) ||
                    (dstWhitePoint.size != 2 && dstWhitePoint.size != 3)
            ) {
                throw IllegalArgumentException("A white point array must have 2 or 3 floats")
            }
            val srcXyz =
                (if (srcWhitePoint.size == 3) srcWhitePoint.copyOf(3) else xyYToXyz(srcWhitePoint))
            val dstXyz =
                (if (dstWhitePoint.size == 3) dstWhitePoint.copyOf(3) else xyYToXyz(dstWhitePoint))

            if (compare(srcXyz, dstXyz)) {
                return floatArrayOf(1.0f, 0.0f, 0.0f, 0.0f, 1.0f, 0.0f, 0.0f, 0.0f, 1.0f)
            }
            return chromaticAdaptation(adaptation.mTransform, srcXyz, dstXyz)
        }

        private fun clamp(x: Float, min: Float, max: Float): Float =
            (if (x < min) min else (if (x > max) max else x))
    }

    // Divergence: inline the Android DataSpace values used by this API.
    private object DataSpace {
        const val DATASPACE_UNKNOWN = 0
        const val DATASPACE_SCRGB_LINEAR = 406913024
        const val DATASPACE_SRGB = 142671872
        const val DATASPACE_SCRGB = 411107328
        const val DATASPACE_DISPLAY_P3 = 143261696
        const val DATASPACE_BT2020_HLG = 168165376
        const val DATASPACE_BT2020_PQ = 163971072
        const val DATASPACE_ADOBE_RGB = 151715840
        const val DATASPACE_BT2020 = 147193856
        const val DATASPACE_BT709 = 281083904
        const val DATASPACE_DCI_P3 = 155844608
        const val DATASPACE_SRGB_LINEAR = 138477568
        const val DATASPACE_DISPLAY_BT2020 = 142999552
    }
}
