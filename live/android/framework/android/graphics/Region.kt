// Translated from frameworks/base/graphics/java/android/graphics/Region.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics

import libcore.util.NativeAllocationRegistry
import android.graphics.natives.Parcel
import android.graphics.natives.RegionNatives
import android.util.Pools.SynchronizedPool

open class Region {
    var mNativeRegion: Long

    enum class Op(internal val nativeInt: Int) {
        DIFFERENCE(0),
        INTERSECT(1),
        UNION(2),
        XOR(3),
        REVERSE_DIFFERENCE(4),
        REPLACE(5),
    }

    constructor() : this(nativeConstructor())

    constructor(region: Region) : this(nativeConstructor()) {
        nativeSetRegion(mNativeRegion, region.mNativeRegion)
    }

    constructor(r: Rect) : this(r.left, r.top, r.right, r.bottom)

    constructor(left: Int, top: Int, right: Int, bottom: Int) : this(nativeConstructor()) {
        nativeSetRect(mNativeRegion, left, top, right, bottom)
    }

    open fun setEmpty() {
        nativeSetRect(mNativeRegion, 0, 0, 0, 0)
    }

    open fun `set`(region: Region): Boolean {
        nativeSetRegion(mNativeRegion, region.mNativeRegion)
        return true
    }

    open fun `set`(r: Rect): Boolean =
        nativeSetRect(mNativeRegion, r.left, r.top, r.right, r.bottom)

    open fun `set`(left: Int, top: Int, right: Int, bottom: Int): Boolean =
        nativeSetRect(mNativeRegion, left, top, right, bottom)

    open fun setPath(path: Path, clip: Region): Boolean =
        nativeSetPath(mNativeRegion, path.readOnlyNI(), clip.mNativeRegion)

    open fun isEmpty(): Boolean = RegionNatives.isEmpty(this)

    open fun isRect(): Boolean = RegionNatives.isRect(this)

    open fun isComplex(): Boolean = RegionNatives.isComplex(this)

    open val bounds: Rect
        get() = Rect().also { nativeGetBounds(mNativeRegion, it) }

    open fun getBounds(r: Rect): Boolean {
        if (r == null) {
            throw NullPointerException()
        }
        return nativeGetBounds(mNativeRegion, r)
    }

    open val boundaryPath: Path
        get() = Path().also { nativeGetBoundaryPath(mNativeRegion, it.mutateNI()) }

    open fun getBoundaryPath(path: Path): Boolean =
        nativeGetBoundaryPath(mNativeRegion, path.mutateNI())

    open fun contains(x: Int, y: Int): Boolean = RegionNatives.contains(this, x, y)

    open fun quickContains(r: Rect): Boolean = quickContains(r.left, r.top, r.right, r.bottom)

    open fun quickContains(left: Int, top: Int, right: Int, bottom: Int): Boolean =
        RegionNatives.quickContains(this, left, top, right, bottom)

    open fun quickReject(r: Rect): Boolean = quickReject(r.left, r.top, r.right, r.bottom)

    open fun quickReject(left: Int, top: Int, right: Int, bottom: Int): Boolean =
        RegionNatives.quickReject(this, left, top, right, bottom)

    open fun quickReject(rgn: Region): Boolean = RegionNatives.quickReject(this, rgn)

    open fun translate(dx: Int, dy: Int) {
        translate(dx, dy, null)
    }

    open fun translate(dx: Int, dy: Int, dst: Region?) = RegionNatives.translate(this, dx, dy, dst)

    open fun scale(scale: Float) {
        scale(scale, null)
    }

    open fun scale(scale: Float, dst: Region?) = RegionNatives.scale(this, scale, dst)

    fun union(r: Rect): Boolean = op(r, Op.UNION)

    open fun op(r: Rect, op: Op): Boolean {
        return nativeOp(mNativeRegion, r.left, r.top, r.right, r.bottom, op.nativeInt)
    }

