// Translated from frameworks/base/core/java/android/text/StaticLayout.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.text

import android.graphics.Paint
import android.graphics.RectF
import android.graphics.text.LineBreakConfig
import android.graphics.text.LineBreaker
import android.text.style.LeadingMarginSpan
import android.text.style.LineHeightSpan
import android.text.style.TabStopSpan
import android.util.Log
import com.android.internal.util.GrowingArrayUtils
import com.android.text.flags.Flags
import kotlin.math.ceil
import kotlin.math.floor
import android.text.Layout.Alignment
import android.text.Layout.Directions
import android.util.Pools.SynchronizedPool

open class StaticLayout : Layout {
    class Builder private constructor() {
        // Kotlin nested classes cannot expose private members to their enclosing class.
        internal var mText: CharSequence? = null
        internal var mStart = 0
        internal var mEnd = 0
        internal var mPaint: TextPaint? = null
        internal var mWidth = 0
        internal var mAlignment = Alignment.ALIGN_NORMAL
        internal var mTextDir = TextDirectionHeuristics.FIRSTSTRONG_LTR
        internal var mSpacingMult = DEFAULT_LINESPACING_MULTIPLIER
        internal var mSpacingAdd = DEFAULT_LINESPACING_ADDITION
        internal var mIncludePad = true
        internal var mFallbackLineSpacing = false
        internal var mEllipsizedWidth = 0
        internal var mEllipsize: TextUtils.TruncateAt? = null
        internal var mMaxLines = Int.MAX_VALUE
        internal var mBreakStrategy = BREAK_STRATEGY_SIMPLE
        internal var mHyphenationFrequency = HYPHENATION_FREQUENCY_NONE
        internal var mLeftIndents: IntArray? = null
        internal var mRightIndents: IntArray? = null
        internal var mJustificationMode = JUSTIFICATION_MODE_NONE
        internal var mAddLastLineLineSpacing = false
        internal var mLineBreakConfig = LineBreakConfig.NONE
        internal var mUseBoundsForWidth = false
        internal var mShiftDrawingOffsetForStartOverhang = false
        internal var mCalculateBounds = false
        internal var mMinimumFontMetrics: Paint.FontMetrics? = null
        internal val mFontMetricsInt = Paint.FontMetricsInt()

        fun finish() {
            mText = null
            mPaint = null
            mLeftIndents = null
            mRightIndents = null
            mMinimumFontMetrics = null
        }

        fun setText(source: CharSequence): Builder {
            return setText(source, 0, source.length)
        }

        fun setText(source: CharSequence, start: Int, end: Int): Builder {
            mText = source
            mStart = start
            mEnd = end
            return this
        }

        fun setPaint(paint: TextPaint): Builder {
            mPaint = paint
            return this
        }

        fun setWidth(width: Int): Builder {
            mWidth = width
            if (mEllipsize == null) {
                mEllipsizedWidth = width
            }
            return this
        }

        fun setAlignment(alignment: Alignment): Builder {
            mAlignment = alignment
            return this
        }

        fun setTextDirection(textDir: TextDirectionHeuristic): Builder {
            mTextDir = textDir
            return this
        }

        fun setLineSpacing(spacingAdd: Float, spacingMult: Float): Builder {
            mSpacingAdd = spacingAdd
            mSpacingMult = spacingMult
            return this
        }

        fun setIncludePad(includePad: Boolean): Builder {
            mIncludePad = includePad
            return this
        }

        fun setUseLineSpacingFromFallbacks(useLineSpacingFromFallbacks: Boolean): Builder {
            mFallbackLineSpacing = useLineSpacingFromFallbacks
            return this
        }

        fun setEllipsizedWidth(ellipsizedWidth: Int): Builder {
            mEllipsizedWidth = ellipsizedWidth
            return this
        }

        fun setEllipsize(ellipsize: TextUtils.TruncateAt?): Builder {
            mEllipsize = ellipsize
            return this
        }

        fun setMaxLines(maxLines: Int): Builder {
            mMaxLines = maxLines
            return this
        }

        fun setBreakStrategy(breakStrategy: Int): Builder {
            mBreakStrategy = breakStrategy
            return this
        }

        fun setHyphenationFrequency(hyphenationFrequency: Int): Builder {
            mHyphenationFrequency = hyphenationFrequency
            return this
        }

        fun setIndents(leftIndents: IntArray?, rightIndents: IntArray?): Builder {
            mLeftIndents = leftIndents
            mRightIndents = rightIndents
            return this
        }

        fun setJustificationMode(justificationMode: Int): Builder {
            mJustificationMode = justificationMode
            return this
        }

        fun setAddLastLineLineSpacing(value: Boolean): Builder {
            mAddLastLineLineSpacing = value
            return this
        }

        fun setLineBreakConfig(lineBreakConfig: LineBreakConfig): Builder {
            mLineBreakConfig = lineBreakConfig
            return this
        }

