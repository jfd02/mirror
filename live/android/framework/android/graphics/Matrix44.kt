// Translated from frameworks/base/graphics/java/android/graphics/Matrix44.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright 2023 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics

open class Matrix44 {
    val mBackingArray: FloatArray

    constructor() {
        mBackingArray =
            floatArrayOf(
                1.0f,
                0.0f,
                0.0f,
                0.0f,
                0.0f,
                1.0f,
                0.0f,
                0.0f,
                0.0f,
                0.0f,
                1.0f,
                0.0f,
                0.0f,
                0.0f,
                0.0f,
                1.0f,
            )
    }

    constructor(mat: Matrix) {
        val m = FloatArray(9)
        mat.getValues(m)
        mBackingArray =
            floatArrayOf(
                m[0],
                m[1],
                0.0f,
                m[2],
                m[3],
                m[4],
                0.0f,
                m[5],
                0.0f,
                0.0f,
                1.0f,
                0.0f,
                m[6],
                m[7],
                0.0f,
                m[8],
            )
    }

    open fun getValues(dst: FloatArray) {
        require(dst.size >= 16) { "Array must have at least 16 elements" }
        mBackingArray.copyInto(dst)
    }

    open fun setValues(src: FloatArray) {
        if (src.size == 16) {
            src.copyInto(mBackingArray, endIndex = mBackingArray.size)
        } else {
            throw IllegalArgumentException("Src array must be of length 16")
        }
    }

    open fun `get`(row: Int, col: Int): Float {
        if (row >= 0 && row < 4 && col >= 0 && col < 4) {
            return mBackingArray[row * 4 + col]
        }
        throw IllegalArgumentException("invalid row and column values")
    }

    open fun `set`(row: Int, col: Int, `val`: Float) {
        if (row >= 0 && row < 4 && col >= 0 && col < 4) {
            mBackingArray[row * 4 + col] = `val`
        } else {
            throw IllegalArgumentException("invalid row and column values")
        }
    }

    open fun reset() {
        for (i in 0 until mBackingArray.size) {
            mBackingArray[i] = (if ((i % 4 == i / 4)) 1.0f else 0.0f)
        }
    }

    open fun invert(): Boolean {
        val a00 = mBackingArray[0]
        val a01 = mBackingArray[1]
        val a02 = mBackingArray[2]
        val a03 = mBackingArray[3]
        val a10 = mBackingArray[4]
        val a11 = mBackingArray[5]
        val a12 = mBackingArray[6]
        val a13 = mBackingArray[7]
        val a20 = mBackingArray[8]
        val a21 = mBackingArray[9]
        val a22 = mBackingArray[10]
        val a23 = mBackingArray[11]
        val a30 = mBackingArray[12]
        val a31 = mBackingArray[13]
        val a32 = mBackingArray[14]
        val a33 = mBackingArray[15]
        val b00 = a00 * a11 - a01 * a10
        val b01 = a00 * a12 - a02 * a10
        val b02 = a00 * a13 - a03 * a10
        val b03 = a01 * a12 - a02 * a11
        val b04 = a01 * a13 - a03 * a11
        val b05 = a02 * a13 - a03 * a12
        val b06 = a20 * a31 - a21 * a30
        val b07 = a20 * a32 - a22 * a30
        val b08 = a20 * a33 - a23 * a30
        val b09 = a21 * a32 - a22 * a31
        val b10 = a21 * a33 - a23 * a31
        val b11 = a22 * a33 - a23 * a32
        val det = (b00 * b11 - b01 * b10 + b02 * b09 + b03 * b08 - b04 * b07 + b05 * b06)
        if (det == 0.0f) {
            return false
        }
        val invDet = 1.0f / det
        mBackingArray[0] = ((a11 * b11 - a12 * b10 + a13 * b09) * invDet)
        mBackingArray[1] = ((-a01 * b11 + a02 * b10 - a03 * b09) * invDet)
        mBackingArray[2] = ((a31 * b05 - a32 * b04 + a33 * b03) * invDet)
        mBackingArray[3] = ((-a21 * b05 + a22 * b04 - a23 * b03) * invDet)
        mBackingArray[4] = ((-a10 * b11 + a12 * b08 - a13 * b07) * invDet)
        mBackingArray[5] = ((a00 * b11 - a02 * b08 + a03 * b07) * invDet)
        mBackingArray[6] = ((-a30 * b05 + a32 * b02 - a33 * b01) * invDet)
        mBackingArray[7] = ((a20 * b05 - a22 * b02 + a23 * b01) * invDet)
        mBackingArray[8] = ((a10 * b10 - a11 * b08 + a13 * b06) * invDet)
        mBackingArray[9] = ((-a00 * b10 + a01 * b08 - a03 * b06) * invDet)
        mBackingArray[10] = ((a30 * b04 - a31 * b02 + a33 * b00) * invDet)
        mBackingArray[11] = ((-a20 * b04 + a21 * b02 - a23 * b00) * invDet)
        mBackingArray[12] = ((-a10 * b09 + a11 * b07 - a12 * b06) * invDet)
        mBackingArray[13] = ((a00 * b09 - a01 * b07 + a02 * b06) * invDet)
        mBackingArray[14] = ((-a30 * b03 + a31 * b01 - a32 * b00) * invDet)
        mBackingArray[15] = ((a20 * b03 - a21 * b01 + a22 * b00) * invDet)
        return true
    }

