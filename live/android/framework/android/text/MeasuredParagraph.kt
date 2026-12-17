// Translated from frameworks/base/core/java/android/text/MeasuredParagraph.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2010 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.text

import android.graphics.Paint
import android.graphics.Rect
import android.graphics.text.LineBreakConfig
import android.graphics.text.MeasuredText
import android.text.AutoGrowArray.ByteArray
import android.text.AutoGrowArray.FloatArray
import android.text.AutoGrowArray.IntArray
import android.text.Layout.Directions
import android.text.style.LineBreakConfigSpan
import android.text.style.MetricAffectingSpan
import android.text.style.ReplacementSpan
import android.util.Pools.SynchronizedPool
import java.lang.Character
import org.jetbrains.skia.icu.CharDirection

open class MeasuredParagraph private constructor() {
    private var mSpanned: Spanned? = null
    private var mTextStart = 0
    private var mTextLength = 0
    private var mCopiedBuffer: CharArray? = null
    private var mParaDir = Layout.DIR_LEFT_TO_RIGHT
    private var mLtrWithoutBidi = false

    // Empty for paragraphs that take the LTR fast path.
    private val mLevels = ByteArray()
    private var mWholeWidth = 0f
    private val mWidths = FloatArray()
    private val mSpanEndCache = IntArray(4)
    private val mFontMetrics = IntArray(4 * 4)
    private var mMeasuredText: MeasuredText? = null
    private val mCachedPaint = TextPaint()
    private var mCachedFm: Paint.FontMetricsInt? = null
    private val mLineBreakConfigBuilder = LineBreakConfig.Builder()

    open val textLength: Int
        get() = mTextLength

    open val chars: CharArray
        get() = checkNotNull(mCopiedBuffer)

    open val paragraphDir: Int
        get() = mParaDir

    open val wholeWidth: Float
        get() = mWholeWidth

    open val widths: FloatArray
        get() = mWidths

    open val spanEndCache: IntArray
        get() = mSpanEndCache

    open val fontMetrics: IntArray
        get() = mFontMetrics

    open val measuredText: MeasuredText
        get() = checkNotNull(mMeasuredText)

    open val memoryUsage: Int
        get() = measuredText.memoryUsage

    interface StyleRunCallback {
        fun onAppendStyleRun(
            paint: Paint,
            lineBreakConfig: LineBreakConfig?,
            length: Int,
            isRtl: Boolean,
        )

        fun onAppendReplacementRun(paint: Paint, length: Int, width: Float)
    }

    // Divergence: Skiko exposes paragraph embedding levels but no ICU createLineBidi.
    // Apply ICU's line trailing-whitespace rule to the existing levels and reorder the runs.
    open fun getDirections(start: Int, end: Int): Directions {
        if (mLtrWithoutBidi) return Layout.DIRS_ALL_LEFT_TO_RIGHT
        val baseLevel = if (mParaDir == Layout.DIR_LEFT_TO_RIGHT) 0 else 1
        if (start == end) return allDirections(baseLevel)
        require(start >= 0 && start < end && end <= mTextLength)

        val chars = chars
        var trailing = end
        if (
            CharDirection.of(Character.codePointBefore(chars, end)) != CharDirection.BLOCK_SEPARATOR
        ) {
            while (trailing > start) {
                val cp = Character.codePointBefore(chars, trailing, start)
                if (!isBidiWhitespace(CharDirection.of(cp))) break
                trailing -= Character.charCount(cp)
            }
        }

        val runStarts = mutableListOf(0)
        val runLevels = mutableListOf<Int>()
        var level = if (start < trailing) mLevels[start].toInt() else baseLevel
        runLevels.add(level)
        for (i in start + 1 until end) {
            val nextLevel = if (i < trailing) mLevels[i].toInt() else baseLevel
            if (nextLevel != level) {
                runStarts.add(i - start)
                runLevels.add(nextLevel)
                level = nextLevel
            }
        }
        if (runLevels.all { (it and 1) == (level and 1) }) return allDirections(level and 1)

        // ICU reorderVisual applies L2 to the levels of the logical runs.
        val count = runLevels.size
        val visualOrder = kotlin.IntArray(count) { it }
        val minOddLevel = runLevels.min() or 1
        for (threshold in runLevels.max() downTo minOddLevel) {
            var i = 0
            while (i < count) {
                if (runLevels[i] < threshold) {
                    i++
                    continue
                }
                val first = i++
                while (i < count && runLevels[i] >= threshold) i++
                visualOrder.reverse(first, i)
            }
        }

        val dirs = kotlin.IntArray(count * 2)
        for (i in 0 until count) {
            // Android draws RTL paragraphs from the right.
            val vIndex = visualOrder[if (baseLevel == 0) i else count - i - 1]
            val runStart = runStarts[vIndex]
            val runEnd = if (vIndex + 1 == count) end - start else runStarts[vIndex + 1]
            dirs[i * 2] = runStart
            dirs[i * 2 + 1] = (runLevels[vIndex] shl Layout.RUN_LEVEL_SHIFT) or (runEnd - runStart)
        }
        return Directions(dirs)
    }

