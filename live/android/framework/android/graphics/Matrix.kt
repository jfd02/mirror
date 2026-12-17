// Translated from frameworks/base/graphics/java/android/graphics/Matrix.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics

import libcore.util.NativeAllocationRegistry
import android.graphics.natives.MatrixExtraNatives
import android.graphics.natives.MatrixNatives

open class Matrix {
    private val native_instance: Long

    constructor() {
        native_instance = ExtraNatives.nCreate(0L)
        NativeAllocationRegistry.register(this, native_instance, MatrixExtraNatives.nGetNativeFinalizer())
    }

    constructor(src: Matrix?) {
        native_instance = ExtraNatives.nCreate((if (src != null) src.native_instance else 0L))
        NativeAllocationRegistry.register(this, native_instance, MatrixExtraNatives.nGetNativeFinalizer())
    }

    open val isIdentity: Boolean
        get() = nIsIdentity(native_instance)

    open val isAffine: Boolean
        get() = nIsAffine(native_instance)

    open fun rectStaysRect(): Boolean = nRectStaysRect(native_instance)

    open fun `set`(src: Matrix?) {
        if (src == null) {
            reset()
        } else {
            nSet(native_instance, src.native_instance)
        }
    }

    override fun equals(other: Any?): Boolean {
        // if (obj == this) return true; -- NaN value would mean matrix != itself
        if (!(other is Matrix)) {
            return false
        }
        return nEquals(native_instance, ((other as Matrix)).native_instance)
    }

    override fun hashCode(): Int {
        // This should generate the hash code by performing some arithmetic operation on all
        // the matrix elements -- our equals() does an element-by-element comparison, and we
        // need to ensure that the hash code for two equal objects is the same. We're not
        // really using this at the moment, so we take the easy way out.
        return 44
    }

    open fun reset() {
        nReset(native_instance)
    }

    open fun setTranslate(dx: Float, dy: Float) {
        nSetTranslate(native_instance, dx, dy)
    }

    open fun setScale(sx: Float, sy: Float, px: Float, py: Float) {
        nSetScale(native_instance, sx, sy, px, py)
    }

    open fun setScale(sx: Float, sy: Float) {
        nSetScale(native_instance, sx, sy)
    }

    open fun setRotate(degrees: Float, px: Float, py: Float) {
        nSetRotate(native_instance, degrees, px, py)
    }

    open fun setRotate(degrees: Float) {
        nSetRotate(native_instance, degrees)
    }

    open fun setSinCos(sinValue: Float, cosValue: Float, px: Float, py: Float) {
        nSetSinCos(native_instance, sinValue, cosValue, px, py)
    }

    open fun setSinCos(sinValue: Float, cosValue: Float) {
        nSetSinCos(native_instance, sinValue, cosValue)
    }

    open fun setSkew(kx: Float, ky: Float, px: Float, py: Float) {
        nSetSkew(native_instance, kx, ky, px, py)
    }

    open fun setSkew(kx: Float, ky: Float) {
        nSetSkew(native_instance, kx, ky)
    }

    open fun setConcat(a: Matrix, b: Matrix): Boolean {
        nSetConcat(native_instance, a.native_instance, b.native_instance)
        return true
    }

    open fun preTranslate(dx: Float, dy: Float): Boolean {
        nPreTranslate(native_instance, dx, dy)
        return true
    }

    open fun preScale(sx: Float, sy: Float, px: Float, py: Float): Boolean {
        nPreScale(native_instance, sx, sy, px, py)
        return true
    }

    open fun preScale(sx: Float, sy: Float): Boolean {
        nPreScale(native_instance, sx, sy)
        return true
    }

    open fun preRotate(degrees: Float, px: Float, py: Float): Boolean {
        nPreRotate(native_instance, degrees, px, py)
        return true
    }

    open fun preRotate(degrees: Float): Boolean {
        nPreRotate(native_instance, degrees)
        return true
    }

