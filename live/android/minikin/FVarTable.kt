// Translated from frameworks/minikin/include/minikin/FVarTable.h (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2024 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package minikin

class FVarEntry {
    var minValue: Float
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var maxValue: Float
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var defValue: Float
        get() = TODO("T1")
        set(value) { TODO("T1") }
}

typealias FVarTable = MutableMap<Int, FVarEntry>
