// Based on frameworks/base/libs/hwui/jni/Paint.cpp (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright 2006, The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics.natives.wasm

import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF

internal object FrameworkPaint {
    fun breakText(paint: Long, text: String, start: Int, end: Int, width: Float, bidi: Int,
        forward: Boolean, measured: FloatArray?): Int = NativeMemory().use { memory ->
        val run = text.substring(start, end)
        val out = memory.optionalFloats(1, measured?.isNotEmpty() == true)
        at_paint_break_text(paint.toInt(), memory.utf16(run), run.length, width, bidi, forward.native(), out).also {
            if (out != 0) measured!![0] = skia_memGetFloat(out)
        }
    }

    fun advances(paint: Long, text: String, start: Int, end: Int, contextStart: Int, contextEnd: Int,
        bidi: Int, advances: FloatArray?, offset: Int): Float = NativeMemory().use { memory ->
        val context = text.substring(contextStart, contextEnd)
        val count = end - start
        if (count == 0) return 0f
        val out = memory.optionalFloats(count, advances != null)
        at_paint_advances(paint.toInt(), memory.utf16(context), context.length, start - contextStart, count, bidi, out)
            .also { copyNativeFloats(out, advances, offset, count) }
    }

    fun cursor(text: String, contextStart: Int, contextEnd: Int, offset: Int, option: Int): Int =
        NativeMemory().use { memory ->
            at_paint_cursor(memory.utf16(text), contextStart, contextEnd - contextStart, offset, option)
        }

    fun bounds(paint: Long, text: String, start: Int, end: Int, bidi: Int, bounds: Rect) = NativeMemory().use { memory ->
        val content = text.substring(start, end)
        val output = memory.alloc(16)
        at_paint_bounds(paint.toInt(), memory.utf16(content), content.length, bidi, output)
        readNativeRect(output, bounds)
    }

    fun runAdvance(paint: Long, text: String, start: Int, end: Int, contextStart: Int, contextEnd: Int,
        rtl: Boolean, offset: Int, advances: FloatArray?, advancesIndex: Int, bounds: RectF?,
        runInfo: Paint.RunInfo?): Float = NativeMemory().use { memory ->
        val context = text.substring(contextStart, contextEnd)
        val count = end - start
        val output = memory.optionalFloats(count, advances != null)
        val rect = memory.optionalFloats(4, bounds != null)
        val clusters = memory.optionalFloats(1, runInfo != null)
        at_paint_run_advance(paint.toInt(), memory.utf16(context), context.length,
            start - contextStart, count, rtl.native(), offset - contextStart, output, rect, clusters).also {
            copyNativeFloats(output, advances, advancesIndex, count)
            if (bounds != null) readNativeRect(rect, bounds)
            if (runInfo != null) runInfo.clusterCount = skia_memGetInt(clusters)
        }
    }

    fun offsetForAdvance(paint: Long, text: String, start: Int, end: Int, contextStart: Int, contextEnd: Int,
        rtl: Boolean, advance: Float): Int = NativeMemory().use { memory ->
        val context = text.substring(contextStart, contextEnd)
        contextStart + at_paint_offset_for_advance(paint.toInt(), memory.utf16(context), context.length,
            start - contextStart, end - start, rtl.native(), advance)
    }

    fun textMetrics(paint: Long, text: String, start: Int, count: Int, contextStart: Int, contextCount: Int,
        rtl: Boolean, output: Paint.FontMetricsInt) = NativeMemory().use { memory ->
        val context = text.substring(contextStart, contextStart + contextCount)
        val metrics = memory.alloc(36)
        at_paint_text_metrics(paint.toInt(), memory.utf16(context), contextCount, start - contextStart,
            count, rtl.native(), metrics)
        readNativeMetricsInt(metrics, output)
    }

    fun metrics(paint: Long, output: Paint.FontMetrics?, locale: Boolean): Float = NativeMemory().use { memory ->
        val metrics = memory.optionalFloats(9, output != null)
        at_paint_metrics(paint.toInt(), locale.native(), metrics).also {
            if (output != null) readNativeMetrics(metrics, output)
        }
    }

    fun metricsInt(paint: Long, output: Paint.FontMetricsInt?, locale: Boolean): Int = NativeMemory().use { memory ->
        val metrics = memory.alloc(36)
        at_paint_metrics(paint.toInt(), locale.native(), metrics)
        readNativeMetricsInt(metrics, output)
    }

    fun textPath(paint: Long, text: String, start: Int, end: Int, bidi: Int, x: Float, y: Float, path: Long) =
        NativeMemory().use { memory ->
            val run = text.substring(start, end)
            at_paint_text_path(paint.toInt(), memory.utf16(run), run.length, bidi, x, y, FrameworkPaths.pointer(path))
        }
}
