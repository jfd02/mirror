// Translated from frameworks/minikin/include/minikin/GraphemeBreak.h (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2014 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package minikin

class GraphemeBreak {
    enum class MoveOpt(val value: Int) {
        AFTER(0),
        AT_OR_AFTER(1),
        BEFORE(2),
        AT_OR_BEFORE(3),
        AT(4),
    }

    companion object {
        fun isGraphemeBreak(
            advances: FloatArray,
            buf: CharArray,
            start: Int,
            count: Int,
            offset: Int,
        ): Boolean = TODO("T1")

        fun getTextRunCursor(
            advances: FloatArray,
            buf: CharArray,
            start: Int,
            count: Int,
            offset: Int,
            opt: MoveOpt,
        ): Int = TODO("T1")
    }
}
