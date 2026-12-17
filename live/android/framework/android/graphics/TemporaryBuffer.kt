// Translated from frameworks/base/graphics/java/android/graphics/TemporaryBuffer.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2007 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics

class TemporaryBuffer private constructor() {
    companion object {
        fun obtain(len: Int): CharArray {
            // Not ported: synchronization is unnecessary on the browser thread.
            val buf = sTemp
            sTemp = null
            return if (buf == null || buf.size < len) CharArray(len) else buf
        }

        fun recycle(temp: CharArray) {
            if (temp.size > 1000) return
            sTemp = temp
        }

        private var sTemp: CharArray? = null
    }
}