    private fun resetAndAnalyzeBidi(
        text: CharSequence,
        start: Int,
        end: Int,
        textDir: TextDirectionHeuristic,
    ) {
        reset()
        val spanned = text as? Spanned
        mSpanned = spanned
        mTextStart = start
        mTextLength = end - start

        val buffer = mCopiedBuffer?.takeIf { it.size == mTextLength } ?: CharArray(mTextLength)
        mCopiedBuffer = buffer
        TextUtils.getChars(text, start, end, buffer, 0)

        // Replace characters associated with ReplacementSpan with U+FFFC.
        if (spanned != null) {
            val spans = spanned.getSpans(start, end, ReplacementSpan::class)
            for (span in spans) {
                val startInPara = maxOf(0, spanned.getSpanStart(span) - start)
                val endInPara = minOf(mTextLength, spanned.getSpanEnd(span) - start)
                buffer.fill(OBJECT_REPLACEMENT_CHARACTER, startInPara, endInPara)
            }
        }

        if (
            (textDir === TextDirectionHeuristics.LTR ||
                textDir === TextDirectionHeuristics.FIRSTSTRONG_LTR ||
                textDir === TextDirectionHeuristics.ANYRTL_LTR) &&
                TextUtils.doesNotNeedBidi(buffer, 0, mTextLength)
        ) {
            mLevels.clear()
            mParaDir = Layout.DIR_LEFT_TO_RIGHT
            mLtrWithoutBidi = true
            return
        }
        val bidiRequest =
            when {
                textDir === TextDirectionHeuristics.LTR -> Layout.DIR_REQUEST_LTR
                textDir === TextDirectionHeuristics.RTL -> Layout.DIR_REQUEST_RTL
                textDir === TextDirectionHeuristics.FIRSTSTRONG_LTR ->
                    Layout.DIR_REQUEST_DEFAULT_LTR
                textDir === TextDirectionHeuristics.FIRSTSTRONG_RTL ->
                    Layout.DIR_REQUEST_DEFAULT_RTL
                textDir.isRtl(buffer, 0, mTextLength) -> Layout.DIR_REQUEST_RTL
                else -> Layout.DIR_REQUEST_LTR
            }

        // Historically MeasuredParagraph considered the requested range a single paragraph.
        // Replace embedded paragraph separators if ICU would analyze multiple paragraphs.
        if (AndroidBidi.paragraphLimit(buffer, 0) < buffer.size) {
            for (i in buffer.indices) {
                if (
                    !Character.isSurrogate(buffer[i]) &&
                        CharDirection.of(buffer[i].code) == CharDirection.BLOCK_SEPARATOR
                ) {
                    buffer[i] = OBJECT_REPLACEMENT_CHARACTER
                }
            }
        }
        mLevels.resize(mTextLength)
        mParaDir = AndroidBidi.bidi(bidiRequest, buffer, mLevels.rawArray)
        mLtrWithoutBidi = false
    }

    open fun recycle() {
        release()
        sPool.release(this)
    }

    open fun release() {
        reset()
        mLevels.clearWithReleasingLargeArray()
        mWidths.clearWithReleasingLargeArray()
        mFontMetrics.clearWithReleasingLargeArray()
        mSpanEndCache.clearWithReleasingLargeArray()
    }

