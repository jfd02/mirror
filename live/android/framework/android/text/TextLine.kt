// Translated from frameworks/base/core/java/android/text/TextLine.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2010 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.text

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Paint.FontMetricsInt
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.text.TextRunShaper
import android.text.Layout.Directions
import android.text.Layout.TabStops
import android.text.style.CharacterStyle
import android.text.style.MetricAffectingSpan
import android.text.style.ReplacementSpan
import kotlin.math.abs
import kotlin.math.sign

open class TextLine {
    private var mPaint: TextPaint? = null
    private var mText: CharSequence? = null
    private var mStart = 0
    private var mLen = 0
    private var mDir = 0
    private var mDirections: Directions? = null
    private var mHasTabs = false
    private var mTabs: TabStops? = null
    private var mChars: CharArray? = null
    private var mCharsValid = false
    private var mSpanned: Spanned? = null
    private var mComputed: PrecomputedText? = null
    private var mTmpRectForMeasure: RectF? = null
    private var mTmpRectForPaintAPI: RectF? = null
    private var mTmpRectForPrecompute: Rect? = null
    private var mRunInfo: Paint.RunInfo? = null

    class LineInfo {
        var clusterCount = 0
    }

    private var mUseFallbackExtent = false
    private var mEllipsisStart = 0
    private var mEllipsisEnd = 0
    private var mAddedWordSpacingInPx = 0f
    private var mAddedLetterSpacingInPx = 0f
    private var mIsJustifying = false
    open val addedWordSpacingInPx: Float get() = mAddedWordSpacingInPx
    open val addedLetterSpacingInPx: Float get() = mAddedLetterSpacingInPx
    open val isJustifying: Boolean get() = mIsJustifying

    private val mWorkPaint = TextPaint()
    private val mActivePaint = TextPaint()
    private val mMetricAffectingSpanSpanSet = SpanSet(MetricAffectingSpan::class)
    private val mCharacterStyleSpanSet = SpanSet(CharacterStyle::class)
    private val mReplacementSpanSpanSet = SpanSet(ReplacementSpan::class)
    private val mDecorationInfo = DecorationInfo()
    private val mDecorations = ArrayList<DecorationInfo>()

    open fun set(
        paint: TextPaint, text: CharSequence, start: Int, limit: Int, dir: Int,
        directions: Directions?, hasTabs: Boolean, tabStops: TabStops?,
        ellipsisStart: Int, ellipsisEnd: Int, useFallbackLineSpacing: Boolean,
    ) {
        mPaint = paint
        mText = text
        mStart = start
        mLen = limit - start
        mDir = dir
        mDirections = directions
        mUseFallbackExtent = useFallbackLineSpacing
        require(directions != null) { "Directions cannot be null" }
        mHasTabs = hasTabs
        mSpanned = null
        var hasReplacement = false
        if (text is Spanned) {
            mSpanned = text
            mReplacementSpanSpanSet.init(text, start, limit)
            hasReplacement = mReplacementSpanSpanSet.numberOfSpans > 0
        }
        mComputed = null
        if (text is PrecomputedText && text.params.textPaint.equalsForTextMeasurement(paint)) {
            mComputed = text
        }

        mCharsValid = hasReplacement
        if (mCharsValid) {
            val chars = mChars?.takeIf { it.size >= mLen } ?: CharArray(mLen).also { mChars = it }
            TextUtils.getChars(text, start, limit, chars, 0)
            // Replace each replacement run with an object marker and zero-width characters.
            var i = start
            while (i < limit) {
                val next = mReplacementSpanSpanSet.getNextTransition(i, limit)
                if (mReplacementSpanSpanSet.hasSpansIntersecting(i, next) &&
                    (i - start >= ellipsisEnd || next - start <= ellipsisStart)) {
                    chars[i - start] = '\ufffc'
                    for (j in i - start + 1 until next - start) chars[j] = '\ufeff'
                }
                i = next
            }
        }
        mTabs = tabStops
        mAddedWordSpacingInPx = 0f
        mIsJustifying = false
        mEllipsisStart = if (ellipsisStart != ellipsisEnd) ellipsisStart else 0
        mEllipsisEnd = if (ellipsisStart != ellipsisEnd) ellipsisEnd else 0
    }

    private fun charAt(i: Int): Char = if (mCharsValid) mChars!![i] else mText!![i + mStart]

    open fun justify(justificationMode: Int, justifyWidth: Float) {
        var end = mLen
        while (end > 0 && isLineEndSpace(mText!![mStart + end - 1])) end--
        if (justificationMode == Layout.JUSTIFICATION_MODE_INTER_WORD) {
            val width = abs(measure(end, false, null, null, null))
            val spaces = countStretchableSpaces(0, end)
            if (spaces == 0) return
            mAddedWordSpacingInPx = (justifyWidth - width) / spaces
            mAddedLetterSpacingInPx = 0f
        } else {
            val lineInfo = LineInfo()
            var width = abs(measure(end, false, null, null, lineInfo))
            var lettersCount = lineInfo.clusterCount
            if (lettersCount < 2) return
            mAddedLetterSpacingInPx = (justifyWidth - width) / (lettersCount - 1)
            if (mAddedLetterSpacingInPx > 0.03) {
                // Letter spacing above 0.03em automatically disables ligatures.
                val paint = mPaint!!
                val oldFontFeatures = paint.fontFeatureSettings
                paint.fontFeatureSettings = "$oldFontFeatures, \"liga\" off, \"cliga\" off"
                width = abs(measure(end, false, null, null, lineInfo))
                lettersCount = lineInfo.clusterCount
                mAddedLetterSpacingInPx = (justifyWidth - width) / (lettersCount - 1)
                paint.fontFeatureSettings = oldFontFeatures
            }
            mAddedWordSpacingInPx = 0f
        }
        mIsJustifying = true
    }