    open val isIdentity: Boolean
        get() {
            for (i in 0 until mBackingArray.size) {
                val expected = (if ((i % 4 == i / 4)) 1.0f else 0.0f)
                if (expected != mBackingArray[i]) return false
            }
            return true
        }

    open fun map(x: Float, y: Float, z: Float, w: Float): FloatArray {
        val dst = FloatArray(4)
        this.map(x, y, z, w, dst)
        return dst
    }

    open fun map(x: Float, y: Float, z: Float, w: Float, dst: FloatArray) {
        if (dst.size != 4) {
            throw IllegalArgumentException("Dst array must be of length 4")
        }
        dst[0] =
            x * mBackingArray[0] +
                y * mBackingArray[1] +
                z * mBackingArray[2] +
                w * mBackingArray[3]
        dst[1] =
            x * mBackingArray[4] +
                y * mBackingArray[5] +
                z * mBackingArray[6] +
                w * mBackingArray[7]
        dst[2] =
            x * mBackingArray[8] +
                y * mBackingArray[9] +
                z * mBackingArray[10] +
                w * mBackingArray[11]
        dst[3] =
            x * mBackingArray[12] +
                y * mBackingArray[13] +
                z * mBackingArray[14] +
                w * mBackingArray[15]
    }

    open fun concat(b: Matrix44): Matrix44 {
        val val00 = dot(this, b, 0, 0)
        val val01 = dot(this, b, 0, 1)
        val val02 = dot(this, b, 0, 2)
        val val03 = dot(this, b, 0, 3)
        val val10 = dot(this, b, 1, 0)
        val val11 = dot(this, b, 1, 1)
        val val12 = dot(this, b, 1, 2)
        val val13 = dot(this, b, 1, 3)
        val val20 = dot(this, b, 2, 0)
        val val21 = dot(this, b, 2, 1)
        val val22 = dot(this, b, 2, 2)
        val val23 = dot(this, b, 2, 3)
        val val30 = dot(this, b, 3, 0)
        val val31 = dot(this, b, 3, 1)
        val val32 = dot(this, b, 3, 2)
        val val33 = dot(this, b, 3, 3)

        mBackingArray[0] = val00
        mBackingArray[1] = val01
        mBackingArray[2] = val02
        mBackingArray[3] = val03
        mBackingArray[4] = val10
        mBackingArray[5] = val11
        mBackingArray[6] = val12
        mBackingArray[7] = val13
        mBackingArray[8] = val20
        mBackingArray[9] = val21
        mBackingArray[10] = val22
        mBackingArray[11] = val23
        mBackingArray[12] = val30
        mBackingArray[13] = val31
        mBackingArray[14] = val32
        mBackingArray[15] = val33

        return this
    }

