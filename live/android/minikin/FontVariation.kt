// Translated from frameworks/minikin/include/minikin/FontVariation.h (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2018 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package minikin

typealias AxisTag = Int

class FontVariation {
    constructor() { TODO("T1") }

    constructor(axisTag: Int, value: Float) { TODO("T1") }

    var axisTag: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var value: Float
        get() = TODO("T1")
        set(value) { TODO("T1") }
}

fun equals(l: FontVariation, r: FontVariation): Boolean = TODO("T1")

fun notEquals(l: FontVariation, r: FontVariation): Boolean = TODO("T1")

fun lessThan(l: FontVariation, r: FontVariation): Boolean = TODO("T1")

fun greaterThan(l: FontVariation, r: FontVariation): Boolean = TODO("T1")

fun lessThanOrEqual(l: FontVariation, r: FontVariation): Boolean = TODO("T1")

fun greaterThanOrEqual(l: FontVariation, r: FontVariation): Boolean = TODO("T1")

typealias VariationSettings = SortedPackedVector<FontVariation>