    private fun reset() {
        mSpanned = null
        mCopiedBuffer = null
        mWholeWidth = 0f
        mLevels.clear()
        mWidths.clear()
        mFontMetrics.clear()
        mSpanEndCache.clear()
        mMeasuredText = null
        mParaDir = Layout.DIR_LEFT_TO_RIGHT
        mLtrWithoutBidi = false
    }

    open fun getWidth(start: Int, end: Int): Float {
        val measuredText = mMeasuredText
        if (measuredText == null) {
            // We have result in Java.
            val widths = mWidths.rawArray
            var r: Float = 0.0f
            for (i in start until end) {
                r += widths[i]
            }
            return r
        } else {
            // We have result in native.
            return measuredText.getWidth(start, end)
        }
    }

    open fun getBounds(start: Int, end: Int, bounds: Rect) {
        measuredText.getBounds(start, end, bounds)
    }

    open fun getFontMetricsInt(start: Int, end: Int, fmi: Paint.FontMetricsInt) {
        measuredText.getFontMetricsInt(start, end, fmi)
    }

    open fun getCharWidthAt(offset: Int): Float {
        return measuredText.getCharWidthAt(offset)
    }

    private fun applyReplacementRun(
        replacement: ReplacementSpan,
        start: Int,
        end: Int,
        paint: TextPaint,
        builder: MeasuredText.Builder?,
        testCallback: StyleRunCallback?,
    ) {
        // Use original text. Shouldn't matter.
        // TODO: passing uninitizlied FontMetrics to developers. Do we need to keep this for
        //       backward compatibility? or Should we initialize them for getFontMetricsInt?
        val width: Float =
            replacement
                .getSize(
                    paint,
                    checkNotNull(mSpanned),
                    start + mTextStart,
                    end + mTextStart,
                    mCachedFm,
                )
                .toFloat()
        if (builder == null) {
            // Assigns all width to the first character. This is the same behavior as minikin.
            mWidths.set(start, width)
            if (end > start + 1) {
                mWidths.rawArray.fill(0.0f, start + 1, end)
            }
            mWholeWidth += width
        } else {
            builder.appendReplacementRun(paint, end - start, width)
        }
        if (testCallback != null) {
            testCallback.onAppendReplacementRun(paint, end - start, width)
        }
    }

    private fun applyStyleRun(
        start: Int,
        end: Int,
        paint: TextPaint,
        config: LineBreakConfig?,
        builder: MeasuredText.Builder?,
        testCallback: StyleRunCallback?,
    ) {

        if (mLtrWithoutBidi) {
            // If the whole text is LTR direction, just apply whole region.
            if (builder == null) {
                // For the compatibility reasons, the letter spacing should not be dropped at the
                // left and right edge.
                val oldFlag = paint.flags
                paint.flags =
                    paint.flags or Paint.TEXT_RUN_FLAG_LEFT_EDGE or Paint.TEXT_RUN_FLAG_RIGHT_EDGE
                try {
                    mWholeWidth +=
                        paint.getTextRunAdvances(
                            chars,
                            start,
                            end - start,
                            start,
                            end - start,
                            false /* isRtl */,
                            mWidths.rawArray,
                            start,
                        )
                } finally {
                    paint.flags = oldFlag
                }
            } else {
                builder.appendStyleRun(paint, config, end - start, false /* isRtl */)
            }
            if (testCallback != null) {
                testCallback.onAppendStyleRun(paint, config, end - start, false)
            }
        } else {
            // If there is multiple bidi levels, split into individual bidi level and apply style.
            var level = mLevels[start]
            // Note that the empty text or empty range won't reach this method.
            // Safe to search from start + 1.
            var levelStart = start
            var levelEnd = start + 1
            while (true) {
                if (levelEnd == end || mLevels[levelEnd] != level) { // transition point
                    val isRtl = (level.toInt() and 0x1) != 0
                    if (builder == null) {
                        val levelLength = levelEnd - levelStart
                        val oldFlag = paint.flags
                        paint.flags =
                            paint.flags or
                                Paint.TEXT_RUN_FLAG_LEFT_EDGE or
                                Paint.TEXT_RUN_FLAG_RIGHT_EDGE
                        try {
                            mWholeWidth +=
                                paint.getTextRunAdvances(
                                    chars,
                                    levelStart,
                                    levelLength,
                                    levelStart,
                                    levelLength,
                                    isRtl,
                                    mWidths.rawArray,
                                    levelStart,
                                )
                        } finally {
                            paint.flags = oldFlag
                        }
                    } else {
                        builder.appendStyleRun(paint, config, levelEnd - levelStart, isRtl)
                    }
                    if (testCallback != null) {
                        testCallback.onAppendStyleRun(paint, config, levelEnd - levelStart, isRtl)
                    }
                    if (levelEnd == end) {
                        break
                    }
                    levelStart = levelEnd
                    level = mLevels[levelEnd]
                }
                ++levelEnd
            }
        }
    }

