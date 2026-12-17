// Translated from frameworks/base/graphics/java/android/graphics/Paint.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics.natives

import libcore.util.NativeAllocationRegistry
import android.graphics.natives.wasm.*
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF

object PaintNatives {
    private val finalizer = NativeAllocationRegistry.finalizer { at_paint_free(it.toInt()) }

    fun nGetNativeFinalizer(): Long = finalizer

    fun nInit(): Long = at_paint_new(0).toLong()

    fun nInitWithPaint(paint: Long): Long = at_paint_new(paint.toInt()).toLong()

    fun nBreakText(
        nObject: Long,
        text: CharArray,
        index: Int,
        count: Int,
        maxWidth: Float,
        bidiFlags: Int,
        measuredWidth: FloatArray?,
    ): Int =
        FrameworkPaint.breakText(nObject, text.concatToString(), index, index + kotlin.math.abs(count), maxWidth, bidiFlags, count >= 0, measuredWidth)

    fun nBreakText(
        nObject: Long,
        text: String,
        measureForwards: Boolean,
        maxWidth: Float,
        bidiFlags: Int,
        measuredWidth: FloatArray?,
    ): Int =
        FrameworkPaint.breakText(nObject, text, 0, text.length, maxWidth, bidiFlags, measureForwards, measuredWidth)

    fun nGetTextAdvances(
        paintPtr: Long,
        text: CharArray,
        index: Int,
        count: Int,
        contextIndex: Int,
        contextCount: Int,
        bidiFlags: Int,
        advances: FloatArray?,
        advancesIndex: Int,
    ): Float =
        FrameworkPaint.advances(paintPtr, text.concatToString(), index, index + count, contextIndex, contextIndex + contextCount, bidiFlags, advances, advancesIndex)

    fun nGetTextAdvances(
        paintPtr: Long,
        text: String,
        start: Int,
        end: Int,
        contextStart: Int,
        contextEnd: Int,
        bidiFlags: Int,
        advances: FloatArray?,
        advancesIndex: Int,
    ): Float =
        FrameworkPaint.advances(paintPtr, text, start, end, contextStart, contextEnd, bidiFlags, advances, advancesIndex)

    fun nGetTextRunCursor(
        paintPtr: Long,
        text: CharArray,
        contextStart: Int,
        contextLength: Int,
        dir: Int,
        offset: Int,
        cursorOpt: Int,
    ): Int = FrameworkPaint.cursor(text.concatToString(), contextStart, contextStart + contextLength, offset, cursorOpt)

    fun nGetTextRunCursor(
        paintPtr: Long,
        text: String,
        contextStart: Int,
        contextEnd: Int,
        dir: Int,
        offset: Int,
        cursorOpt: Int,
    ): Int = FrameworkPaint.cursor(text, contextStart, contextEnd, offset, cursorOpt)

    fun nGetTextPath(
        paintPtr: Long,
        bidiFlags: Int,
        text: CharArray,
        index: Int,
        count: Int,
        x: Float,
        y: Float,
        path: Long,
    ): Unit = FrameworkPaint.textPath(paintPtr, text.concatToString(), index, index + count, bidiFlags, x, y, path)

    fun nGetTextPath(
        paintPtr: Long,
        bidiFlags: Int,
        text: String,
        start: Int,
        end: Int,
        x: Float,
        y: Float,
        path: Long,
    ): Unit = FrameworkPaint.textPath(paintPtr, text, start, end, bidiFlags, x, y, path)

    fun nGetStringBounds(
        nativePaint: Long,
        text: String,
        start: Int,
        end: Int,
        bidiFlags: Int,
        bounds: Rect,
    ): Unit = FrameworkPaint.bounds(nativePaint, text, start, end, bidiFlags, bounds)

    fun nGetCharArrayBounds(
        nativePaint: Long,
        text: CharArray,
        index: Int,
        count: Int,
        bidiFlags: Int,
        bounds: Rect,
    ): Unit = FrameworkPaint.bounds(nativePaint, text.concatToString(), index, index + count, bidiFlags, bounds)

    fun nHasGlyph(paintPtr: Long, bidiFlags: Int, string: String): Boolean = NativeMemory().use { memory ->
        at_paint_has_glyph(paintPtr.toInt(), memory.utf16(string), string.length, bidiFlags) != 0
    }

