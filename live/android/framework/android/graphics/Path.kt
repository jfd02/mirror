// Translated from frameworks/base/graphics/java/android/graphics/Path.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics

import libcore.util.NativeAllocationRegistry
import android.graphics.natives.PathNatives
import android.graphics.natives.wasm.FrameworkPaths

open class Path {
    val mNativePath: Long

    constructor() {
        mNativePath = nInit()
        NativeAllocationRegistry.register(this, mNativePath, PathNatives.nGetFinalizer())
    }

    constructor(src: Path?) {
        mNativePath = nInit((if (src != null) src.mNativePath else 0L))
        NativeAllocationRegistry.register(this, mNativePath, PathNatives.nGetFinalizer())
    }

    // Browser interop borrows the path owned by Compose's Skia wrapper.
    internal constructor(path: org.jetbrains.skia.Path) {
        mNativePath = FrameworkPaths.borrow(path)
        NativeAllocationRegistry.register(this, mNativePath, PathNatives.nGetFinalizer())
    }

    open fun reset() {
        nReset(mNativePath)
    }

    open fun rewind() {
        nRewind(mNativePath)
    }

    open fun `set`(src: Path) {
        if (this === src) {
            return
        }
        nSet(mNativePath, src.mNativePath)
    }

    enum class Op {
        DIFFERENCE,
        INTERSECT,
        UNION,
        XOR,
        REVERSE_DIFFERENCE,
    }

    open fun op(path: Path, op: Op): Boolean = op(this, path, op)

    open fun op(path1: Path, path2: Path, op: Op): Boolean =
        nOp(path1.mNativePath, path2.mNativePath, op.ordinal, this.mNativePath)

    open val isConvex: Boolean
        get() = nIsConvex(mNativePath)

    enum class FillType(private val ni: Int) {
        WINDING(0),
        EVEN_ODD(1),
        INVERSE_WINDING(2),
        INVERSE_EVEN_ODD(3);

        val nativeInt: Int
            get() = ni
    }

    open var fillType: FillType
        get() = sFillTypeArray[nGetFillType(mNativePath)]
        set(value) {
            nSetFillType(mNativePath, value.nativeInt)
        }

    open val isInverseFillType: Boolean
        get() = fillType.nativeInt and 2 != 0

    open fun toggleInverseFillType() {
        var ft = nGetFillType(mNativePath)
        ft = ft xor FillType.INVERSE_WINDING.nativeInt
        nSetFillType(mNativePath, ft)
    }

    open val isEmpty: Boolean
        get() = nIsEmpty(mNativePath)

    val pathIterator: PathIterator get() = PathIterator(this)

    open fun isRect(rect: RectF?): Boolean = nIsRect(mNativePath, rect)

    open fun computeBounds(bounds: RectF, exact: Boolean) {
        computeBounds(bounds)
    }

    open fun computeBounds(bounds: RectF) {
        nComputeBounds(mNativePath, bounds)
    }

    open fun incReserve(extraPtCount: Int) {
        nIncReserve(mNativePath, extraPtCount)
    }

    open fun moveTo(x: Float, y: Float) {
        nMoveTo(mNativePath, x, y)
    }

    open fun rMoveTo(dx: Float, dy: Float) {
        nRMoveTo(mNativePath, dx, dy)
    }

    open fun lineTo(x: Float, y: Float) {
        nLineTo(mNativePath, x, y)
    }

    open fun rLineTo(dx: Float, dy: Float) {
        nRLineTo(mNativePath, dx, dy)
    }

    open fun quadTo(x1: Float, y1: Float, x2: Float, y2: Float) {
        nQuadTo(mNativePath, x1, y1, x2, y2)
    }

    open fun rQuadTo(dx1: Float, dy1: Float, dx2: Float, dy2: Float) {
        nRQuadTo(mNativePath, dx1, dy1, dx2, dy2)
    }

    open fun conicTo(x1: Float, y1: Float, x2: Float, y2: Float, weight: Float) {
        nConicTo(mNativePath, x1, y1, x2, y2, weight)
    }

    open fun rConicTo(dx1: Float, dy1: Float, dx2: Float, dy2: Float, weight: Float) {
        nRConicTo(mNativePath, dx1, dy1, dx2, dy2, weight)
    }

