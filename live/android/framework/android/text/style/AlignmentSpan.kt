// Translated from frameworks/base/core/java/android/text/style/AlignmentSpan.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.text.style

import android.text.Layout

interface AlignmentSpan : ParagraphStyle {
    val alignment: Layout.Alignment

    open class Standard(align: Layout.Alignment) : AlignmentSpan {
        private val mAlignment = align
        override val alignment: Layout.Alignment
            get() = mAlignment

        override fun toString(): String = "AlignmentSpan.Standard{alignment=$alignment}"
    }
}