    fun nGetRunAdvance(
        paintPtr: Long,
        text: CharArray,
        start: Int,
        end: Int,
        contextStart: Int,
        contextEnd: Int,
        isRtl: Boolean,
        offset: Int,
    ): Float =
        FrameworkPaint.runAdvance(paintPtr, text.concatToString(), start, end, contextStart, contextEnd, isRtl, offset, null, 0, null, null)

    fun nGetRunCharacterAdvance(
        paintPtr: Long,
        text: CharArray,
        start: Int,
        end: Int,
        contextStart: Int,
        contextEnd: Int,
        isRtl: Boolean,
        offset: Int,
        advances: FloatArray?,
        advancesIndex: Int,
        drawingBounds: RectF?,
        runInfo: Paint.RunInfo?,
    ): Float =
        FrameworkPaint.runAdvance(paintPtr, text.concatToString(), start, end, contextStart, contextEnd, isRtl, offset, advances, advancesIndex, drawingBounds, runInfo)

    fun nGetOffsetForAdvance(
        paintPtr: Long,
        text: CharArray,
        start: Int,
        end: Int,
        contextStart: Int,
        contextEnd: Int,
        isRtl: Boolean,
        advance: Float,
    ): Int =
        FrameworkPaint.offsetForAdvance(paintPtr, text.concatToString(), start, end, contextStart, contextEnd, isRtl, advance)

    fun nGetFontMetricsIntForText(
        paintPtr: Long,
        text: CharArray,
        start: Int,
        count: Int,
        ctxStart: Int,
        ctxCount: Int,
        isRtl: Boolean,
        outMetrics: Paint.FontMetricsInt,
    ): Unit { FrameworkPaint.textMetrics(paintPtr, text.concatToString(), start, count, ctxStart, ctxCount, isRtl, outMetrics) }

    fun nGetFontMetricsIntForText(
        paintPtr: Long,
        text: String,
        start: Int,
        count: Int,
        ctxStart: Int,
        ctxCount: Int,
        isRtl: Boolean,
        outMetrics: Paint.FontMetricsInt,
    ): Unit { FrameworkPaint.textMetrics(paintPtr, text, start, count, ctxStart, ctxCount, isRtl, outMetrics) }

    fun nSetTextLocales(paintPtr: Long, locales: String): Int =
        NativeMemory().use { memory -> at_paint_locales(paintPtr.toInt(), memory.utf8(locales)) }

    fun nSetFontFeatureSettings(paintPtr: Long, settings: String?): Unit =
        NativeMemory().use { memory -> at_paint_features(paintPtr.toInt(), memory.nullableUtf8(settings)) }

    fun nGetFontMetrics(paintPtr: Long, metrics: Paint.FontMetrics?, useLocale: Boolean): Float =
        FrameworkPaint.metrics(paintPtr, metrics, useLocale)

    fun nGetFontMetricsInt(paintPtr: Long, fmi: Paint.FontMetricsInt?, useLocale: Boolean): Int =
        FrameworkPaint.metricsInt(paintPtr, fmi, useLocale)

    fun nReset(paintPtr: Long): Unit = at_paint_reset(paintPtr.toInt())

    fun nSet(paintPtrDest: Long, paintPtrSrc: Long): Unit = at_paint_assign(paintPtrDest.toInt(), paintPtrSrc.toInt())

    fun nGetStyle(paintPtr: Long): Int = at_paint_style(paintPtr.toInt())

    fun nSetStyle(paintPtr: Long, style: Int): Unit = at_paint_set_style(paintPtr.toInt(), style)

    fun nGetStrokeCap(paintPtr: Long): Int = at_paint_cap(paintPtr.toInt())

    fun nSetStrokeCap(paintPtr: Long, cap: Int): Unit = at_paint_set_cap(paintPtr.toInt(), cap)

    fun nGetStrokeJoin(paintPtr: Long): Int = at_paint_join(paintPtr.toInt())

    fun nSetStrokeJoin(paintPtr: Long, join: Int): Unit = at_paint_set_join(paintPtr.toInt(), join)

    fun nGetFillPath(paintPtr: Long, src: Long, dst: Long): Boolean =
        at_paint_fill_path(paintPtr.toInt(), FrameworkPaths.pointer(src), FrameworkPaths.pointer(dst)) != 0

    fun nSetShader(paintPtr: Long, shader: Long): Long {
        at_paint_shader(paintPtr.toInt(), shader.toInt())
        return shader
    }

