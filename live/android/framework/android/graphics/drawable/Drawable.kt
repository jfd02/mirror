// Based on frameworks/base/graphics/java/android/graphics/drawable/Drawable.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics.drawable

import android.graphics.Canvas
import android.graphics.Rect
import android.graphics.natives.wasm.withAndroidCanvas

abstract class Drawable {
    open val intrinsicWidth: Int get() = -1
    open val intrinsicHeight: Int get() = -1
    val bounds = Rect()
    var state: IntArray = intArrayOf()
        set(value) {
            if (!field.contentEquals(value)) {
                field = value.copyOf()
                onStateChange(field)
            }
        }

    fun setBounds(left: Int, top: Int, right: Int, bottom: Int) {
        if (bounds.left == left && bounds.top == top && bounds.right == right && bounds.bottom == bottom) return
        bounds.set(left, top, right, bottom)
        onBoundsChange(bounds)
    }

    protected open fun onStateChange(state: IntArray): Boolean = false
    protected open fun onBoundsChange(bounds: Rect) {}
    abstract fun draw(canvas: Canvas)
    fun draw(canvas: org.jetbrains.skia.Canvas) = withAndroidCanvas(canvas, ::draw)
}
