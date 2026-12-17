// Translated from frameworks/base/graphics/java/android/graphics/Shader.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics

import libcore.util.NativeAllocationRegistry
import android.graphics.natives.ShaderNatives

open class Shader {
    // Not ported: Parcel serialization and native allocation registries require Android runtime
    // services.

    constructor() {
        mColorSpace = null
    }

    protected constructor(colorSpace: ColorSpace) {
        mColorSpace = colorSpace
        // Fail immediately if the ColorSpace cannot supply a native instance.
        mColorSpace.nativeInstance
    }

    private val mColorSpace: ColorSpace?

    protected open fun colorSpace(): ColorSpace? = mColorSpace

    private var mNativeInstance: Long = 0L

    private var mLocalMatrix: Matrix? = null

    enum class TileMode(internal val nativeInt: Int) {
        CLAMP(0),
        REPEAT(1),
        MIRROR(2),
        DECAL(3),
    }

    open fun getLocalMatrix(localM: Matrix): Boolean {
        val matrix = mLocalMatrix ?: return false
        localM.`set`(matrix)
        return true
    }

    open fun setLocalMatrix(localM: Matrix?) {
        if (localM == null || localM.isIdentity) {
            if (mLocalMatrix != null) {
                mLocalMatrix = null
                discardNativeInstance()
            }
        } else {
            val matrix = mLocalMatrix
            if (matrix == null) {
                mLocalMatrix = Matrix(localM)
                discardNativeInstance()
            } else if (matrix != localM) {
                matrix.`set`(localM)
                discardNativeInstance()
            }
        }
    }

    protected open fun createNativeInstance(nativeMatrix: Long, filterFromPaint: Boolean): Long = 0L

    private var releaseNative: (() -> Unit)? = null

    protected fun discardNativeInstance() {
        releaseNative?.invoke()
        releaseNative = null
        mNativeInstance = 0L
    }

    protected open fun shouldDiscardNativeInstance(filterBitmap: Boolean): Boolean = false

    fun getNativeInstance(filterFromPaint: Boolean): Long {
        if (shouldDiscardNativeInstance(filterFromPaint)) discardNativeInstance()
        if (mNativeInstance == 0L) {
            mNativeInstance = createNativeInstance(mLocalMatrix?.ni() ?: 0L, filterFromPaint)
            releaseNative = NativeAllocationRegistry.register(this, mNativeInstance, nativeGetFinalizer())
        }
        return mNativeInstance
    }

    val nativeInstance: Long
        get() = getNativeInstance(false)

    companion object {
        private fun nativeGetFinalizer(): Long = ShaderNatives.nativeGetFinalizer()

        protected fun convertColors(colors: IntArray): LongArray {
            require(colors.size >= 2) { "needs >= 2 number of colors" }
            return LongArray(colors.size) { Color.pack(colors[it]) }
        }

        protected fun detectColorSpace(colors: LongArray): ColorSpace {
            require(colors.size >= 2) { "needs >= 2 number of colors" }
            val colorSpace = Color.colorSpace(colors[0])
            for (i in 1 until colors.size) {
                require(Color.colorSpace(colors[i]) === colorSpace) {
                    "All colors must be in the same ColorSpace!"
                }
            }
            return colorSpace
        }
    }
}