        fun setUseBoundsForWidth(useBoundsForWidth: Boolean): Builder {
            mUseBoundsForWidth = useBoundsForWidth
            return this
        }

        fun setShiftDrawingOffsetForStartOverhang(shiftDrawingOffsetForStartOverhang: Boolean): Builder {
            mShiftDrawingOffsetForStartOverhang = shiftDrawingOffsetForStartOverhang
            return this
        }

        fun setCalculateBounds(value: Boolean): Builder {
            mCalculateBounds = value
            return this
        }

        fun setMinimumFontMetrics(minimumFontMetrics: Paint.FontMetrics?): Builder {
            mMinimumFontMetrics = minimumFontMetrics
            return this
        }

        fun build(): StaticLayout {
            val result = StaticLayout(this, mIncludePad, if (mEllipsize != null) COLUMNS_ELLIPSIZE else COLUMNS_NORMAL)
            finish()
            sPool.release(this)
            return result
        }

        fun buildPartialStaticLayoutForDynamicLayout(trackpadding: Boolean, recycle: StaticLayout?): StaticLayout {
            val result = recycle ?: StaticLayout()
            // Not ported: Android runtime tracing.
            result.generate(this, mIncludePad, trackpadding)
            return result
        }

        companion object {
            fun obtain(source: CharSequence, start: Int, end: Int, paint: TextPaint, width: Int): Builder {
                val b = sPool.acquire() ?: Builder()
                // set default initial values
                b.mText = source
                b.mStart = start
                b.mEnd = end
                b.mPaint = paint
                b.mWidth = width
                b.mAlignment = Alignment.ALIGN_NORMAL
                b.mTextDir = TextDirectionHeuristics.FIRSTSTRONG_LTR
                b.mSpacingMult = DEFAULT_LINESPACING_MULTIPLIER
                b.mSpacingAdd = DEFAULT_LINESPACING_ADDITION
                b.mIncludePad = true
                b.mFallbackLineSpacing = false
                b.mEllipsizedWidth = width
                b.mEllipsize = null
                b.mMaxLines = Int.MAX_VALUE
                b.mBreakStrategy = Layout.BREAK_STRATEGY_SIMPLE
                b.mHyphenationFrequency = Layout.HYPHENATION_FREQUENCY_NONE
                b.mJustificationMode = Layout.JUSTIFICATION_MODE_NONE
                b.mLineBreakConfig = LineBreakConfig.NONE
                b.mUseBoundsForWidth = false
                b.mMinimumFontMetrics = null
                return b
            }

            private val sPool = SynchronizedPool<Builder>(3)
        }
    }

    private constructor() : super(
        null, null, 0, null, null, 1f, 0f, false, false, 0, null, 1,
        BREAK_STRATEGY_SIMPLE, HYPHENATION_FREQUENCY_NONE, null, null,
        JUSTIFICATION_MODE_NONE, null, false, false, null,
    )

    constructor(
        source: CharSequence, paint: TextPaint, width: Int, align: Alignment,
        spacingmult: Float, spacingadd: Float, includepad: Boolean,
    ) : this(source, 0, source.length, paint, width, align, spacingmult, spacingadd, includepad)

    constructor(
        source: CharSequence, bufstart: Int, bufend: Int, paint: TextPaint, outerwidth: Int,
        align: Alignment, spacingmult: Float, spacingadd: Float, includepad: Boolean,
    ) : this(source, bufstart, bufend, paint, outerwidth, align, spacingmult, spacingadd, includepad, null, 0)

    constructor(
        source: CharSequence, bufstart: Int, bufend: Int, paint: TextPaint, outerwidth: Int,
        align: Alignment, spacingmult: Float, spacingadd: Float, includepad: Boolean,
        ellipsize: TextUtils.TruncateAt?, ellipsizedWidth: Int,
    ) : this(
        source, bufstart, bufend, paint, outerwidth, align, TextDirectionHeuristics.FIRSTSTRONG_LTR,
        spacingmult, spacingadd, includepad, ellipsize, ellipsizedWidth, Int.MAX_VALUE,
    )

    constructor(
        source: CharSequence, bufstart: Int, bufend: Int, paint: TextPaint, outerwidth: Int,
        align: Alignment, textDir: TextDirectionHeuristic, spacingmult: Float, spacingadd: Float,
        includepad: Boolean, ellipsize: TextUtils.TruncateAt?, ellipsizedWidth: Int, maxLines: Int,
    ) : this(
        Builder.obtain(source, bufstart, bufend, paint, outerwidth)
            .setAlignment(align).setTextDirection(textDir).setLineSpacing(spacingadd, spacingmult)
            .setIncludePad(includepad).setEllipsize(ellipsize)
            .setEllipsizedWidth(ellipsizedWidth).setMaxLines(maxLines),
        includepad, if (ellipsize != null) COLUMNS_ELLIPSIZE else COLUMNS_NORMAL,
    )