    open fun cubicTo(x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) {
        nCubicTo(mNativePath, x1, y1, x2, y2, x3, y3)
    }

    open fun rCubicTo(x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) {
        nRCubicTo(mNativePath, x1, y1, x2, y2, x3, y3)
    }

    open fun arcTo(oval: RectF, startAngle: Float, sweepAngle: Float, forceMoveTo: Boolean) {
        arcTo(oval.left, oval.top, oval.right, oval.bottom, startAngle, sweepAngle, forceMoveTo)
    }

    open fun arcTo(oval: RectF, startAngle: Float, sweepAngle: Float) {
        arcTo(oval.left, oval.top, oval.right, oval.bottom, startAngle, sweepAngle, false)
    }

    open fun arcTo(
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        startAngle: Float,
        sweepAngle: Float,
        forceMoveTo: Boolean,
    ) {
        nArcTo(mNativePath, left, top, right, bottom, startAngle, sweepAngle, forceMoveTo)
    }

    open fun close() {
        nClose(mNativePath)
    }

    enum class Direction(private val ni: Int) {
        CW(0),
        CCW(1);

        val nativeInt: Int
            get() = ni
    }

    open fun addRect(rect: RectF, dir: Direction) {
        addRect(rect.left, rect.top, rect.right, rect.bottom, dir)
    }

    open fun addRect(left: Float, top: Float, right: Float, bottom: Float, dir: Direction) {
        nAddRect(mNativePath, left, top, right, bottom, dir.nativeInt)
    }

    open fun addOval(oval: RectF, dir: Direction) {
        addOval(oval.left, oval.top, oval.right, oval.bottom, dir)
    }

    open fun addOval(left: Float, top: Float, right: Float, bottom: Float, dir: Direction) {
        nAddOval(mNativePath, left, top, right, bottom, dir.nativeInt)
    }

    open fun addCircle(x: Float, y: Float, radius: Float, dir: Direction) {
        nAddCircle(mNativePath, x, y, radius, dir.nativeInt)
    }

    open fun addArc(oval: RectF, startAngle: Float, sweepAngle: Float) {
        addArc(oval.left, oval.top, oval.right, oval.bottom, startAngle, sweepAngle)
    }

    open fun addArc(
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        startAngle: Float,
        sweepAngle: Float,
    ) {
        nAddArc(mNativePath, left, top, right, bottom, startAngle, sweepAngle)
    }

    open fun addRoundRect(rect: RectF, rx: Float, ry: Float, dir: Direction) {
        addRoundRect(rect.left, rect.top, rect.right, rect.bottom, rx, ry, dir)
    }

    open fun addRoundRect(
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        rx: Float,
        ry: Float,
        dir: Direction,
    ) {
        nAddRoundRect(mNativePath, left, top, right, bottom, rx, ry, dir.nativeInt)
    }

    open fun addRoundRect(rect: RectF, radii: FloatArray, dir: Direction) {
        if (rect == null) {
            throw NullPointerException("need rect parameter")
        }
        addRoundRect(rect.left, rect.top, rect.right, rect.bottom, radii, dir)
    }

    open fun addRoundRect(
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        radii: FloatArray,
        dir: Direction,
    ) {
        if (radii.size < 8) {
            throw IndexOutOfBoundsException("radii[] needs 8 values")
        }
        nAddRoundRect(mNativePath, left, top, right, bottom, radii, dir.nativeInt)
    }

    open fun addPath(src: Path, dx: Float, dy: Float) {
        nAddPath(mNativePath, src.mNativePath, dx, dy)
    }

    open fun addPath(src: Path) {
        nAddPath(mNativePath, src.mNativePath)
    }

    open fun addPath(src: Path, matrix: Matrix) {
        nAddPath(mNativePath, src.mNativePath, matrix.ni())
    }

    open fun offset(dx: Float, dy: Float, dst: Path?) {
        var dst = dst
        if (dst != null) {
            dst.`set`(this)
        } else {
            dst = this
        }
        dst.offset(dx, dy)
    }

    open fun offset(dx: Float, dy: Float) {
        nOffset(mNativePath, dx, dy)
    }

