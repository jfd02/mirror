// Translated from frameworks/base/graphics/java/android/graphics/Path.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics.natives

import libcore.util.NativeAllocationRegistry
import android.graphics.RectF
import android.graphics.natives.wasm.*
import org.jetbrains.skia.Path
import org.jetbrains.skia.PathDirection
import org.jetbrains.skia.PathFillMode
import org.jetbrains.skia.PathOp

object PathNatives {
    fun nInit(): Long = FrameworkPaths.create()

    fun nInit(nPath: Long): Long = FrameworkPaths.create(nPath)

    private val finalizer = NativeAllocationRegistry.finalizer(::release)

    fun nGetFinalizer(): Long = finalizer

    internal fun release(handle: Long) = FrameworkPaths.release(handle)

    fun nSet(native_dst: Long, nSrc: Long): Unit = FrameworkPaths.copy(native_dst, nSrc)

    fun nComputeBounds(nPath: Long, bounds: RectF): Unit {
        val rect = FrameworkPaths.path(nPath).bounds
        bounds.set(rect.left, rect.top, rect.right, rect.bottom)
    }

    fun nIncReserve(nPath: Long, extraPtCount: Int): Unit = FrameworkPaths.update(nPath) { incReserve(extraPtCount) }

    fun nMoveTo(nPath: Long, x: Float, y: Float): Unit = FrameworkPaths.update(nPath) { moveTo(x, y) }

    fun nRMoveTo(nPath: Long, dx: Float, dy: Float): Unit = FrameworkPaths.update(nPath) { rMoveTo(dx, dy) }

    fun nLineTo(nPath: Long, x: Float, y: Float): Unit = FrameworkPaths.update(nPath) { lineTo(x, y) }

    fun nRLineTo(nPath: Long, dx: Float, dy: Float): Unit = FrameworkPaths.update(nPath) { rLineTo(dx, dy) }

    fun nQuadTo(nPath: Long, x1: Float, y1: Float, x2: Float, y2: Float): Unit =
        FrameworkPaths.update(nPath) { quadTo(x1, y1, x2, y2) }

    fun nRQuadTo(nPath: Long, dx1: Float, dy1: Float, dx2: Float, dy2: Float): Unit =
        FrameworkPaths.update(nPath) { rQuadTo(dx1, dy1, dx2, dy2) }

    fun nConicTo(nPath: Long, x1: Float, y1: Float, x2: Float, y2: Float, weight: Float): Unit =
        FrameworkPaths.update(nPath) { conicTo(x1, y1, x2, y2, weight) }

    fun nRConicTo(
        nPath: Long,
        dx1: Float,
        dy1: Float,
        dx2: Float,
        dy2: Float,
        weight: Float,
    ): Unit = FrameworkPaths.update(nPath) { rConicTo(dx1, dy1, dx2, dy2, weight) }

    fun nCubicTo(
        nPath: Long,
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
        x3: Float,
        y3: Float,
    ): Unit = FrameworkPaths.update(nPath) { cubicTo(x1, y1, x2, y2, x3, y3) }

    fun nRCubicTo(
        nPath: Long,
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
        x3: Float,
        y3: Float,
    ): Unit = FrameworkPaths.update(nPath) { rCubicTo(x1, y1, x2, y2, x3, y3) }

    fun nArcTo(
        nPath: Long,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        startAngle: Float,
        sweepAngle: Float,
        forceMoveTo: Boolean,
    ): Unit = FrameworkPaths.update(nPath) { arcTo(left, top, right, bottom, startAngle, sweepAngle, forceMoveTo) }

    fun nClose(nPath: Long): Unit = FrameworkPaths.update(nPath) { closePath() }

    fun nAddRect(
        nPath: Long,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        dir: Int,
    ): Unit = FrameworkPaths.update(nPath) { addRect(left, top, right, bottom, PathDirection.entries[dir]) }

    fun nAddOval(
        nPath: Long,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        dir: Int,
    ): Unit = FrameworkPaths.update(nPath) { addOval(left, top, right, bottom, PathDirection.entries[dir]) }

    fun nAddCircle(nPath: Long, x: Float, y: Float, radius: Float, dir: Int): Unit =
        FrameworkPaths.update(nPath) { addCircle(x, y, radius, PathDirection.entries[dir]) }

    fun nAddArc(
        nPath: Long,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        startAngle: Float,
        sweepAngle: Float,
    ): Unit = FrameworkPaths.update(nPath) { addArc(left, top, right, bottom, startAngle, sweepAngle) }