    private constructor(b: Builder, trackPadding: Boolean, columnSize: Int) : super(
        if (b.mEllipsize == null) b.mText else if (b.mText is Spanned) SpannedEllipsizer(b.mText!!) else Ellipsizer(b.mText!!),
        b.mPaint, b.mWidth, b.mAlignment, b.mTextDir, b.mSpacingMult, b.mSpacingAdd,
        b.mIncludePad, b.mFallbackLineSpacing, b.mEllipsizedWidth, b.mEllipsize,
        b.mMaxLines, b.mBreakStrategy, b.mHyphenationFrequency, b.mLeftIndents,
        b.mRightIndents, b.mJustificationMode, b.mLineBreakConfig, b.mUseBoundsForWidth,
        b.mShiftDrawingOffsetForStartOverhang, b.mMinimumFontMetrics,
    ) {
        mColumns = columnSize
        if (b.mEllipsize != null) {
            val e = text as Ellipsizer
            e.mLayout = this
            e.mWidth = b.mEllipsizedWidth
            e.mMethod = b.mEllipsize!!
        }
        mLineDirections = arrayOfNulls(2)
        mLines = IntArray(2 * mColumns)
        mMaximumVisibleLineCount = b.mMaxLines
        mLeftIndents = b.mLeftIndents
        mRightIndents = b.mRightIndents
        // Not ported: Android runtime tracing.
        generate(b, b.mIncludePad, trackPadding)
    }

