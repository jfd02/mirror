// Based on frameworks/base/core/java/android/view/animation/AccelerateDecelerateInterpolator.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2007 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.view.animation

import kotlin.math.PI
import kotlin.math.cos

/** The cosine easing from AOSP AccelerateDecelerateInterpolator.java. */
class AccelerateDecelerateInterpolator {
    fun getInterpolation(input: Float): Float = (cos((input + 1) * PI) / 2).toFloat() + 0.5f
}
