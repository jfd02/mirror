// Translated from frameworks/base/graphics/java/android/graphics/PorterDuffXfermode.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics

open class PorterDuffXfermode : Xfermode {
    var porterDuffMode: Int = DEFAULT

    constructor() : super()

    constructor(mode: PorterDuff.Mode) : super() {
        porterDuffMode = mode.nativeInt
    }

    companion object {
        val DEFAULT: Int = PorterDuff.Mode.SRC_OVER.nativeInt
    }
}
