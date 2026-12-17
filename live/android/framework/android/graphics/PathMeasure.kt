// Adapted from frameworks/base/graphics/java/android/graphics/PathMeasure.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2007 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics

import android.graphics.natives.wasm.FrameworkPaths
import org.jetbrains.skia.PathMeasure as SkiaPathMeasure

class PathMeasure(path: Path? = null, forceClosed: Boolean = false) {
    private val measure = SkiaPathMeasure(path?.let { FrameworkPaths.path(it.mNativePath) }, forceClosed)

    val length: Float get() = measure.length
    val isClosed: Boolean get() = measure.isClosed
    fun nextContour(): Boolean = measure.nextContour()

    fun getPosTan(distance: Float, position: FloatArray?, tangent: FloatArray?): Boolean {
        if (position != null && position.size < 2 || tangent != null && tangent.size < 2) {
            throw IndexOutOfBoundsException("PathMeasure needs two floats")
        }
        val point = measure.getPosition(distance) ?: return false
        if (position != null) {
            position[0] = point.x
            position[1] = point.y
        }
        if (tangent != null) {
            val direction = measure.getTangent(distance) ?: return false
            tangent[0] = direction.x
            tangent[1] = direction.y
        }
        return true
    }
}