    open fun generate(b: Builder, includepad: Boolean, trackpad: Boolean) {
        val source = b.mText!!
        val bufStart = b.mStart
        val bufEnd = b.mEnd
        val paint = b.mPaint!!
        val outerWidth = b.mWidth
        val textDir = b.mTextDir
        val spacingmult = b.mSpacingMult
        val spacingadd = b.mSpacingAdd
        val ellipsizedWidth = b.mEllipsizedWidth.toFloat()
        val ellipsize = b.mEllipsize
        val addLastLineSpacing = b.mAddLastLineLineSpacing

        var breaks = IntArray(0)
        var lineWidths = FloatArray(0)
        var ascents = FloatArray(0)
        var descents = FloatArray(0)
        var hasTabs = BooleanArray(0)
        var hyphenEdits = IntArray(0)

        mLineCount = 0
        mEllipsized = false
        mMaxLineHeight = if (mMaximumVisibleLineCount < 1) 0 else DEFAULT_MAX_LINE_HEIGHT
        mDrawingBounds = null
        val isFallbackLineSpacing = b.mFallbackLineSpacing

        var v = 0
        val needMultiply = spacingmult != 1f || spacingadd != 0f
        val fm = b.mFontMetricsInt
        var chooseHtv = IntArray(0)

        val leftIndents = mLeftIndents
        val rightIndents = mRightIndents
        val indents = if (leftIndents != null || rightIndents != null) {
            val leftLen = leftIndents?.size ?: 0
            val rightLen = rightIndents?.size ?: 0
            val combined = IntArray(maxOf(leftLen, rightLen))
            leftIndents?.copyInto(combined)
            if (rightIndents != null) {
                for (i in 0 until rightLen) combined[i] += rightIndents[i]
            }
            combined
        } else null

        val defaultTop: Int
        val defaultAscent: Int
        val defaultDescent: Int
        val defaultBottom: Int
        val minimumFontMetrics = b.mMinimumFontMetrics
        if (Flags.fixLineHeightForLocale() && minimumFontMetrics != null) {
            defaultAscent = roundMetric(minimumFontMetrics.ascent)
            defaultDescent = roundMetric(minimumFontMetrics.descent)
            // Adjust top and bottom so they contain ascent and descent.
            defaultTop = minOf(floor(minimumFontMetrics.top).toInt(), defaultAscent)
            defaultBottom = maxOf(ceil(minimumFontMetrics.bottom).toInt(), defaultDescent)
        } else {
            defaultTop = 0
            defaultAscent = 0
            defaultDescent = 0
            defaultBottom = 0
        }

        val lineBreaker = LineBreaker.Builder()
            .setBreakStrategy(b.mBreakStrategy)
            .setHyphenationFrequency(getBaseHyphenationFrequency(b.mHyphenationFrequency))
            .setJustificationMode(b.mJustificationMode)
            .setIndents(indents)
            .setUseBoundsForWidth(b.mUseBoundsForWidth)
            .build()
        val constraints = LineBreaker.ParagraphConstraints()
        var paragraphInfo: Array<PrecomputedText.ParagraphInfo>? = null
        val spanned = source as? Spanned
        if (source is PrecomputedText) {
            when (source.checkResultUsable(
                bufStart, bufEnd, textDir, paint, b.mBreakStrategy, b.mHyphenationFrequency, b.mLineBreakConfig,
            )) {
                PrecomputedText.Params.NEED_RECOMPUTE -> {
                    val newParams = PrecomputedText.Params.Builder(paint)
                        .setBreakStrategy(b.mBreakStrategy)
                        .setHyphenationFrequency(b.mHyphenationFrequency)
                        .setTextDirection(textDir)
                        .setLineBreakConfig(b.mLineBreakConfig)
                        .build()
                    paragraphInfo = PrecomputedText.create(source, newParams).paragraphInfo
                }
                PrecomputedText.Params.USABLE -> paragraphInfo = source.paragraphInfo
            }
        }
        if (paragraphInfo == null) {
            val param = PrecomputedText.Params(paint, b.mLineBreakConfig, textDir, b.mBreakStrategy, b.mHyphenationFrequency)
            paragraphInfo = PrecomputedText.createMeasuredParagraphs(source, param, bufStart, bufEnd, false, b.mCalculateBounds)
        }

        for (paraIndex in paragraphInfo.indices) {
            val paraStart = if (paraIndex == 0) bufStart else paragraphInfo[paraIndex - 1].paragraphEnd
            val paraEnd = paragraphInfo[paraIndex].paragraphEnd
            var firstWidthLineCount = 1
            var firstWidth = outerWidth
            var restWidth = outerWidth

            var chooseHt: Array<LineHeightSpan>? = null
            if (spanned != null) {
                val spans = getParagraphSpans(spanned, paraStart, paraEnd, LeadingMarginSpan::class)
                for (lms in spans) {
                    firstWidth -= lms.getLeadingMargin(true)
                    restWidth -= lms.getLeadingMargin(false)
                    // LeadingMarginSpan2's count affects all leading margin spans.
                    if (lms is LeadingMarginSpan.LeadingMarginSpan2) {
                        firstWidthLineCount = maxOf(firstWidthLineCount, lms.leadingMarginLineCount)
                    }
                }
                chooseHt = getParagraphSpans(spanned, paraStart, paraEnd, LineHeightSpan::class)
                if (chooseHt.isEmpty()) {
                    chooseHt = null
                } else {
                    if (chooseHtv.size < chooseHt.size) chooseHtv = IntArray(chooseHt.size)
                    for (i in chooseHt.indices) {
                        val o = spanned.getSpanStart(chooseHt[i])
                        chooseHtv[i] = if (o < paraStart) getLineTop(getLineForOffset(o)) else v
                    }
                }
            }

            var variableTabStops: FloatArray? = null
            if (spanned != null) {
                val spans = getParagraphSpans(spanned, paraStart, paraEnd, TabStopSpan::class)
                if (spans.isNotEmpty()) {
                    variableTabStops = FloatArray(spans.size) { spans[it].tabStop.toFloat() }
                    variableTabStops.sort()
                }
            }

            val measuredPara = paragraphInfo[paraIndex].measured
            val spanEndCache = measuredPara.spanEndCache.rawArray
            val fmCache = measuredPara.fontMetrics.rawArray
            constraints.width = restWidth.toFloat()
            constraints.setIndent(firstWidth.toFloat(), firstWidthLineCount)
            constraints.setTabStops(variableTabStops, TAB_INCREMENT)

            val res = lineBreaker.computeLineBreaks(measuredPara.measuredText, constraints, mLineCount)
            var breakCount = res.lineCount
            if (breaks.size < breakCount) {
                breaks = IntArray(breakCount)
                lineWidths = FloatArray(breakCount)
                ascents = FloatArray(breakCount)
                descents = FloatArray(breakCount)
                hasTabs = BooleanArray(breakCount)
                hyphenEdits = IntArray(breakCount)
            }

            for (i in 0 until breakCount) {
                breaks[i] = res.getLineBreakOffset(i)
                lineWidths[i] = res.getLineWidth(i)
                ascents[i] = res.getLineAscent(i)
                descents[i] = res.getLineDescent(i)
                hasTabs[i] = res.hasLineTab(i)
                hyphenEdits[i] = packHyphenEdit(res.getStartLineHyphenEdit(i), res.getEndLineHyphenEdit(i))
            }

            val remainingLineCount = mMaximumVisibleLineCount - mLineCount
            val ellipsisMayBeApplied = ellipsize != null &&
                (ellipsize == TextUtils.TruncateAt.END ||
                    (mMaximumVisibleLineCount == 1 && ellipsize != TextUtils.TruncateAt.MARQUEE))
            if (remainingLineCount in 1 until breakCount && ellipsisMayBeApplied) {
                var width = 0f
                var hasTab = false
                for (i in remainingLineCount - 1 until breakCount) {
                    if (i == breakCount - 1) {
                        width += lineWidths[i]
                    } else {
                        for (j in (if (i == 0) 0 else breaks[i - 1]) until breaks[i]) {
                            width += measuredPara.getCharWidthAt(j)
                        }
                    }
                    hasTab = hasTab || hasTabs[i]
                }
                // Treat the last line and overflowed lines as a single line.
                breaks[remainingLineCount - 1] = breaks[breakCount - 1]
                lineWidths[remainingLineCount - 1] = width
                hasTabs[remainingLineCount - 1] = hasTab
                breakCount = remainingLineCount
            }

            var here = paraStart
            var fmTop = defaultTop
            var fmBottom = defaultBottom
            var fmAscent = defaultAscent
            var fmDescent = defaultDescent
            var fmCacheIndex = 0
            var spanEndCacheIndex = 0
            var breakIndex = 0
            var spanStart = paraStart
            while (spanStart < paraEnd) {
                val spanEnd = spanEndCache.get(spanEndCacheIndex++)
                fm.top = fmCache.get(fmCacheIndex * 4)
                fm.bottom = fmCache.get(fmCacheIndex * 4 + 1)
                fm.ascent = fmCache.get(fmCacheIndex * 4 + 2)
                fm.descent = fmCache.get(fmCacheIndex * 4 + 3)
                fmCacheIndex++

                fmTop = minOf(fm.top, fmTop)
                fmAscent = minOf(fm.ascent, fmAscent)
                fmDescent = maxOf(fm.descent, fmDescent)
                fmBottom = maxOf(fm.bottom, fmBottom)

                // Skip breaks ending before the current span range.
                while (breakIndex < breakCount && paraStart + breaks[breakIndex] < spanStart) breakIndex++
                while (breakIndex < breakCount && paraStart + breaks[breakIndex] <= spanEnd) {
                    val endPos = paraStart + breaks[breakIndex]
                    val moreChars = endPos < bufEnd
                    val ascent = if (isFallbackLineSpacing) minOf(fmAscent, roundMetric(ascents[breakIndex])) else fmAscent
                    val descent = if (isFallbackLineSpacing) maxOf(fmDescent, roundMetric(descents[breakIndex])) else fmDescent
                    // Keep fallback glyphs from clipping against the default font metrics.
                    if (isFallbackLineSpacing) {
                        fmTop = minOf(fmTop, ascent)
                        fmBottom = maxOf(fmBottom, descent)
                    }

                    v = out(
                        source, here, endPos, ascent, descent, fmTop, fmBottom,
                        v, spacingmult, spacingadd, chooseHt, chooseHtv, fm,
                        hasTabs[breakIndex], hyphenEdits[breakIndex], needMultiply, measuredPara,
                        bufEnd, includepad, trackpad, addLastLineSpacing, paraStart, ellipsize,
                        ellipsizedWidth, lineWidths[breakIndex], paint, moreChars,
                    )

                    if (endPos < spanEnd) {
                        // Preserve metrics for the current span.
                        fmTop = minOf(defaultTop, fm.top)
                        fmBottom = maxOf(defaultBottom, fm.bottom)
                        fmAscent = minOf(defaultAscent, fm.ascent)
                        fmDescent = maxOf(defaultDescent, fm.descent)
                    } else {
                        fmTop = 0
                        fmBottom = 0
                        fmAscent = 0
                        fmDescent = 0
                    }
                    here = endPos
                    breakIndex++
                    if (mLineCount >= mMaximumVisibleLineCount && mEllipsized) return
                }
                spanStart = spanEnd
            }
            if (paraEnd == bufEnd) break
        }

        if ((bufEnd == bufStart || source[bufEnd - 1] == CHAR_NEW_LINE) && mLineCount < mMaximumVisibleLineCount) {
            val measuredPara = MeasuredParagraph.buildForBidi(source, bufEnd, bufEnd, textDir, null)
            if (defaultAscent != 0 && defaultDescent != 0) {
                fm.top = defaultTop
                fm.ascent = defaultAscent
                fm.descent = defaultDescent
                fm.bottom = defaultBottom
            } else {
                paint.getFontMetricsInt(fm)
            }
            out(
                source, bufEnd, bufEnd, fm.ascent, fm.descent, fm.top, fm.bottom,
                v, spacingmult, spacingadd, null, chooseHtv, fm, false, 0, needMultiply,
                measuredPara, bufEnd, includepad, trackpad, addLastLineSpacing, bufStart,
                ellipsize, ellipsizedWidth, 0f, paint, false,
            )
        }
    }