    open fun rotate(deg: Float, xComp: Float, yComp: Float, zComp: Float): Matrix44 {
        val sum = xComp + yComp + zComp
        val x = xComp / sum
        val y = yComp / sum
        val z = zComp / sum

        val c = kotlin.math.cos(deg * kotlin.math.PI / 180.0f).toFloat()
        val s = kotlin.math.sin(deg * kotlin.math.PI / 180.0f).toFloat()
        val t = 1 - c

        val rotVals00 = t * x * x + c
        val rotVals01 = t * x * y - s * z
        val rotVals02 = t * x * z + s * y
        val rotVals10 = t * x * y + s * z
        val rotVals11 = t * y * y + c
        val rotVals12 = t * y * z - s * x
        val rotVals20 = t * x * z - s * y
        val rotVals21 = t * y * z + s * x
        val rotVals22 = t * z * z + c

        val v00 =
            dot(
                mBackingArray[0],
                mBackingArray[1],
                mBackingArray[2],
                mBackingArray[3],
                rotVals00,
                rotVals10,
                rotVals20,
                0f,
            )
        val v01 =
            dot(
                mBackingArray[0],
                mBackingArray[1],
                mBackingArray[2],
                mBackingArray[3],
                rotVals01,
                rotVals11,
                rotVals21,
                0f,
            )
        val v02 =
            dot(
                mBackingArray[0],
                mBackingArray[1],
                mBackingArray[2],
                mBackingArray[3],
                rotVals02,
                rotVals12,
                rotVals22,
                0f,
            )
        val v03 =
            dot(
                mBackingArray[0],
                mBackingArray[1],
                mBackingArray[2],
                mBackingArray[3],
                0f,
                0f,
                0f,
                1f,
            )
        val v10 =
            dot(
                mBackingArray[4],
                mBackingArray[5],
                mBackingArray[6],
                mBackingArray[7],
                rotVals00,
                rotVals10,
                rotVals20,
                0f,
            )
        val v11 =
            dot(
                mBackingArray[4],
                mBackingArray[5],
                mBackingArray[6],
                mBackingArray[7],
                rotVals01,
                rotVals11,
                rotVals21,
                0f,
            )
        val v12 =
            dot(
                mBackingArray[4],
                mBackingArray[5],
                mBackingArray[6],
                mBackingArray[7],
                rotVals02,
                rotVals12,
                rotVals22,
                0f,
            )
        val v13 =
            dot(
                mBackingArray[4],
                mBackingArray[5],
                mBackingArray[6],
                mBackingArray[7],
                0f,
                0f,
                0f,
                1f,
            )
        val v20 =
            dot(
                mBackingArray[8],
                mBackingArray[9],
                mBackingArray[10],
                mBackingArray[11],
                rotVals00,
                rotVals10,
                rotVals20,
                0f,
            )
        val v21 =
            dot(
                mBackingArray[8],
                mBackingArray[9],
                mBackingArray[10],
                mBackingArray[11],
                rotVals01,
                rotVals11,
                rotVals21,
                0f,
            )
        val v22 =
            dot(
                mBackingArray[8],
                mBackingArray[9],
                mBackingArray[10],
                mBackingArray[11],
                rotVals02,
                rotVals12,
                rotVals22,
                0f,
            )
        val v23 =
            dot(
                mBackingArray[8],
                mBackingArray[9],
                mBackingArray[10],
                mBackingArray[11],
                0f,
                0f,
                0f,
                1f,
            )
        val v30 =
            dot(
                mBackingArray[12],
                mBackingArray[13],
                mBackingArray[14],
                mBackingArray[15],
                rotVals00,
                rotVals10,
                rotVals20,
                0f,
            )
        val v31 =
            dot(
                mBackingArray[12],
                mBackingArray[13],
                mBackingArray[14],
                mBackingArray[15],
                rotVals01,
                rotVals11,
                rotVals21,
                0f,
            )
        val v32 =
            dot(
                mBackingArray[12],
                mBackingArray[13],
                mBackingArray[14],
                mBackingArray[15],
                rotVals02,
                rotVals12,
                rotVals22,
                0f,
            )
        val v33 =
            dot(
                mBackingArray[12],
                mBackingArray[13],
                mBackingArray[14],
                mBackingArray[15],
                0f,
                0f,
                0f,
                1f,
            )

        mBackingArray[0] = v00
        mBackingArray[1] = v01
        mBackingArray[2] = v02
        mBackingArray[3] = v03
        mBackingArray[4] = v10
        mBackingArray[5] = v11
        mBackingArray[6] = v12
        mBackingArray[7] = v13
        mBackingArray[8] = v20
        mBackingArray[9] = v21
        mBackingArray[10] = v22
        mBackingArray[11] = v23
        mBackingArray[12] = v30
        mBackingArray[13] = v31
        mBackingArray[14] = v32
        mBackingArray[15] = v33

        return this
    }