    open fun op(left: Int, top: Int, right: Int, bottom: Int, op: Op): Boolean {
        return nativeOp(mNativeRegion, left, top, right, bottom, op.nativeInt)
    }

    open fun op(region: Region, op: Op): Boolean = op(this, region, op)

    open fun op(rect: Rect, region: Region, op: Op): Boolean {
        return nativeOp(mNativeRegion, rect, region.mNativeRegion, op.nativeInt)
    }

    open fun op(region1: Region, region2: Region, op: Op): Boolean {
        return nativeOp(mNativeRegion, region1.mNativeRegion, region2.mNativeRegion, op.nativeInt)
    }

    override fun toString(): String = nativeToString(mNativeRegion)

    open fun recycle() {
        setEmpty()
        sPool.release(this)
    }

    override fun equals(other: Any?): Boolean {
        if (other == null || !(other is Region)) {
            return false
        }
        val peer = (other as Region)
        return nativeEquals(mNativeRegion, peer.mNativeRegion)
    }

    constructor(ni: Long) {
        if (ni == 0L) throw RuntimeException()
        mNativeRegion = ni
        NativeAllocationRegistry.register(this, mNativeRegion, RegionNatives::nativeDestructor)
    }

    private constructor(ni: Long, unused: Int) : this(ni)

    fun ni(): Long = mNativeRegion

    companion object {
        private fun nativeEquals(native_r1: Long, native_r2: Long): Boolean =
            RegionNatives.nativeEquals(native_r1, native_r2)

        private fun nativeConstructor(): Long = RegionNatives.nativeConstructor()

        private fun nativeDestructor(native_region: Long) =
            RegionNatives.nativeDestructor(native_region)

        private fun nativeSetRegion(native_dst: Long, native_src: Long) =
            RegionNatives.nativeSetRegion(native_dst, native_src)

        private fun nativeSetRect(
            native_dst: Long,
            left: Int,
            top: Int,
            right: Int,
            bottom: Int,
        ): Boolean = RegionNatives.nativeSetRect(native_dst, left, top, right, bottom)

        private fun nativeSetPath(native_dst: Long, native_path: Long, native_clip: Long): Boolean =
            RegionNatives.nativeSetPath(native_dst, native_path, native_clip)

        private fun nativeGetBounds(native_region: Long, rect: Rect): Boolean =
            RegionNatives.nativeGetBounds(native_region, rect)

        private fun nativeGetBoundaryPath(native_region: Long, native_path: Long): Boolean =
            RegionNatives.nativeGetBoundaryPath(native_region, native_path)

        private fun nativeOp(
            native_dst: Long,
            left: Int,
            top: Int,
            right: Int,
            bottom: Int,
            op: Int,
        ): Boolean = RegionNatives.nativeOp(native_dst, left, top, right, bottom, op)

        private fun nativeOp(native_dst: Long, rect: Rect, native_region: Long, op: Int): Boolean =
            RegionNatives.nativeOp(native_dst, rect, native_region, op)

        private fun nativeOp(
            native_dst: Long,
            native_region1: Long,
            native_region2: Long,
            op: Int,
        ): Boolean = RegionNatives.nativeOp(native_dst, native_region1, native_region2, op)

        private fun nativeCreateFromParcel(p: Parcel): Long =
            RegionNatives.nativeCreateFromParcel(p)

        private fun nativeWriteToParcel(native_region: Long, p: Parcel): Boolean =
            RegionNatives.nativeWriteToParcel(native_region, p)

        private fun nativeToString(native_region: Long): String =
            RegionNatives.nativeToString(native_region)

        private const val MAX_POOL_SIZE: Int = 10

        private val sPool: SynchronizedPool<Region> = SynchronizedPool(MAX_POOL_SIZE)

        fun obtain(): Region {
            val region = sPool.acquire()
            return (if ((region != null)) region else Region())
        }

        fun obtain(other: Region): Region {
            val region = obtain()
            region.`set`(other)
            return region
        }
    }
}