    open fun draw(c: Canvas, x: Float, top: Int, y: Int, bottom: Int) {
        var h = 0f
        val directions = mDirections!!
        val runCount = directions.runCount
        for (runIndex in 0 until runCount) {
            val runStart = directions.getRunStart(runIndex)
            if (runStart > mLen) break
            val runLimit = minOf(runStart + directions.getRunLength(runIndex), mLen)
            val runIsRtl = directions.isRunRtl(runIndex)
            val runFlag = calculateRunFlag(runIndex, runCount, mDir)
            var segStart = runStart
            for (j in (if (mHasTabs) runStart else runLimit)..runLimit) {
                if (j == runLimit || charAt(j) == TAB_CHAR) {
                    h += drawRun(c, segStart, j, runIsRtl, x + h, top, y, bottom,
                        runIndex != runCount - 1 || j != mLen, runFlag)
                    if (j != runLimit) h = mDir * nextTab(h * mDir)
                    segStart = j + 1
                }
            }
        }
    }

    open fun metrics(fmi: FontMetricsInt?, drawBounds: RectF?, returnDrawWidth: Boolean, lineInfo: LineInfo?): Float {
        if (returnDrawWidth) {
            val bounds = drawBounds ?: mTmpRectForMeasure ?: RectF().also { mTmpRectForMeasure = it }
            bounds.setEmpty()
            val w = measure(mLen, false, fmi, bounds, lineInfo)
            val boundsWidth = if (w >= 0) maxOf(bounds.right, w) - minOf(0f, bounds.left)
                else maxOf(bounds.right, 0f) - minOf(w, bounds.left)
            return if (abs(w) > boundsWidth) w else sign(w) * boundsWidth
        }
        return measure(mLen, false, fmi, drawBounds, lineInfo)
    }

    open fun shape(consumer: TextShaper.GlyphsConsumer) {
        var horizontal = 0f
        val directions = mDirections!!
        val runCount = directions.runCount
        for (runIndex in 0 until runCount) {
            val runStart = directions.getRunStart(runIndex)
            if (runStart > mLen) break
            val runLimit = minOf(runStart + directions.getRunLength(runIndex), mLen)
            val runIsRtl = directions.isRunRtl(runIndex)
            val runFlag = calculateRunFlag(runIndex, runCount, mDir)
            var segStart = runStart
            for (j in (if (mHasTabs) runStart else runLimit)..runLimit) {
                if (j == runLimit || charAt(j) == TAB_CHAR) {
                    horizontal += shapeRun(consumer, segStart, j, runIsRtl, horizontal,
                        runIndex != runCount - 1 || j != mLen, runFlag)
                    if (j != runLimit) horizontal = mDir * nextTab(horizontal * mDir)
                    segStart = j + 1
                }
            }
        }
    }

    open fun measure(offset: Int, trailing: Boolean, fmi: FontMetricsInt?, drawBounds: RectF?, lineInfo: LineInfo?): Float {
        if (offset > mLen) throw IndexOutOfBoundsException("offset($offset) should be less than line limit($mLen)")
        lineInfo?.clusterCount = 0
        val target = if (trailing) offset - 1 else offset
        if (target < 0) return 0f

        var h = 0f
        val directions = mDirections!!
        val runCount = directions.runCount
        for (runIndex in 0 until runCount) {
            val runStart = directions.getRunStart(runIndex)
            if (runStart > mLen) break
            val runLimit = minOf(runStart + directions.getRunLength(runIndex), mLen)
            val runIsRtl = directions.isRunRtl(runIndex)
            val runFlag = calculateRunFlag(runIndex, runCount, mDir)
            var segStart = runStart
            for (j in (if (mHasTabs) runStart else runLimit)..runLimit) {
                if (j == runLimit || charAt(j) == TAB_CHAR) {
                    val targetIsInThisSegment = target in segStart until j
                    val sameDirection = (mDir == Layout.DIR_RIGHT_TO_LEFT) == runIsRtl
                    if (targetIsInThisSegment && sameDirection) {
                        return h + measureRun(segStart, offset, j, runIsRtl, fmi, drawBounds, null, 0, h, lineInfo, runFlag)
                    }
                    val segmentWidth = measureRun(segStart, j, j, runIsRtl, fmi, drawBounds, null, 0, h, lineInfo, runFlag)
                    h += if (sameDirection) segmentWidth else -segmentWidth
                    if (targetIsInThisSegment) {
                        return h + measureRun(segStart, offset, j, runIsRtl, null, null, null, 0, h, lineInfo, runFlag)
                    }
                    if (j != runLimit) {
                        if (offset == j) return h
                        h = mDir * nextTab(h * mDir)
                        if (target == j) return h
                    }
                    segStart = j + 1
                }
            }
        }
        return h
    }

    open fun measureAllBounds(bounds: FloatArray, advances: FloatArray?) {
        if (bounds.size < 2 * mLen) throw IndexOutOfBoundsException(
            "bounds doesn't have enough space to receive the result, needed: ${2 * mLen} had: ${bounds.size}",
        )
        val runAdvances = advances ?: FloatArray(mLen)
        if (runAdvances.size < mLen) throw IndexOutOfBoundsException(
            "advance doesn't have enough space to receive the result, needed: $mLen had: ${runAdvances.size}",
        )
        var h = 0f
        val directions = mDirections!!
        val runCount = directions.runCount
        for (runIndex in 0 until runCount) {
            val runStart = directions.getRunStart(runIndex)
            if (runStart > mLen) break
            val runLimit = minOf(runStart + directions.getRunLength(runIndex), mLen)
            val runIsRtl = directions.isRunRtl(runIndex)
            val runFlag = calculateRunFlag(runIndex, runCount, mDir)
            var segStart = runStart
            for (j in (if (mHasTabs) runStart else runLimit)..runLimit) {
                if (j == runLimit || charAt(j) == TAB_CHAR) {
                    val sameDirection = (mDir == Layout.DIR_RIGHT_TO_LEFT) == runIsRtl
                    val segmentWidth = measureRun(segStart, j, j, runIsRtl, null, null, runAdvances, segStart, 0f, null, runFlag)
                    val oldh = h
                    h += if (sameDirection) segmentWidth else -segmentWidth
                    var currh = if (sameDirection) oldh else h
                    for (offset in segStart until minOf(j, mLen)) {
                        if (runIsRtl) {
                            bounds[2 * offset + 1] = currh
                            currh -= runAdvances[offset]
                            bounds[2 * offset] = currh
                        } else {
                            bounds[2 * offset] = currh
                            currh += runAdvances[offset]
                            bounds[2 * offset + 1] = currh
                        }
                    }
                    if (j != runLimit) {
                        val next = mDir * nextTab(h * mDir)
                        val left = if (runIsRtl) next else h
                        val right = if (runIsRtl) h else next
                        h = next
                        bounds[2 * j] = left
                        bounds[2 * j + 1] = right
                        runAdvances[j] = right - left
                    }
                    segStart = j + 1
                }
            }
        }
    }