    fun nSetColorFilter(paintPtr: Long, filter: Long): Long {
        at_paint_color_filter(paintPtr.toInt(), filter.toInt())
        return filter
    }

    fun nSetXfermode(paintPtr: Long, xfermode: Int): Unit = at_paint_blend(paintPtr.toInt(), xfermode)

    fun nSetXfermode(paintPtr: Long, xfermodePtr: Long): Unit = at_paint_blender(paintPtr.toInt(), xfermodePtr.toInt())

    fun nSetPathEffect(paintPtr: Long, effect: Long): Long {
        at_paint_path_effect(paintPtr.toInt(), effect.toInt())
        return effect
    }

    fun nSetMaskFilter(paintPtr: Long, maskfilter: Long): Long {
        at_paint_mask_filter(paintPtr.toInt(), maskfilter.toInt())
        return maskfilter
    }

    fun nSetTypeface(paintPtr: Long, typeface: Long): Unit = at_paint_typeface(paintPtr.toInt(), typeface.toInt())

    fun nGetTextAlign(paintPtr: Long): Int = at_paint_align(paintPtr.toInt())

    fun nSetTextAlign(paintPtr: Long, align: Int): Unit = at_paint_set_align(paintPtr.toInt(), align)

    fun nSetTextLocalesByMinikinLocaleListId(paintPtr: Long, mMinikinLocaleListId: Int): Unit =
        at_paint_set_locale_id(paintPtr.toInt(), mMinikinLocaleListId)

    fun nSetShadowLayer(
        paintPtr: Long,
        radius: Float,
        dx: Float,
        dy: Float,
        colorSpaceHandle: Long,
        shadowColor: Long,
    ): Unit = at_paint_set_shadow(paintPtr.toInt(), radius, dx, dy, android.graphics.Color.toArgb(shadowColor))

    fun nHasShadowLayer(paintPtr: Long): Boolean = at_paint_has_shadow(paintPtr.toInt()) != 0

    fun nGetLetterSpacing(paintPtr: Long): Float = at_paint_letter_spacing(paintPtr.toInt())

    fun nSetLetterSpacing(paintPtr: Long, letterSpacing: Float): Unit =
        at_paint_set_letter_spacing(paintPtr.toInt(), letterSpacing)

    fun nGetWordSpacing(paintPtr: Long): Float = at_paint_word_spacing(paintPtr.toInt())

    fun nSetWordSpacing(paintPtr: Long, wordSpacing: Float): Unit =
        at_paint_set_word_spacing(paintPtr.toInt(), wordSpacing)

    fun nGetStartHyphenEdit(paintPtr: Long): Int = at_paint_start_hyphen(paintPtr.toInt())

    fun nGetEndHyphenEdit(paintPtr: Long): Int = at_paint_end_hyphen(paintPtr.toInt())

    fun nSetStartHyphenEdit(paintPtr: Long, hyphen: Int): Unit = at_paint_set_start_hyphen(paintPtr.toInt(), hyphen)

    fun nSetEndHyphenEdit(paintPtr: Long, hyphen: Int): Unit = at_paint_set_end_hyphen(paintPtr.toInt(), hyphen)

    fun nSetStrokeMiter(paintPtr: Long, miter: Float): Unit = at_paint_set_miter(paintPtr.toInt(), miter)

    fun nGetStrokeMiter(paintPtr: Long): Float = at_paint_miter(paintPtr.toInt())

    fun nSetStrokeWidth(paintPtr: Long, width: Float): Unit = at_paint_set_stroke(paintPtr.toInt(), width)

    fun nGetStrokeWidth(paintPtr: Long): Float = at_paint_stroke(paintPtr.toInt())

    fun nSetAlpha(paintPtr: Long, a: Int): Unit = at_paint_set_alpha(paintPtr.toInt(), a)

    fun nSetDither(paintPtr: Long, dither: Boolean): Unit = at_paint_set_dither(paintPtr.toInt(), dither.native())

    fun nGetFlags(paintPtr: Long): Int = at_paint_flags(paintPtr.toInt())

    fun nSetFlags(paintPtr: Long, flags: Int): Unit = at_paint_set_flags(paintPtr.toInt(), flags)

    fun nGetHinting(paintPtr: Long): Int = at_paint_hinting(paintPtr.toInt())

    fun nSetHinting(paintPtr: Long, mode: Int): Unit = at_paint_set_hinting(paintPtr.toInt(), mode)

