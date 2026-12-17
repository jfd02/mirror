// Translated from frameworks/minikin/include/minikin/FontStyle.h (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2017 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package minikin

class FontStyle {
    enum class Weight(val value: Int) {
        THIN(100),
        EXTRA_LIGHT(200),
        LIGHT(300),
        NORMAL(400),
        MEDIUM(500),
        SEMI_BOLD(600),
        BOLD(700),
        EXTRA_BOLD(800),
        BLACK(900),
        EXTRA_BLACK(1000),
    }

    enum class Slant(val value: Int) {
        ITALIC(0),
        UPRIGHT(1),
    }

    constructor() { TODO("T1") }

    constructor(weight: Weight) { TODO("T1") }

    constructor(slant: Slant) { TODO("T1") }

    constructor(weight: Weight, slant: Slant) { TODO("T1") }

    constructor(weight: Int, slant: Slant) { TODO("T1") }

    constructor(reader: BufferReader) { TODO("T1") }

    fun writeTo(writer: BufferWriter) { TODO("T1") }

    fun weight(): Int = TODO("T1")

    fun slant(): Slant = TODO("T1")

    fun isItalic(): Boolean = TODO("T1")

    fun identifier(): Int = TODO("T1")

    private var mWeight: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mSlant: Slant
        get() = TODO("T1")
        set(value) { TODO("T1") }
}

fun equals(l: FontStyle, r: FontStyle): Boolean = TODO("T1")

fun notEquals(l: FontStyle, r: FontStyle): Boolean = TODO("T1")