    open fun measureAllOffsets(trailing: BooleanArray, fmi: FontMetricsInt?): FloatArray {
        val measurement = FloatArray(mLen + 1)
        var horizontal = 0f
        val directions = mDirections!!
        val runCount = directions.runCount
        for (runIndex in 0 until runCount) {
            val runStart = directions.getRunStart(runIndex)
            if (runStart > mLen) break
            val runLimit = minOf(runStart + directions.getRunLength(runIndex), mLen)
            val runIsRtl = directions.isRunRtl(runIndex)
            val runFlag = calculateRunFlag(runIndex, runCount, mDir)
            var segStart = runStart
            for (j in (if (mHasTabs) runStart else runLimit)..runLimit) {
                if (j == runLimit || charAt(j) == TAB_CHAR) {
                    val oldHorizontal = horizontal
                    val sameDirection = (mDir == Layout.DIR_RIGHT_TO_LEFT) == runIsRtl
                    // measureRun reuses measurement for character advances. Preserve the previous
                    // run's result when the first offset uses its trailing edge.
                    val previousSegEndHorizontal = measurement[segStart]
                    val width = measureRun(segStart, j, j, runIsRtl, fmi, null, measurement, segStart, 0f, null, runFlag)
                    horizontal += if (sameDirection) width else -width
                    var currHorizontal = if (sameDirection) oldHorizontal else horizontal
                    val segLimit = minOf(j, mLen)
                    for (offset in segStart..segLimit) {
                        val advance = if (offset == segLimit) 0f else if (runIsRtl) -measurement[offset] else measurement[offset]
                        if (offset == segStart && trailing[offset]) {
                            measurement[offset] = previousSegEndHorizontal
                        } else if (offset != segLimit || trailing[offset]) {
                            measurement[offset] = currHorizontal
                        }
                        currHorizontal += advance
                    }
                    if (j != runLimit) {
                        if (!trailing[j]) measurement[j] = horizontal
                        horizontal = mDir * nextTab(horizontal * mDir)
                        if (trailing[j + 1]) measurement[j + 1] = horizontal
                    }
                    segStart = j + 1
                }
            }
        }
        if (!trailing[mLen]) measurement[mLen] = horizontal
        return measurement
    }

    private fun drawRun(
        c: Canvas, start: Int, limit: Int, runIsRtl: Boolean, x: Float, top: Int, y: Int, bottom: Int,
        needWidth: Boolean, runFlag: Int,
    ): Float {
        if ((mDir == Layout.DIR_LEFT_TO_RIGHT) == runIsRtl) {
            val w = -measureRun(start, limit, limit, runIsRtl, null, null, null, 0, 0f, null, runFlag)
            handleRun(start, limit, limit, runIsRtl, c, null, x + w, top, y, bottom, null, null, false, null, 0, null, runFlag)
            return w
        }
        return handleRun(start, limit, limit, runIsRtl, c, null, x, top, y, bottom, null, null, needWidth, null, 0, null, runFlag)
    }

    private fun measureRun(
        start: Int, offset: Int, limit: Int, runIsRtl: Boolean, fmi: FontMetricsInt?, drawBounds: RectF?,
        advances: FloatArray?, advancesIndex: Int, x: Float, lineInfo: LineInfo?, runFlag: Int,
    ): Float {
        if (drawBounds != null && (mDir == Layout.DIR_LEFT_TO_RIGHT) == runIsRtl) {
            val w = -measureRun(start, offset, limit, runIsRtl, null, null, null, 0, 0f, null, runFlag)
            return handleRun(start, offset, limit, runIsRtl, null, null, x + w, 0, 0, 0, fmi,
                drawBounds, true, advances, advancesIndex, lineInfo, runFlag)
        }
        return handleRun(start, offset, limit, runIsRtl, null, null, x, 0, 0, 0, fmi, drawBounds,
            true, advances, advancesIndex, lineInfo, runFlag)
    }

    private fun shapeRun(
        consumer: TextShaper.GlyphsConsumer, start: Int, limit: Int,
        runIsRtl: Boolean, x: Float, needWidth: Boolean, runFlag: Int,
    ): Float {
        if ((mDir == Layout.DIR_LEFT_TO_RIGHT) == runIsRtl) {
            val w = -measureRun(start, limit, limit, runIsRtl, null, null, null, 0, 0f, null, runFlag)
            handleRun(start, limit, limit, runIsRtl, null, consumer, x + w, 0, 0, 0, null, null, false, null, 0, null, runFlag)
            return w
        }
        return handleRun(start, limit, limit, runIsRtl, null, consumer, x, 0, 0, 0, null, null, needWidth, null, 0, null, runFlag)
    }

