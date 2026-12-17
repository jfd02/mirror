// Based on libcore/luni/src/main/java/libcore/util/NativeAllocationRegistry.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2015 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package libcore.util

import android.graphics.natives.wasm.at_graphics_unref

/** Releases a Wasm allocation when its Kotlin owner becomes unreachable. */
internal object NativeAllocationRegistry {
    private val finalizers = mutableListOf<(Long) -> Unit>()
    val refCountedFinalizer = finalizer { at_graphics_unref(it.toInt()) }

    fun finalizer(free: (Long) -> Unit): Long {
        finalizers.add(free)
        return finalizers.size.toLong()
    }

    fun register(owner: Any, handle: Long, finalizer: Long): () -> Unit =
        register(owner, handle, finalizers[finalizer.toInt() - 1])

    fun register(owner: Any, handle: Long, free: (Long) -> Unit): () -> Unit {
        if (handle == 0L) return {}
        val allocation = Allocation(handle, free)
        val record = allocation.toJsReference()
        registry.register(owner.toJsReference(), record, record)
        return {
            registry.unregister(record)
            allocation.release()
        }
    }

    // The registry retains this record, so it must never hold the owner.
    class Allocation(private var handle: Long, private val free: (Long) -> Unit) {
        fun release() {
            val pointer = handle
            if (pointer == 0L) return
            handle = 0L
            free(pointer)
        }
    }

    private val registry = FinalizationRegistry { allocation -> allocation.get().release() }
}

private external class FinalizationRegistry(cleanup: (JsReference<NativeAllocationRegistry.Allocation>) -> Unit) {
    fun register(
        target: JsReference<Any>,
        allocation: JsReference<NativeAllocationRegistry.Allocation>,
        token: JsReference<NativeAllocationRegistry.Allocation>,
    )
    fun unregister(token: JsReference<NativeAllocationRegistry.Allocation>)
}
