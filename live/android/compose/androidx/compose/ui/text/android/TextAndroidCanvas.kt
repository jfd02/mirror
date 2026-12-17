// Copied from ui-text-android 1.13.1: androidMain/androidx/compose/ui/text/android/TextAndroidCanvas.android.kt.
// Modified for Mirror’s WebAssembly runtime.
// SPDX-License-Identifier: Apache-2.0
/*
 * Copyright 2022 The Android Open Source Project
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

@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")

package androidx.compose.ui.text.android

import android.graphics.Canvas
import android.graphics.Rect

/**
 * This is a wrapper around Android Canvas that we get from Compose's native canvas.
 * It exposes the full clip to Layout while drawing into the actual clip on the Skia canvas.
 */
// Divergence: graphics Canvas takes a borrowed Skia handle on Wasm. Sharing that handle delegates
// drawing to the same native canvas, so the Android method-by-method proxy is unnecessary.
internal class TextAndroidCanvas(private val canvas: Canvas) : Canvas(canvas.nativeCanvasWrapper) {
    override fun getClipBounds(bounds: Rect): Boolean {
        // Layout uses these bounds to select which text to draw. Keep all lines when the
        // recording canvas cannot provide bounds. Its clip still applies during playback.
        val currentWidth = if (canvas.getClipBounds(bounds)) bounds.width() else Int.MAX_VALUE
        bounds.set(0, 0, currentWidth, Int.MAX_VALUE)
        return true
    }
}