    open fun preSkew(kx: Float, ky: Float, px: Float, py: Float): Boolean {
        nPreSkew(native_instance, kx, ky, px, py)
        return true
    }

    open fun preSkew(kx: Float, ky: Float): Boolean {
        nPreSkew(native_instance, kx, ky)
        return true
    }

    open fun preConcat(other: Matrix): Boolean {
        nPreConcat(native_instance, other.native_instance)
        return true
    }

    open fun postTranslate(dx: Float, dy: Float): Boolean {
        nPostTranslate(native_instance, dx, dy)
        return true
    }

    open fun postScale(sx: Float, sy: Float, px: Float, py: Float): Boolean {
        nPostScale(native_instance, sx, sy, px, py)
        return true
    }

    open fun postScale(sx: Float, sy: Float): Boolean {
        nPostScale(native_instance, sx, sy)
        return true
    }

    open fun postRotate(degrees: Float, px: Float, py: Float): Boolean {
        nPostRotate(native_instance, degrees, px, py)
        return true
    }

    open fun postRotate(degrees: Float): Boolean {
        nPostRotate(native_instance, degrees)
        return true
    }

    open fun postSkew(kx: Float, ky: Float, px: Float, py: Float): Boolean {
        nPostSkew(native_instance, kx, ky, px, py)
        return true
    }

    open fun postSkew(kx: Float, ky: Float): Boolean {
        nPostSkew(native_instance, kx, ky)
        return true
    }

    open fun postConcat(other: Matrix): Boolean {
        nPostConcat(native_instance, other.native_instance)
        return true
    }

    enum class ScaleToFit(internal val nativeInt: Int) {
        FILL(0),
        START(1),
        CENTER(2),
        END(3),
    }

    open fun setRectToRect(src: RectF, dst: RectF, stf: ScaleToFit): Boolean {
        if (dst == null || src == null) {
            throw NullPointerException()
        }
        return nSetRectToRect(native_instance, src, dst, stf.nativeInt)
    }

    open fun setPolyToPoly(
        src: FloatArray,
        srcIndex: Int,
        dst: FloatArray,
        dstIndex: Int,
        pointCount: Int,
    ): Boolean {
        if (pointCount > 4) {
            throw IllegalArgumentException()
        }
        checkPointArrays(src, srcIndex, dst, dstIndex, pointCount)
        return nSetPolyToPoly(native_instance, src, srcIndex, dst, dstIndex, pointCount)
    }

    open fun invert(inverse: Matrix): Boolean = nInvert(native_instance, inverse.native_instance)

    open fun mapPoints(
        dst: FloatArray,
        dstIndex: Int,
        src: FloatArray,
        srcIndex: Int,
        pointCount: Int,
    ) {
        checkPointArrays(src, srcIndex, dst, dstIndex, pointCount)
        nMapPoints(native_instance, dst, dstIndex, src, srcIndex, pointCount, true)
    }

    open fun mapVectors(
        dst: FloatArray,
        dstIndex: Int,
        src: FloatArray,
        srcIndex: Int,
        vectorCount: Int,
    ) {
        checkPointArrays(src, srcIndex, dst, dstIndex, vectorCount)
        nMapPoints(native_instance, dst, dstIndex, src, srcIndex, vectorCount, false)
    }

    open fun mapPoints(dst: FloatArray, src: FloatArray) {
        if (dst.size != src.size) {
            throw IndexOutOfBoundsException()
        }
        mapPoints(dst, 0, src, 0, dst.size shr 1)
    }

    open fun mapVectors(dst: FloatArray, src: FloatArray) {
        if (dst.size != src.size) {
            throw IndexOutOfBoundsException()
        }
        mapVectors(dst, 0, src, 0, dst.size shr 1)
    }

    open fun mapPoints(pts: FloatArray) {
        mapPoints(pts, 0, pts, 0, pts.size shr 1)
    }