    open fun setLastPoint(dx: Float, dy: Float) {
        nSetLastPoint(mNativePath, dx, dy)
    }

    open fun transform(matrix: Matrix, dst: Path?) {
        nTransform(mNativePath, matrix.ni(), (if (dst != null) dst.mNativePath else 0L))
    }

    open fun transform(matrix: Matrix) {
        nTransform(mNativePath, matrix.ni())
    }

    fun readOnlyNI(): Long = mNativePath

    fun mutateNI(): Long = mNativePath

    open fun approximate(acceptableError: Float): FloatArray {
        if (acceptableError < 0) {
            throw IllegalArgumentException("AcceptableError must be greater than or equal to 0")
        }
        return nApproximate(mNativePath, acceptableError)
    }

    open val generationId: Int
        get() = nGetGenerationID(mNativePath)

    open fun isInterpolatable(otherPath: Path): Boolean =
        nIsInterpolatable(mNativePath, otherPath.mNativePath)

    open fun interpolate(otherPath: Path, t: Float, interpolatedPath: Path): Boolean =
        nInterpolate(mNativePath, otherPath.mNativePath, t, interpolatedPath.mNativePath)

    companion object {
        val sFillTypeArray =
            arrayOf(
                FillType.WINDING,
                FillType.EVEN_ODD,
                FillType.INVERSE_WINDING,
                FillType.INVERSE_EVEN_ODD,
            )

        private fun nInit(): Long = PathNatives.nInit()

        private fun nInit(nPath: Long): Long = PathNatives.nInit(nPath)

        private fun nGetFinalizer(): Long = PathNatives.nGetFinalizer()

        private fun nSet(native_dst: Long, nSrc: Long) = PathNatives.nSet(native_dst, nSrc)

        private fun nComputeBounds(nPath: Long, bounds: RectF) =
            PathNatives.nComputeBounds(nPath, bounds)

        private fun nIncReserve(nPath: Long, extraPtCount: Int) =
            PathNatives.nIncReserve(nPath, extraPtCount)

        private fun nMoveTo(nPath: Long, x: Float, y: Float) = PathNatives.nMoveTo(nPath, x, y)

        private fun nRMoveTo(nPath: Long, dx: Float, dy: Float) =
            PathNatives.nRMoveTo(nPath, dx, dy)

        private fun nLineTo(nPath: Long, x: Float, y: Float) = PathNatives.nLineTo(nPath, x, y)

        private fun nRLineTo(nPath: Long, dx: Float, dy: Float) =
            PathNatives.nRLineTo(nPath, dx, dy)

        private fun nQuadTo(nPath: Long, x1: Float, y1: Float, x2: Float, y2: Float) =
            PathNatives.nQuadTo(nPath, x1, y1, x2, y2)

        private fun nRQuadTo(nPath: Long, dx1: Float, dy1: Float, dx2: Float, dy2: Float) =
            PathNatives.nRQuadTo(nPath, dx1, dy1, dx2, dy2)

        private fun nConicTo(
            nPath: Long,
            x1: Float,
            y1: Float,
            x2: Float,
            y2: Float,
            weight: Float,
        ) = PathNatives.nConicTo(nPath, x1, y1, x2, y2, weight)

        private fun nRConicTo(
            nPath: Long,
            dx1: Float,
            dy1: Float,
            dx2: Float,
            dy2: Float,
            weight: Float,
        ) = PathNatives.nRConicTo(nPath, dx1, dy1, dx2, dy2, weight)

        private fun nCubicTo(
            nPath: Long,
            x1: Float,
            y1: Float,
            x2: Float,
            y2: Float,
            x3: Float,
            y3: Float,
        ) = PathNatives.nCubicTo(nPath, x1, y1, x2, y2, x3, y3)

        private fun nRCubicTo(
            nPath: Long,
            x1: Float,
            y1: Float,
            x2: Float,
            y2: Float,
            x3: Float,
            y3: Float,
        ) = PathNatives.nRCubicTo(nPath, x1, y1, x2, y2, x3, y3)

        private fun nArcTo(
            nPath: Long,
            left: Float,
            top: Float,
            right: Float,
            bottom: Float,
            startAngle: Float,
            sweepAngle: Float,
            forceMoveTo: Boolean,
        ) = PathNatives.nArcTo(nPath, left, top, right, bottom, startAngle, sweepAngle, forceMoveTo)

        private fun nClose(nPath: Long) = PathNatives.nClose(nPath)

        private fun nAddRect(
            nPath: Long,
            left: Float,
            top: Float,
            right: Float,
            bottom: Float,
            dir: Int,
        ) = PathNatives.nAddRect(nPath, left, top, right, bottom, dir)

        private fun nAddOval(
            nPath: Long,
            left: Float,
            top: Float,
            right: Float,
            bottom: Float,
            dir: Int,
        ) = PathNatives.nAddOval(nPath, left, top, right, bottom, dir)

        private fun nAddCircle(nPath: Long, x: Float, y: Float, radius: Float, dir: Int) =
            PathNatives.nAddCircle(nPath, x, y, radius, dir)

        private fun nAddArc(
            nPath: Long,
            left: Float,
            top: Float,
            right: Float,
            bottom: Float,
            startAngle: Float,
            sweepAngle: Float,
        ) = PathNatives.nAddArc(nPath, left, top, right, bottom, startAngle, sweepAngle)

        private fun nAddRoundRect(
            nPath: Long,
            left: Float,
            top: Float,
            right: Float,
            bottom: Float,
            rx: Float,
            ry: Float,
            dir: Int,
        ) = PathNatives.nAddRoundRect(nPath, left, top, right, bottom, rx, ry, dir)

        private fun nAddRoundRect(
            nPath: Long,
            left: Float,
            top: Float,
            right: Float,
            bottom: Float,
            radii: FloatArray,
            dir: Int,
        ) = PathNatives.nAddRoundRect(nPath, left, top, right, bottom, radii, dir)

        private fun nAddPath(nPath: Long, src: Long, dx: Float, dy: Float) =
            PathNatives.nAddPath(nPath, src, dx, dy)

        private fun nAddPath(nPath: Long, src: Long) = PathNatives.nAddPath(nPath, src)

        private fun nAddPath(nPath: Long, src: Long, matrix: Long) =
            PathNatives.nAddPath(nPath, src, matrix)

        private fun nOffset(nPath: Long, dx: Float, dy: Float) = PathNatives.nOffset(nPath, dx, dy)

        private fun nSetLastPoint(nPath: Long, dx: Float, dy: Float) =
            PathNatives.nSetLastPoint(nPath, dx, dy)

        private fun nTransform(nPath: Long, matrix: Long, dst_path: Long) =
            PathNatives.nTransform(nPath, matrix, dst_path)

        private fun nTransform(nPath: Long, matrix: Long) = PathNatives.nTransform(nPath, matrix)

        private fun nOp(path1: Long, path2: Long, op: Int, result: Long): Boolean =
            PathNatives.nOp(path1, path2, op, result)

        private fun nApproximate(nPath: Long, error: Float): FloatArray =
            PathNatives.nApproximate(nPath, error)

        private fun nInterpolate(
            startPath: Long,
            endPath: Long,
            t: Float,
            interpolatedPath: Long,
        ): Boolean = PathNatives.nInterpolate(startPath, endPath, t, interpolatedPath)

        private fun nIsRect(nPath: Long, rect: RectF?): Boolean = PathNatives.nIsRect(nPath, rect)

        private fun nGetGenerationID(nativePath: Long): Int =
            PathNatives.nGetGenerationID(nativePath)

        private fun nIsInterpolatable(startPath: Long, endPath: Long): Boolean =
            PathNatives.nIsInterpolatable(startPath, endPath)

        private fun nReset(nPath: Long) = PathNatives.nReset(nPath)

        private fun nRewind(nPath: Long) = PathNatives.nRewind(nPath)

        private fun nIsEmpty(nPath: Long): Boolean = PathNatives.nIsEmpty(nPath)

        private fun nIsConvex(nPath: Long): Boolean = PathNatives.nIsConvex(nPath)

        private fun nGetFillType(nPath: Long): Int = PathNatives.nGetFillType(nPath)

        private fun nSetFillType(nPath: Long, ft: Int) = PathNatives.nSetFillType(nPath, ft)
    }
}