    private fun out(
        text: CharSequence, start: Int, end: Int, ascent: Int, descent: Int,
        metricTop: Int, metricBottom: Int, vertical: Int, spacingmult: Float, spacingadd: Float,
        chooseHt: Array<LineHeightSpan>?, chooseHtv: IntArray, fm: Paint.FontMetricsInt,
        hasTab: Boolean, hyphenEdit: Int, needMultiply: Boolean, measured: MeasuredParagraph,
        bufEnd: Int, includePad: Boolean, trackPad: Boolean, addLastLineLineSpacing: Boolean,
        widthStart: Int, ellipsize: TextUtils.TruncateAt?, ellipsisWidth: Float,
        textWidth: Float, paint: TextPaint, moreChars: Boolean,
    ): Int {
        var above = ascent
        var below = descent
        var top = metricTop
        var bottom = metricBottom
        var v = vertical
        val j = mLineCount
        val off = j * mColumns
        val want = off + mColumns + TOP
        val dir = measured.paragraphDir

        if (want >= mLines.size) mLines = mLines.copyOf(GrowingArrayUtils.growSize(want))
        val lines = mLines
        if (j >= mLineDirections.size) mLineDirections = mLineDirections.copyOf(GrowingArrayUtils.growSize(j))

        if (chooseHt != null) {
            fm.ascent = above
            fm.descent = below
            fm.top = top
            fm.bottom = bottom
            for (i in chooseHt.indices) {
                val span = chooseHt[i]
                if (span is LineHeightSpan.WithDensity) {
                    span.chooseHeight(text, start, end, chooseHtv[i], v, fm, paint)
                } else {
                    span.chooseHeight(text, start, end, chooseHtv[i], v, fm)
                }
            }
            above = fm.ascent
            below = fm.descent
            top = fm.top
            bottom = fm.bottom
        }

        val firstLine = j == 0
        val currentLineIsTheLastVisibleOne = j + 1 == mMaximumVisibleLineCount
        if (ellipsize != null) {
            // Multiline layouts only support END ellipsis on the last visible line.
            val forceEllipsis = moreChars && mLineCount + 1 == mMaximumVisibleLineCount
            val doEllipsis = (((mMaximumVisibleLineCount == 1 && moreChars) || (firstLine && !moreChars)) &&
                ellipsize != TextUtils.TruncateAt.MARQUEE) ||
                (!firstLine && (currentLineIsTheLastVisibleOne || !moreChars) && ellipsize == TextUtils.TruncateAt.END)
            if (doEllipsis) {
                calculateEllipsis(start, end, measured, widthStart, ellipsisWidth, ellipsize, j, textWidth, paint, forceEllipsis)
            } else {
                lines[off + ELLIPSIS_START] = 0
                lines[off + ELLIPSIS_COUNT] = 0
            }
        }

        val lastLine = if (mEllipsized) {
            true
        } else {
            val lastCharIsNewLine = widthStart != bufEnd && bufEnd > 0 && text[bufEnd - 1] == CHAR_NEW_LINE
            (end == bufEnd && !lastCharIsNewLine) || (start == bufEnd && lastCharIsNewLine)
        }

        if (firstLine) {
            if (trackPad) mTopPadding = top - above
            if (includePad) above = top
        }
        if (lastLine) {
            if (trackPad) mBottomPadding = bottom - below
            if (includePad) below = bottom
        }

        val extra = if (needMultiply && (addLastLineLineSpacing || !lastLine)) {
            val ex = ((below - above) * (spacingmult - 1) + spacingadd).toDouble()
            if (ex >= 0) (ex + EXTRA_ROUNDING).toInt() else -(-ex + EXTRA_ROUNDING).toInt()
        } else 0

        lines[off + START] = start
        lines[off + TOP] = v
        lines[off + DESCENT] = below + extra
        lines[off + EXTRA] = extra

        // Store the height of the last visible line as if it were ellipsized.
        if (!mEllipsized && currentLineIsTheLastVisibleOne) {
            val maxLineBelow = if (includePad) bottom else below
            mMaxLineHeight = v + (maxLineBelow - above)
        }

        v += below - above + extra
        lines[off + mColumns + START] = end
        lines[off + mColumns + TOP] = v
        lines[off + TAB] = lines[off + TAB] or (if (hasTab) TAB_MASK else 0)
        lines[off + HYPHEN] = if (mEllipsized) {
            when (ellipsize) {
                TextUtils.TruncateAt.START -> packHyphenEdit(Paint.START_HYPHEN_EDIT_NO_EDIT, unpackEndHyphenEdit(hyphenEdit))
                TextUtils.TruncateAt.END -> packHyphenEdit(unpackStartHyphenEdit(hyphenEdit), Paint.END_HYPHEN_EDIT_NO_EDIT)
                else -> packHyphenEdit(Paint.START_HYPHEN_EDIT_NO_EDIT, Paint.END_HYPHEN_EDIT_NO_EDIT)
            }
        } else hyphenEdit

        lines[off + DIR] = lines[off + DIR] or (dir shl DIR_SHIFT)
        mLineDirections[j] = measured.getDirections(start - widthStart, end - widthStart)
        mLineCount++
        return v
    }