    open fun mapVectors(vecs: FloatArray) {
        mapVectors(vecs, 0, vecs, 0, vecs.size shr 1)
    }

    open fun mapRect(dst: RectF, src: RectF): Boolean {
        if (dst == null || src == null) {
            throw NullPointerException()
        }
        return nMapRect(native_instance, dst, src)
    }

    open fun mapRect(rect: RectF): Boolean = mapRect(rect, rect)

    open fun mapRadius(radius: Float): Float = nMapRadius(native_instance, radius)

    open fun getValues(values: FloatArray) {
        if (values.size < 9) {
            throw IndexOutOfBoundsException()
        }
        nGetValues(native_instance, values)
    }

    open fun setValues(values: FloatArray) {
        if (values.size < 9) {
            throw IndexOutOfBoundsException()
        }
        nSetValues(native_instance, values)
    }

    override fun toString(): String = "Matrix{${toShortString()}}"

    open fun toShortString(): String {
        val values = FloatArray(9)
        getValues(values)
        return "[${values[0]}, ${values[1]}, ${values[2]}]" +
            "[${values[3]}, ${values[4]}, ${values[5]}]" +
            "[${values[6]}, ${values[7]}, ${values[8]}]"
    }

    fun ni(): Long = native_instance

    private class ExtraNatives {

        companion object {
            fun nCreate(nSrc_or_zero: Long): Long = MatrixExtraNatives.nCreate(nSrc_or_zero)

            private fun nGetNativeFinalizer(): Long = MatrixExtraNatives.nGetNativeFinalizer()
        }
    }

