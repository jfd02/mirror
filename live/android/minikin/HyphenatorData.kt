// Translated from frameworks/minikin/rust/hyphenator_data.rs (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright 2026 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package minikin

internal class HyphenatorData {
    private val path: String?
        get() = TODO("T1")

    // Divergence: VirtualFiles supplies immutable bytes in place of mmap and OnceLock.
    private var data: ByteArray?
        get() = TODO("T1")
        set(value) { TODO("T1") }

    fun get(): ByteArray = TODO("T1")

    fun ensure_initialized(): Boolean = TODO("T1")

    companion object {
        fun new_from_path(path: String): HyphenatorData = TODO("T1")

        fun new_from_ptr(ptr: ByteArray): HyphenatorData = TODO("T1")
    }
}
