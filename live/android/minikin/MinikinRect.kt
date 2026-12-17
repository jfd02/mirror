// Translated from frameworks/minikin/include/minikin/MinikinRect.h (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2018 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package minikin

class MinikinRect {
    constructor() { TODO("T1") }

    constructor(left: Float, top: Float, right: Float, bottom: Float) { TODO("T1") }

    fun isEmpty(): Boolean = TODO("T1")

    fun isValid(): Boolean = TODO("T1")

    fun width(): Float = TODO("T1")

    fun setEmpty() { TODO("T1") }

    fun offset(dx: Float, dy: Float) { TODO("T1") }

    fun join(l: Float, t: Float, r: Float, b: Float, dx: Float, dy: Float) { TODO("T1") }

    fun offset(p: Point) { TODO("T1") }

    fun join(r: MinikinRect) { TODO("T1") }

    fun join(r: MinikinRect, dx: Float, dy: Float) { TODO("T1") }

    fun join(r: MinikinRect, p: Point) { TODO("T1") }

    var mLeft: Float
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var mTop: Float
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var mRight: Float
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var mBottom: Float
        get() = TODO("T1")
        set(value) { TODO("T1") }

    companion object {
        fun makeInvalid(): MinikinRect = TODO("T1")
    }
}

fun equals(l: MinikinRect, r: MinikinRect): Boolean = TODO("T1")

fun notEquals(l: MinikinRect, r: MinikinRect): Boolean = TODO("T1")