    private fun calculateEllipsis(
        lineStart: Int, lineEnd: Int, measured: MeasuredParagraph, widthStart: Int,
        available: Float, where: TextUtils.TruncateAt, line: Int, textWidth: Float,
        paint: TextPaint, forceEllipsis: Boolean,
    ) {
        val avail = available - getTotalInsets(line)
        if (textWidth <= avail && !forceEllipsis) {
            mLines[mColumns * line + ELLIPSIS_START] = 0
            mLines[mColumns * line + ELLIPSIS_COUNT] = 0
            return
        }

        val ellipsisWidth = paint.measureText(TextUtils.getEllipsisString(where))
        var ellipsisStart = 0
        var ellipsisCount = 0
        val len = lineEnd - lineStart
        when (where) {
            TextUtils.TruncateAt.START -> {
                if (mMaximumVisibleLineCount == 1) {
                    var sum = 0f
                    var i = len
                    while (i > 0) {
                        val w = measured.getCharWidthAt(i - 1 + lineStart - widthStart)
                        if (w + sum + ellipsisWidth > avail) {
                            while (i < len && measured.getCharWidthAt(i + lineStart - widthStart) == 0f) i++
                            break
                        }
                        sum += w
                        i--
                    }
                    ellipsisCount = i
                } else if (Log.isLoggable(TAG, Log.WARN)) {
                    Log.w(TAG, "Start Ellipsis only supported with one line")
                }
            }
            TextUtils.TruncateAt.END, TextUtils.TruncateAt.MARQUEE, TextUtils.TruncateAt.END_SMALL -> {
                var sum = 0f
                var i = 0
                while (i < len) {
                    val w = measured.getCharWidthAt(i + lineStart - widthStart)
                    if (w + sum + ellipsisWidth > avail) break
                    sum += w
                    i++
                }
                ellipsisStart = i
                ellipsisCount = len - i
                if (forceEllipsis && ellipsisCount == 0 && len > 0) {
                    ellipsisStart = len - 1
                    ellipsisCount = 1
                }
            }
            else -> {
                if (mMaximumVisibleLineCount == 1) {
                    var lsum = 0f
                    var rsum = 0f
                    val ravail = (avail - ellipsisWidth) / 2
                    var right = len
                    while (right > 0) {
                        val w = measured.getCharWidthAt(right - 1 + lineStart - widthStart)
                        if (w + rsum > ravail) {
                            while (right < len && measured.getCharWidthAt(right + lineStart - widthStart) == 0f) right++
                            break
                        }
                        rsum += w
                        right--
                    }
                    val lavail = avail - ellipsisWidth - rsum
                    var left = 0
                    while (left < right) {
                        val w = measured.getCharWidthAt(left + lineStart - widthStart)
                        if (w + lsum > lavail) break
                        lsum += w
                        left++
                    }
                    ellipsisStart = left
                    ellipsisCount = right - left
                } else if (Log.isLoggable(TAG, Log.WARN)) {
                    Log.w(TAG, "Middle Ellipsis only supported with one line")
                }
            }
        }
        mEllipsized = true
        mLines[mColumns * line + ELLIPSIS_START] = ellipsisStart
        mLines[mColumns * line + ELLIPSIS_COUNT] = ellipsisCount
    }

