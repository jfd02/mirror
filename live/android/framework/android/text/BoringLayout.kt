// Translated from frameworks/base/core/java/android/text/BoringLayout.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.text

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.text.LineBreakConfig
import android.text.Layout.Alignment
import android.text.Layout.Directions
import android.text.style.ParagraphStyle
import com.android.text.flags.Flags
import kotlin.math.ceil

open class BoringLayout : Layout, TextUtils.EllipsizeCallback {
    open fun replaceOrMake(
        source: CharSequence, paint: TextPaint, outerwidth: Int, align: Alignment,
        spacingMult: Float, spacingAdd: Float, metrics: Metrics, includePad: Boolean,
    ): BoringLayout {
        replaceWith(source, paint, outerwidth, align, spacingMult, spacingAdd)
        mEllipsizedWidth = outerwidth
        mEllipsizedStart = 0
        mEllipsizedCount = 0
        mUseFallbackLineSpacing = false
        init(source, paint, align, metrics, includePad, true, false)
        return this
    }

    open fun replaceOrMake(
        source: CharSequence, paint: TextPaint, outerwidth: Int, align: Alignment, metrics: Metrics,
        includePad: Boolean, ellipsize: TextUtils.TruncateAt?, ellipsizedWidth: Int, useFallbackLineSpacing: Boolean,
    ): BoringLayout = replaceOrMake(source, paint, outerwidth, align, 1f, 0f, metrics, includePad,
        ellipsize, ellipsizedWidth, useFallbackLineSpacing, false, null)

    open fun replaceOrMake(
        source: CharSequence, paint: TextPaint, outerwidth: Int, align: Alignment, spacingMultiplier: Float,
        spacingAmount: Float, metrics: Metrics, includePad: Boolean, ellipsize: TextUtils.TruncateAt?,
        ellipsizedWidth: Int, useFallbackLineSpacing: Boolean, useBoundsForWidth: Boolean, minimumFontMetrics: Paint.FontMetrics?,
    ): BoringLayout {
        val trust: Boolean
        if (ellipsize == null || ellipsize == TextUtils.TruncateAt.MARQUEE) {
            replaceWith(source, paint, outerwidth, align, 1f, 0f)
            mEllipsizedWidth = outerwidth
            mEllipsizedStart = 0
            mEllipsizedCount = 0
            trust = true
        } else {
            replaceWith(TextUtils.ellipsize(source, paint, ellipsizedWidth.toFloat(), ellipsize, true, this),
                paint, outerwidth, align, spacingMultiplier, spacingAmount)
            mEllipsizedWidth = ellipsizedWidth
            trust = false
        }
        mUseFallbackLineSpacing = useFallbackLineSpacing
        init(text, paint, align, metrics, includePad, trust, useFallbackLineSpacing)
        return this
    }

    open fun replaceOrMake(
        source: CharSequence, paint: TextPaint, outerwidth: Int, align: Alignment, spacingMult: Float,
        spacingAdd: Float, metrics: Metrics, includePad: Boolean, ellipsize: TextUtils.TruncateAt?, ellipsizedWidth: Int,
    ): BoringLayout = replaceOrMake(source, paint, outerwidth, align, metrics, includePad, ellipsize, ellipsizedWidth, false)

    constructor(
        source: CharSequence, paint: TextPaint, outerwidth: Int, align: Alignment,
        spacingMult: Float, spacingAdd: Float, metrics: Metrics, includePad: Boolean,
    ) : super(source, paint, outerwidth, align, TextDirectionHeuristics.LTR, spacingMult, spacingAdd,
        includePad, false, outerwidth, null, 1, BREAK_STRATEGY_SIMPLE, HYPHENATION_FREQUENCY_NONE,
        null, null, JUSTIFICATION_MODE_NONE, LineBreakConfig.NONE, false, false, null) {
        mEllipsizedWidth = outerwidth
        mEllipsizedStart = 0
        mEllipsizedCount = 0
        mUseFallbackLineSpacing = false
        init(source, paint, align, metrics, includePad, true, false)
    }