    private fun applyMetricsAffectingSpan(
        paint: TextPaint,
        lineBreakConfig: LineBreakConfig?,
        spans: Array<MetricAffectingSpan>?,
        lbcSpans: Array<LineBreakConfigSpan>?,
        start: Int,
        end: Int,
        builder: MeasuredText.Builder?,
        testCallback: StyleRunCallback?,
    ) {
        var lineBreakConfig = lineBreakConfig
        mCachedPaint.set(paint)
        // XXX paint should not have a baseline shift, but...
        mCachedPaint.baselineShift = 0

        val needFontMetrics = builder != null

        if (needFontMetrics && mCachedFm == null) {
            mCachedFm = Paint.FontMetricsInt()
        }

        var replacement: ReplacementSpan? = null
        if (spans != null) {
            for (i in 0 until spans.size) {
                val span = spans[i]
                if (span is ReplacementSpan) {
                    // The last ReplacementSpan is effective for backward compatibility reasons.
                    replacement = span
                } else {
                    // TODO: No need to call updateMeasureState for ReplacementSpan as well?
                    span.updateMeasureState(mCachedPaint)
                }
            }
        }

        if (lbcSpans != null) {
            mLineBreakConfigBuilder.reset(lineBreakConfig)
            for (lbcSpan in lbcSpans) {
                mLineBreakConfigBuilder.merge(lbcSpan.lineBreakConfig)
            }
            lineBreakConfig = mLineBreakConfigBuilder.build()
        }

        val startInCopiedBuffer = start - mTextStart
        val endInCopiedBuffer = end - mTextStart

        val fm = mCachedFm
        if (builder != null && fm != null) {
            mCachedPaint.getFontMetricsInt(fm)
        }

        if (replacement != null) {
            applyReplacementRun(
                replacement,
                startInCopiedBuffer,
                endInCopiedBuffer,
                mCachedPaint,
                builder,
                testCallback,
            )
        } else {
            applyStyleRun(
                startInCopiedBuffer,
                endInCopiedBuffer,
                mCachedPaint,
                lineBreakConfig,
                builder,
                testCallback,
            )
        }

        if (needFontMetrics && fm != null) {
            if (mCachedPaint.baselineShift < 0) {
                fm.ascent += mCachedPaint.baselineShift
                fm.top += mCachedPaint.baselineShift
            } else {
                fm.descent += mCachedPaint.baselineShift
                fm.bottom += mCachedPaint.baselineShift
            }

            mFontMetrics.append(fm.top)
            mFontMetrics.append(fm.bottom)
            mFontMetrics.append(fm.ascent)
            mFontMetrics.append(fm.descent)
        }
    }

    open fun breakText(limit: Int, forwards: Boolean, width: Float): Int {
        var width = width
        val w = mWidths.rawArray
        if (forwards) {
            var i = 0
            while (i < limit) {
                width -= w[i]
                if (width < 0.0f) break
                i++
            }
            while (i > 0 && chars[i - 1] == ' ') i--
            return i
        } else {
            var i = limit - 1
            while (i >= 0) {
                width -= w[i]
                if (width < 0.0f) break
                i--
            }
            while (i < limit - 1 && (chars[i + 1] == ' ' || w[i + 1] == 0.0f)) {
                i++
            }
            return limit - i - 1
        }
    }

    open fun measure(start: Int, limit: Int): Float {
        var width: Float = 0.0f
        val w = mWidths.rawArray
        for (i in start until limit) {
            width += w[i]
        }
        return width
    }