    open fun getOffsetToLeftRightOf(cursor: Int, toLeft: Boolean): Int {
        // The primary caret belongs to the adjacent character with the lower bidi level.
        val lineEnd = mLen
        val paraIsRtl = mDir == -1
        val runs = mDirections!!.mDirections
        var runIndex: Int
        var runLevel = 0
        var runStart = 0
        var runLimit = lineEnd
        var newCaret = -1
        var trailing = false
        if (cursor == 0) {
            runIndex = -2
        } else if (cursor == lineEnd) {
            runIndex = runs.size
        } else {
            runIndex = 0
            while (runIndex < runs.size) {
                runStart = runs[runIndex]
                if (cursor >= runStart) {
                    runLimit = minOf(runStart + (runs[runIndex + 1] and Layout.RUN_LENGTH_MASK), lineEnd)
                    if (cursor < runLimit) {
                        runLevel = (runs[runIndex + 1] ushr Layout.RUN_LEVEL_SHIFT) and Layout.RUN_LEVEL_MASK
                        if (cursor == runStart) {
                            val pos = cursor - 1
                            for (previous in runs.indices step 2) {
                                val prevRunStart = runs[previous]
                                if (pos >= prevRunStart) {
                                    val prevRunLimit = minOf(prevRunStart + (runs[previous + 1] and Layout.RUN_LENGTH_MASK), lineEnd)
                                    if (pos < prevRunLimit) {
                                        val prevRunLevel = (runs[previous + 1] ushr Layout.RUN_LEVEL_SHIFT) and Layout.RUN_LEVEL_MASK
                                        if (prevRunLevel < runLevel) {
                                            runIndex = previous
                                            runLevel = prevRunLevel
                                            runStart = prevRunStart
                                            runLimit = prevRunLimit
                                            trailing = true
                                            break
                                        }
                                    }
                                }
                            }
                        }
                        break
                    }
                }
                runIndex += 2
            }
            if (runIndex != runs.size) {
                val runIsRtl = (runLevel and 1) != 0
                val advance = toLeft == runIsRtl
                val boundary = if (advance) runLimit else runStart
                if (cursor != boundary || advance != trailing) {
                    newCaret = getOffsetBeforeAfter(runIndex, runStart, runLimit, runIsRtl, cursor, advance)
                    if (newCaret != boundary) return newCaret
                }
            }
        }

        // A move within a run can end at a boundary. Attach that caret to the stronger run.
        while (true) {
            val advance = toLeft == paraIsRtl
            val otherRunIndex = runIndex + if (advance) 2 else -2
            if (otherRunIndex in runs.indices) {
                val otherRunStart = runs[otherRunIndex]
                val otherRunLimit = minOf(otherRunStart + (runs[otherRunIndex + 1] and Layout.RUN_LENGTH_MASK), lineEnd)
                val otherRunLevel = (runs[otherRunIndex + 1] ushr Layout.RUN_LEVEL_SHIFT) and Layout.RUN_LEVEL_MASK
                val otherRunIsRtl = (otherRunLevel and 1) != 0
                val otherAdvance = toLeft == otherRunIsRtl
                if (newCaret == -1) {
                    newCaret = getOffsetBeforeAfter(otherRunIndex, otherRunStart, otherRunLimit, otherRunIsRtl,
                        if (otherAdvance) otherRunStart else otherRunLimit, otherAdvance)
                    if (newCaret == (if (otherAdvance) otherRunLimit else otherRunStart)) {
                        runIndex = otherRunIndex
                        runLevel = otherRunLevel
                        continue
                    }
                    break
                }
                if (otherRunLevel < runLevel) newCaret = if (otherAdvance) otherRunStart else otherRunLimit
                break
            }
            if (newCaret == -1) {
                newCaret = if (advance) mLen + 1 else -1
                break
            }
            if (newCaret <= lineEnd) newCaret = if (advance) lineEnd else 0
            break
        }
        return newCaret
    }

    private fun getOffsetBeforeAfter(
        runIndex: Int, runStart: Int, runLimit: Int, runIsRtl: Boolean, offset: Int, after: Boolean,
    ): Int {
        val text = mText!!
        if (runIndex < 0 || offset == (if (after) mLen else 0)) {
            return (if (after) TextUtils.getOffsetAfter(text, offset + mStart)
                else TextUtils.getOffsetBefore(text, offset + mStart)) - mStart
        }

        val wp = mWorkPaint
        wp.set(mPaint!!)
        if (mIsJustifying) {
            wp.wordSpacing = mAddedWordSpacingInPx
            wp.letterSpacing = mAddedLetterSpacingInPx / wp.textSize
        }
        var spanStart = runStart
        val spanLimit: Int
        val spanned = mSpanned
        if (spanned == null || runStart == runLimit) {
            spanLimit = runLimit
        } else {
            val target = if (after) offset + 1 else offset
            val limit = mStart + runLimit
            var next: Int
            while (true) {
                next = spanned.nextSpanTransition(mStart + spanStart, limit, MetricAffectingSpan::class) - mStart
                if (next >= target) break
                spanStart = next
            }
            spanLimit = next
            val spans = TextUtils.removeEmptySpans(
                spanned.getSpans(mStart + spanStart, mStart + spanLimit, MetricAffectingSpan::class),
                spanned, MetricAffectingSpan::class,
            )
            var replacement: ReplacementSpan? = null
            for (span in spans) {
                if (span is ReplacementSpan) replacement = span else span.updateMeasureState(wp)
            }
            if (replacement != null) return if (after) spanLimit else spanStart
        }

        val cursorOpt = if (after) Paint.CURSOR_AFTER else Paint.CURSOR_BEFORE
        return if (mCharsValid) {
            wp.getTextRunCursor(mChars!!, spanStart, spanLimit - spanStart, runIsRtl, offset, cursorOpt)
        } else {
            wp.getTextRunCursor(text, mStart + spanStart, mStart + spanLimit, runIsRtl, mStart + offset, cursorOpt) - mStart
        }
    }