    private fun getTotalInsets(line: Int): Float {
        var totalIndent = 0
        mLeftIndents?.let { totalIndent = it[minOf(line, it.size - 1)] }
        mRightIndents?.let { totalIndent += it[minOf(line, it.size - 1)] }
        return totalIndent.toFloat()
    }

    override fun getLineForVertical(vertical: Int): Int {
        var high = mLineCount
        var low = -1
        val lines = mLines
        while (high - low > 1) {
            val guess = (high + low) shr 1
            if (lines[mColumns * guess + TOP] > vertical) high = guess else low = guess
        }
        return maxOf(0, low)
    }

    override val lineCount: Int get() = mLineCount
    override fun getLineTop(line: Int): Int = mLines[mColumns * line + TOP]
    override fun getLineExtra(line: Int): Int = mLines[mColumns * line + EXTRA]
    override fun getLineDescent(line: Int): Int = mLines[mColumns * line + DESCENT]
    override fun getLineStart(line: Int): Int = mLines[mColumns * line + START] and START_MASK
    override fun getParagraphDirection(line: Int): Int = mLines[mColumns * line + DIR] shr DIR_SHIFT
    override fun getLineContainsTab(line: Int): Boolean = (mLines[mColumns * line + TAB] and TAB_MASK) != 0

    override fun getLineDirections(line: Int): Directions? {
        if (line > lineCount) throw IndexOutOfBoundsException()
        return mLineDirections[line]
    }

    override val topPadding: Int get() = mTopPadding
    override val bottomPadding: Int get() = mBottomPadding

    override fun getStartHyphenEdit(lineNumber: Int): Int =
        unpackStartHyphenEdit(mLines[mColumns * lineNumber + HYPHEN] and HYPHEN_MASK)

    override fun getEndHyphenEdit(lineNumber: Int): Int =
        unpackEndHyphenEdit(mLines[mColumns * lineNumber + HYPHEN] and HYPHEN_MASK)