    open fun scale(x: Float, y: Float, z: Float): Matrix44 {
        mBackingArray[0] *= x
        mBackingArray[4] *= x
        mBackingArray[8] *= x
        mBackingArray[12] *= x
        mBackingArray[1] *= y
        mBackingArray[5] *= y
        mBackingArray[9] *= y
        mBackingArray[13] *= y
        mBackingArray[2] *= z
        mBackingArray[6] *= z
        mBackingArray[10] *= z
        mBackingArray[14] *= z

        return this
    }

    open fun translate(x: Float, y: Float, z: Float): Matrix44 {
        val newX =
            x * mBackingArray[0] + y * mBackingArray[1] + z * mBackingArray[2] + mBackingArray[3]
        val newY =
            x * mBackingArray[4] + y * mBackingArray[5] + z * mBackingArray[6] + mBackingArray[7]
        val newZ =
            x * mBackingArray[8] + y * mBackingArray[9] + z * mBackingArray[10] + mBackingArray[11]
        val newW =
            x * mBackingArray[12] +
                y * mBackingArray[13] +
                z * mBackingArray[14] +
                mBackingArray[15]

        mBackingArray[3] = newX
        mBackingArray[7] = newY
        mBackingArray[11] = newZ
        mBackingArray[15] = newW

        return this
    }

    override fun toString(): String = buildString {
        // Divergence: Kotlin/Wasm has no java.util.Formatter.
        for (row in 0 until 4) {
            append("| ")
            for (col in 0 until 4) {
                append(mBackingArray[row * 4 + col])
                append(' ')
            }
            appendLine('|')
        }
    }

    override fun equals(other: Any?): Boolean {
        if (other is Matrix44) {
            return mBackingArray.contentEquals(other.mBackingArray)
        }
        return false
    }

    override fun hashCode(): Int {
        return mBackingArray[0].toInt() +
            mBackingArray[1].toInt() +
            mBackingArray[2].toInt() +
            mBackingArray[3].toInt() +
            mBackingArray[4].toInt() +
            mBackingArray[5].toInt() +
            mBackingArray[6].toInt() +
            mBackingArray[7].toInt() +
            mBackingArray[8].toInt() +
            mBackingArray[9].toInt() +
            mBackingArray[10].toInt() +
            mBackingArray[11].toInt() +
            mBackingArray[12].toInt() +
            mBackingArray[13].toInt() +
            mBackingArray[14].toInt() +
            mBackingArray[15].toInt()
    }

    companion object {
        private fun dot(a: Matrix44, b: Matrix44, row: Int, col: Int): Float {
            return (a.`get`(row, 0) * b.`get`(0, col)) +
                (a.`get`(row, 1) * b.`get`(1, col)) +
                (a.`get`(row, 2) * b.`get`(2, col)) +
                (a.`get`(row, 3) * b.`get`(3, col))
        }

        private fun dot(
            r0: Float,
            r1: Float,
            r2: Float,
            r3: Float,
            c0: Float,
            c1: Float,
            c2: Float,
            c3: Float,
        ): Float {
            return (r0 * c0) + (r1 * c1) + (r2 * c2) + (r3 * c3)
        }
    }
}