    fun nSetAntiAlias(paintPtr: Long, aa: Boolean): Unit = at_paint_set_antialias(paintPtr.toInt(), aa.native())

    fun nSetLinearText(paintPtr: Long, linearText: Boolean): Unit =
        at_paint_set_linear(paintPtr.toInt(), linearText.native())

    fun nSetSubpixelText(paintPtr: Long, subpixelText: Boolean): Unit =
        at_paint_set_subpixel(paintPtr.toInt(), subpixelText.native())

    fun nSetUnderlineText(paintPtr: Long, underlineText: Boolean): Unit =
        at_paint_set_underline(paintPtr.toInt(), underlineText.native())

    fun nSetFakeBoldText(paintPtr: Long, fakeBoldText: Boolean): Unit =
        at_paint_set_bold(paintPtr.toInt(), fakeBoldText.native())

    fun nSetFilterBitmap(paintPtr: Long, filter: Boolean): Unit = at_paint_set_filter(paintPtr.toInt(), filter.native())

    fun nSetColor(paintPtr: Long, colorSpaceHandle: Long, color: Long): Unit =
        at_paint_set_color(paintPtr.toInt(), android.graphics.Color.toArgb(color))

    fun nSetColor(paintPtr: Long, color: Int): Unit = at_paint_set_color(paintPtr.toInt(), color)

    fun nSetStrikeThruText(paintPtr: Long, strikeThruText: Boolean): Unit =
        at_paint_set_strike(paintPtr.toInt(), strikeThruText.native())

    fun nGetElegantTextHeight(paintPtr: Long): Int = at_paint_variant(paintPtr.toInt())

    fun nSetElegantTextHeight(paintPtr: Long, elegant: Int): Unit = at_paint_set_variant(paintPtr.toInt(), elegant)

    fun nGetTextSize(paintPtr: Long): Float = at_paint_size(paintPtr.toInt())

    fun nGetTextScaleX(paintPtr: Long): Float = at_paint_scale(paintPtr.toInt())

    fun nSetTextScaleX(paintPtr: Long, scaleX: Float): Unit = at_paint_set_scale(paintPtr.toInt(), scaleX)

    fun nGetTextSkewX(paintPtr: Long): Float = at_paint_skew(paintPtr.toInt())

    fun nSetTextSkewX(paintPtr: Long, skewX: Float): Unit = at_paint_set_skew(paintPtr.toInt(), skewX)

    fun nAscent(paintPtr: Long): Float = at_paint_ascent(paintPtr.toInt())

    fun nDescent(paintPtr: Long): Float = at_paint_descent(paintPtr.toInt())

    fun nGetUnderlinePosition(paintPtr: Long): Float = at_paint_underline_position(paintPtr.toInt())

    fun nGetUnderlineThickness(paintPtr: Long): Float = at_paint_underline_thickness(paintPtr.toInt())

    fun nGetStrikeThruPosition(paintPtr: Long): Float = at_paint_strike_position(paintPtr.toInt())

    fun nGetStrikeThruThickness(paintPtr: Long): Float = at_paint_strike_thickness(paintPtr.toInt())

    fun nSetTextSize(paintPtr: Long, textSize: Float): Unit = at_paint_set_size(paintPtr.toInt(), textSize)

    fun nEqualsForTextMeasurement(leftPaintPtr: Long, rightPaintPtr: Long): Boolean =
        at_paint_equal(leftPaintPtr.toInt(), rightPaintPtr.toInt()) != 0

    fun nCreateFontVariationBuilder(size: Int): Long = FrameworkFonts.newFontBuilder()

    fun nAddFontVariationToBuilder(builderPtr: Long, tag: Int, value: Float): Unit =
        FrameworkFonts.addFontAxis(builderPtr, tag, value)

    fun nSetFontVariationOverride(paintPtr: Long, builderPtr: Long): Unit =
        FrameworkFonts.applyPaintAxes(paintPtr, builderPtr)

    fun nGetRunCharacterAdvance(
        paintPtr: Long,
        text: CharArray,
        start: Int,
        end: Int,
        contextStart: Int,
        contextEnd: Int,
        isRtl: Boolean,
        offset: Int,
        advances: FloatArray?,
        advancesIndex: Int,
        drawingBounds: RectF?,
    ): Float =
        FrameworkPaint.runAdvance(paintPtr, text.concatToString(), start, end, contextStart, contextEnd, isRtl, offset, advances, advancesIndex, drawingBounds, null)
}