    override fun getIndentAdjust(line: Int, align: Alignment): Int = when (align) {
        Alignment.ALIGN_LEFT -> mLeftIndents?.let { it[minOf(line, it.size - 1)] } ?: 0
        Alignment.ALIGN_RIGHT -> mRightIndents?.let { -it[minOf(line, it.size - 1)] } ?: 0
        Alignment.ALIGN_CENTER -> {
            val left = mLeftIndents?.let { it[minOf(line, it.size - 1)] } ?: 0
            val right = mRightIndents?.let { it[minOf(line, it.size - 1)] } ?: 0
            (left - right) shr 1
        }
        else -> throw AssertionError("unhandled alignment $align")
    }

    override fun getEllipsisCount(line: Int): Int =
        if (mColumns < COLUMNS_ELLIPSIZE) 0 else mLines[mColumns * line + ELLIPSIS_COUNT]

    override fun getEllipsisStart(line: Int): Int =
        if (mColumns < COLUMNS_ELLIPSIZE) 0 else mLines[mColumns * line + ELLIPSIS_START]

    override fun computeDrawingBoundingBox(): RectF {
        // Cache the drawing bounds because they do not change after creation.
        if (mDrawingBounds == null) mDrawingBounds = super.computeDrawingBoundingBox()
        return mDrawingBounds!!
    }

    override fun getHeight(cap: Boolean): Int {
        if (cap && mLineCount > mMaximumVisibleLineCount && mMaxLineHeight == -1 && Log.isLoggable(TAG, Log.WARN)) {
            Log.w(TAG, "maxLineHeight should not be -1.  maxLines:$mMaximumVisibleLineCount lineCount:$mLineCount")
        }
        return if (cap && mLineCount > mMaximumVisibleLineCount && mMaxLineHeight != -1) mMaxLineHeight else super.height
    }

    private var mLineCount = 0
    private var mTopPadding = 0
    private var mBottomPadding = 0
    private var mColumns = COLUMNS_ELLIPSIZE
    private var mDrawingBounds: RectF? = null
    private var mEllipsized = false
    private var mMaxLineHeight = DEFAULT_MAX_LINE_HEIGHT
    private var mLines = IntArray(2 * mColumns)
    private var mLineDirections = arrayOfNulls<Directions>(2)
    private var mMaximumVisibleLineCount = Int.MAX_VALUE

    open class LineBreaks {
        var breaks = IntArray(INITIAL_SIZE)
        var widths = FloatArray(INITIAL_SIZE)
        var ascents = FloatArray(INITIAL_SIZE)
        var descents = FloatArray(INITIAL_SIZE)
        var flags = IntArray(INITIAL_SIZE)

        companion object {
            private const val INITIAL_SIZE = 16
        }
    }

    private var mLeftIndents: IntArray? = null
    private var mRightIndents: IntArray? = null

    companion object {
        const val TAG: String = "StaticLayout"

        fun packHyphenEdit(start: Int, end: Int): Int = (start shl START_HYPHEN_BITS_SHIFT) or end

        fun unpackStartHyphenEdit(packedHyphenEdit: Int): Int = (packedHyphenEdit and START_HYPHEN_MASK) shr START_HYPHEN_BITS_SHIFT

        fun unpackEndHyphenEdit(packedHyphenEdit: Int): Int = packedHyphenEdit and END_HYPHEN_MASK

        private fun getBaseHyphenationFrequency(frequency: Int): Int = when (frequency) {
            HYPHENATION_FREQUENCY_FULL, HYPHENATION_FREQUENCY_FULL_FAST -> LineBreaker.HYPHENATION_FREQUENCY_FULL
            HYPHENATION_FREQUENCY_NORMAL, HYPHENATION_FREQUENCY_NORMAL_FAST -> LineBreaker.HYPHENATION_FREQUENCY_NORMAL
            else -> LineBreaker.HYPHENATION_FREQUENCY_NONE
        }

        private fun roundMetric(value: Float): Int = floor(value.toDouble() + 0.5).toInt()

        private const val COLUMNS_NORMAL: Int = 5

        private const val COLUMNS_ELLIPSIZE: Int = 7

        private const val START: Int = 0

        private const val DIR: Int = START

        private const val TAB: Int = START

        private const val TOP: Int = 1

        private const val DESCENT: Int = 2

        private const val EXTRA: Int = 3

        private const val HYPHEN: Int = 4

        private const val ELLIPSIS_START: Int = 5

        private const val ELLIPSIS_COUNT: Int = 6

        private const val START_MASK: Int = 536870911

        private const val DIR_SHIFT: Int = 30

        private const val TAB_MASK: Int = 536870912

        private const val HYPHEN_MASK: Int = 255

        private const val START_HYPHEN_BITS_SHIFT: Int = 3

        private const val START_HYPHEN_MASK: Int = 24

        private const val END_HYPHEN_MASK: Int = 7

        private const val TAB_INCREMENT: Float = 20.0f

        private const val CHAR_NEW_LINE: Char = '\n'

        private const val EXTRA_ROUNDING: Double = 0.5

        private const val DEFAULT_MAX_LINE_HEIGHT: Int = -1
    }
}