    fun nAddRoundRect(
        nPath: Long,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        rx: Float,
        ry: Float,
        dir: Int,
    ): Unit = FrameworkPaths.update(nPath) {
        addRRect(left, top, right, bottom, floatArrayOf(rx, ry), PathDirection.entries[dir], if (dir == 0) 6 else 7)
    }

    fun nAddRoundRect(
        nPath: Long,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        radii: FloatArray,
        dir: Int,
    ): Unit = FrameworkPaths.update(nPath) {
        addRRect(left, top, right, bottom, radii.copyOfRange(0, 8), PathDirection.entries[dir], if (dir == 0) 6 else 7)
    }

    fun nAddPath(nPath: Long, src: Long, dx: Float, dy: Float): Unit =
        FrameworkPaths.update(nPath) { addPath(FrameworkPaths.path(src), dx, dy) }

    fun nAddPath(nPath: Long, src: Long): Unit = FrameworkPaths.update(nPath) { addPath(FrameworkPaths.path(src)) }

    fun nAddPath(nPath: Long, src: Long, matrix: Long): Unit = FrameworkPaths.update(nPath) {
        addPath(FrameworkPaths.path(src), MatrixNatives.skiaMatrix(matrix))
    }

    fun nOffset(nPath: Long, dx: Float, dy: Float): Unit = FrameworkPaths.update(nPath) { offset(dx, dy) }

    fun nSetLastPoint(nPath: Long, dx: Float, dy: Float): Unit = FrameworkPaths.update(nPath) { setLastPt(dx, dy) }

    fun nTransform(nPath: Long, matrix: Long, dst_path: Long): Unit = run {
        val target = if (dst_path == 0L) nPath else dst_path
        if (target != nPath) FrameworkPaths.copy(target, nPath)
        nTransform(target, matrix)
    }

    fun nTransform(nPath: Long, matrix: Long): Unit = FrameworkPaths.update(nPath) { transform(MatrixNatives.skiaMatrix(matrix)) }

    fun nOp(path1: Long, path2: Long, op: Int, result: Long): Boolean = run {
        val path = Path.makeCombining(FrameworkPaths.path(path1), FrameworkPaths.path(path2), PathOp.entries[op])
        if (path == null) false else {
            FrameworkPaths.replace(result, path)
            true
        }
    }

    fun nApproximate(nPath: Long, error: Float): FloatArray = NativeMemory().use { memory ->
        val size = memory.alloc(4)
        val values = at_path_approximate(FrameworkPaths.pointer(nPath), error, size)
        check(values != 0) { "Could not allocate Path approximation" }
        try {
            FloatArray(skia_memGetInt(size)) { skia_memGetFloat(values + it * 4) }
        } finally {
            at_free(values)
        }
    }

    fun nInterpolate(startPath: Long, endPath: Long, t: Float, interpolatedPath: Long): Boolean =
        run {
            val start = FrameworkPaths.path(startPath)
            val end = FrameworkPaths.path(endPath)
            if (start.pointsCount != end.pointsCount) false else {
                if (!start.isEmpty) FrameworkPaths.replace(interpolatedPath, start.makeLerp(end, t))
                true
            }
        }

    fun nIsRect(nPath: Long, rect: RectF?): Boolean = run {
        val bounds = FrameworkPaths.path(nPath).isRect
        if (bounds == null) false else {
            rect?.set(bounds.left, bounds.top, bounds.right, bounds.bottom)
            true
        }
    }

    fun nGetGenerationID(nativePath: Long): Int = FrameworkPaths.path(nativePath).generationId

    fun nIsInterpolatable(startPath: Long, endPath: Long): Boolean =
        FrameworkPaths.path(startPath).isInterpolatable(FrameworkPaths.path(endPath))

    fun nReset(nPath: Long): Unit = FrameworkPaths.replace(nPath, Path())

    fun nRewind(nPath: Long): Unit =
        FrameworkPaths.replace(nPath, Path().apply { fillMode = FrameworkPaths.path(nPath).fillMode })

    fun nIsEmpty(nPath: Long): Boolean = FrameworkPaths.path(nPath).isEmpty

    fun nIsConvex(nPath: Long): Boolean = FrameworkPaths.path(nPath).isConvex

    fun nGetFillType(nPath: Long): Int = FrameworkPaths.path(nPath).fillMode.ordinal

    fun nSetFillType(nPath: Long, ft: Int): Unit { FrameworkPaths.path(nPath).fillMode = PathFillMode.entries[ft] }
}