    companion object {
        private const val OBJECT_REPLACEMENT_CHARACTER = '\ufffc'
        private val sPool = SynchronizedPool<MeasuredParagraph>(1)

        private fun allDirections(level: Int): Directions =
            if (level == 0) Layout.DIRS_ALL_LEFT_TO_RIGHT else Layout.DIRS_ALL_RIGHT_TO_LEFT

        private fun isBidiWhitespace(direction: Int): Boolean =
            when (direction) {
                CharDirection.BLOCK_SEPARATOR,
                CharDirection.SEGMENT_SEPARATOR,
                CharDirection.WHITE_SPACE_NEUTRAL,
                CharDirection.BOUNDARY_NEUTRAL,
                CharDirection.LEFT_TO_RIGHT_EMBEDDING,
                CharDirection.RIGHT_TO_LEFT_EMBEDDING,
                CharDirection.LEFT_TO_RIGHT_OVERRIDE,
                CharDirection.RIGHT_TO_LEFT_OVERRIDE,
                CharDirection.POP_DIRECTIONAL_FORMAT,
                CharDirection.FIRST_STRONG_ISOLATE,
                CharDirection.LEFT_TO_RIGHT_ISOLATE,
                CharDirection.RIGHT_TO_LEFT_ISOLATE,
                CharDirection.POP_DIRECTIONAL_ISOLATE -> true
                else -> false
            }

        private fun obtain(): MeasuredParagraph { // Use build static functions instead.
            val mt = sPool.acquire()
            return if (mt != null) mt else MeasuredParagraph()
        }

        fun buildForBidi(
            text: CharSequence,
            start: Int,
            end: Int,
            textDir: TextDirectionHeuristic,
            recycle: MeasuredParagraph?,
        ): MeasuredParagraph {
            val mt = if (recycle == null) obtain() else recycle
            mt.resetAndAnalyzeBidi(text, start, end, textDir)
            return mt
        }

        fun buildForMeasurement(
            paint: TextPaint,
            text: CharSequence,
            start: Int,
            end: Int,
            textDir: TextDirectionHeuristic,
            recycle: MeasuredParagraph?,
        ): MeasuredParagraph {
            val mt = if (recycle == null) obtain() else recycle
            mt.resetAndAnalyzeBidi(text, start, end, textDir)

            mt.mWidths.resize(mt.mTextLength)
            if (mt.mTextLength == 0) {
                return mt
            }

            val spanned = mt.mSpanned
            if (spanned == null) {
                // No style change by MetricsAffectingSpan. Just measure all text.
                mt.applyMetricsAffectingSpan(
                    paint,
                    null /* lineBreakConfig */,
                    null /* spans */,
                    null /* lbcSpans */,
                    start,
                    end,
                    null /* native builder ptr */,
                    null,
                )
            } else {
                // There may be a MetricsAffectingSpan. Split into span transitions and apply
                // styles.
                var spanStart = start
                while (spanStart < end) {
                    val maSpanEnd =
                        spanned.nextSpanTransition(
                            spanStart,
                            end,
                            MetricAffectingSpan::class,
                        )
                    val lbcSpanEnd =
                        spanned.nextSpanTransition(
                            spanStart,
                            end,
                            LineBreakConfigSpan::class,
                        )
                    val spanEnd = minOf(maSpanEnd, lbcSpanEnd)
                    var spans =
                        spanned.getSpans(
                            spanStart,
                            spanEnd,
                            MetricAffectingSpan::class,
                        )
                    var lbcSpans =
                        spanned.getSpans(
                            spanStart,
                            spanEnd,
                            LineBreakConfigSpan::class,
                        )
                    spans = TextUtils.removeEmptySpans(spans, spanned, MetricAffectingSpan::class)
                    lbcSpans =
                        TextUtils.removeEmptySpans(
                            lbcSpans,
                            spanned,
                            LineBreakConfigSpan::class,
                        )
                    mt.applyMetricsAffectingSpan(
                        paint,
                        null /* line break config */,
                        spans,
                        lbcSpans,
                        spanStart,
                        spanEnd,
                        null /* native builder ptr */,
                        null,
                    )
                    spanStart = spanEnd
                }
            }
            return mt
        }

        fun buildForStaticLayout(
            paint: TextPaint,
            lineBreakConfig: LineBreakConfig?,
            text: CharSequence,
            start: Int,
            end: Int,
            textDir: TextDirectionHeuristic,
            hyphenationMode: Int,
            computeLayout: Boolean,
            computeBounds: Boolean,
            hint: MeasuredParagraph?,
            recycle: MeasuredParagraph?,
        ): MeasuredParagraph {
            return buildForStaticLayoutInternal(
                paint,
                lineBreakConfig,
                text,
                start,
                end,
                textDir,
                hyphenationMode,
                computeLayout,
                computeBounds,
                hint,
                recycle,
                null,
            )
        }

        fun buildForStaticLayoutTest(
            paint: TextPaint,
            lineBreakConfig: LineBreakConfig?,
            text: CharSequence,
            start: Int,
            end: Int,
            textDir: TextDirectionHeuristic,
            hyphenationMode: Int,
            computeLayout: Boolean,
            testCallback: StyleRunCallback?,
        ): MeasuredParagraph {
            return buildForStaticLayoutInternal(
                paint,
                lineBreakConfig,
                text,
                start,
                end,
                textDir,
                hyphenationMode,
                computeLayout,
                false,
                null,
                null,
                testCallback,
            )
        }

        private fun buildForStaticLayoutInternal(
            paint: TextPaint,
            lineBreakConfig: LineBreakConfig?,
            text: CharSequence,
            start: Int,
            end: Int,
            textDir: TextDirectionHeuristic,
            hyphenationMode: Int,
            computeLayout: Boolean,
            computeBounds: Boolean,
            hint: MeasuredParagraph?,
            recycle: MeasuredParagraph?,
            testCallback: StyleRunCallback?,
        ): MeasuredParagraph {
            val mt = if (recycle == null) obtain() else recycle
            mt.resetAndAnalyzeBidi(text, start, end, textDir)
            val builder: MeasuredText.Builder
            if (hint == null) {
                builder =
                    MeasuredText.Builder(mt.chars)
                        .setComputeHyphenation(hyphenationMode)
                        .setComputeLayout(computeLayout)
                        .setComputeBounds(computeBounds)
            } else {
                builder = MeasuredText.Builder(hint.measuredText)
            }
            val spanned = mt.mSpanned
            if (mt.mTextLength == 0) {
                // Need to build empty native measured text for StaticLayout.
                // TODO: Stop creating empty measured text for empty lines.
                mt.mMeasuredText = builder.build()
            } else {
                if (spanned == null) {
                    // No style change by MetricsAffectingSpan. Just measure all text.
                    mt.applyMetricsAffectingSpan(
                        paint,
                        lineBreakConfig,
                        null /* spans */,
                        null,
                        start,
                        end,
                        builder,
                        testCallback,
                    )
                    mt.mSpanEndCache.append(end)
                } else {
                    // There may be a MetricsAffectingSpan. Split into span transitions and apply
                    // styles.
                    var spanStart = start
                    while (spanStart < end) {
                        val maSpanEnd =
                            spanned.nextSpanTransition(
                                spanStart,
                                end,
                                MetricAffectingSpan::class,
                            )
                        val lbcSpanEnd =
                            spanned.nextSpanTransition(
                                spanStart,
                                end,
                                LineBreakConfigSpan::class,
                            )
                        val spanEnd = minOf(maSpanEnd, lbcSpanEnd)
                        var spans =
                            spanned.getSpans(
                                spanStart,
                                spanEnd,
                                MetricAffectingSpan::class,
                            )
                        var lbcSpans =
                            spanned.getSpans(
                                spanStart,
                                spanEnd,
                                LineBreakConfigSpan::class,
                            )
                        spans =
                            TextUtils.removeEmptySpans(
                                spans,
                                spanned,
                                MetricAffectingSpan::class,
                            )
                        lbcSpans =
                            TextUtils.removeEmptySpans(
                                lbcSpans,
                                spanned,
                                LineBreakConfigSpan::class,
                            )
                        mt.applyMetricsAffectingSpan(
                            paint,
                            lineBreakConfig,
                            spans,
                            lbcSpans,
                            spanStart,
                            spanEnd,
                            builder,
                            testCallback,
                        )
                        mt.mSpanEndCache.append(spanEnd)
                        spanStart = spanEnd
                    }
                }
                mt.mMeasuredText = builder.build()
            }

            return mt
        }
    }
}
