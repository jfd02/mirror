// Translated from frameworks/base/core/java/android/text/style/TabStopSpan.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.text.style

interface TabStopSpan : ParagraphStyle {
    val tabStop: Int

    open class Standard(offset: Int) : TabStopSpan {
        private var mTabOffset = offset
        override val tabStop: Int
            get() = mTabOffset

        override fun toString(): String = "TabStopSpan.Standard{tabOffset=$tabStop}"
    }
}