    companion object {
        private fun checkPointArrays(
            src: FloatArray,
            srcIndex: Int,
            dst: FloatArray,
            dstIndex: Int,
            pointCount: Int,
        ) {
            val srcStop = srcIndex + (pointCount shl 1)
            val dstStop = dstIndex + (pointCount shl 1)
            if (
                (pointCount or srcIndex or dstIndex or srcStop or dstStop) < 0 ||
                    srcStop > src.size ||
                    dstStop > dst.size
            )
                throw IndexOutOfBoundsException()
        }

        private fun nSetRectToRect(nObject: Long, src: RectF, dst: RectF, stf: Int): Boolean =
            MatrixNatives.nSetRectToRect(nObject, src, dst, stf)

        private fun nSetPolyToPoly(
            nObject: Long,
            src: FloatArray,
            srcIndex: Int,
            dst: FloatArray,
            dstIndex: Int,
            pointCount: Int,
        ): Boolean = MatrixNatives.nSetPolyToPoly(nObject, src, srcIndex, dst, dstIndex, pointCount)

        private fun nMapPoints(
            nObject: Long,
            dst: FloatArray,
            dstIndex: Int,
            src: FloatArray,
            srcIndex: Int,
            ptCount: Int,
            isPts: Boolean,
        ) = MatrixNatives.nMapPoints(nObject, dst, dstIndex, src, srcIndex, ptCount, isPts)

        private fun nMapRect(nObject: Long, dst: RectF, src: RectF): Boolean =
            MatrixNatives.nMapRect(nObject, dst, src)

        private fun nGetValues(nObject: Long, values: FloatArray) =
            MatrixNatives.nGetValues(nObject, values)

        private fun nSetValues(nObject: Long, values: FloatArray) =
            MatrixNatives.nSetValues(nObject, values)

        private fun nIsIdentity(nObject: Long): Boolean = MatrixNatives.nIsIdentity(nObject)

        private fun nIsAffine(nObject: Long): Boolean = MatrixNatives.nIsAffine(nObject)

        private fun nRectStaysRect(nObject: Long): Boolean = MatrixNatives.nRectStaysRect(nObject)

        private fun nReset(nObject: Long) = MatrixNatives.nReset(nObject)

        private fun nSet(nObject: Long, nOther: Long) = MatrixNatives.nSet(nObject, nOther)

        private fun nSetTranslate(nObject: Long, dx: Float, dy: Float) =
            MatrixNatives.nSetTranslate(nObject, dx, dy)

        private fun nSetScale(nObject: Long, sx: Float, sy: Float, px: Float, py: Float) =
            MatrixNatives.nSetScale(nObject, sx, sy, px, py)

        private fun nSetScale(nObject: Long, sx: Float, sy: Float) =
            MatrixNatives.nSetScale(nObject, sx, sy)

        private fun nSetRotate(nObject: Long, degrees: Float, px: Float, py: Float) =
            MatrixNatives.nSetRotate(nObject, degrees, px, py)

        private fun nSetRotate(nObject: Long, degrees: Float) =
            MatrixNatives.nSetRotate(nObject, degrees)

        private fun nSetSinCos(
            nObject: Long,
            sinValue: Float,
            cosValue: Float,
            px: Float,
            py: Float,
        ) = MatrixNatives.nSetSinCos(nObject, sinValue, cosValue, px, py)

        private fun nSetSinCos(nObject: Long, sinValue: Float, cosValue: Float) =
            MatrixNatives.nSetSinCos(nObject, sinValue, cosValue)

        private fun nSetSkew(nObject: Long, kx: Float, ky: Float, px: Float, py: Float) =
            MatrixNatives.nSetSkew(nObject, kx, ky, px, py)

        private fun nSetSkew(nObject: Long, kx: Float, ky: Float) =
            MatrixNatives.nSetSkew(nObject, kx, ky)

        private fun nSetConcat(nObject: Long, nA: Long, nB: Long) =
            MatrixNatives.nSetConcat(nObject, nA, nB)

        private fun nPreTranslate(nObject: Long, dx: Float, dy: Float) =
            MatrixNatives.nPreTranslate(nObject, dx, dy)

        private fun nPreScale(nObject: Long, sx: Float, sy: Float, px: Float, py: Float) =
            MatrixNatives.nPreScale(nObject, sx, sy, px, py)

        private fun nPreScale(nObject: Long, sx: Float, sy: Float) =
            MatrixNatives.nPreScale(nObject, sx, sy)

        private fun nPreRotate(nObject: Long, degrees: Float, px: Float, py: Float) =
            MatrixNatives.nPreRotate(nObject, degrees, px, py)

        private fun nPreRotate(nObject: Long, degrees: Float) =
            MatrixNatives.nPreRotate(nObject, degrees)

        private fun nPreSkew(nObject: Long, kx: Float, ky: Float, px: Float, py: Float) =
            MatrixNatives.nPreSkew(nObject, kx, ky, px, py)

        private fun nPreSkew(nObject: Long, kx: Float, ky: Float) =
            MatrixNatives.nPreSkew(nObject, kx, ky)

        private fun nPreConcat(nObject: Long, nOther_matrix: Long) =
            MatrixNatives.nPreConcat(nObject, nOther_matrix)

        private fun nPostTranslate(nObject: Long, dx: Float, dy: Float) =
            MatrixNatives.nPostTranslate(nObject, dx, dy)

        private fun nPostScale(nObject: Long, sx: Float, sy: Float, px: Float, py: Float) =
            MatrixNatives.nPostScale(nObject, sx, sy, px, py)

        private fun nPostScale(nObject: Long, sx: Float, sy: Float) =
            MatrixNatives.nPostScale(nObject, sx, sy)

        private fun nPostRotate(nObject: Long, degrees: Float, px: Float, py: Float) =
            MatrixNatives.nPostRotate(nObject, degrees, px, py)

        private fun nPostRotate(nObject: Long, degrees: Float) =
            MatrixNatives.nPostRotate(nObject, degrees)

        private fun nPostSkew(nObject: Long, kx: Float, ky: Float, px: Float, py: Float) =
            MatrixNatives.nPostSkew(nObject, kx, ky, px, py)

        private fun nPostSkew(nObject: Long, kx: Float, ky: Float) =
            MatrixNatives.nPostSkew(nObject, kx, ky)

        private fun nPostConcat(nObject: Long, nOther_matrix: Long) =
            MatrixNatives.nPostConcat(nObject, nOther_matrix)

        private fun nInvert(nObject: Long, nInverse: Long): Boolean =
            MatrixNatives.nInvert(nObject, nInverse)

        private fun nMapRadius(nObject: Long, radius: Float): Float =
            MatrixNatives.nMapRadius(nObject, radius)

        private fun nEquals(nA: Long, nB: Long): Boolean = MatrixNatives.nEquals(nA, nB)

        const val MSCALE_X: Int = 0

        const val MSKEW_X: Int = 1

        const val MTRANS_X: Int = 2

        const val MSKEW_Y: Int = 3

        const val MSCALE_Y: Int = 4

        const val MTRANS_Y: Int = 5

        const val MPERSP_0: Int = 6

        const val MPERSP_1: Int = 7

        const val MPERSP_2: Int = 8

        val IDENTITY_MATRIX: Matrix by lazy {
            object : Matrix() {
                private fun immutable(): Nothing =
                    throw IllegalStateException("Matrix can not be modified")

                override fun `set`(src: Matrix?) = immutable()

                override fun reset() = immutable()

                override fun setTranslate(dx: Float, dy: Float) = immutable()

                override fun setScale(sx: Float, sy: Float, px: Float, py: Float) = immutable()

                override fun setScale(sx: Float, sy: Float) = immutable()

                override fun setRotate(degrees: Float, px: Float, py: Float) = immutable()

                override fun setRotate(degrees: Float) = immutable()

                override fun setSinCos(sinValue: Float, cosValue: Float, px: Float, py: Float) =
                    immutable()

                override fun setSinCos(sinValue: Float, cosValue: Float) = immutable()

                override fun setSkew(kx: Float, ky: Float, px: Float, py: Float) = immutable()

                override fun setSkew(kx: Float, ky: Float) = immutable()

                override fun setConcat(a: Matrix, b: Matrix): Boolean = immutable()

                override fun preTranslate(dx: Float, dy: Float): Boolean = immutable()

                override fun preScale(sx: Float, sy: Float, px: Float, py: Float): Boolean =
                    immutable()

                override fun preScale(sx: Float, sy: Float): Boolean = immutable()

                override fun preRotate(degrees: Float, px: Float, py: Float): Boolean = immutable()

                override fun preRotate(degrees: Float): Boolean = immutable()

                override fun preSkew(kx: Float, ky: Float, px: Float, py: Float): Boolean =
                    immutable()

                override fun preSkew(kx: Float, ky: Float): Boolean = immutable()

                override fun preConcat(other: Matrix): Boolean = immutable()

                override fun postTranslate(dx: Float, dy: Float): Boolean = immutable()

                override fun postScale(sx: Float, sy: Float, px: Float, py: Float): Boolean =
                    immutable()

                override fun postScale(sx: Float, sy: Float): Boolean = immutable()

                override fun postRotate(degrees: Float, px: Float, py: Float): Boolean = immutable()

                override fun postRotate(degrees: Float): Boolean = immutable()

                override fun postSkew(kx: Float, ky: Float, px: Float, py: Float): Boolean =
                    immutable()

                override fun postSkew(kx: Float, ky: Float): Boolean = immutable()

                override fun postConcat(other: Matrix): Boolean = immutable()

                override fun setRectToRect(src: RectF, dst: RectF, stf: ScaleToFit): Boolean =
                    immutable()

                override fun setPolyToPoly(
                    src: FloatArray,
                    srcIndex: Int,
                    dst: FloatArray,
                    dstIndex: Int,
                    pointCount: Int,
                ): Boolean = immutable()

                override fun setValues(values: FloatArray) = immutable()
            }
        }
    }
}
