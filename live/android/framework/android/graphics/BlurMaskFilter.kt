// Translated from frameworks/base/graphics/java/android/graphics/BlurMaskFilter.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// SPDX-License-Identifier: Apache-2.0
/*
 * Copyright (C) 2006 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package android.graphics

import android.graphics.natives.wasm.org_jetbrains_skia_MaskFilter__1nMakeBlur
import org.jetbrains.skia.MaskFilter.Companion.convertRadiusToSigma

class BlurMaskFilter(radius: Float, style: Blur) : MaskFilter() {
    enum class Blur { NORMAL, SOLID, OUTER, INNER }

    init {
        val handle = org_jetbrains_skia_MaskFilter__1nMakeBlur(style.ordinal, convertRadiusToSigma(radius), true)
        require(handle != 0) { "Blur mask radius must be positive" }
        native_instance = handle.toUInt().toLong()
    }
}
