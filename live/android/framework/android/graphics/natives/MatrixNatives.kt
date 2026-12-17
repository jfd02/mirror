// Translated from frameworks/base/graphics/java/android/graphics/Matrix.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics.natives

import android.graphics.RectF
import android.graphics.natives.wasm.*
import org.jetbrains.skia.Matrix33

object MatrixNatives {
    private const val SET = 0
    private const val PRE = 1
    private const val POST = 2

    internal fun skiaMatrix(handle: Long): Matrix33 {
        if (handle == 0L) return Matrix33.IDENTITY
        val values = FloatArray(9)
        nGetValues(handle, values)
        return Matrix33(
            values[0], values[1], values[2],
            values[3], values[4], values[5],
            values[6], values[7], values[8],
        )
    }

    private fun NativeMemory.rect(rect: RectF): Int =
        floats(floatArrayOf(rect.left, rect.top, rect.right, rect.bottom))

    fun nSetRectToRect(nObject: Long, src: RectF, dst: RectF, stf: Int): Boolean = NativeMemory().use { memory ->
        at_matrix_rect_to_rect(nObject.toInt(), memory.rect(src), memory.rect(dst), stf) != 0
    }

    fun nSetPolyToPoly(
        nObject: Long,
        src: FloatArray,
        srcIndex: Int,
        dst: FloatArray,
        dstIndex: Int,
        pointCount: Int,
    ): Boolean = NativeMemory().use { memory ->
        val srcPoints = memory.floats(src.copyOfRange(srcIndex, srcIndex + pointCount * 2))
        val dstPoints = memory.floats(dst.copyOfRange(dstIndex, dstIndex + pointCount * 2))
        at_matrix_poly_to_poly(nObject.toInt(), srcPoints, dstPoints, pointCount) != 0
    }

    fun nMapPoints(
        nObject: Long,
        dst: FloatArray,
        dstIndex: Int,
        src: FloatArray,
        srcIndex: Int,
        ptCount: Int,
        isPts: Boolean,
    ): Unit = NativeMemory().use { memory ->
        val input = memory.floats(src.copyOfRange(srcIndex, srcIndex + ptCount * 2))
        val result = memory.alloc(ptCount * 8)
        at_matrix_map_points(nObject.toInt(), result, input, ptCount, isPts.native())
        copyNativeFloats(result, dst, dstIndex, ptCount * 2)
    }

    fun nMapRect(nObject: Long, dst: RectF, src: RectF): Boolean = NativeMemory().use { memory ->
        val output = memory.alloc(16)
        val staysRect = at_matrix_map_rect(nObject.toInt(), output, memory.rect(src)) != 0
        readNativeRect(output, dst)
        staysRect
    }

    fun nGetValues(nObject: Long, values: FloatArray): Unit = NativeMemory().use { memory ->
        val output = memory.alloc(36)
        at_matrix_get(nObject.toInt(), output)
        copyNativeFloats(output, values, 0, 9)
    }

    fun nSetValues(nObject: Long, values: FloatArray): Unit = NativeMemory().use { memory ->
        at_matrix_put(nObject.toInt(), memory.floats(values.copyOfRange(0, 9)))
    }

    fun nIsIdentity(nObject: Long): Boolean = at_matrix_is_identity(nObject.toInt()) != 0

    fun nIsAffine(nObject: Long): Boolean = at_matrix_is_affine(nObject.toInt()) != 0

    fun nRectStaysRect(nObject: Long): Boolean = at_matrix_rect_stays_rect(nObject.toInt()) != 0

    fun nReset(nObject: Long): Unit = at_matrix_reset(nObject.toInt())

    fun nSet(nObject: Long, nOther: Long): Unit = at_matrix_set(nObject.toInt(), nOther.toInt())

    fun nSetTranslate(nObject: Long, dx: Float, dy: Float): Unit = at_matrix_translate(nObject.toInt(), SET, dx, dy)

    fun nSetScale(nObject: Long, sx: Float, sy: Float, px: Float, py: Float): Unit = at_matrix_scale(nObject.toInt(), SET, sx, sy, px, py, 1)

    fun nSetScale(nObject: Long, sx: Float, sy: Float): Unit = at_matrix_scale(nObject.toInt(), SET, sx, sy, 0f, 0f, 0)

    fun nSetRotate(nObject: Long, degrees: Float, px: Float, py: Float): Unit = at_matrix_rotate(nObject.toInt(), SET, degrees, px, py, 1)