    private fun expandMetricsFromPaint(
        wp: TextPaint, start: Int, end: Int, contextStart: Int, contextEnd: Int,
        runIsRtl: Boolean, fmi: FontMetricsInt,
    ) {
        val previousTop = fmi.top
        val previousAscent = fmi.ascent
        val previousDescent = fmi.descent
        val previousBottom = fmi.bottom
        val previousLeading = fmi.leading
        val count = end - start
        val contextCount = contextEnd - contextStart
        val computed = mComputed
        if (mCharsValid) {
            wp.getFontMetricsInt(mChars!!, start, count, contextStart, contextCount, runIsRtl, fmi)
        } else if (computed == null) {
            wp.getFontMetricsInt(mText!!, mStart + start, count, mStart + contextStart, contextCount, runIsRtl, fmi)
        } else {
            computed.getFontMetricsInt(mStart + start, mStart + end, fmi)
        }
        updateMetrics(fmi, previousTop, previousAscent, previousDescent, previousBottom, previousLeading)
    }

    private fun getRunAdvance(
        wp: TextPaint, start: Int, end: Int, contextStart: Int, contextEnd: Int,
        runIsRtl: Boolean, offset: Int, advances: FloatArray?, advancesIndex: Int,
        drawingBounds: RectF?, lineInfo: LineInfo?,
    ): Float {
        val runInfo = if (lineInfo == null) null else (mRunInfo ?: Paint.RunInfo()).also { it.clusterCount = 0 }
        mRunInfo = runInfo
        if (mCharsValid) {
            val r = wp.getRunCharacterAdvance(mChars!!, start, end, contextStart, contextEnd,
                runIsRtl, offset, advances, advancesIndex, drawingBounds, runInfo)
            if (lineInfo != null) lineInfo.clusterCount += runInfo!!.clusterCount
            return r
        }

        val delta = mStart
        val computed = mComputed
        if (computed == null || advances != null || lineInfo != null) {
            val r = wp.getRunCharacterAdvance(mText!!, delta + start, delta + end,
                delta + contextStart, delta + contextEnd, runIsRtl, delta + offset,
                advances, advancesIndex, drawingBounds, runInfo)
            if (lineInfo != null) lineInfo.clusterCount += runInfo!!.clusterCount
            return r
        }

        if (drawingBounds != null) {
            val tmp = mTmpRectForPrecompute ?: Rect().also { mTmpRectForPrecompute = it }
            computed.getBounds(start + delta, end + delta, tmp)
            drawingBounds.set(tmp)
        }
        return computed.getWidth(start + delta, end + delta)
    }

    private fun handleText(
        wp: TextPaint, start: Int, end: Int, contextStart: Int, contextEnd: Int, runIsRtl: Boolean,
        c: Canvas?, consumer: TextShaper.GlyphsConsumer?, x: Float, top: Int, y: Int, bottom: Int,
        fmi: FontMetricsInt?, drawBounds: RectF?, needWidth: Boolean, offset: Int,
        decorations: ArrayList<DecorationInfo>?, advances: FloatArray?, advancesIndex: Int,
        lineInfo: LineInfo?, runFlag: Int,
    ): Float {
        if (mIsJustifying) {
            wp.wordSpacing = mAddedWordSpacingInPx
            wp.letterSpacing = mAddedLetterSpacingInPx / wp.textSize
        }
        // Get metrics even for empty and zero-width runs.
        val metrics = fmi ?: if (drawBounds != null) FontMetricsInt() else null
        if (metrics != null) expandMetricsFromPaint(metrics, wp)
        if (end == start) return 0f

        var totalWidth = 0f
        val edgeFlags = Paint.TEXT_RUN_FLAG_LEFT_EDGE or Paint.TEXT_RUN_FLAG_RIGHT_EDGE
        wp.flags = (wp.flags and edgeFlags.inv()) or (runFlag and edgeFlags)
        val numDecorations = decorations?.size ?: 0
        if (needWidth || ((c != null || consumer != null) && (wp.bgColor != 0 || numDecorations != 0 || runIsRtl))) {
            val bounds = if (drawBounds == null) null else
                (mTmpRectForPaintAPI ?: RectF().also { mTmpRectForPaintAPI = it }).also { it.setEmpty() }
            totalWidth = getRunAdvance(wp, start, end, contextStart, contextEnd, runIsRtl, offset,
                advances, advancesIndex, bounds, lineInfo)
            if (drawBounds != null && bounds != null) {
                bounds.offset(if (runIsRtl) x - totalWidth else x, 0f)
                drawBounds.union(bounds)
            }
        }

        val leftX = if (runIsRtl) x - totalWidth else x
        val rightX = if (runIsRtl) x else x + totalWidth
        if (consumer != null) shapeTextRun(consumer, wp, start, end, contextStart, contextEnd, runIsRtl, leftX)
        if (mUseFallbackExtent && metrics != null) {
            expandMetricsFromPaint(wp, start, end, contextStart, contextEnd, runIsRtl, metrics)
        }
        if (c != null) {
            if (wp.bgColor != 0) {
                val previousColor = wp.color
                val previousStyle = wp.style
                wp.color = wp.bgColor
                wp.style = Paint.Style.FILL
                c.drawRect(leftX, top.toFloat(), rightX, bottom.toFloat(), wp)
                wp.style = previousStyle
                wp.color = previousColor
            }

            drawTextRun(c, wp, start, end, contextStart, contextEnd, runIsRtl, leftX, y + wp.baselineShift)
            if (decorations != null) {
                for (info in decorations) {
                    val decorationStart = maxOf(info.start, start)
                    val decorationEnd = minOf(info.end, offset)
                    val from = getRunAdvance(wp, start, end, contextStart, contextEnd, runIsRtl, decorationStart, null, 0, null, null)
                    val to = getRunAdvance(wp, start, end, contextStart, contextEnd, runIsRtl, decorationEnd, null, 0, null, null)
                    val decorationXLeft = if (runIsRtl) rightX - to else leftX + from
                    val decorationXRight = if (runIsRtl) rightX - from else leftX + to
                    // Paint and TextPaint can both supply underlines. Draw the custom one first.
                    if (info.underlineColor != 0) {
                        drawStroke(wp, c, info.underlineColor, wp.underlinePosition, info.underlineThickness,
                            decorationXLeft, decorationXRight, y.toFloat())
                    }
                    if (info.isUnderlineText) {
                        drawStroke(wp, c, wp.color, wp.underlinePosition, maxOf(wp.underlineThickness, 1f),
                            decorationXLeft, decorationXRight, y.toFloat())
                    }
                    if (info.isStrikeThruText) {
                        drawStroke(wp, c, wp.color, wp.strikeThruPosition, maxOf(wp.strikeThruThickness, 1f),
                            decorationXLeft, decorationXRight, y.toFloat())
                    }
                }
            }
        }
        return if (runIsRtl) -totalWidth else totalWidth
    }

