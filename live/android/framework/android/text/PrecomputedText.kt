// Translated from frameworks/base/core/java/android/text/PrecomputedText.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2017 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.text

import android.graphics.Paint
import android.graphics.Rect
import android.graphics.text.LineBreakConfig
import android.graphics.text.MeasuredText
import android.text.style.MetricAffectingSpan
import kotlin.reflect.KClass

open class PrecomputedText private constructor(
    text: CharSequence,
    private val mStart: Int,
    private val mEnd: Int,
    private val mParams: Params,
    private val mParagraphInfo: Array<ParagraphInfo>,
) : Spannable {
    class Params(
        paint: TextPaint,
        lineBreakConfig: LineBreakConfig,
        textDir: TextDirectionHeuristic,
        strategy: Int,
        frequency: Int,
    ) {
        val textPaint = paint
        val textDirection = textDir
        val breakStrategy = strategy
        val hyphenationFrequency = frequency
        val lineBreakConfig = lineBreakConfig

        open class Builder(private val mPaint: TextPaint) {
            private var mTextDir = TextDirectionHeuristics.FIRSTSTRONG_LTR
            private var mBreakStrategy = Layout.BREAK_STRATEGY_HIGH_QUALITY
            private var mHyphenationFrequency = Layout.HYPHENATION_FREQUENCY_NORMAL
            private var mLineBreakConfig = LineBreakConfig.NONE

            constructor(params: Params) : this(params.textPaint) {
                mTextDir = params.textDirection
                mBreakStrategy = params.breakStrategy
                mHyphenationFrequency = params.hyphenationFrequency
                mLineBreakConfig = params.lineBreakConfig
            }

            open fun setBreakStrategy(strategy: Int): Builder {
                mBreakStrategy = strategy
                return this
            }

            open fun setHyphenationFrequency(frequency: Int): Builder {
                mHyphenationFrequency = frequency
                return this
            }

            open fun setTextDirection(textDir: TextDirectionHeuristic): Builder {
                mTextDir = textDir
                return this
            }

            open fun setLineBreakConfig(lineBreakConfig: LineBreakConfig): Builder {
                mLineBreakConfig = lineBreakConfig
                return this
            }

            open fun build(): Params = Params(mPaint, mLineBreakConfig, mTextDir, mBreakStrategy, mHyphenationFrequency)
        }

        fun checkResultUsable(
            paint: TextPaint, textDir: TextDirectionHeuristic, strategy: Int, frequency: Int, lbConfig: LineBreakConfig,
        ): Int {
            if (breakStrategy == strategy && hyphenationFrequency == frequency &&
                lineBreakConfig == lbConfig && textPaint.equalsForTextMeasurement(paint)) {
                return if (textDirection === textDir) USABLE else NEED_RECOMPUTE
            }
            return UNUSABLE
        }

        override fun equals(other: Any?): Boolean {
            if (other === this) return true
            if (other !is Params) return false
            return checkResultUsable(
                other.textPaint, other.textDirection, other.breakStrategy, other.hyphenationFrequency, other.lineBreakConfig,
            ) == USABLE
        }

        override fun hashCode(): Int = arrayOf(
            textPaint.textSize, textPaint.textScaleX, textPaint.textSkewX, textPaint.letterSpacing,
            textPaint.wordSpacing, textPaint.flags, textPaint.textLocales, textPaint.typeface,
            textPaint.fontVariationSettings, textPaint.isElegantTextHeight, textDirection,
            breakStrategy, hyphenationFrequency, LineBreakConfig.getResolvedLineBreakStyle(lineBreakConfig),
            LineBreakConfig.getResolvedLineBreakWordStyle(lineBreakConfig),
        ).contentHashCode()

        override fun toString(): String =
            "{textSize=${textPaint.textSize}, textScaleX=${textPaint.textScaleX}, textSkewX=${textPaint.textSkewX}" +
                ", letterSpacing=${textPaint.letterSpacing}, textLocale=${textPaint.textLocales}" +
                ", typeface=${textPaint.typeface}, variationSettings=${textPaint.fontVariationSettings}" +
                ", elegantTextHeight=${textPaint.isElegantTextHeight}, textDir=$textDirection" +
                ", breakStrategy=$breakStrategy, hyphenationFrequency=$hyphenationFrequency" +
                ", lineBreakStyle=${LineBreakConfig.getResolvedLineBreakStyle(lineBreakConfig)}" +
                ", lineBreakWordStyle=${LineBreakConfig.getResolvedLineBreakWordStyle(lineBreakConfig)}}"

        companion object {
            const val UNUSABLE = 0
            const val NEED_RECOMPUTE = 1
            const val USABLE = 2
        }
    }

    open class ParagraphInfo(paraEnd: Int, val measured: MeasuredParagraph) {
        val paragraphEnd = paraEnd
    }

    private val mText = SpannableString(text, true)
    open val text: CharSequence get() = mText
    open val start: Int get() = mStart
    open val end: Int get() = mEnd
    open val params: Params get() = mParams
    open val paragraphCount: Int get() = mParagraphInfo.size

    open fun getParagraphStart(paraIndex: Int): Int {
        require(paraIndex in 0..paragraphCount) { "Invalid paraIndex $paraIndex" }
        return if (paraIndex == 0) mStart else getParagraphEnd(paraIndex - 1)
    }

    open fun getParagraphEnd(paraIndex: Int): Int {
        require(paraIndex in 0..paragraphCount) { "Invalid paraIndex $paraIndex" }
        return mParagraphInfo[paraIndex].paragraphEnd
    }

    open fun getMeasuredParagraph(paraIndex: Int): MeasuredParagraph = mParagraphInfo[paraIndex].measured
    open val paragraphInfo: Array<ParagraphInfo> get() = mParagraphInfo

    open fun checkResultUsable(
        start: Int, end: Int, textDir: TextDirectionHeuristic, paint: TextPaint,
        strategy: Int, frequency: Int, lbConfig: LineBreakConfig,
    ): Int = if (mStart != start || mEnd != end) Params.UNUSABLE else
        mParams.checkResultUsable(paint, textDir, strategy, frequency, lbConfig)

    open fun findParaIndex(pos: Int): Int {
        for (i in mParagraphInfo.indices) {
            if (pos < mParagraphInfo[i].paragraphEnd) return i
        }
        throw IndexOutOfBoundsException("pos must be less than ${mParagraphInfo.last().paragraphEnd}, gave $pos")
    }

    open fun getWidth(start: Int, end: Int): Float {
        checkRange(start, end)
        if (start == end) return 0f
        val paraIndex = findParaIndex(start)
        val paraStart = getParagraphStart(paraIndex)
        checkParagraph(start, end, paraStart, getParagraphEnd(paraIndex))
        return getMeasuredParagraph(paraIndex).getWidth(start - paraStart, end - paraStart)
    }

    open fun getBounds(start: Int, end: Int, bounds: Rect) {
        checkRange(start, end)
        if (start == end) {
            bounds.set(0, 0, 0, 0)
            return
        }
        val paraIndex = findParaIndex(start)
        val paraStart = getParagraphStart(paraIndex)
        checkParagraph(start, end, paraStart, getParagraphEnd(paraIndex))
        getMeasuredParagraph(paraIndex).getBounds(start - paraStart, end - paraStart, bounds)
    }

    open fun getFontMetricsInt(start: Int, end: Int, outMetrics: Paint.FontMetricsInt) {
        checkRange(start, end)
        if (start == end) {
            mParams.textPaint.getFontMetricsInt(outMetrics)
            return
        }
        val paraIndex = findParaIndex(start)
        val paraStart = getParagraphStart(paraIndex)
        checkParagraph(start, end, paraStart, getParagraphEnd(paraIndex))
        getMeasuredParagraph(paraIndex).getFontMetricsInt(start - paraStart, end - paraStart, outMetrics)
    }

    private fun checkRange(start: Int, end: Int) {
        require(start in 0..mText.length) { "invalid start offset" }
        require(end in 0..mText.length) { "invalid end offset" }
        require(start <= end) { "start offset can not be larger than end offset" }
    }

    private fun checkParagraph(start: Int, end: Int, paraStart: Int, paraEnd: Int) {
        require(start >= paraStart && end <= paraEnd) {
            "Cannot measured across the paragraph:para: ($paraStart, $paraEnd), request: ($start, $end)"
        }
    }

    open fun getCharWidthAt(offset: Int): Float {
        require(offset in 0 until mText.length) { "invalid offset" }
        val paraIndex = findParaIndex(offset)
        return getMeasuredParagraph(paraIndex).getCharWidthAt(offset - getParagraphStart(paraIndex))
    }

    open val memoryUsage: Int
        get() {
            var result = 0
            for (i in 0 until paragraphCount) result += getMeasuredParagraph(i).memoryUsage
            return result
        }

    override fun setSpan(what: Any, start: Int, end: Int, flags: Int) {
        require(what !is MetricAffectingSpan) { "MetricAffectingSpan can not be set to PrecomputedText." }
        mText.setSpan(what, start, end, flags)
    }

    override fun removeSpan(what: Any) {
        require(what !is MetricAffectingSpan) { "MetricAffectingSpan can not be removed from PrecomputedText." }
        mText.removeSpan(what)
    }

    override fun <T : Any> getSpans(start: Int, end: Int, type: KClass<T>): Array<T> = mText.getSpans(start, end, type)
    override fun getSpanStart(tag: Any): Int = mText.getSpanStart(tag)
    override fun getSpanEnd(tag: Any): Int = mText.getSpanEnd(tag)
    override fun getSpanFlags(tag: Any): Int = mText.getSpanFlags(tag)
    override fun nextSpanTransition(start: Int, limit: Int, type: KClass<*>?): Int = mText.nextSpanTransition(start, limit, type)
    override val length: Int get() = mText.length
    override fun get(index: Int): Char = mText.get(index)
    override fun subSequence(start: Int, end: Int): CharSequence = create(mText.subSequence(start, end), mParams)
    override fun toString(): String = mText.toString()

    companion object {
        private const val LINE_FEED = '\n'

        fun create(text: CharSequence, params: Params): PrecomputedText {
            var paraInfo: Array<ParagraphInfo>? = null
            if (text is PrecomputedText) {
                val hintParams = text.params
                when (hintParams.checkResultUsable(
                    params.textPaint, params.textDirection, params.breakStrategy, params.hyphenationFrequency, params.lineBreakConfig,
                )) {
                    Params.USABLE -> return text
                    Params.NEED_RECOMPUTE -> {
                        if (params.breakStrategy == hintParams.breakStrategy &&
                            params.hyphenationFrequency == hintParams.hyphenationFrequency) {
                            paraInfo = createMeasuredParagraphsFromPrecomputedText(text, params, true)
                        }
                    }
                }
            }
            if (paraInfo == null) paraInfo = createMeasuredParagraphs(text, params, 0, text.length, true, true)
            return PrecomputedText(text, 0, text.length, params, paraInfo)
        }

        private fun getHyphenationMode(params: Params): Int {
            val frequency = params.hyphenationFrequency
            val needHyphenation = params.breakStrategy != Layout.BREAK_STRATEGY_SIMPLE &&
                frequency != Layout.HYPHENATION_FREQUENCY_NONE
            return when {
                !needHyphenation -> MeasuredText.Builder.HYPHENATION_MODE_NONE
                frequency == Layout.HYPHENATION_FREQUENCY_FULL_FAST ||
                    frequency == Layout.HYPHENATION_FREQUENCY_NORMAL_FAST -> MeasuredText.Builder.HYPHENATION_MODE_FAST
                else -> MeasuredText.Builder.HYPHENATION_MODE_NORMAL
            }
        }

        private fun createMeasuredParagraphsFromPrecomputedText(
            pct: PrecomputedText, params: Params, computeLayout: Boolean,
        ): Array<ParagraphInfo> {
            val hyphenationMode = getHyphenationMode(params)
            var config = params.lineBreakConfig
            if (config.lineBreakWordStyle == LineBreakConfig.LINE_BREAK_WORD_STYLE_AUTO && pct.paragraphCount != 1) {
                config = LineBreakConfig.Builder().merge(config)
                    .setLineBreakWordStyle(LineBreakConfig.LINE_BREAK_WORD_STYLE_NONE).build()
            }
            val result = ArrayList<ParagraphInfo>()
            for (i in 0 until pct.paragraphCount) {
                val paraStart = pct.getParagraphStart(i)
                val paraEnd = pct.getParagraphEnd(i)
                result.add(ParagraphInfo(paraEnd, MeasuredParagraph.buildForStaticLayout(
                    params.textPaint, config, pct, paraStart, paraEnd, params.textDirection,
                    hyphenationMode, computeLayout, true, pct.getMeasuredParagraph(i), null,
                )))
            }
            return result.toTypedArray()
        }

        fun createMeasuredParagraphs(
            text: CharSequence, params: Params, start: Int, end: Int, computeLayout: Boolean, computeBounds: Boolean,
        ): Array<ParagraphInfo> {
            val result = ArrayList<ParagraphInfo>()
            val hyphenationMode = getHyphenationMode(params)
            var config: LineBreakConfig? = null
            var paraStart = start
            while (paraStart < end) {
                val newline = TextUtils.indexOf(text, LINE_FEED, paraStart, end)
                val paraEnd = if (newline < 0) end else newline + 1
                if (config == null) {
                    config = params.lineBreakConfig
                    if (config.lineBreakWordStyle == LineBreakConfig.LINE_BREAK_WORD_STYLE_AUTO &&
                        !(paraStart == start && paraEnd == end)) {
                        // Resolve AUTO to NONE for text with multiple paragraphs.
                        config = LineBreakConfig.Builder().merge(config)
                            .setLineBreakWordStyle(LineBreakConfig.LINE_BREAK_WORD_STYLE_NONE).build()
                    }
                }
                result.add(ParagraphInfo(paraEnd, MeasuredParagraph.buildForStaticLayout(
                    params.textPaint, config, text, paraStart, paraEnd, params.textDirection,
                    hyphenationMode, computeLayout, computeBounds, null, null,
                )))
                paraStart = paraEnd
            }
            return result.toTypedArray()
        }
    }
}
