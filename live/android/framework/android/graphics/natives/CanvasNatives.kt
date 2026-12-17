// Translated from frameworks/base/graphics/java/android/graphics/Canvas.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics.natives

import libcore.util.NativeAllocationRegistry
import android.graphics.natives.wasm.*
import android.graphics.Rect

object CanvasNatives {
    fun nFreeCaches(): Unit = at_canvas_purge_font_cache()

    fun nFreeTextLayoutCaches(): Unit = at_canvas_purge_text_cache()

    private val finalizer = NativeAllocationRegistry.finalizer(::release)

    fun nGetNativeFinalizer(): Long = finalizer

    internal fun release(handle: Long) = FrameworkCanvas.release(handle)

    fun nSetCompatibilityVersion(apiLevel: Int): Unit = run { FrameworkCanvas.compatibilityVersion = apiLevel }

    fun nInitRaster(bitmapHandle: Long): Long = FrameworkCanvas.create(bitmapHandle)

    fun nSetBitmap(canvasHandle: Long, bitmapHandle: Long): Unit = FrameworkCanvas.setBitmap(canvasHandle, bitmapHandle)

    fun nGetClipBounds(nativeCanvas: Long, bounds: Rect): Boolean = NativeMemory().use { memory ->
        val result = memory.alloc(16)
        (at_canvas_clip_bounds(FrameworkCanvas.pointer(nativeCanvas), result) != 0).also { valid ->
            if (valid) readNativeRect(result, bounds) else bounds.setEmpty()
        }
    }

    fun nIsOpaque(canvasHandle: Long): Boolean = at_canvas_opaque(FrameworkCanvas.pointer(canvasHandle)) != 0

    fun nIsHighContrastText(canvasHandle: Long): Boolean = false

    fun nGetWidth(canvasHandle: Long): Int = at_canvas_width(FrameworkCanvas.pointer(canvasHandle))

    fun nGetHeight(canvasHandle: Long): Int = at_canvas_height(FrameworkCanvas.pointer(canvasHandle))

    fun nSave(canvasHandle: Long, saveFlags: Int): Int = at_canvas_save(FrameworkCanvas.pointer(canvasHandle), saveFlags)

    fun nSaveLayer(
        nativeCanvas: Long,
        l: Float,
        t: Float,
        r: Float,
        b: Float,
        nativePaint: Long,
    ): Int =
        at_canvas_save_layer(FrameworkCanvas.pointer(nativeCanvas), l, t, r, b, nativePaint.toInt())

    fun nSaveLayerAlpha(
        nativeCanvas: Long,
        l: Float,
        t: Float,
        r: Float,
        b: Float,
        alpha: Int,
    ): Int =
        at_canvas_save_layer_alpha(FrameworkCanvas.pointer(nativeCanvas), l, t, r, b, alpha)

    fun nSaveUnclippedLayer(nativeCanvas: Long, l: Int, t: Int, r: Int, b: Int): Int =
        at_canvas_save_behind(FrameworkCanvas.pointer(nativeCanvas), l, t, r, b)

    fun nRestoreUnclippedLayer(nativeCanvas: Long, saveCount: Int, nativePaint: Long): Unit =
        at_canvas_restore_behind(FrameworkCanvas.pointer(nativeCanvas), saveCount, nativePaint.toInt())

    fun nRestore(canvasHandle: Long): Boolean = at_canvas_restore(FrameworkCanvas.pointer(canvasHandle)) != 0

    fun nRestoreToCount(canvasHandle: Long, saveCount: Int): Unit =
        at_canvas_restore_to_count(FrameworkCanvas.pointer(canvasHandle), saveCount)

    fun nGetSaveCount(canvasHandle: Long): Int = at_canvas_save_count(FrameworkCanvas.pointer(canvasHandle))

    fun nTranslate(canvasHandle: Long, dx: Float, dy: Float): Unit =
        at_canvas_translate(FrameworkCanvas.pointer(canvasHandle), dx, dy)

    fun nScale(canvasHandle: Long, sx: Float, sy: Float): Unit = at_canvas_scale(FrameworkCanvas.pointer(canvasHandle), sx, sy)

    fun nRotate(canvasHandle: Long, degrees: Float): Unit = at_canvas_rotate(FrameworkCanvas.pointer(canvasHandle), degrees)

    fun nSkew(canvasHandle: Long, sx: Float, sy: Float): Unit = at_canvas_skew(FrameworkCanvas.pointer(canvasHandle), sx, sy)

    fun nConcat(nativeCanvas: Long, nativeMatrix: Long): Unit =
        at_canvas_concat(FrameworkCanvas.pointer(nativeCanvas), nativeMatrix.toInt())

    fun nConcat(nativeCanvas: Long, mat: FloatArray): Unit =
        NativeMemory().use { memory -> at_canvas_concat44(FrameworkCanvas.pointer(nativeCanvas), memory.floats(mat)) }

    fun nSetMatrix(nativeCanvas: Long, nativeMatrix: Long): Unit =
        at_canvas_set_matrix(FrameworkCanvas.pointer(nativeCanvas), nativeMatrix.toInt())

    fun nClipRect(
        nativeCanvas: Long,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        regionOp: Int,
    ): Boolean =
        at_canvas_clip_rect(FrameworkCanvas.pointer(nativeCanvas), left, top, right, bottom, regionOp) != 0

    fun nClipPath(nativeCanvas: Long, nativePath: Long, regionOp: Int): Boolean =
        at_canvas_clip_path(FrameworkCanvas.pointer(nativeCanvas), FrameworkPaths.pointer(nativePath), regionOp) != 0

    fun nClipShader(nativeCanvas: Long, nativeShader: Long, regionOp: Int): Unit =
        at_canvas_clip_shader(FrameworkCanvas.pointer(nativeCanvas), nativeShader.toInt(), regionOp)

    fun nSetDrawFilter(nativeCanvas: Long, nativeFilter: Long): Unit =
        at_canvas_set_draw_filter(FrameworkCanvas.pointer(nativeCanvas), nativeFilter.toInt())

    fun nGetMatrix(nativeCanvas: Long, nativeMatrix: Long): Unit =
        at_canvas_get_matrix(FrameworkCanvas.pointer(nativeCanvas), nativeMatrix.toInt())

    fun nQuickReject(nativeCanvas: Long, nativePath: Long): Boolean =
        at_canvas_reject_path(FrameworkCanvas.pointer(nativeCanvas), FrameworkPaths.pointer(nativePath)) != 0

    fun nQuickReject(
        nativeCanvas: Long,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
    ): Boolean =
        at_canvas_reject_rect(FrameworkCanvas.pointer(nativeCanvas), left, top, right, bottom) != 0
}