    private fun handleReplacement(
        replacement: ReplacementSpan, wp: TextPaint, start: Int, limit: Int, runIsRtl: Boolean,
        c: Canvas?, x: Float, top: Int, y: Int, bottom: Int, fmi: FontMetricsInt?, needWidth: Boolean,
    ): Float {
        var ret = 0f
        val textStart = mStart + start
        val textLimit = mStart + limit
        if (needWidth || (c != null && runIsRtl)) {
            val previousTop = fmi?.top ?: 0
            val previousAscent = fmi?.ascent ?: 0
            val previousDescent = fmi?.descent ?: 0
            val previousBottom = fmi?.bottom ?: 0
            val previousLeading = fmi?.leading ?: 0
            ret = replacement.getSize(wp, mText!!, textStart, textLimit, fmi).toFloat()
            if (fmi != null) updateMetrics(fmi, previousTop, previousAscent, previousDescent, previousBottom, previousLeading)
        }
        if (c != null) {
            replacement.draw(c, mText!!, textStart, textLimit, if (runIsRtl) x - ret else x, top, y, bottom, wp)
        }
        return if (runIsRtl) -ret else ret
    }

    private fun adjustStartHyphenEdit(start: Int, startHyphenEdit: Int): Int =
        if (start > 0) Paint.START_HYPHEN_EDIT_NO_EDIT else startHyphenEdit

    private fun adjustEndHyphenEdit(limit: Int, endHyphenEdit: Int): Int =
        if (limit < mLen) Paint.END_HYPHEN_EDIT_NO_EDIT else endHyphenEdit

    private class DecorationInfo {
        var isStrikeThruText = false
        var isUnderlineText = false
        var underlineColor = 0
        var underlineThickness = 0f
        var start = -1
        var end = -1

        fun hasDecoration(): Boolean = isStrikeThruText || isUnderlineText || underlineColor != 0
        fun copyInfo(): DecorationInfo = DecorationInfo().also {
            it.isStrikeThruText = isStrikeThruText
            it.isUnderlineText = isUnderlineText
            it.underlineColor = underlineColor
            it.underlineThickness = underlineThickness
        }
    }

    private fun extractDecorationInfo(paint: TextPaint, info: DecorationInfo) {
        info.isStrikeThruText = paint.isStrikeThruText
        if (info.isStrikeThruText) paint.isStrikeThruText = false
        info.isUnderlineText = paint.isUnderlineText
        if (info.isUnderlineText) paint.isUnderlineText = false
        info.underlineColor = paint.underlineColor
        info.underlineThickness = paint.underlineThickness
        paint.setUnderlineText(0, 0f)
    }