    constructor(
        source: CharSequence, paint: TextPaint, outerWidth: Int, align: Alignment, spacingMult: Float,
        spacingAdd: Float, metrics: Metrics, includePad: Boolean, ellipsize: TextUtils.TruncateAt?, ellipsizedWidth: Int,
    ) : this(source, paint, outerWidth, align, spacingMult, spacingAdd, metrics, includePad, ellipsize, ellipsizedWidth, false)

    constructor(
        source: CharSequence, paint: TextPaint, outerWidth: Int, align: Alignment, spacingMult: Float,
        spacingAdd: Float, metrics: Metrics, includePad: Boolean, ellipsize: TextUtils.TruncateAt?, ellipsizedWidth: Int,
        useFallbackLineSpacing: Boolean,
    ) : this(source, paint, outerWidth, align, TextDirectionHeuristics.LTR, spacingMult, spacingAdd,
        includePad, useFallbackLineSpacing, ellipsizedWidth, ellipsize, 1, BREAK_STRATEGY_SIMPLE,
        HYPHENATION_FREQUENCY_NONE, null, null, JUSTIFICATION_MODE_NONE, LineBreakConfig.NONE, metrics, false, false, null)

    constructor(
        text: CharSequence, paint: TextPaint, width: Int, align: Alignment, spacingMult: Float, spacingAdd: Float,
        includePad: Boolean, fallbackLineSpacing: Boolean, ellipsizedWidth: Int, ellipsize: TextUtils.TruncateAt?,
        metrics: Metrics, useBoundsForWidth: Boolean, shiftDrawingOffsetForStartOverhang: Boolean,
        minimumFontMetrics: Paint.FontMetrics?,
    ) : this(text, paint, width, align, TextDirectionHeuristics.LTR, spacingMult, spacingAdd, includePad,
        fallbackLineSpacing, ellipsizedWidth, ellipsize, 1, BREAK_STRATEGY_SIMPLE, HYPHENATION_FREQUENCY_NONE,
        null, null, JUSTIFICATION_MODE_NONE, LineBreakConfig.NONE, metrics, useBoundsForWidth,
        shiftDrawingOffsetForStartOverhang, minimumFontMetrics)

    constructor(
        text: CharSequence, paint: TextPaint, width: Int, align: Alignment, textDir: TextDirectionHeuristic,
        spacingMult: Float, spacingAdd: Float, includePad: Boolean, fallbackLineSpacing: Boolean,
        ellipsizedWidth: Int, ellipsize: TextUtils.TruncateAt?, maxLines: Int, breakStrategy: Int,
        hyphenationFrequency: Int, leftIndents: IntArray?, rightIndents: IntArray?, justificationMode: Int,
        lineBreakConfig: LineBreakConfig, metrics: Metrics, useBoundsForWidth: Boolean,
        shiftDrawingOffsetForStartOverhang: Boolean, minimumFontMetrics: Paint.FontMetrics?,
    ) : super(text, paint, width, align, textDir, spacingMult, spacingAdd, includePad, fallbackLineSpacing,
        ellipsizedWidth, ellipsize, maxLines, breakStrategy, hyphenationFrequency, leftIndents, rightIndents,
        justificationMode, lineBreakConfig, useBoundsForWidth, shiftDrawingOffsetForStartOverhang, minimumFontMetrics) {
        val trust: Boolean
        if (ellipsize == null || ellipsize == TextUtils.TruncateAt.MARQUEE) {
            mEllipsizedWidth = width
            mEllipsizedStart = 0
            mEllipsizedCount = 0
            trust = true
        } else {
            replaceWith(TextUtils.ellipsize(text, paint, ellipsizedWidth.toFloat(), ellipsize, true, this),
                paint, width, align, spacingMult, spacingAdd)
            mEllipsizedWidth = ellipsizedWidth
            trust = false
        }
        mUseFallbackLineSpacing = fallbackLineSpacing
        init(this.text, paint, align, metrics, includePad, trust, fallbackLineSpacing)
    }

