// Translated from frameworks/base/core/java/android/text/Layout.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.text

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.text.LineBreakConfig
import android.graphics.text.LineBreaker
import android.text.style.AlignmentSpan
import android.text.style.LeadingMarginSpan
import android.text.style.LeadingMarginSpan.LeadingMarginSpan2
import android.text.style.LineBackgroundSpan
import android.text.style.ReplacementSpan
import android.text.style.TabStopSpan
import com.android.internal.util.ArrayUtils
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import android.text.style.ParagraphStyle
import kotlin.reflect.KClass

abstract class Layout protected constructor(
    text: CharSequence?,
    paint: TextPaint?,
    width: Int,
    align: Alignment?,
    textDir: TextDirectionHeuristic?,
    spacingMult: Float,
    spacingAdd: Float,
    includePad: Boolean,
    fallbackLineSpacing: Boolean,
    ellipsizedWidth: Int,
    ellipsize: TextUtils.TruncateAt?,
    maxLines: Int,
    breakStrategy: Int,
    hyphenationFrequency: Int,
    leftIndents: IntArray?,
    rightIndents: IntArray?,
    justificationMode: Int,
    lineBreakConfig: LineBreakConfig?,
    useBoundsForWidth: Boolean,
    shiftDrawingOffsetForStartOverhang: Boolean,
    minimumFontMetrics: Paint.FontMetrics?,
) {
    protected constructor(
        text: CharSequence, paint: TextPaint, width: Int, align: Alignment, spacingMult: Float, spacingAdd: Float,
    ) : this(text, paint, width, align, TextDirectionHeuristics.FIRSTSTRONG_LTR, spacingMult, spacingAdd,
        false, false, 0, null, Int.MAX_VALUE, BREAK_STRATEGY_SIMPLE, HYPHENATION_FREQUENCY_NONE,
        null, null, JUSTIFICATION_MODE_NONE, LineBreakConfig.NONE, false, false, null)

    private var mText = text
    private var mPaint = paint
    private val mWorkPaint = TextPaint()
    private var mWidth = width
    private var mAlignment = align
    private var mSpacingMult = spacingMult
    private var mSpacingAdd = spacingAdd
    private var mSpannedText = text is Spanned
    private val mTextDir = textDir
    private var mLineBackgroundSpans: SpanSet<LineBackgroundSpan>? = null
    private val mIncludePad = includePad
    private val mFallbackLineSpacing = fallbackLineSpacing
    private val mEllipsizedWidth = if (ellipsize == null) width else ellipsizedWidth
    private val mEllipsize = ellipsize
    private val mMaxLines = maxLines
    private val mBreakStrategy = breakStrategy
    private val mHyphenationFrequency = hyphenationFrequency
    private val mLeftIndents = leftIndents
    private val mRightIndents = rightIndents
    private val mJustificationMode = justificationMode
    private val mLineBreakConfig = lineBreakConfig
    private val mUseBoundsForWidth = useBoundsForWidth
    private val mShiftDrawingOffsetForStartOverhang = shiftDrawingOffsetForStartOverhang
    private val mMinimumFontMetrics = minimumFontMetrics
    private var mLineInfo: TextLine.LineInfo? = null

    val text: CharSequence get() = mText!!
    val paint: TextPaint get() = mPaint!!
    val width: Int get() = mWidth
    val alignment: Alignment get() = mAlignment!!
    val textDirectionHeuristic: TextDirectionHeuristic get() = mTextDir!!
    val spacingMultiplier: Float get() = mSpacingMult
    val lineSpacingMultiplier: Float get() = mSpacingMult
    val spacingAdd: Float get() = mSpacingAdd
    val lineSpacingAmount: Float get() = mSpacingAdd
    val isFontPaddingIncluded: Boolean get() = mIncludePad
    open val isFallbackLineSpacingEnabled: Boolean get() = mFallbackLineSpacing
    open val ellipsizedWidth: Int get() = mEllipsizedWidth
    val ellipsize: TextUtils.TruncateAt? get() = mEllipsize
    val maxLines: Int get() = mMaxLines
    val breakStrategy: Int get() = mBreakStrategy
    val hyphenationFrequency: Int get() = mHyphenationFrequency
    val leftIndents: IntArray? get() = mLeftIndents?.copyOf()
    val rightIndents: IntArray? get() = mRightIndents?.copyOf()
    val justificationMode: Int get() = mJustificationMode
    open val lineBreakConfig: LineBreakConfig get() = mLineBreakConfig!!
    open val useBoundsForWidth: Boolean get() = mUseBoundsForWidth
    open val shiftDrawingOffsetForStartOverhang: Boolean get() = mShiftDrawingOffsetForStartOverhang
    open val minimumFontMetrics: Paint.FontMetrics? get() = mMinimumFontMetrics

    init {
        require(width >= 0) { "Layout: $width < 0" }
        // Styled drawing expects the incoming paint to start without span state.
        paint?.let {
            it.bgColor = 0
            it.baselineShift = 0
        }
    }

    open fun replaceWith(
        text: CharSequence, paint: TextPaint, width: Int, align: Alignment, spacingmult: Float, spacingadd: Float,
    ) {
        require(width >= 0) { "Layout: $width < 0" }
        mText = text
        mPaint = paint
        mWidth = width
        mAlignment = align
        mSpacingMult = spacingmult
        mSpacingAdd = spacingadd
        mSpannedText = text is Spanned
    }

    open fun draw(c: Canvas) {
        draw(c, null, null, 0)
    }

    open fun draw(canvas: Canvas, selectionHighlight: Path?, selectionHighlightPaint: Paint?, cursorOffsetVertical: Int) {
        draw(canvas, null, null, selectionHighlight, selectionHighlightPaint, cursorOffsetVertical)
    }

    open fun draw(
        canvas: Canvas, highlightPaths: List<Path?>?, highlightPaints: List<Paint>?,
        selectionPath: Path?, selectionPaint: Paint?, cursorOffsetVertical: Int,
    ) {
        val lineRange = getLineRangeForDraw(canvas)
        val firstLine = TextUtils.unpackRangeStartFromLong(lineRange)
        val lastLine = TextUtils.unpackRangeEndFromLong(lineRange)
        if (lastLine < 0) return

        // Not ported: Android Canvas high-contrast text mode is unavailable in the browser.
        drawWithoutText(canvas, highlightPaths, highlightPaints, selectionPath, selectionPaint, cursorOffsetVertical, firstLine, lastLine)
        drawText(canvas, firstLine, lastLine)
    }

    open fun drawText(canvas: Canvas) {
        val lineRange = getLineRangeForDraw(canvas)
        val firstLine = TextUtils.unpackRangeStartFromLong(lineRange)
        val lastLine = TextUtils.unpackRangeEndFromLong(lineRange)
        if (lastLine < 0) return
        drawText(canvas, firstLine, lastLine)
    }

    open fun drawBackground(canvas: Canvas) {
        val lineRange = getLineRangeForDraw(canvas)
        val firstLine = TextUtils.unpackRangeStartFromLong(lineRange)
        val lastLine = TextUtils.unpackRangeEndFromLong(lineRange)
        if (lastLine < 0) return
        drawBackground(canvas, firstLine, lastLine)
    }

    open fun drawWithoutText(
        canvas: Canvas, highlightPaths: List<Path?>?, highlightPaints: List<Paint>?,
        selectionPath: Path?, selectionPaint: Paint?, cursorOffsetVertical: Int, firstLine: Int, lastLine: Int,
    ) {
        drawBackground(canvas, firstLine, lastLine)
        drawHighlights(canvas, highlightPaths, highlightPaints, selectionPath, selectionPaint, cursorOffsetVertical, firstLine, lastLine)
    }

    open fun drawHighlights(
        canvas: Canvas, highlightPaths: List<Path?>?, highlightPaints: List<Paint>?,
        selectionPath: Path?, selectionPaint: Paint?, cursorOffsetVertical: Int, firstLine: Int, lastLine: Int,
    ) {
        if (highlightPaths == null && highlightPaints == null) return
        if (cursorOffsetVertical != 0) canvas.translate(0f, cursorOffsetVertical.toFloat())
        try {
            // Not ported: high-contrast blend modes depend on Android Canvas accessibility state.
            if (highlightPaths != null) {
                require(highlightPaints != null) { "if highlight is specified, highlightPaint must be specified." }
                require(highlightPaints.size == highlightPaths.size) {
                    "The highlight path size is different from the size of highlight paints"
                }
                for (i in highlightPaths.indices) {
                    val path = highlightPaths[i]
                    if (path != null) canvas.drawPath(path, highlightPaints[i])
                }
            }
            if (selectionPath != null) canvas.drawPath(selectionPath, selectionPaint!!)
        } finally {
            if (cursorOffsetVertical != 0) canvas.translate(0f, -cursorOffsetVertical.toFloat())
        }
    }

    private fun isJustificationRequired(lineNum: Int): Boolean {
        if (mJustificationMode == JUSTIFICATION_MODE_NONE) return false
        val lineEnd = getLineEnd(lineNum)
        return lineEnd < text.length && text[lineEnd - 1] != '\n'
    }

    private fun getJustifyWidth(lineNum: Int): Float {
        var paraAlign = mAlignment
        var left = 0
        var right = mWidth
        val dir = getParagraphDirection(lineNum)
        var spans = NO_PARA_SPANS
        val sp = mText as? Spanned
        if (sp != null) {
            val start = getLineStart(lineNum)
            val isFirstParaLine = start == 0 || sp[start - 1] == '\n'
            if (isFirstParaLine) {
                val spanEnd = sp.nextSpanTransition(start, sp.length, ParagraphStyle::class)
                spans = getParagraphSpans(sp, start, spanEnd, ParagraphStyle::class)
                for (n in spans.indices.reversed()) {
                    val span = spans[n]
                    if (span is AlignmentSpan) {
                        paraAlign = span.alignment
                        break
                    }
                }
            }
            var useFirstLineMargin = isFirstParaLine
            for (span in spans) {
                if (span is LeadingMarginSpan2) {
                    val startLine = getLineForOffset(sp.getSpanStart(span))
                    if (lineNum < startLine + span.leadingMarginLineCount) {
                        useFirstLineMargin = true
                        break
                    }
                }
            }
            for (span in spans) {
                if (span is LeadingMarginSpan) {
                    if (dir == DIR_RIGHT_TO_LEFT) right -= span.getLeadingMargin(useFirstLineMargin)
                    else left += span.getLeadingMargin(useFirstLineMargin)
                }
            }
        }
        val align = relativeAlignment(paraAlign, dir)
        val indentWidth = when (align) {
            Alignment.ALIGN_NORMAL -> if (dir == DIR_LEFT_TO_RIGHT) getIndentAdjust(lineNum, Alignment.ALIGN_LEFT)
                else -getIndentAdjust(lineNum, Alignment.ALIGN_RIGHT)
            Alignment.ALIGN_OPPOSITE -> if (dir == DIR_LEFT_TO_RIGHT) -getIndentAdjust(lineNum, Alignment.ALIGN_RIGHT)
                else getIndentAdjust(lineNum, Alignment.ALIGN_LEFT)
            else -> getIndentAdjust(lineNum, Alignment.ALIGN_CENTER)
        }
        return (right - left - indentWidth).toFloat()
    }

    open fun drawText(canvas: Canvas, firstLine: Int, lastLine: Int) {
        var previousLineBottom = getLineTop(firstLine)
        var previousLineEnd = getLineStart(firstLine)
        var spans = NO_PARA_SPANS
        var spanEnd = 0
        val paint = mWorkPaint
        paint.set(this.paint)
        val buf = text
        var paraAlign = mAlignment
        var tabStops: TabStops? = null
        var tabStopsIsInitialized = false
        val tl = TextLine.obtain()
        var leftOverhang = 0
        var rightOverhang = 0
        if (mUseBoundsForWidth && mShiftDrawingOffsetForStartOverhang) {
            val drawingRect = computeDrawingBoundingBox()
            leftOverhang = ceil(maxOf(-drawingRect.left, 0f)).toInt()
            rightOverhang = ceil(maxOf(drawingRect.right - mWidth, 0f)).toInt()
        }

        for (lineNum in firstLine..lastLine) {
            val start = previousLineEnd
            previousLineEnd = getLineStart(lineNum + 1)
            val justify = isJustificationRequired(lineNum)
            val end = getLineVisibleEnd(lineNum, start, previousLineEnd, true)
            paint.startHyphenEdit = getStartHyphenEdit(lineNum)
            paint.endHyphenEdit = getEndHyphenEdit(lineNum)

            val ltop = previousLineBottom
            val lbottom = getLineTop(lineNum + 1)
            previousLineBottom = lbottom
            val lbaseline = lbottom - getLineDescent(lineNum)
            val dir = getParagraphDirection(lineNum)
            var left = 0
            var right = mWidth
            if (buf is Spanned) {
                val isFirstParaLine = start == 0 || buf[start - 1] == '\n'
                // Collect paragraph styles once per paragraph. The last alignment span wins.
                if (start >= spanEnd && (lineNum == firstLine || isFirstParaLine)) {
                    spanEnd = buf.nextSpanTransition(start, buf.length, ParagraphStyle::class)
                    spans = getParagraphSpans(buf, start, spanEnd, ParagraphStyle::class)
                    paraAlign = mAlignment
                    for (n in spans.indices.reversed()) {
                        val span = spans[n]
                        if (span is AlignmentSpan) {
                            paraAlign = span.alignment
                            break
                        }
                    }
                    tabStopsIsInitialized = false
                }

                var useFirstLineMargin = isFirstParaLine
                for (span in spans) {
                    if (span is LeadingMarginSpan2) {
                        val startLine = getLineForOffset(buf.getSpanStart(span))
                        if (lineNum < startLine + span.leadingMarginLineCount) {
                            useFirstLineMargin = true
                            break
                        }
                    }
                }
                for (span in spans) {
                    if (span is LeadingMarginSpan) {
                        if (dir == DIR_RIGHT_TO_LEFT) {
                            span.drawLeadingMargin(canvas, paint, right, dir, ltop, lbaseline, lbottom, buf, start, end, isFirstParaLine, this)
                            right -= span.getLeadingMargin(useFirstLineMargin)
                        } else {
                            span.drawLeadingMargin(canvas, paint, left, dir, ltop, lbaseline, lbottom, buf, start, end, isFirstParaLine, this)
                            left += span.getLeadingMargin(useFirstLineMargin)
                        }
                    }
                }
            }

            val hasTab = getLineContainsTab(lineNum)
            if (hasTab && !tabStopsIsInitialized) {
                if (tabStops == null) tabStops = TabStops(TAB_INCREMENT, spans) else tabStops.reset(TAB_INCREMENT, spans)
                tabStopsIsInitialized = true
            }

            val align = relativeAlignment(paraAlign, dir)
            val x: Int
            val indentWidth: Int
            if (align == Alignment.ALIGN_NORMAL) {
                if (dir == DIR_LEFT_TO_RIGHT) {
                    indentWidth = getIndentAdjust(lineNum, Alignment.ALIGN_LEFT)
                    x = left + indentWidth + leftOverhang
                } else {
                    indentWidth = -getIndentAdjust(lineNum, Alignment.ALIGN_RIGHT)
                    x = right - indentWidth - rightOverhang
                }
            } else {
                val max = getLineExtent(lineNum, tabStops, false).toInt()
                if (align == Alignment.ALIGN_OPPOSITE) {
                    if (dir == DIR_LEFT_TO_RIGHT) {
                        indentWidth = -getIndentAdjust(lineNum, Alignment.ALIGN_RIGHT)
                        x = right - max - indentWidth - rightOverhang
                    } else {
                        indentWidth = getIndentAdjust(lineNum, Alignment.ALIGN_LEFT)
                        x = left - max + indentWidth + leftOverhang
                    }
                } else {
                    indentWidth = getIndentAdjust(lineNum, Alignment.ALIGN_CENTER)
                    x = ((right + left - (max and 1.inv())) shr 1) + indentWidth + leftOverhang
                }
            }

            val directions = getLineDirections(lineNum)
            if (directions === DIRS_ALL_LEFT_TO_RIGHT && !mSpannedText && !hasTab && !justify) {
                canvas.drawText(buf, start, end, x.toFloat(), lbaseline.toFloat(), paint)
            } else {
                tl.set(paint, buf, start, end, dir, directions, hasTab, tabStops, getEllipsisStart(lineNum),
                    getEllipsisStart(lineNum) + getEllipsisCount(lineNum), isFallbackLineSpacingEnabled)
                if (justify) tl.justify(mJustificationMode, (right - left - indentWidth).toFloat())
                tl.draw(canvas, x.toFloat(), ltop, lbaseline, lbottom)
            }
        }
        TextLine.recycle(tl)
    }

    open fun drawBackground(canvas: Canvas, firstLine: Int, lastLine: Int) {
        // Not ported: Android high-contrast background drawing depends on Canvas accessibility state.
        val buffer = mText as? Spanned ?: return
        val spanSet = mLineBackgroundSpans ?: SpanSet(LineBackgroundSpan::class).also { mLineBackgroundSpans = it }
        val textLength = buffer.length
        spanSet.init(buffer, 0, textLength)
        if (spanSet.numberOfSpans > 0) {
            var previousLineBottom = getLineTop(firstLine)
            var previousLineEnd = getLineStart(firstLine)
            val spans = ArrayList<LineBackgroundSpan>()
            val paint = paint
            var spanEnd = 0
            val width = mWidth
            for (i in firstLine..lastLine) {
                val start = previousLineEnd
                val end = getLineStart(i + 1)
                previousLineEnd = end
                val ltop = previousLineBottom
                val lbottom = getLineTop(i + 1)
                previousLineBottom = lbottom
                val lbaseline = lbottom - getLineDescent(i)
                if (end >= spanEnd) {
                    spanEnd = spanSet.getNextTransition(start, textLength)
                    spans.clear()
                    if (start != end || start == 0) {
                        for (j in 0 until spanSet.numberOfSpans) {
                            if (spanSet.spanStarts[j] >= end || spanSet.spanEnds[j] <= start) continue
                            spans.add(spanSet.spans[j])
                        }
                    }
                }
                for (span in spans) {
                    span.drawBackground(canvas, paint, 0, width, ltop, lbaseline, lbottom, buffer, start, end, i)
                }
            }
        }
        spanSet.recycle()
    }

    open fun getLineRangeForDraw(canvas: Canvas): Long {
        if (!canvas.getClipBounds(sTempRect)) return TextUtils.packRangeInLong(0, -1)
        val top = maxOf(sTempRect.top, 0)
        val bottom = minOf(getLineTop(lineCount), sTempRect.bottom)
        if (top >= bottom) return TextUtils.packRangeInLong(0, -1)
        return TextUtils.packRangeInLong(getLineForVertical(top), getLineForVertical(bottom))
    }

    private fun getLineStartPos(line: Int, left: Int, right: Int): Int {
        val dir = getParagraphDirection(line)
        val align = relativeAlignment(getParagraphAlignment(line), dir)
        if (align == Alignment.ALIGN_NORMAL) {
            return if (dir == DIR_LEFT_TO_RIGHT) left + getIndentAdjust(line, Alignment.ALIGN_LEFT)
                else right + getIndentAdjust(line, Alignment.ALIGN_RIGHT)
        }
        val start = getLineStart(line)
        val spanned = mText as? Spanned
        var tabStops: TabStops? = null
        if (spanned != null && getLineContainsTab(line)) {
            val spanEnd = spanned.nextSpanTransition(start, spanned.length, TabStopSpan::class)
            val tabSpans = getParagraphSpans(spanned, start, spanEnd, TabStopSpan::class)
            if (tabSpans.isNotEmpty()) tabStops = TabStops(TAB_INCREMENT, tabSpans)
        }
        val max = getLineExtent(line, tabStops, false).toInt()
        return if (align == Alignment.ALIGN_OPPOSITE) {
            if (dir == DIR_LEFT_TO_RIGHT) right - max + getIndentAdjust(line, Alignment.ALIGN_RIGHT)
            else left - max + getIndentAdjust(line, Alignment.ALIGN_LEFT)
        } else {
            // Java evaluates the addition on the right of the shift first.
            (left + right - (max and 1.inv())) shr (1 + getIndentAdjust(line, Alignment.ALIGN_CENTER))
        }
    }

    fun increaseWidthTo(wid: Int) {
        if (wid < mWidth) throw RuntimeException("attempted to reduce Layout width")
        mWidth = wid
    }

    open val height: Int get() = getLineTop(lineCount)
    open fun getHeight(cap: Boolean): Int = height
    abstract val lineCount: Int

    open fun computeDrawingBoundingBox(): RectF {
        var left = 0f
        var right = 0f
        var top = 0f
        var bottom = 0f
        val tl = TextLine.obtain()
        val rectF = RectF()
        for (line in 0 until lineCount) {
            rectF.setEmpty()
            val start = getLineStart(line)
            val end = getLineVisibleEnd(line)
            val hasTabs = getLineContainsTab(line)
            val tabStops = getTabStops(start, end, hasTabs)
            val directions = getLineDirections(line) ?: continue
            val dir = getParagraphDirection(line)
            val paint = mWorkPaint
            paint.set(this.paint)
            paint.startHyphenEdit = getStartHyphenEdit(line)
            paint.endHyphenEdit = getEndHyphenEdit(line)
            tl.set(paint, text, start, end, dir, directions, hasTabs, tabStops,
                getEllipsisStart(line), getEllipsisStart(line) + getEllipsisCount(line), isFallbackLineSpacingEnabled)
            if (isJustificationRequired(line)) tl.justify(mJustificationMode, getJustifyWidth(line))
            tl.metrics(null, rectF, false, null)

            var lineLeft = rectF.left
            var lineRight = rectF.right
            val lineTop = rectF.top + getLineBaseline(line)
            val lineBottom = rectF.bottom + getLineBaseline(line)
            if (getParagraphDirection(line) == DIR_RIGHT_TO_LEFT) {
                lineLeft += width
                lineRight += width
            }
            if (line == 0) {
                left = lineLeft
                right = lineRight
                top = lineTop
                bottom = lineBottom
            } else {
                left = minOf(left, lineLeft)
                right = maxOf(right, lineRight)
                top = minOf(top, lineTop)
                bottom = maxOf(bottom, lineBottom)
            }
        }
        TextLine.recycle(tl)
        return RectF(left, top, right, bottom)
    }

    open fun getLineBounds(line: Int, bounds: Rect?): Int {
        if (bounds != null) {
            bounds.left = 0
            bounds.top = getLineTop(line)
            bounds.right = mWidth
            bounds.bottom = getLineTop(line + 1)
        }
        return getLineBaseline(line)
    }

    abstract fun getLineTop(line: Int): Int
    abstract fun getLineDescent(line: Int): Int
    abstract fun getLineStart(line: Int): Int
    abstract fun getParagraphDirection(line: Int): Int
    abstract fun getLineContainsTab(line: Int): Boolean
    abstract fun getLineDirections(line: Int): Directions?
    abstract val topPadding: Int
    abstract val bottomPadding: Int
    open fun getStartHyphenEdit(line: Int): Int = Paint.START_HYPHEN_EDIT_NO_EDIT
    open fun getEndHyphenEdit(line: Int): Int = Paint.END_HYPHEN_EDIT_NO_EDIT
    open fun getIndentAdjust(line: Int, alignment: Alignment): Int = 0

    open fun isLevelBoundary(offset: Int): Boolean {
        val line = getLineForOffset(offset)
        val dirs = getLineDirections(line)!!
        if (dirs === DIRS_ALL_LEFT_TO_RIGHT || dirs === DIRS_ALL_RIGHT_TO_LEFT) return false
        val lineStart = getLineStart(line)
        val lineEnd = getLineEnd(line)
        if (offset == lineStart || offset == lineEnd) {
            val paraLevel = if (getParagraphDirection(line) == 1) 0 else 1
            val runIndex = if (offset == lineStart) 0 else dirs.runCount - 1
            return dirs.getRunLevel(runIndex) != paraLevel
        }
        for (i in 0 until dirs.runCount) {
            if (offset - lineStart == dirs.getRunStart(i)) return true
        }
        return false
    }

    open fun isRtlCharAt(offset: Int): Boolean {
        val line = getLineForOffset(offset)
        val dirs = getLineDirections(line)!!
        if (dirs === DIRS_ALL_LEFT_TO_RIGHT) return false
        if (dirs === DIRS_ALL_RIGHT_TO_LEFT) return true
        val lineStart = getLineStart(line)
        for (i in 0 until dirs.runCount) {
            val start = lineStart + dirs.getRunStart(i)
            val limit = start + dirs.getRunLength(i)
            if (offset in start until limit) return dirs.isRunRtl(i)
        }
        return false
    }

    open fun getRunRange(offset: Int): Long {
        val line = getLineForOffset(offset)
        val dirs = getLineDirections(line)!!
        if (dirs === DIRS_ALL_LEFT_TO_RIGHT || dirs === DIRS_ALL_RIGHT_TO_LEFT) return TextUtils.packRangeInLong(0, getLineEnd(line))
        val lineStart = getLineStart(line)
        for (i in 0 until dirs.runCount) {
            val start = lineStart + dirs.getRunStart(i)
            val limit = start + dirs.getRunLength(i)
            if (offset in start until limit) return TextUtils.packRangeInLong(start, limit)
        }
        return TextUtils.packRangeInLong(0, getLineEnd(line))
    }

    open fun primaryIsTrailingPrevious(offset: Int): Boolean {
        val line = getLineForOffset(offset)
        val lineStart = getLineStart(line)
        val lineEnd = getLineEnd(line)
        val dirs = getLineDirections(line)!!
        var levelAt = -1
        for (i in 0 until dirs.runCount) {
            val start = lineStart + dirs.getRunStart(i)
            val limit = minOf(start + dirs.getRunLength(i), lineEnd)
            if (offset in start until limit) {
                // A character within the run has the same level as its predecessor.
                if (offset > start) return false
                levelAt = dirs.getRunLevel(i)
                break
            }
        }
        val paraLevel = if (getParagraphDirection(line) == 1) 0 else 1
        if (levelAt == -1) levelAt = paraLevel
        var levelBefore = -1
        if (offset == lineStart) {
            levelBefore = paraLevel
        } else {
            val previous = offset - 1
            for (i in 0 until dirs.runCount) {
                val start = lineStart + dirs.getRunStart(i)
                val limit = minOf(start + dirs.getRunLength(i), lineEnd)
                if (previous in start until limit) {
                    levelBefore = dirs.getRunLevel(i)
                    break
                }
            }
        }
        return levelBefore < levelAt
    }

    open fun primaryIsTrailingPreviousAllLineOffsets(line: Int): BooleanArray {
        val lineStart = getLineStart(line)
        val lineEnd = getLineEnd(line)
        val dirs = getLineDirections(line)!!
        val trailing = BooleanArray(lineEnd - lineStart + 1)
        val level = ByteArray(lineEnd - lineStart + 1)
        for (i in 0 until dirs.runCount) {
            val start = lineStart + dirs.getRunStart(i)
            val limit = minOf(start + dirs.getRunLength(i), lineEnd)
            if (limit == start) continue
            level[limit - lineStart - 1] = dirs.getRunLevel(i).toByte()
        }
        for (i in 0 until dirs.runCount) {
            val start = dirs.getRunStart(i)
            val currentLevel = dirs.getRunLevel(i)
            trailing[start] = currentLevel > if (start == 0) {
                if (getParagraphDirection(line) == 1) 0 else 1
            } else level[start - 1].toInt()
        }
        return trailing
    }

    open fun getPrimaryHorizontal(offset: Int): Float = getPrimaryHorizontal(offset, false)
    open fun getPrimaryHorizontal(offset: Int, clamped: Boolean): Float =
        getHorizontal(offset, primaryIsTrailingPrevious(offset), getLineForOffset(offset), clamped)

    open fun getSecondaryHorizontal(offset: Int): Float = getSecondaryHorizontal(offset, false)
    open fun getSecondaryHorizontal(offset: Int, clamped: Boolean): Float =
        getHorizontal(offset, !primaryIsTrailingPrevious(offset), getLineForOffset(offset), clamped)

    private fun getTabStops(start: Int, end: Int, hasTab: Boolean): TabStops? {
        val spanned = mText as? Spanned
        if (hasTab && spanned != null) {
            val tabs = getParagraphSpans(spanned, start, end, TabStopSpan::class)
            if (tabs.isNotEmpty()) return TabStops(TAB_INCREMENT, tabs)
        }
        return null
    }

    private fun getHorizontal(offset: Int, trailing: Boolean, line: Int, clamped: Boolean): Float {
        val start = getLineStart(line)
        val end = getLineEnd(line)
        val hasTab = getLineContainsTab(line)
        val tabStops = getTabStops(start, end, hasTab)
        val tl = TextLine.obtain()
        tl.set(paint, text, start, end, getParagraphDirection(line), getLineDirections(line), hasTab, tabStops,
            getEllipsisStart(line), getEllipsisStart(line) + getEllipsisCount(line), isFallbackLineSpacingEnabled)
        var wid = tl.measure(offset - start, trailing, null, null, null)
        TextLine.recycle(tl)
        if (clamped && wid > mWidth) wid = mWidth.toFloat()
        return getLineStartPos(line, getParagraphLeft(line), getParagraphRight(line)) + wid
    }

    private fun getLineHorizontals(line: Int, clamped: Boolean, primary: Boolean): FloatArray {
        val start = getLineStart(line)
        val end = getLineEnd(line)
        val hasTab = getLineContainsTab(line)
        val tabStops = getTabStops(start, end, hasTab)
        val tl = TextLine.obtain()
        tl.set(paint, text, start, end, getParagraphDirection(line), getLineDirections(line), hasTab, tabStops,
            getEllipsisStart(line), getEllipsisStart(line) + getEllipsisCount(line), isFallbackLineSpacingEnabled)
        val trailings = primaryIsTrailingPreviousAllLineOffsets(line)
        if (!primary) {
            for (i in trailings.indices) trailings[i] = !trailings[i]
        }
        val wid = tl.measureAllOffsets(trailings, null)
        TextLine.recycle(tl)
        if (clamped) {
            for (i in wid.indices) if (wid[i] > mWidth) wid[i] = mWidth.toFloat()
        }
        val lineStartPos = getLineStartPos(line, getParagraphLeft(line), getParagraphRight(line))
        return FloatArray(end - start + 1) { lineStartPos + wid[it] }
    }

    private fun fillHorizontalBoundsForLine(line: Int, horizontalBounds: FloatArray) {
        val start = getLineStart(line)
        val end = getLineEnd(line)
        val hasTab = getLineContainsTab(line)
        val tabStops = getTabStops(start, end, hasTab)
        val tl = TextLine.obtain()
        tl.set(paint, text, start, end, getParagraphDirection(line), getLineDirections(line), hasTab, tabStops,
            getEllipsisStart(line), getEllipsisStart(line) + getEllipsisCount(line), isFallbackLineSpacingEnabled)
        tl.measureAllBounds(horizontalBounds, null)
        TextLine.recycle(tl)
    }

    open fun fillCharacterBounds(start: Int, end: Int, bounds: FloatArray, boundsStart: Int) {
        if (start < 0 || end < start || end > text.length) {
            throw IndexOutOfBoundsException("given range: $start, $end is out of the text range: 0, ${text.length}")
        }
        val neededLength = 4 * (end - start)
        if (neededLength > bounds.size - boundsStart) {
            throw IndexOutOfBoundsException(
                "bounds doesn't have enough space to store the result, needed: $neededLength had: ${bounds.size - boundsStart}",
            )
        }
        if (start == end) return
        val startLine = getLineForOffset(start)
        val endLine = getLineForOffset(end - 1)
        var horizontalBounds = FloatArray(0)
        for (line in startLine..endLine) {
            val lineStart = getLineStart(line)
            val lineEnd = getLineEnd(line)
            val lineLength = lineEnd - lineStart
            if (horizontalBounds.size < 2 * lineLength) horizontalBounds = FloatArray(2 * lineLength)
            fillHorizontalBoundsForLine(line, horizontalBounds)
            val lineStartPos = getLineStartPos(line, getParagraphLeft(line), getParagraphRight(line))
            val lineTop = getLineTop(line).toFloat()
            val lineBottom = getLineBottom(line).toFloat()
            for (index in maxOf(start, lineStart) until minOf(end, lineEnd)) {
                val offset = index - lineStart
                val boundsIndex = boundsStart + 4 * (index - start)
                bounds[boundsIndex] = horizontalBounds[offset * 2] + lineStartPos
                bounds[boundsIndex + 1] = lineTop
                bounds[boundsIndex + 2] = horizontalBounds[offset * 2 + 1] + lineStartPos
                bounds[boundsIndex + 3] = lineBottom
            }
        }
    }

    open fun getLineLeft(line: Int): Float = when (absoluteAlignment(line)) {
        Alignment.ALIGN_CENTER -> floor(getParagraphLeft(line) + (mWidth - getLineMax(line)) / 2)
        Alignment.ALIGN_RIGHT -> mWidth - getLineMax(line)
        else -> 0f
    }

    open fun getLineRight(line: Int): Float = when (absoluteAlignment(line)) {
        Alignment.ALIGN_CENTER -> ceil(getParagraphRight(line) - (mWidth - getLineMax(line)) / 2)
        Alignment.ALIGN_RIGHT -> mWidth.toFloat()
        else -> getLineMax(line)
    }

    private fun absoluteAlignment(line: Int): Alignment {
        val dir = getParagraphDirection(line)
        return when (getParagraphAlignment(line) ?: Alignment.ALIGN_CENTER) {
            Alignment.ALIGN_NORMAL -> if (dir == DIR_RIGHT_TO_LEFT) Alignment.ALIGN_RIGHT else Alignment.ALIGN_LEFT
            Alignment.ALIGN_OPPOSITE -> if (dir == DIR_RIGHT_TO_LEFT) Alignment.ALIGN_LEFT else Alignment.ALIGN_RIGHT
            Alignment.ALIGN_CENTER -> Alignment.ALIGN_CENTER
            Alignment.ALIGN_RIGHT -> Alignment.ALIGN_RIGHT
            Alignment.ALIGN_LEFT -> Alignment.ALIGN_LEFT
        }
    }

    open fun getLineMax(line: Int): Float = getParagraphLeadingMargin(line) + abs(getLineExtent(line, false))
    open fun getLineWidth(line: Int): Float = getParagraphLeadingMargin(line) + abs(getLineExtent(line, true))

    private fun getLineExtent(line: Int, full: Boolean): Float {
        val start = getLineStart(line)
        val end = if (full) getLineEnd(line) else getLineVisibleEnd(line)
        val tabStops = getTabStops(start, end, getLineContainsTab(line))
        if (getLineDirections(line) == null) return 0f
        return getLineExtent(line, tabStops, full)
    }

    open fun getLineLetterSpacingUnitCount(line: Int, includeTrailingWhitespace: Boolean): Int {
        val start = getLineStart(line)
        val end = if (includeTrailingWhitespace) getLineEnd(line) else getLineVisibleEnd(line, start, getLineEnd(line), false)
        val directions = getLineDirections(line) ?: return 0
        val tl = TextLine.obtain()
        val paint = mWorkPaint
        paint.set(this.paint)
        paint.startHyphenEdit = getStartHyphenEdit(line)
        paint.endHyphenEdit = getEndHyphenEdit(line)
        tl.set(paint, text, start, end, getParagraphDirection(line), directions, false, null,
            getEllipsisStart(line), getEllipsisStart(line) + getEllipsisCount(line), isFallbackLineSpacingEnabled)
        val info = mLineInfo ?: TextLine.LineInfo().also { mLineInfo = it }
        info.clusterCount = 0
        tl.metrics(null, null, mUseBoundsForWidth, info)
        TextLine.recycle(tl)
        return info.clusterCount
    }

    private fun getLineExtent(line: Int, tabStops: TabStops?, full: Boolean): Float {
        val start = getLineStart(line)
        val end = if (full) getLineEnd(line) else getLineVisibleEnd(line)
        val tl = TextLine.obtain()
        val paint = mWorkPaint
        paint.set(this.paint)
        paint.startHyphenEdit = getStartHyphenEdit(line)
        paint.endHyphenEdit = getEndHyphenEdit(line)
        tl.set(paint, text, start, end, getParagraphDirection(line), getLineDirections(line), getLineContainsTab(line), tabStops,
            getEllipsisStart(line), getEllipsisStart(line) + getEllipsisCount(line), isFallbackLineSpacingEnabled)
        if (isJustificationRequired(line)) tl.justify(mJustificationMode, getJustifyWidth(line))
        val width = tl.metrics(null, null, mUseBoundsForWidth, null)
        TextLine.recycle(tl)
        return width
    }

    open fun getLineForVertical(vertical: Int): Int {
        var high = lineCount
        var low = -1
        while (high - low > 1) {
            val guess = (high + low) / 2
            if (getLineTop(guess) > vertical) high = guess else low = guess
        }
        return maxOf(0, low)
    }

    open fun getLineForOffset(offset: Int): Int {
        var high = lineCount
        var low = -1
        while (high - low > 1) {
            val guess = (high + low) / 2
            if (getLineStart(guess) > offset) high = guess else low = guess
        }
        return maxOf(0, low)
    }

    open fun getOffsetForHorizontal(line: Int, horiz: Float): Int = getOffsetForHorizontal(line, horiz, true)

    open fun getOffsetForHorizontal(line: Int, horiz: Float, primary: Boolean): Int {
        val lineEndOffset = getLineEnd(line)
        val lineStartOffset = getLineStart(line)
        val dirs = getLineDirections(line)!!
        val tl = TextLine.obtain()
        // Tabs do not affect TextLine's cursor movement.
        tl.set(paint, text, lineStartOffset, lineEndOffset, getParagraphDirection(line), dirs, false, null,
            getEllipsisStart(line), getEllipsisStart(line) + getEllipsisCount(line), isFallbackLineSpacingEnabled)
        val horizontal = HorizontalMeasurementProvider(line, primary)
        val max = if (line == lineCount - 1) lineEndOffset else
            tl.getOffsetToLeftRightOf(lineEndOffset - lineStartOffset, !isRtlCharAt(lineEndOffset - 1)) + lineStartOffset
        var best = lineStartOffset
        var bestdist = abs(horizontal.get(lineStartOffset) - horiz)

        for (i in 0 until dirs.runCount) {
            val here = lineStartOffset + dirs.getRunStart(i)
            val there = minOf(here + dirs.getRunLength(i), max)
            val isRtl = dirs.isRunRtl(i)
            val swap = if (isRtl) -1 else 1
            var high = there
            var low = here
            while (high - low > 1) {
                val guess = (high + low) / 2
                val adguess = getOffsetAtStartOf(guess)
                if (horizontal.get(adguess) * swap >= horiz * swap) high = guess else low = guess
            }
            if (low < here + 1) low = here + 1
            if (low < there) {
                val aft = tl.getOffsetToLeftRightOf(low - lineStartOffset, isRtl) + lineStartOffset
                low = tl.getOffsetToLeftRightOf(aft - lineStartOffset, !isRtl) + lineStartOffset
                if (low >= here && low < there) {
                    var dist = abs(horizontal.get(low) - horiz)
                    if (aft < there) {
                        val other = abs(horizontal.get(aft) - horiz)
                        if (other < dist) {
                            dist = other
                            low = aft
                        }
                    }
                    if (dist < bestdist) {
                        bestdist = dist
                        best = low
                    }
                }
            }
            val dist = abs(horizontal.get(here) - horiz)
            if (dist < bestdist) {
                bestdist = dist
                best = here
            }
        }
        if (abs(horizontal.get(max) - horiz) <= bestdist) best = max
        TextLine.recycle(tl)
        return best
    }

    private inner class HorizontalMeasurementProvider(line: Int, private val mPrimary: Boolean) {
        private val mHorizontals = if (getLineDirections(line) === DIRS_ALL_LEFT_TO_RIGHT) null else
            getLineHorizontals(line, false, mPrimary)
        private val mLineStartOffset = if (mHorizontals == null) 0 else getLineStart(line)

        fun get(offset: Int): Float {
            val index = offset - mLineStartOffset
            val horizontals = mHorizontals
            return if (horizontals == null || index !in horizontals.indices) {
                if (mPrimary) getPrimaryHorizontal(offset) else getSecondaryHorizontal(offset)
            } else horizontals[index]
        }
    }

    open fun getRangeForRect(area: RectF, segmentFinder: SegmentFinder, inclusionStrategy: TextInclusionStrategy): IntArray? {
        var startLine = getLineForVertical(area.top.toInt())
        if (area.top > getLineBottom(startLine, false)) {
            startLine++
            if (startLine >= lineCount) return null
        }
        var endLine = getLineForVertical(area.bottom.toInt())
        if ((endLine == 0 && area.bottom < getLineTop(0)) || endLine < startLine) return null

        var start = getStartOrEndOffsetForAreaWithinLine(startLine, area, segmentFinder, inclusionStrategy, true)
        while (start == -1 && startLine < endLine) {
            startLine++
            start = getStartOrEndOffsetForAreaWithinLine(startLine, area, segmentFinder, inclusionStrategy, true)
        }
        if (start == -1) return null
        var end = getStartOrEndOffsetForAreaWithinLine(endLine, area, segmentFinder, inclusionStrategy, false)
        while (end == -1 && startLine < endLine) {
            endLine--
            end = getStartOrEndOffsetForAreaWithinLine(endLine, area, segmentFinder, inclusionStrategy, false)
        }
        if (end == -1) return null
        // Include the rest of any segment that straddles multiple runs or lines.
        return intArrayOf(segmentFinder.previousStartBoundary(start + 1), segmentFinder.nextEndBoundary(end - 1))
    }

    private fun getStartOrEndOffsetForAreaWithinLine(
        line: Int, area: RectF, segmentFinder: SegmentFinder, inclusionStrategy: TextInclusionStrategy, getStart: Boolean,
    ): Int {
        val lineTop = getLineTop(line)
        val lineBottom = getLineBottom(line, false)
        val lineStartOffset = getLineStart(line)
        val lineEndOffset = getLineEnd(line)
        if (lineStartOffset == lineEndOffset) return -1
        val horizontalBounds = FloatArray(2 * (lineEndOffset - lineStartOffset))
        fillHorizontalBoundsForLine(line, horizontalBounds)
        val lineStartPos = getLineStartPos(line, getParagraphLeft(line), getParagraphRight(line))
        val directions = getLineDirections(line)!!
        val runIndices = 0 until directions.runCount
        for (runIndex in if (getStart) runIndices else runIndices.reversed()) {
            val runStartOffset = directions.getRunStart(runIndex)
            val runEndOffset = minOf(runStartOffset + directions.getRunLength(runIndex), lineEndOffset - lineStartOffset)
            val isRtl = directions.isRunRtl(runIndex)
            val runLeft = lineStartPos + horizontalBounds[2 * (if (isRtl) runEndOffset - 1 else runStartOffset)]
            val runRight = lineStartPos + horizontalBounds[2 * (if (isRtl) runStartOffset else runEndOffset - 1) + 1]
            val result = if (getStart) {
                getStartOffsetForAreaWithinRun(area, lineTop, lineBottom, lineStartOffset, lineStartPos, horizontalBounds,
                    runStartOffset, runEndOffset, runLeft, runRight, isRtl, segmentFinder, inclusionStrategy)
            } else {
                getEndOffsetForAreaWithinRun(area, lineTop, lineBottom, lineStartOffset, lineStartPos, horizontalBounds,
                    runStartOffset, runEndOffset, runLeft, runRight, isRtl, segmentFinder, inclusionStrategy)
            }
            if (result >= 0) return result
        }
        return -1
    }

    fun getLineEnd(line: Int): Int = getLineStart(line + 1)

    open fun getLineVisibleEnd(line: Int): Int = getLineVisibleEnd(line, getLineStart(line), getLineEnd(line), true)

    private fun getLineVisibleEnd(line: Int, start: Int, end: Int, trailingSpaceAtLastLineIsVisible: Boolean): Int {
        if (trailingSpaceAtLastLineIsVisible && line == lineCount - 1) return end
        var visibleEnd = end
        while (visibleEnd > start) {
            val ch = text[visibleEnd - 1]
            if (ch == '\n') return visibleEnd - 1
            if (!TextLine.isLineEndSpace(ch)) break
            visibleEnd--
        }
        return visibleEnd
    }

    fun getLineBottom(line: Int): Int = getLineBottom(line, true)
    open fun getLineBottom(line: Int, includeLineSpacing: Boolean): Int =
        if (includeLineSpacing) getLineTop(line + 1) else getLineTop(line + 1) - getLineExtra(line)

    fun getLineBaseline(line: Int): Int = getLineTop(line + 1) - getLineDescent(line)
    fun getLineAscent(line: Int): Int = getLineTop(line) - (getLineTop(line + 1) - getLineDescent(line))
    open fun getLineExtra(line: Int): Int = 0

    open fun getOffsetToLeftOf(offset: Int): Int = getOffsetToLeftRightOf(offset, true)
    open fun getOffsetToRightOf(offset: Int): Int = getOffsetToLeftRightOf(offset, false)

    private fun getOffsetToLeftRightOf(caret: Int, toLeft: Boolean): Int {
        var line = getLineForOffset(caret)
        var lineStart = getLineStart(line)
        var lineEnd = getLineEnd(line)
        var lineDir = getParagraphDirection(line)
        var lineChanged = false
        val advance = toLeft == (lineDir == DIR_RIGHT_TO_LEFT)
        var moveLeft = toLeft
        if (advance) {
            if (caret == lineEnd) {
                if (line < lineCount - 1) {
                    lineChanged = true
                    line++
                } else return caret
            }
        } else if (caret == lineStart) {
            if (line > 0) {
                lineChanged = true
                line--
            } else return caret
        }
        if (lineChanged) {
            lineStart = getLineStart(line)
            lineEnd = getLineEnd(line)
            val newDir = getParagraphDirection(line)
            if (newDir != lineDir) {
                moveLeft = !moveLeft
                lineDir = newDir
            }
        }
        val tl = TextLine.obtain()
        tl.set(paint, text, lineStart, lineEnd, lineDir, getLineDirections(line), false, null,
            getEllipsisStart(line), getEllipsisStart(line) + getEllipsisCount(line), isFallbackLineSpacingEnabled)
        val offset = lineStart + tl.getOffsetToLeftRightOf(caret - lineStart, moveLeft)
        TextLine.recycle(tl)
        return offset
    }

    private fun getOffsetAtStartOf(offset: Int): Int {
        if (offset == 0) return 0
        val text = text
        var adjusted = offset
        val c = text[offset]
        if (c in '\udc00'..'\udfff' && text[offset - 1] in '\ud800'..'\udbff') adjusted--
        if (text is Spanned) {
            val spans = text.getSpans(adjusted, adjusted, ReplacementSpan::class)
            for (span in spans) {
                val start = text.getSpanStart(span)
                val end = text.getSpanEnd(span)
                if (start < adjusted && end > adjusted) adjusted = start
            }
        }
        return adjusted
    }

    open fun shouldClampCursor(line: Int): Boolean = when (getParagraphAlignment(line)) {
        Alignment.ALIGN_LEFT -> true
        Alignment.ALIGN_NORMAL -> getParagraphDirection(line) > 0
        else -> false
    }

    open fun getCursorPath(point: Int, dest: Path, editingBuffer: CharSequence) {
        dest.reset()
        val line = getLineForOffset(point)
        val top = getLineTop(line)
        val bottom = getLineBottom(line, false)
        val h1 = maxOf(0.5f, getPrimaryHorizontal(point, shouldClampCursor(line)) - 0.5f)
        // Not ported: cursor adornments tracked by Android's View TextKeyListener.
        dest.moveTo(h1, top.toFloat())
        dest.lineTo(h1, bottom.toFloat())
    }

    private fun addSelection(line: Int, start: Int, end: Int, top: Int, bottom: Int, consumer: SelectionRectangleConsumer) {
        val lineStart = getLineStart(line)
        var lineEnd = getLineEnd(line)
        val dirs = getLineDirections(line)!!
        if (lineEnd > lineStart && text[lineEnd - 1] == '\n') lineEnd--
        for (i in 0 until dirs.runCount) {
            val here = lineStart + dirs.getRunStart(i)
            val there = minOf(here + dirs.getRunLength(i), lineEnd)
            if (start <= there && end >= here) {
                val st = maxOf(start, here)
                val en = minOf(end, there)
                if (st != en) {
                    val h1 = getHorizontal(st, false, line, false)
                    val h2 = getHorizontal(en, true, line, false)
                    val layout = if (dirs.isRunRtl(i)) TEXT_SELECTION_LAYOUT_RIGHT_TO_LEFT else TEXT_SELECTION_LAYOUT_LEFT_TO_RIGHT
                    consumer.accept(minOf(h1, h2), top.toFloat(), maxOf(h1, h2), bottom.toFloat(), layout)
                }
            }
        }
    }

    open fun getSelectionPath(start: Int, end: Int, dest: Path) {
        dest.reset()
        getSelection(start, end) { left, top, right, bottom, _ ->
            dest.addRect(left, top, right, bottom, Path.Direction.CW)
        }
    }

    fun getSelection(start: Int, end: Int, consumer: SelectionRectangleConsumer) {
        if (start == end) return
        val selectionStart = minOf(start, end)
        val selectionEnd = maxOf(start, end)
        val startline = getLineForOffset(selectionStart)
        val endline = getLineForOffset(selectionEnd)
        var top = getLineTop(startline)
        var bottom = getLineBottom(endline, false)
        if (startline == endline) {
            addSelection(startline, selectionStart, selectionEnd, top, bottom, consumer)
        } else {
            val width = mWidth.toFloat()
            addSelection(startline, selectionStart, getLineEnd(startline), top, getLineBottom(startline), consumer)
            if (getParagraphDirection(startline) == DIR_RIGHT_TO_LEFT) {
                consumer.accept(getLineLeft(startline), top.toFloat(), 0f, getLineBottom(startline).toFloat(), TEXT_SELECTION_LAYOUT_RIGHT_TO_LEFT)
            } else {
                consumer.accept(getLineRight(startline), top.toFloat(), width, getLineBottom(startline).toFloat(), TEXT_SELECTION_LAYOUT_LEFT_TO_RIGHT)
            }
            for (i in startline + 1 until endline) {
                top = getLineTop(i)
                bottom = getLineBottom(i)
                val direction = if (getParagraphDirection(i) == DIR_RIGHT_TO_LEFT) TEXT_SELECTION_LAYOUT_RIGHT_TO_LEFT
                    else TEXT_SELECTION_LAYOUT_LEFT_TO_RIGHT
                consumer.accept(0f, top.toFloat(), width, bottom.toFloat(), direction)
            }
            top = getLineTop(endline)
            bottom = getLineBottom(endline, false)
            addSelection(endline, getLineStart(endline), selectionEnd, top, bottom, consumer)
            if (getParagraphDirection(endline) == DIR_RIGHT_TO_LEFT) {
                consumer.accept(width, top.toFloat(), getLineRight(endline), bottom.toFloat(), TEXT_SELECTION_LAYOUT_RIGHT_TO_LEFT)
            } else {
                consumer.accept(0f, top.toFloat(), getLineLeft(endline), bottom.toFloat(), TEXT_SELECTION_LAYOUT_LEFT_TO_RIGHT)
            }
        }
    }

    fun getParagraphAlignment(line: Int): Alignment? {
        val spanned = mText as? Spanned
        if (spanned != null) {
            val spans = getParagraphSpans(spanned, getLineStart(line), getLineEnd(line), AlignmentSpan::class)
            if (spans.isNotEmpty()) return spans.last().alignment
        }
        return mAlignment
    }

    fun getParagraphLeft(line: Int): Int =
        if (getParagraphDirection(line) == DIR_RIGHT_TO_LEFT || !mSpannedText) 0 else getParagraphLeadingMargin(line)

    fun getParagraphRight(line: Int): Int =
        if (getParagraphDirection(line) == DIR_LEFT_TO_RIGHT || !mSpannedText) mWidth else mWidth - getParagraphLeadingMargin(line)

    private fun getParagraphLeadingMargin(line: Int): Int {
        val spanned = mText as? Spanned ?: return 0
        val lineStart = getLineStart(line)
        val lineEnd = getLineEnd(line)
        val spanEnd = spanned.nextSpanTransition(lineStart, lineEnd, LeadingMarginSpan::class)
        val spans = getParagraphSpans(spanned, lineStart, spanEnd, LeadingMarginSpan::class)
        if (spans.isEmpty()) return 0
        var margin = 0
        var useFirstLineMargin = lineStart == 0 || spanned[lineStart - 1] == '\n'
        for (span in spans) {
            if (span is LeadingMarginSpan2) {
                val spanLine = getLineForOffset(spanned.getSpanStart(span))
                useFirstLineMargin = useFirstLineMargin or (line < spanLine + span.leadingMarginLineCount)
            }
        }
        for (span in spans) margin += span.getLeadingMargin(useFirstLineMargin)
        return margin
    }

    open class TabStops(increment: Float, spans: Array<out Any>?) {
        private var mStops: FloatArray? = null
        private var mNumStops = 0
        private var mIncrement = 0f

        init {
            reset(increment, spans)
        }

        open fun reset(increment: Float, spans: Array<out Any>?) {
            mIncrement = increment
            var ns = 0
            if (spans != null) {
                var stops = mStops
                for (span in spans) {
                    if (span is TabStopSpan) {
                        if (stops == null) stops = FloatArray(10)
                        else if (ns == stops.size) stops = stops.copyOf(ns * 2)
                        stops[ns++] = span.tabStop.toFloat()
                    }
                }
                if (ns > 1) stops!!.sort(0, ns)
                mStops = stops
            }
            mNumStops = ns
        }

        open fun nextTab(h: Float): Float {
            for (i in 0 until mNumStops) {
                val stop = mStops!![i]
                if (stop > h) return stop
            }
            return nextDefaultStop(h, mIncrement)
        }

        companion object {
            fun nextDefaultStop(h: Float, inc: Float): Float = ((h + inc) / inc).toInt() * inc
        }
    }

    protected val isSpanned: Boolean get() = mSpannedText

    private fun ellipsize(start: Int, end: Int, line: Int, dest: CharArray, destoff: Int, method: TextUtils.TruncateAt) {
        val ellipsisCount = getEllipsisCount(line)
        if (ellipsisCount == 0) return
        val ellipsisStart = getEllipsisStart(line)
        val lineStart = getLineStart(line)
        val ellipsisString = TextUtils.getEllipsisString(method)
        val ellipsisStringLen = ellipsisString.length
        val useEllipsisString = ellipsisCount >= ellipsisStringLen
        val min = maxOf(0, start - ellipsisStart - lineStart)
        val max = minOf(ellipsisCount, end - ellipsisStart - lineStart)
        for (i in min until max) {
            val c = if (useEllipsisString && i < ellipsisStringLen) ellipsisString[i] else TextUtils.ELLIPSIS_FILLER
            val a = i + ellipsisStart + lineStart
            dest[destoff + a - start] = c
        }
    }

    open class Directions(dirs: IntArray) {
        var mDirections = dirs
        open val runCount: Int get() = mDirections.size / 2
        open fun getRunStart(runIndex: Int): Int = mDirections[runIndex * 2]
        open fun getRunLength(runIndex: Int): Int = mDirections[runIndex * 2 + 1] and RUN_LENGTH_MASK
        open fun getRunLevel(runIndex: Int): Int = (mDirections[runIndex * 2 + 1] ushr RUN_LEVEL_SHIFT) and RUN_LEVEL_MASK
        open fun isRunRtl(runIndex: Int): Boolean = (mDirections[runIndex * 2 + 1] and RUN_RTL_FLAG) != 0
    }

    abstract fun getEllipsisStart(line: Int): Int
    abstract fun getEllipsisCount(line: Int): Int

    open class Ellipsizer(s: CharSequence) : CharSequence, GetChars {
        var mText = s
        lateinit var mLayout: Layout
        var mWidth = 0
        lateinit var mMethod: TextUtils.TruncateAt

        override fun get(index: Int): Char {
            val buf = TextUtils.obtain(1)
            getChars(index, index + 1, buf, 0)
            val ret = buf[0]
            TextUtils.recycle(buf)
            return ret
        }

        override fun getChars(start: Int, end: Int, dest: CharArray, destoff: Int) {
            val line1 = mLayout.getLineForOffset(start)
            val line2 = mLayout.getLineForOffset(end)
            TextUtils.getChars(mText, start, end, dest, destoff)
            for (i in line1..line2) mLayout.ellipsize(start, end, i, dest, destoff, mMethod)
        }

        override val length: Int get() = mText.length

        override fun subSequence(start: Int, end: Int): CharSequence {
            val s = CharArray(end - start)
            getChars(start, end, s, 0)
            return s.concatToString()
        }

        override fun toString(): String {
            val s = CharArray(length)
            getChars(0, length, s, 0)
            return s.concatToString()
        }
    }

    open class SpannedEllipsizer(display: CharSequence) : Ellipsizer(display), Spanned {
        private val mSpanned = display as Spanned
        override fun <T : Any> getSpans(start: Int, end: Int, type: KClass<T>): Array<T> = mSpanned.getSpans(start, end, type)
        override fun getSpanStart(tag: Any): Int = mSpanned.getSpanStart(tag)
        override fun getSpanEnd(tag: Any): Int = mSpanned.getSpanEnd(tag)
        override fun getSpanFlags(tag: Any): Int = mSpanned.getSpanFlags(tag)
        override fun nextSpanTransition(start: Int, limit: Int, type: KClass<*>?): Int = mSpanned.nextSpanTransition(start, limit, type)

        override fun subSequence(start: Int, end: Int): CharSequence {
            val s = CharArray(end - start)
            getChars(start, end, s, 0)
            val ss = SpannableString(s.concatToString())
            TextUtils.copySpansFrom(mSpanned, start, end, Any::class, ss, 0)
            return ss
        }
    }

    enum class Alignment {
        ALIGN_NORMAL, ALIGN_OPPOSITE, ALIGN_CENTER, ALIGN_LEFT, ALIGN_RIGHT,
    }

    fun interface SelectionRectangleConsumer {
        fun accept(left: Float, top: Float, right: Float, bottom: Float, textSelectionLayout: Int)
    }

    fun interface TextInclusionStrategy {
        fun isSegmentInside(segmentBounds: RectF, area: RectF): Boolean
    }

    class Builder {
        constructor(text: CharSequence, start: Int, end: Int, paint: TextPaint, width: Int) {
            mText = text
            mStart = start
            mEnd = end
            mPaint = paint
            mWidth = width
            mEllipsizedWidth = width
        }

        fun setAlignment(alignment: Alignment): Builder {
            mAlignment = alignment
            return this
        }

        fun setTextDirectionHeuristic(textDirection: TextDirectionHeuristic): Builder {
            mTextDir = textDirection
            return this
        }

        fun setLineSpacingAmount(amount: Float): Builder {
            mSpacingAdd = amount
            return this
        }

        fun setLineSpacingMultiplier(multiplier: Float): Builder {
            mSpacingMult = multiplier
            return this
        }

        fun setFontPaddingIncluded(includeFontPadding: Boolean): Builder {
            mIncludePad = includeFontPadding
            return this
        }

        fun setFallbackLineSpacingEnabled(fallbackLineSpacing: Boolean): Builder {
            mFallbackLineSpacing = fallbackLineSpacing
            return this
        }

        fun setEllipsizedWidth(ellipsizeWidth: Int): Builder {
            mEllipsizedWidth = ellipsizeWidth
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

        fun setLeftIndents(leftIndents: IntArray?): Builder {
            mLeftIndents = leftIndents
            return this
        }

        fun setRightIndents(rightIndents: IntArray?): Builder {
            mRightIndents = rightIndents
            return this
        }

        fun setJustificationMode(justificationMode: Int): Builder {
            mJustificationMode = justificationMode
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

        fun setMinimumFontMetrics(minimumFontMetrics: Paint.FontMetrics?): Builder {
            mMinimumFontMetrics = minimumFontMetrics
            return this
        }

        private fun isBoring(): BoringLayout.Metrics? {
            // BoringLayout supports only the entire text.
            if (mStart != 0 || mEnd != mText.length) return null
            val metrics = BoringLayout.isBoring(mText, mPaint, mTextDir, mFallbackLineSpacing, mMinimumFontMetrics, null)
                ?: return null
            if (metrics.width <= mWidth || mEllipsize != null) return metrics
            return null
        }

        fun build(): Layout {
            val metrics = isBoring()
            if (metrics == null) {
                return StaticLayout.Builder.obtain(mText, mStart, mEnd, mPaint, mWidth)
                    .setAlignment(mAlignment)
                    .setLineSpacing(mSpacingAdd, mSpacingMult)
                    .setTextDirection(mTextDir)
                    .setIncludePad(mIncludePad)
                    .setUseLineSpacingFromFallbacks(mFallbackLineSpacing)
                    .setEllipsizedWidth(mEllipsizedWidth)
                    .setEllipsize(mEllipsize)
                    .setMaxLines(mMaxLines)
                    .setBreakStrategy(mBreakStrategy)
                    .setHyphenationFrequency(mHyphenationFrequency)
                    .setIndents(mLeftIndents, mRightIndents)
                    .setJustificationMode(mJustificationMode)
                    .setLineBreakConfig(mLineBreakConfig)
                    .setUseBoundsForWidth(mUseBoundsForWidth)
                    .setShiftDrawingOffsetForStartOverhang(mShiftDrawingOffsetForStartOverhang)
                    .build()
            }
            return BoringLayout(mText, mPaint, mWidth, mAlignment, mTextDir, mSpacingMult, mSpacingAdd,
                mIncludePad, mFallbackLineSpacing, mEllipsizedWidth, mEllipsize, mMaxLines, mBreakStrategy,
                mHyphenationFrequency, mLeftIndents, mRightIndents, mJustificationMode, mLineBreakConfig,
                metrics, mUseBoundsForWidth, mShiftDrawingOffsetForStartOverhang, mMinimumFontMetrics)
        }

        private val mText: CharSequence
        private val mStart: Int
        private val mEnd: Int
        private val mPaint: TextPaint
        private val mWidth: Int
        private var mAlignment = Alignment.ALIGN_NORMAL
        private var mSpacingMult = 1f
        private var mSpacingAdd = 0f
        private var mTextDir = TextDirectionHeuristics.FIRSTSTRONG_LTR
        private var mIncludePad = true
        private var mFallbackLineSpacing = false
        private var mEllipsizedWidth: Int
        private var mEllipsize: TextUtils.TruncateAt? = null
        private var mMaxLines = Int.MAX_VALUE
        private var mBreakStrategy = BREAK_STRATEGY_SIMPLE
        private var mHyphenationFrequency = HYPHENATION_FREQUENCY_NONE
        private var mLeftIndents: IntArray? = null
        private var mRightIndents: IntArray? = null
        private var mJustificationMode = JUSTIFICATION_MODE_NONE
        private var mLineBreakConfig = LineBreakConfig.NONE
        private var mUseBoundsForWidth = false
        private var mShiftDrawingOffsetForStartOverhang = false
        private var mMinimumFontMetrics: Paint.FontMetrics? = null
    }

    companion object {
        const val HIGH_CONTRAST_TEXT_BACKGROUND_CORNER_RADIUS_MIN_DP = 5f
        const val HIGH_CONTRAST_TEXT_BACKGROUND_CORNER_RADIUS_FACTOR = 0.5f
        const val BREAK_STRATEGY_SIMPLE = LineBreaker.BREAK_STRATEGY_SIMPLE
        const val BREAK_STRATEGY_HIGH_QUALITY = LineBreaker.BREAK_STRATEGY_HIGH_QUALITY
        const val BREAK_STRATEGY_BALANCED = LineBreaker.BREAK_STRATEGY_BALANCED
        const val HYPHENATION_FREQUENCY_NONE = 0
        const val HYPHENATION_FREQUENCY_NORMAL = 1
        const val HYPHENATION_FREQUENCY_FULL = 2
        const val HYPHENATION_FREQUENCY_NORMAL_FAST = 3
        const val HYPHENATION_FREQUENCY_FULL_FAST = 4
        private val NO_PARA_SPANS = emptyArray<ParagraphStyle>()
        const val JUSTIFICATION_MODE_NONE = LineBreaker.JUSTIFICATION_MODE_NONE
        const val JUSTIFICATION_MODE_INTER_WORD = LineBreaker.JUSTIFICATION_MODE_INTER_WORD
        const val JUSTIFICATION_MODE_INTER_CHARACTER = LineBreaker.JUSTIFICATION_MODE_INTER_CHARACTER
        const val DEFAULT_LINESPACING_MULTIPLIER = 1f
        const val DEFAULT_LINESPACING_ADDITION = 0f

        val INCLUSION_STRATEGY_ANY_OVERLAP = TextInclusionStrategy { segmentBounds, area ->
            RectF.intersects(segmentBounds, area)
        }
        val INCLUSION_STRATEGY_CONTAINS_CENTER = TextInclusionStrategy { segmentBounds, area ->
            area.contains(segmentBounds.centerX(), segmentBounds.centerY())
        }
        val INCLUSION_STRATEGY_CONTAINS_ALL = TextInclusionStrategy { segmentBounds, area ->
            area.contains(segmentBounds)
        }

        fun getDesiredWidth(source: CharSequence, paint: TextPaint): Float = getDesiredWidth(source, 0, source.length, paint)

        fun getDesiredWidth(source: CharSequence, start: Int, end: Int, paint: TextPaint): Float =
            getDesiredWidth(source, start, end, paint, TextDirectionHeuristics.FIRSTSTRONG_LTR)

        fun getDesiredWidth(source: CharSequence, start: Int, end: Int, paint: TextPaint, textDir: TextDirectionHeuristic): Float =
            getDesiredWidthWithLimit(source, start, end, paint, textDir, Float.MAX_VALUE, false)

        fun getDesiredWidthWithLimit(
            source: CharSequence, start: Int, end: Int, paint: TextPaint, textDir: TextDirectionHeuristic,
            upperLimit: Float, useBoundsForWidth: Boolean,
        ): Float {
            var need = 0f
            val bounds = if (useBoundsForWidth) RectF() else null
            var left = 0f
            var right = 0f
            var i = start
            while (i <= end) {
                var next = TextUtils.indexOf(source, '\n', i, end)
                if (next < 0) next = end
                var w = measurePara(paint, source, i, next, textDir, bounds)
                if (bounds != null) {
                    left = minOf(bounds.left, left)
                    right = maxOf(bounds.right, right)
                    w = maxOf(right - left, w)
                }
                if (w > upperLimit) return upperLimit
                if (w > need) need = w
                i = next + 1
            }
            return need
        }

        private fun measurePara(
            paint: TextPaint, text: CharSequence, start: Int, end: Int, textDir: TextDirectionHeuristic, bounds: RectF?,
        ): Float {
            var mt: MeasuredParagraph? = null
            val tl = TextLine.obtain()
            bounds?.setEmpty()
            try {
                mt = MeasuredParagraph.buildForBidi(text, start, end, textDir, mt)
                val chars = mt.chars
                val directions = mt.getDirections(0, chars.size)
                val dir = mt.paragraphDir
                var hasTabs = false
                var tabStops: TabStops? = null
                var margin = 0
                if (text is Spanned) {
                    val spans = getParagraphSpans(text, start, end, LeadingMarginSpan::class)
                    for (span in spans) margin += span.getLeadingMargin(true)
                }
                for (c in chars) {
                    if (c == '\t') {
                        hasTabs = true
                        if (text is Spanned) {
                            val spanEnd = text.nextSpanTransition(start, end, TabStopSpan::class)
                            val spans = getParagraphSpans(text, start, spanEnd, TabStopSpan::class)
                            if (spans.isNotEmpty()) tabStops = TabStops(TAB_INCREMENT, spans)
                        }
                        break
                    }
                }
                tl.set(paint, text, start, end, dir, directions, hasTabs, tabStops, 0, 0, false)
                val w = tl.metrics(null, bounds, bounds != null, null)
                if (bounds != null && w < 0) bounds.offset(-w, 0f)
                return margin + abs(w)
            } finally {
                TextLine.recycle(tl)
                mt?.recycle()
            }
        }

        fun nextTab(text: CharSequence, start: Int, end: Int, h: Float, tabs: Array<out Any>?): Float {
            var nh = Float.MAX_VALUE
            if (text is Spanned) {
                val stops = tabs ?: getParagraphSpans(text, start, end, TabStopSpan::class)
                for (stop in stops) {
                    if (stop is TabStopSpan) {
                        val where = stop.tabStop.toFloat()
                        if (where < nh && where > h) nh = where
                    }
                }
                if (nh != Float.MAX_VALUE) return nh
            }
            return TabStops.nextDefaultStop(h, TAB_INCREMENT)
        }

        fun <T : Any> getParagraphSpans(text: Spanned, start: Int, end: Int, type: KClass<T>): Array<T> {
            if (start == end && start > 0) return ArrayUtils.emptyArray(type)
            return if (text is SpannableStringBuilder) text.getSpans(start, end, type, false)
                else text.getSpans(start, end, type)
        }

        private fun relativeAlignment(align: Alignment?, dir: Int): Alignment? = when (align) {
            Alignment.ALIGN_LEFT -> if (dir == DIR_LEFT_TO_RIGHT) Alignment.ALIGN_NORMAL else Alignment.ALIGN_OPPOSITE
            Alignment.ALIGN_RIGHT -> if (dir == DIR_LEFT_TO_RIGHT) Alignment.ALIGN_OPPOSITE else Alignment.ALIGN_NORMAL
            else -> align
        }

        private fun getStartOffsetForAreaWithinRun(
            area: RectF, lineTop: Int, lineBottom: Int, lineStartOffset: Int, lineStartPos: Int,
            horizontalBounds: FloatArray, runStartOffset: Int, runEndOffset: Int, runLeft: Float, runRight: Float,
            isRtl: Boolean, segmentFinder: SegmentFinder, inclusionStrategy: TextInclusionStrategy,
        ): Int {
            if (runRight < area.left || runLeft > area.right) return -1

            // Find the first character whose bounds overlap the area.
            val firstCharOffset: Int
            if ((!isRtl && area.left <= runLeft) || (isRtl && area.right >= runRight)) {
                firstCharOffset = runStartOffset
            } else {
                var low = runStartOffset
                var high = runEndOffset
                while (high - low > 1) {
                    val guess = (high + low) / 2
                    val pos = lineStartPos + horizontalBounds[2 * guess]
                    if ((!isRtl && pos > area.left) || (isRtl && pos < area.right)) high = guess else low = guess
                }
                firstCharOffset = if (isRtl) high else low
            }

            var segmentEndOffset = segmentFinder.nextEndBoundary(lineStartOffset + firstCharOffset)
            if (segmentEndOffset == SegmentFinder.DONE) return -1
            var segmentStartOffset = segmentFinder.previousStartBoundary(segmentEndOffset)
            if (segmentStartOffset >= lineStartOffset + runEndOffset) return -1
            // Consider only the piece of the segment in this run.
            segmentStartOffset = maxOf(segmentStartOffset, lineStartOffset + runStartOffset)
            segmentEndOffset = minOf(segmentEndOffset, lineStartOffset + runEndOffset)
            val segmentBounds = RectF(0f, lineTop.toFloat(), 0f, lineBottom.toFloat())
            while (true) {
                val segmentStart = lineStartPos + horizontalBounds[2 * (segmentStartOffset - lineStartOffset) + if (isRtl) 1 else 0]
                if ((!isRtl && segmentStart > area.right) || (isRtl && segmentStart < area.left)) return -1
                val segmentEnd = lineStartPos + horizontalBounds[2 * (segmentEndOffset - lineStartOffset - 1) + if (isRtl) 0 else 1]
                segmentBounds.left = if (isRtl) segmentEnd else segmentStart
                segmentBounds.right = if (isRtl) segmentStart else segmentEnd
                if (inclusionStrategy.isSegmentInside(segmentBounds, area)) return segmentStartOffset
                segmentStartOffset = segmentFinder.nextStartBoundary(segmentStartOffset)
                if (segmentStartOffset == SegmentFinder.DONE || segmentStartOffset >= lineStartOffset + runEndOffset) return -1
                segmentEndOffset = minOf(segmentFinder.nextEndBoundary(segmentStartOffset), lineStartOffset + runEndOffset)
            }
        }

        private fun getEndOffsetForAreaWithinRun(
            area: RectF, lineTop: Int, lineBottom: Int, lineStartOffset: Int, lineStartPos: Int,
            horizontalBounds: FloatArray, runStartOffset: Int, runEndOffset: Int, runLeft: Float, runRight: Float,
            isRtl: Boolean, segmentFinder: SegmentFinder, inclusionStrategy: TextInclusionStrategy,
        ): Int {
            if (runRight < area.left || runLeft > area.right) return -1

            // Find the last character whose bounds overlap the area.
            val lastCharOffset: Int
            if ((!isRtl && area.right >= runRight) || (isRtl && area.left <= runLeft)) {
                lastCharOffset = runEndOffset - 1
            } else {
                var low = runStartOffset
                var high = runEndOffset
                while (high - low > 1) {
                    val guess = (high + low) / 2
                    val pos = lineStartPos + horizontalBounds[2 * guess]
                    if ((!isRtl && pos > area.right) || (isRtl && pos < area.left)) high = guess else low = guess
                }
                lastCharOffset = if (isRtl) high else low
            }

            var segmentStartOffset = segmentFinder.previousStartBoundary(lineStartOffset + lastCharOffset + 1)
            if (segmentStartOffset == SegmentFinder.DONE) return -1
            var segmentEndOffset = segmentFinder.nextEndBoundary(segmentStartOffset)
            if (segmentEndOffset <= lineStartOffset + runStartOffset) return -1
            segmentStartOffset = maxOf(segmentStartOffset, lineStartOffset + runStartOffset)
            segmentEndOffset = minOf(segmentEndOffset, lineStartOffset + runEndOffset)
            val segmentBounds = RectF(0f, lineTop.toFloat(), 0f, lineBottom.toFloat())
            while (true) {
                val segmentEnd = lineStartPos + horizontalBounds[2 * (segmentEndOffset - lineStartOffset - 1) + if (isRtl) 0 else 1]
                if ((!isRtl && segmentEnd < area.left) || (isRtl && segmentEnd > area.right)) return -1
                val segmentStart = lineStartPos + horizontalBounds[2 * (segmentStartOffset - lineStartOffset) + if (isRtl) 1 else 0]
                segmentBounds.left = if (isRtl) segmentEnd else segmentStart
                segmentBounds.right = if (isRtl) segmentStart else segmentEnd
                if (inclusionStrategy.isSegmentInside(segmentBounds, area)) return segmentEndOffset
                segmentEndOffset = segmentFinder.previousEndBoundary(segmentEndOffset)
                if (segmentEndOffset == SegmentFinder.DONE || segmentEndOffset <= lineStartOffset + runStartOffset) return -1
                segmentStartOffset = maxOf(segmentFinder.previousStartBoundary(segmentEndOffset), lineStartOffset + runStartOffset)
            }
        }

        private val sTempRect = Rect()
        const val DIR_LEFT_TO_RIGHT = 1
        const val DIR_RIGHT_TO_LEFT = -1
        const val DIR_REQUEST_LTR = 1
        const val DIR_REQUEST_RTL = -1
        const val DIR_REQUEST_DEFAULT_LTR = 2
        const val DIR_REQUEST_DEFAULT_RTL = -2
        const val RUN_LENGTH_MASK = 0x03ffffff
        const val RUN_LEVEL_SHIFT = 26
        const val RUN_LEVEL_MASK = 0x3f
        const val RUN_RTL_FLAG = 1 shl RUN_LEVEL_SHIFT
        private const val TAB_INCREMENT = 20f
        val DIRS_ALL_LEFT_TO_RIGHT = Directions(intArrayOf(0, RUN_LENGTH_MASK))
        val DIRS_ALL_RIGHT_TO_LEFT = Directions(intArrayOf(0, RUN_LENGTH_MASK or RUN_RTL_FLAG))
        const val TEXT_SELECTION_LAYOUT_RIGHT_TO_LEFT = 0
        const val TEXT_SELECTION_LAYOUT_LEFT_TO_RIGHT = 1
    }
}