    private fun handleRun(
        start: Int, measureLimit: Int, limit: Int, runIsRtl: Boolean, c: Canvas?,
        consumer: TextShaper.GlyphsConsumer?, runX: Float, top: Int, y: Int, bottom: Int,
        fmi: FontMetricsInt?, drawBounds: RectF?, needWidth: Boolean, advances: FloatArray?,
        advancesIndex: Int, lineInfo: LineInfo?, runFlag: Int,
    ): Float {
        if (measureLimit !in start..limit) throw IndexOutOfBoundsException(
            "measureLimit ($measureLimit) is out of start ($start) and limit ($limit) bounds",
        )
        if (advances != null && advances.size - advancesIndex < measureLimit - start) {
            throw IndexOutOfBoundsException("advances doesn't have enough space to receive the result")
        }

        val paint = mPaint!!
        val wp = mWorkPaint
        if (start == measureLimit) {
            wp.set(paint)
            if (fmi != null) expandMetricsFromPaint(fmi, wp)
            if (drawBounds != null) {
                val metrics = fmi ?: FontMetricsInt().also { expandMetricsFromPaint(it, wp) }
                drawBounds.union(0f, metrics.top.toFloat(), 0f, metrics.bottom.toFloat())
            }
            return 0f
        }

        val spanned = mSpanned
        val needsSpanMeasurement = if (spanned == null) {
            false
        } else {
            mMetricAffectingSpanSpanSet.init(spanned, mStart + start, mStart + limit)
            mCharacterStyleSpanSet.init(spanned, mStart + start, mStart + limit)
            mMetricAffectingSpanSpanSet.numberOfSpans != 0 || mCharacterStyleSpanSet.numberOfSpans != 0
        }
        if (!needsSpanMeasurement) {
            wp.set(paint)
            wp.startHyphenEdit = adjustStartHyphenEdit(start, wp.startHyphenEdit)
            wp.endHyphenEdit = adjustEndHyphenEdit(limit, wp.endHyphenEdit)
            return handleText(wp, start, limit, start, limit, runIsRtl, c, consumer, runX, top, y, bottom,
                fmi, drawBounds, needWidth, measureLimit, null, advances, advancesIndex, lineInfo, runFlag)
        }

        // Shape with context up to metric boundaries, then render at character-style boundaries.
        var x = runX
        var i = start
        while (i < measureLimit) {
            wp.set(paint)
            val inext = mMetricAffectingSpanSpanSet.getNextTransition(mStart + i, mStart + limit) - mStart
            val mlimit = minOf(inext, measureLimit)
            var replacement: ReplacementSpan? = null
            for (j in 0 until mMetricAffectingSpanSpanSet.numberOfSpans) {
                val spanStart = mMetricAffectingSpanSpanSet.spanStarts[j]
                val spanEnd = mMetricAffectingSpanSpanSet.spanEnds[j]
                if (spanStart >= mStart + mlimit || spanEnd <= mStart + i) continue
                val insideEllipsis = mStart + mEllipsisStart <= spanStart && spanEnd <= mStart + mEllipsisEnd
                val span = mMetricAffectingSpanSpanSet.spans[j]
                if (span is ReplacementSpan) {
                    replacement = if (insideEllipsis) null else span
                } else {
                    span.updateDrawState(wp)
                }
            }
            if (replacement != null) {
                val width = handleReplacement(replacement, wp, i, mlimit, runIsRtl, c, x, top, y, bottom,
                    fmi, needWidth || mlimit < measureLimit)
                x += width
                if (advances != null) {
                    advances[advancesIndex + i - start] = if (runIsRtl) -width else width
                    for (j in i + 1 until mlimit) advances[advancesIndex + j - start] = 0f
                }
                i = inext
                continue
            }

            val activePaint = mActivePaint
            activePaint.set(paint)
            var activeStart = i
            var activeEnd = mlimit
            val decorationInfo = mDecorationInfo
            mDecorations.clear()
            var j = i
            while (j < mlimit) {
                val jnext = mCharacterStyleSpanSet.getNextTransition(mStart + j, mStart + inext) - mStart
                val offset = minOf(jnext, mlimit)
                wp.set(paint)
                for (k in 0 until mCharacterStyleSpanSet.numberOfSpans) {
                    if (mCharacterStyleSpanSet.spanStarts[k] >= mStart + offset ||
                        mCharacterStyleSpanSet.spanEnds[k] <= mStart + j) continue
                    mCharacterStyleSpanSet.spans[k].updateDrawState(wp)
                }
                extractDecorationInfo(wp, decorationInfo)
                if (j == i) {
                    activePaint.set(wp)
                } else if (!equalAttributes(wp, activePaint)) {
                    val spanRunFlag = resolveRunFlagForSubSequence(runFlag, runIsRtl, start, measureLimit, activeStart, activeEnd)
                    activePaint.startHyphenEdit = adjustStartHyphenEdit(activeStart, paint.startHyphenEdit)
                    activePaint.endHyphenEdit = adjustEndHyphenEdit(activeEnd, paint.endHyphenEdit)
                    x += handleText(activePaint, activeStart, activeEnd, i, inext, runIsRtl, c, consumer, x, top, y, bottom,
                        fmi, drawBounds, needWidth || activeEnd < measureLimit, minOf(activeEnd, mlimit),
                        mDecorations, advances, advancesIndex + activeStart - start, lineInfo, spanRunFlag)
                    activeStart = j
                    activePaint.set(wp)
                    mDecorations.clear()
                }

                activeEnd = jnext
                if (decorationInfo.hasDecoration()) {
                    val copy = decorationInfo.copyInfo()
                    copy.start = j
                    copy.end = jnext
                    mDecorations.add(copy)
                }
                j = jnext
            }

            val spanRunFlag = resolveRunFlagForSubSequence(runFlag, runIsRtl, start, measureLimit, activeStart, activeEnd)
            activePaint.startHyphenEdit = adjustStartHyphenEdit(activeStart, paint.startHyphenEdit)
            activePaint.endHyphenEdit = adjustEndHyphenEdit(activeEnd, paint.endHyphenEdit)
            x += handleText(activePaint, activeStart, activeEnd, i, inext, runIsRtl, c, consumer, x, top, y, bottom,
                fmi, drawBounds, needWidth || activeEnd < measureLimit, minOf(activeEnd, mlimit),
                mDecorations, advances, advancesIndex + activeStart - start, lineInfo, spanRunFlag)
            i = inext
        }
        return x - runX
    }

    private fun drawTextRun(
        c: Canvas, wp: TextPaint, start: Int, end: Int, contextStart: Int, contextEnd: Int,
        runIsRtl: Boolean, x: Float, y: Int,
    ) {
        if (mCharsValid) {
            c.drawTextRun(mChars!!, start, end - start, contextStart, contextEnd - contextStart, x, y.toFloat(), runIsRtl, wp)
        } else {
            val delta = mStart
            c.drawTextRun(mText!!, delta + start, delta + end, delta + contextStart, delta + contextEnd, x, y.toFloat(), runIsRtl, wp)
        }
    }

    private fun shapeTextRun(
        consumer: TextShaper.GlyphsConsumer, paint: TextPaint, start: Int, end: Int, contextStart: Int,
        contextEnd: Int, runIsRtl: Boolean, x: Float,
    ) {
        val count = end - start
        val contextCount = contextEnd - contextStart
        val glyphs = if (mCharsValid) {
            TextRunShaper.shapeTextRun(mChars!!, start, count, contextStart, contextCount, x, 0f, runIsRtl, paint)
        } else {
            TextRunShaper.shapeTextRun(mText!!, mStart + start, count, mStart + contextStart, contextCount, x, 0f, runIsRtl, paint)
        }
        consumer.accept(start, count, glyphs, paint)
    }

    open fun nextTab(h: Float): Float = mTabs?.nextTab(h) ?: TabStops.nextDefaultStop(h, TAB_INCREMENT.toFloat())

    private fun countStretchableSpaces(start: Int, end: Int): Int {
        var count = 0
        for (i in start until end) {
            if (charAt(i) == ' ') count++
        }
        return count
    }