    open fun init(
        source: CharSequence, paint: TextPaint, align: Alignment, metrics: Metrics, includePad: Boolean,
        trustWidth: Boolean, useFallbackLineSpacing: Boolean,
    ) {
        mDirect = if (source is String && align == Alignment.ALIGN_NORMAL) source.toString() else null
        mPaint = paint
        val spacing: Int
        if (includePad) {
            spacing = metrics.bottom - metrics.top
            mDesc = metrics.bottom
        } else {
            spacing = metrics.descent - metrics.ascent
            mDesc = metrics.descent
        }
        mBottom = spacing
        if (trustWidth) {
            mMax = metrics.width.toFloat()
        } else {
            // The recorded metrics are for the full text, so measure the ellipsized text.
            val line = TextLine.obtain()
            line.set(paint, source, 0, source.length, DIR_LEFT_TO_RIGHT, DIRS_ALL_LEFT_TO_RIGHT, false, null,
                mEllipsizedStart, mEllipsizedStart + mEllipsizedCount, useFallbackLineSpacing)
            mMax = ceil(line.metrics(null, null, false, null)).toInt().toFloat()
            TextLine.recycle(line)
        }
        if (includePad) {
            mTopPadding = metrics.top - metrics.ascent
            mBottomPadding = metrics.bottom - metrics.descent
        }
        mDrawingBounds.set(metrics.drawingBoundingBox)
        mDrawingBounds.offset(0f, (mBottom - mDesc).toFloat())
    }

    override val height: Int get() = mBottom
    override val lineCount: Int get() = 1
    override fun getLineTop(line: Int): Int = if (line == 0) 0 else mBottom
    override fun getLineDescent(line: Int): Int = mDesc
    override fun getLineStart(line: Int): Int = if (line == 0) 0 else text.length
    override fun getParagraphDirection(line: Int): Int = DIR_LEFT_TO_RIGHT
    override fun getLineContainsTab(line: Int): Boolean = false
    override fun getLineMax(line: Int): Float = if (useBoundsForWidth) super.getLineMax(line) else mMax
    override fun getLineWidth(line: Int): Float = if (useBoundsForWidth) super.getLineWidth(line) else if (line == 0) mMax else 0f
    override fun getLineDirections(line: Int): Directions = DIRS_ALL_LEFT_TO_RIGHT
    override val topPadding: Int get() = mTopPadding
    override val bottomPadding: Int get() = mBottomPadding
    override fun getEllipsisCount(line: Int): Int = mEllipsizedCount
    override fun getEllipsisStart(line: Int): Int = mEllipsizedStart
    override val ellipsizedWidth: Int get() = mEllipsizedWidth
    override val isFallbackLineSpacingEnabled: Boolean get() = mUseFallbackLineSpacing
    override fun computeDrawingBoundingBox(): RectF = mDrawingBounds

    override fun draw(c: Canvas, highlight: Path?, highlightpaint: Paint?, cursorOffset: Int) {
        val direct = mDirect
        if (direct != null && highlight == null) {
            var leftShift = 0f
            if (useBoundsForWidth && shiftDrawingOffsetForStartOverhang) {
                val drawingRect = computeDrawingBoundingBox()
                if (drawingRect.left < 0) leftShift = -drawingRect.left
            }
            // Not ported: Android Canvas high-contrast text mode is unavailable in the browser.
            c.drawText(direct, leftShift, (mBottom - mDesc).toFloat(), mPaint!!)
        } else {
            super.draw(c, highlight, highlightpaint, cursorOffset)
        }
    }

    override fun ellipsized(start: Int, end: Int) {
        mEllipsizedStart = start
        mEllipsizedCount = end - start
    }

    private var mDirect: String? = null
    private var mPaint: Paint? = null
    private var mUseFallbackLineSpacing = false
    var mBottom = 0
    var mDesc = 0
    private var mTopPadding = 0
    private var mBottomPadding = 0
    private var mMax = 0f
    private var mEllipsizedWidth = 0
    private var mEllipsizedStart = 0
    private var mEllipsizedCount = 0
    private val mDrawingBounds = RectF()

    open class Metrics : Paint.FontMetricsInt() {
        var width = 0
        private val mDrawingBounds = RectF()
        open val drawingBoundingBox: RectF get() = mDrawingBounds

        override fun toString(): String = super.toString() + " width=$width, drawingBounds = $mDrawingBounds"

        internal fun reset() {
            top = 0
            bottom = 0
            ascent = 0
            descent = 0
            width = 0
            leading = 0
            mDrawingBounds.setEmpty()
        }
    }

