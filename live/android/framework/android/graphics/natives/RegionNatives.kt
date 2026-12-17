// Translated from frameworks/base/graphics/java/android/graphics/Region.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics.natives

import android.graphics.Rect
import android.graphics.Region
import android.graphics.natives.wasm.*
import org.jetbrains.skia.IRect
import org.jetbrains.skia.Region as SkRegion
import org.jetbrains.skia.impl.getPtr
import org.jetbrains.skiko.InternalSkikoApi

// Divergence: the browser has no Binder transport. The seam stores the same int vector locally.
class Parcel {
    internal var rects: IntArray? = null
}

@OptIn(InternalSkikoApi::class)
object RegionNatives {
    private val regions = mutableMapOf<Long, SkRegion>()
    private var next = 1L

    internal fun skiaRegion(handle: Long): SkRegion = regions.getValue(handle)

    private fun Region.skia(): SkRegion = skiaRegion(mNativeRegion)

    private fun rects(handle: Long): IntArray = NativeMemory().use { memory ->
        val region = skiaRegion(handle)
        val size = region.computeRegionComplexity() * 4
        if (size == 0) return IntArray(0)
        val out = memory.alloc(size * 4)
        at_region_rects(getPtr(region), out)
        IntArray(size) { skia_memGetInt(out + it * 4) }
    }

    fun isEmpty(region: Region): Boolean = region.skia().isEmpty

    fun isRect(region: Region): Boolean = region.skia().isRect

    fun isComplex(region: Region): Boolean = region.skia().isComplex

    fun contains(region: Region, x: Int, y: Int): Boolean = region.skia().contains(x, y)

    fun quickContains(region: Region, left: Int, top: Int, right: Int, bottom: Int): Boolean =
        region.skia().quickContains(left, top, right, bottom)

    fun quickReject(region: Region, left: Int, top: Int, right: Int, bottom: Int): Boolean =
        region.skia().quickReject(left, top, right, bottom)

    fun quickReject(region: Region, rgn: Region): Boolean = region.skia().quickReject(rgn.skia())

    fun translate(region: Region, dx: Int, dy: Int, dst: Region?): Unit = run {
        val target = (dst ?: region).skia()
        if (target !== region.skia()) target.set(region.skia())
        target.translate(dx, dy)
    }

    fun scale(region: Region, scale: Float, dst: Region?): Unit = at_region_scale(getPtr(region.skia()), getPtr((dst ?: region).skia()), scale)

    fun nativeEquals(native_r1: Long, native_r2: Long): Boolean = at_region_equals(getPtr(skiaRegion(native_r1)), getPtr(skiaRegion(native_r2))) != 0

    fun nativeConstructor(): Long = next++.also { regions[it] = SkRegion() }

    fun nativeDestructor(native_region: Long): Unit = run { regions.remove(native_region)?.close() }

    fun nativeSetRegion(native_dst: Long, native_src: Long): Unit = run { skiaRegion(native_dst).set(skiaRegion(native_src)) }

    fun nativeSetRect(native_dst: Long, left: Int, top: Int, right: Int, bottom: Int): Boolean =
        skiaRegion(native_dst).setRect(left, top, right, bottom)

    fun nativeSetPath(native_dst: Long, native_path: Long, native_clip: Long): Boolean =
        skiaRegion(native_dst).setPath(FrameworkPaths.path(native_path), skiaRegion(native_clip))

    fun nativeGetBounds(native_region: Long, rect: Rect): Boolean = run {
        val region = skiaRegion(native_region)
        val bounds = region.bounds
        rect.set(bounds.left, bounds.top, bounds.right, bounds.bottom)
        !region.isEmpty
    }

    fun nativeGetBoundaryPath(native_region: Long, native_path: Long): Boolean = run {
        val region = skiaRegion(native_region)
        if (region.isEmpty) false else {
            FrameworkPaths.replace(native_path, region.getBoundaryPath())
            true
        }
    }

    fun nativeOp(native_dst: Long, left: Int, top: Int, right: Int, bottom: Int, op: Int): Boolean =
        skiaRegion(native_dst).op(left, top, right, bottom, SkRegion.Op.entries[op])

    fun nativeOp(native_dst: Long, rect: Rect, native_region: Long, op: Int): Boolean =
        skiaRegion(native_dst).op(rect.left, rect.top, rect.right, rect.bottom, skiaRegion(native_region), SkRegion.Op.entries[op])

    fun nativeOp(native_dst: Long, native_region1: Long, native_region2: Long, op: Int): Boolean =
        skiaRegion(native_dst).op(skiaRegion(native_region1), skiaRegion(native_region2), SkRegion.Op.entries[op])

    fun nativeCreateFromParcel(p: Parcel): Long {
        val rects = p.rects ?: return 0L
        if (rects.size % 4 != 0) return 0L
        return nativeConstructor().also { handle ->
            val region = skiaRegion(handle)
            region.setRects(Array(rects.size / 4) { index ->
                val i = index * 4
                IRect.makeLTRB(rects[i], rects[i + 1], rects[i + 2], rects[i + 3])
            })
        }
    }

    fun nativeWriteToParcel(native_region: Long, p: Parcel): Boolean = run {
        p.rects = rects(native_region)
        true
    }

    fun nativeToString(native_region: Long): String = buildString {
        append("SkRegion(")
        val rects = rects(native_region)
        for (i in rects.indices step 4) {
            append('(')
            append(rects[i])
            for (j in 1..3) {
                append(',')
                append(rects[i + j])
            }
            append(')')
        }
        append(')')
    }
}