    companion object {
        private const val TAB_CHAR = '\t'
        private const val TAB_INCREMENT = 20
        private val sCached = arrayOfNulls<TextLine>(3)

        fun obtain(): TextLine {
            for (i in sCached.indices.reversed()) {
                val tl = sCached[i]
                if (tl != null) {
                    sCached[i] = null
                    return tl
                }
            }
            return TextLine()
        }

        fun recycle(tl: TextLine): TextLine? {
            tl.mText = null
            tl.mPaint = null
            tl.mDirections = null
            tl.mSpanned = null
            tl.mTabs = null
            tl.mChars = null
            tl.mComputed = null
            tl.mUseFallbackExtent = false
            tl.mMetricAffectingSpanSpanSet.recycle()
            tl.mCharacterStyleSpanSet.recycle()
            tl.mReplacementSpanSpanSet.recycle()
            for (i in sCached.indices) {
                if (sCached[i] == null) {
                    sCached[i] = tl
                    break
                }
            }
            return null
        }

        fun calculateRunFlag(bidiRunIndex: Int, bidiRunCount: Int, lineDirection: Int): Int {
            if (bidiRunCount == 1) return Paint.TEXT_RUN_FLAG_LEFT_EDGE or Paint.TEXT_RUN_FLAG_RIGHT_EDGE
            if (bidiRunIndex != 0 && bidiRunIndex != bidiRunCount - 1) return 0
            // Android orders visual runs from the paragraph's leading edge.
            val left = (bidiRunIndex == 0) == (lineDirection == Layout.DIR_LEFT_TO_RIGHT)
            return if (left) Paint.TEXT_RUN_FLAG_LEFT_EDGE else Paint.TEXT_RUN_FLAG_RIGHT_EDGE
        }

        fun resolveRunFlagForSubSequence(
            runFlag: Int, isRtlRun: Boolean, runStart: Int, runEnd: Int, spanStart: Int, spanEnd: Int,
        ): Int {
            if (runFlag == 0) return 0
            var localRunFlag = runFlag
            if (if (isRtlRun) spanEnd != runEnd else spanStart != runStart) {
                localRunFlag = localRunFlag and Paint.TEXT_RUN_FLAG_LEFT_EDGE.inv()
            }
            if (if (isRtlRun) spanStart != runStart else spanEnd != runEnd) {
                localRunFlag = localRunFlag and Paint.TEXT_RUN_FLAG_RIGHT_EDGE.inv()
            }
            return localRunFlag
        }

        private fun expandMetricsFromPaint(fmi: FontMetricsInt, wp: TextPaint) {
            val previousTop = fmi.top
            val previousAscent = fmi.ascent
            val previousDescent = fmi.descent
            val previousBottom = fmi.bottom
            val previousLeading = fmi.leading
            wp.getFontMetricsInt(fmi)
            updateMetrics(fmi, previousTop, previousAscent, previousDescent, previousBottom, previousLeading)
        }

        fun updateMetrics(
            fmi: FontMetricsInt, previousTop: Int, previousAscent: Int, previousDescent: Int,
            previousBottom: Int, previousLeading: Int,
        ) {
            fmi.top = minOf(fmi.top, previousTop)
            fmi.ascent = minOf(fmi.ascent, previousAscent)
            fmi.descent = maxOf(fmi.descent, previousDescent)
            fmi.bottom = maxOf(fmi.bottom, previousBottom)
            fmi.leading = maxOf(fmi.leading, previousLeading)
        }

        private fun drawStroke(
            wp: TextPaint, c: Canvas, color: Int, position: Float, thickness: Float,
            xleft: Float, xright: Float, baseline: Float,
        ) {
            val strokeTop = baseline + wp.baselineShift + position
            val previousColor = wp.color
            val previousStyle = wp.style
            val previousAntiAlias = wp.isAntiAlias
            wp.style = Paint.Style.FILL
            wp.isAntiAlias = true
            wp.color = color
            c.drawRect(xleft, strokeTop, xright, strokeTop + thickness, wp)
            wp.style = previousStyle
            wp.color = previousColor
            wp.isAntiAlias = previousAntiAlias
        }

        // Keep in sync with Minikin LineBreaker::isLineEndSpace().
        fun isLineEndSpace(ch: Char): Boolean = ch == ' ' || ch == '\t' || ch == '\u1680' ||
            (ch in '\u2000'..'\u200a' && ch != '\u2007') || ch == '\u205f' || ch == '\u3000'

        private fun equalAttributes(lp: TextPaint, rp: TextPaint): Boolean =
            lp.colorFilter === rp.colorFilter && lp.maskFilter === rp.maskFilter &&
                lp.shader === rp.shader && lp.typeface === rp.typeface && lp.xfermode === rp.xfermode &&
                lp.textLocales == rp.textLocales && lp.fontFeatureSettings == rp.fontFeatureSettings &&
                lp.fontVariationSettings == rp.fontVariationSettings && lp.shadowLayerRadius == rp.shadowLayerRadius &&
                lp.shadowLayerDx == rp.shadowLayerDx && lp.shadowLayerDy == rp.shadowLayerDy &&
                lp.shadowLayerColor == rp.shadowLayerColor && lp.flags == rp.flags && lp.hinting == rp.hinting &&
                lp.style == rp.style && lp.color == rp.color && lp.strokeWidth == rp.strokeWidth &&
                lp.strokeMiter == rp.strokeMiter && lp.strokeCap == rp.strokeCap && lp.strokeJoin == rp.strokeJoin &&
                lp.textAlign == rp.textAlign && lp.isElegantTextHeight == rp.isElegantTextHeight &&
                lp.textSize == rp.textSize && lp.textScaleX == rp.textScaleX && lp.textSkewX == rp.textSkewX &&
                lp.letterSpacing == rp.letterSpacing && lp.wordSpacing == rp.wordSpacing &&
                lp.startHyphenEdit == rp.startHyphenEdit && lp.endHyphenEdit == rp.endHyphenEdit &&
                lp.bgColor == rp.bgColor && lp.baselineShift == rp.baselineShift && lp.linkColor == rp.linkColor &&
                lp.drawableState === rp.drawableState && lp.density == rp.density &&
                lp.underlineColor == rp.underlineColor && lp.underlineThickness == rp.underlineThickness
    }
}