    companion object {
        fun make(
            source: CharSequence, paint: TextPaint, outerWidth: Int, align: Alignment, spacingMult: Float,
            spacingAdd: Float, metrics: Metrics, includePad: Boolean,
        ): BoringLayout = BoringLayout(source, paint, outerWidth, align, spacingMult, spacingAdd, metrics, includePad)

        fun make(
            source: CharSequence, paint: TextPaint, outerWidth: Int, align: Alignment, spacingmult: Float,
            spacingadd: Float, metrics: Metrics, includePad: Boolean, ellipsize: TextUtils.TruncateAt?, ellipsizedWidth: Int,
        ): BoringLayout = BoringLayout(source, paint, outerWidth, align, spacingmult, spacingadd, metrics, includePad, ellipsize, ellipsizedWidth)

        fun make(
            source: CharSequence, paint: TextPaint, outerWidth: Int, align: Alignment, metrics: Metrics,
            includePad: Boolean, ellipsize: TextUtils.TruncateAt?, ellipsizedWidth: Int, useFallbackLineSpacing: Boolean,
        ): BoringLayout = BoringLayout(source, paint, outerWidth, align, 1f, 0f, metrics, includePad,
            ellipsize, ellipsizedWidth, useFallbackLineSpacing)

        fun isBoring(text: CharSequence, paint: TextPaint): Metrics? =
            isBoring(text, paint, TextDirectionHeuristics.FIRSTSTRONG_LTR, null)

        fun isBoring(text: CharSequence, paint: TextPaint, metrics: Metrics?): Metrics? =
            isBoring(text, paint, TextDirectionHeuristics.FIRSTSTRONG_LTR, metrics)

        private fun hasAnyInterestingChars(text: CharSequence, textLength: Int): Boolean {
            val maxBufLen = 500
            val buffer = TextUtils.obtain(maxBufLen)
            try {
                for (start in 0 until textLength step maxBufLen) {
                    val end = minOf(start + maxBufLen, textLength)
                    // A surrogate code unit is enough to rule the fast path out.
                    TextUtils.getChars(text, start, end, buffer, 0)
                    for (i in 0 until end - start) {
                        val c = buffer[i]
                        if (c == '\n' || c == '\t' || TextUtils.couldAffectRtl(c)) return true
                    }
                }
                return false
            } finally {
                TextUtils.recycle(buffer)
            }
        }

        fun isBoring(text: CharSequence, paint: TextPaint, textDir: TextDirectionHeuristic?, metrics: Metrics?): Metrics? =
            isBoring(text, paint, textDir, false, metrics)

        fun isBoring(
            text: CharSequence, paint: TextPaint, textDir: TextDirectionHeuristic?,
            useFallbackLineSpacing: Boolean, metrics: Metrics?,
        ): Metrics? = isBoring(text, paint, textDir, useFallbackLineSpacing, null, metrics)

        fun isBoring(
            text: CharSequence, paint: TextPaint, textDir: TextDirectionHeuristic?,
            useFallbackLineSpacing: Boolean, minimumFontMetrics: Paint.FontMetrics?, metrics: Metrics?,
        ): Metrics? {
            val textLength = text.length
            if (hasAnyInterestingChars(text, textLength)) return null
            if (textDir != null && textDir.isRtl(text, 0, textLength)) return null
            if (text is Spanned && text.getSpans(0, textLength, ParagraphStyle::class).isNotEmpty()) return null

            val fm = metrics?.also { it.reset() } ?: Metrics()
            if (Flags.fixLineHeightForLocale() && minimumFontMetrics != null) {
                fm.set(minimumFontMetrics)
                // Keep public metrics' top/bottom outside the ascent/descent.
                fm.top = minOf(fm.top, fm.ascent)
                fm.bottom = maxOf(fm.bottom, fm.descent)
            }

            val line = TextLine.obtain()
            line.set(paint, text, 0, textLength, DIR_LEFT_TO_RIGHT, DIRS_ALL_LEFT_TO_RIGHT, false, null, 0, 0,
                useFallbackLineSpacing)
            fm.width = ceil(line.metrics(fm, fm.drawingBoundingBox, false, null)).toInt()
            TextLine.recycle(line)
            return fm
        }
    }
}