    fun nSetRotate(nObject: Long, degrees: Float): Unit = at_matrix_rotate(nObject.toInt(), SET, degrees, 0f, 0f, 0)

    fun nSetSinCos(nObject: Long, sinValue: Float, cosValue: Float, px: Float, py: Float): Unit =
        at_matrix_set_sin_cos(nObject.toInt(), sinValue, cosValue, px, py, 1)

    fun nSetSinCos(nObject: Long, sinValue: Float, cosValue: Float): Unit =
        at_matrix_set_sin_cos(nObject.toInt(), sinValue, cosValue, 0f, 0f, 0)

    fun nSetSkew(nObject: Long, kx: Float, ky: Float, px: Float, py: Float): Unit = at_matrix_skew(nObject.toInt(), SET, kx, ky, px, py, 1)

    fun nSetSkew(nObject: Long, kx: Float, ky: Float): Unit = at_matrix_skew(nObject.toInt(), SET, kx, ky, 0f, 0f, 0)

    fun nSetConcat(nObject: Long, nA: Long, nB: Long): Unit = at_matrix_set_concat(nObject.toInt(), nA.toInt(), nB.toInt())

    fun nPreTranslate(nObject: Long, dx: Float, dy: Float): Unit = at_matrix_translate(nObject.toInt(), PRE, dx, dy)

    fun nPreScale(nObject: Long, sx: Float, sy: Float, px: Float, py: Float): Unit = at_matrix_scale(nObject.toInt(), PRE, sx, sy, px, py, 1)

    fun nPreScale(nObject: Long, sx: Float, sy: Float): Unit = at_matrix_scale(nObject.toInt(), PRE, sx, sy, 0f, 0f, 0)

    fun nPreRotate(nObject: Long, degrees: Float, px: Float, py: Float): Unit = at_matrix_rotate(nObject.toInt(), PRE, degrees, px, py, 1)

    fun nPreRotate(nObject: Long, degrees: Float): Unit = at_matrix_rotate(nObject.toInt(), PRE, degrees, 0f, 0f, 0)

    fun nPreSkew(nObject: Long, kx: Float, ky: Float, px: Float, py: Float): Unit = at_matrix_skew(nObject.toInt(), PRE, kx, ky, px, py, 1)

    fun nPreSkew(nObject: Long, kx: Float, ky: Float): Unit = at_matrix_skew(nObject.toInt(), PRE, kx, ky, 0f, 0f, 0)

    fun nPreConcat(nObject: Long, nOther_matrix: Long): Unit = at_matrix_concat(nObject.toInt(), nOther_matrix.toInt(), 1)

    fun nPostTranslate(nObject: Long, dx: Float, dy: Float): Unit = at_matrix_translate(nObject.toInt(), POST, dx, dy)

    fun nPostScale(nObject: Long, sx: Float, sy: Float, px: Float, py: Float): Unit = at_matrix_scale(nObject.toInt(), POST, sx, sy, px, py, 1)

    fun nPostScale(nObject: Long, sx: Float, sy: Float): Unit = at_matrix_scale(nObject.toInt(), POST, sx, sy, 0f, 0f, 0)

    fun nPostRotate(nObject: Long, degrees: Float, px: Float, py: Float): Unit = at_matrix_rotate(nObject.toInt(), POST, degrees, px, py, 1)

    fun nPostRotate(nObject: Long, degrees: Float): Unit = at_matrix_rotate(nObject.toInt(), POST, degrees, 0f, 0f, 0)

    fun nPostSkew(nObject: Long, kx: Float, ky: Float, px: Float, py: Float): Unit = at_matrix_skew(nObject.toInt(), POST, kx, ky, px, py, 1)

    fun nPostSkew(nObject: Long, kx: Float, ky: Float): Unit = at_matrix_skew(nObject.toInt(), POST, kx, ky, 0f, 0f, 0)

    fun nPostConcat(nObject: Long, nOther_matrix: Long): Unit = at_matrix_concat(nObject.toInt(), nOther_matrix.toInt(), 0)

    fun nInvert(nObject: Long, nInverse: Long): Boolean = at_matrix_invert(nObject.toInt(), nInverse.toInt()) != 0

    fun nMapRadius(nObject: Long, radius: Float): Float = at_matrix_map_radius(nObject.toInt(), radius)

    fun nEquals(nA: Long, nB: Long): Boolean = at_matrix_equals(nA.toInt(), nB.toInt()) != 0
}
