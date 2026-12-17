// Translated from frameworks/base/graphics/java/android/graphics/text/LineBreaker.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2018 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics.text

import libcore.util.NativeAllocationRegistry
import android.graphics.natives.LineBreakerNatives

open class LineBreaker {
    class Builder {
        private var mBreakStrategy: Int = BREAK_STRATEGY_SIMPLE

        private var mHyphenationFrequency: Int = HYPHENATION_FREQUENCY_NONE

        private var mJustificationMode: Int = JUSTIFICATION_MODE_NONE

        private var mIndents: IntArray? = null

        private var mUseBoundsForWidth: Boolean = false

        fun setBreakStrategy(breakStrategy: Int): Builder {
            mBreakStrategy = breakStrategy
            return this
        }

        fun setHyphenationFrequency(hyphenationFrequency: Int): Builder {
            mHyphenationFrequency = hyphenationFrequency
            return this
        }

        fun setJustificationMode(justificationMode: Int): Builder {
            mJustificationMode = justificationMode
            return this
        }

        fun setIndents(indents: IntArray?): Builder {
            mIndents = indents
            return this
        }

        fun setUseBoundsForWidth(useBoundsForWidth: Boolean): Builder {
            mUseBoundsForWidth = useBoundsForWidth
            return this
        }

        fun build(): LineBreaker =
            LineBreaker(
                mBreakStrategy,
                mHyphenationFrequency,
                mJustificationMode,
                mIndents,
                mUseBoundsForWidth,
            )
    }

    open class ParagraphConstraints {
        private var mWidth: Float = 0f

        private var mFirstWidth: Float = 0f

        private var mFirstWidthLineCount: Int = 0

        private var mVariableTabStops: FloatArray? = null

        private var mDefaultTabStop: Float = 0f

        constructor()

        open fun setWidth(width: Float) {
            mWidth = width
        }

        open fun setIndent(firstWidth: Float, firstWidthLineCount: Int) {
            mFirstWidth = firstWidth
            mFirstWidthLineCount = firstWidthLineCount
        }

        open fun setTabStops(tabStops: FloatArray?, defaultTabStop: Float) {
            mVariableTabStops = tabStops
            mDefaultTabStop = defaultTabStop
        }

        open var width: Float
            get() = mWidth
            set(value) {
                setWidth(value)
            }

        open val firstWidth: Float
            get() = mFirstWidth

        open val firstWidthLineCount: Int
            get() = mFirstWidthLineCount

        open val tabStops: FloatArray?
            get() = mVariableTabStops

        open val defaultTabStop: Float
            get() = mDefaultTabStop
    }

    open class Result {

        private val mPtr: Long

        internal constructor(ptr: Long) {
            mPtr = ptr
            NativeAllocationRegistry.register(this, ptr, nGetReleaseResultFunc())
        }

        open val lineCount: Int
            get() = nGetLineCount(mPtr)

        open fun getLineBreakOffset(lineIndex: Int): Int = nGetLineBreakOffset(mPtr, lineIndex)

        open fun getLineWidth(lineIndex: Int): Float = nGetLineWidth(mPtr, lineIndex)

        open fun getLineAscent(lineIndex: Int): Float = nGetLineAscent(mPtr, lineIndex)

        open fun getLineDescent(lineIndex: Int): Float = nGetLineDescent(mPtr, lineIndex)

        open fun hasLineTab(lineIndex: Int): Boolean =
            nGetLineFlag(mPtr, lineIndex) and TAB_MASK != 0

        open fun getStartLineHyphenEdit(lineIndex: Int): Int =
            (nGetLineFlag(mPtr, lineIndex) and START_HYPHEN_MASK) shr START_HYPHEN_BITS_SHIFT

        open fun getEndLineHyphenEdit(lineIndex: Int): Int =
            nGetLineFlag(mPtr, lineIndex) and END_HYPHEN_MASK

        companion object {
            private const val TAB_MASK: Int = 536870912

            private const val HYPHEN_MASK: Int = 255

            private const val START_HYPHEN_MASK: Int = 24

            private const val END_HYPHEN_MASK: Int = 7

            private const val START_HYPHEN_BITS_SHIFT: Int = 3
        }
    }

    private val mNativePtr: Long

    private val mBreakStrategy: Int

    private val mHyphenationFrequency: Int

    private val mJustificationMode: Int

    private val mIndents: IntArray?

    private val mUseBoundsForWidth: Boolean

    private constructor(
        breakStrategy: Int,
        hyphenationFrequency: Int,
        justify: Int,
        indents: IntArray?,
        useBoundsForWidth: Boolean,
    ) {
        mNativePtr =
            nInit(
                breakStrategy,
                hyphenationFrequency,
                justify == JUSTIFICATION_MODE_INTER_WORD,
                indents,
                useBoundsForWidth,
            )
        NativeAllocationRegistry.register(this, mNativePtr, nGetReleaseFunc())
        mBreakStrategy = breakStrategy
        mHyphenationFrequency = hyphenationFrequency
        mJustificationMode = justify
        mIndents = indents
        mUseBoundsForWidth = useBoundsForWidth
    }

    open val breakStrategy: Int
        get() = mBreakStrategy

    open val hyphenationFrequency: Int
        get() = mHyphenationFrequency

    open val justificationMode: Int
        get() = mJustificationMode

    open val indents: IntArray?
        get() = mIndents

    open val useBoundsForWidth: Boolean
        get() = mUseBoundsForWidth

    open fun computeLineBreaks(
        measuredPara: MeasuredText,
        constraints: ParagraphConstraints,
        lineNumber: Int,
    ): Result =
        Result(
            nComputeLineBreaks(
                mNativePtr,
                measuredPara.chars,
                measuredPara.nativePtr,
                measuredPara.chars.size,
                constraints.firstWidth,
                constraints.firstWidthLineCount,
                constraints.width,
                constraints.tabStops,
                constraints.defaultTabStop,
                lineNumber,
            )
        )

    companion object {
        private fun nInit(
            breakStrategy: Int,
            hyphenationFrequency: Int,
            isJustified: Boolean,
            indents: IntArray?,
            useBoundsForWidth: Boolean,
        ): Long =
            LineBreakerNatives.nInit(
                breakStrategy,
                hyphenationFrequency,
                isJustified,
                indents,
                useBoundsForWidth,
            )

        private fun nGetReleaseFunc(): Long = LineBreakerNatives.nGetReleaseFunc()

        private fun nComputeLineBreaks(
            nativePtr: Long,
            text: CharArray,
            measuredTextPtr: Long,
            length: Int,
            firstWidth: Float,
            firstWidthLineCount: Int,
            restWidth: Float,
            variableTabStops: FloatArray?,
            defaultTabStop: Float,
            indentsOffset: Int,
        ): Long =
            LineBreakerNatives.nComputeLineBreaks(
                nativePtr,
                text,
                measuredTextPtr,
                length,
                firstWidth,
                firstWidthLineCount,
                restWidth,
                variableTabStops,
                defaultTabStop,
                indentsOffset,
            )

        private fun nGetLineCount(ptr: Long): Int = LineBreakerNatives.nGetLineCount(ptr)

        private fun nGetLineBreakOffset(ptr: Long, idx: Int): Int =
            LineBreakerNatives.nGetLineBreakOffset(ptr, idx)

        private fun nGetLineWidth(ptr: Long, idx: Int): Float =
            LineBreakerNatives.nGetLineWidth(ptr, idx)

        private fun nGetLineAscent(ptr: Long, idx: Int): Float =
            LineBreakerNatives.nGetLineAscent(ptr, idx)

        private fun nGetLineDescent(ptr: Long, idx: Int): Float =
            LineBreakerNatives.nGetLineDescent(ptr, idx)

        private fun nGetLineFlag(ptr: Long, idx: Int): Int =
            LineBreakerNatives.nGetLineFlag(ptr, idx)

        private fun nGetReleaseResultFunc(): Long = LineBreakerNatives.nGetReleaseResultFunc()

        const val BREAK_STRATEGY_SIMPLE: Int = 0

        const val BREAK_STRATEGY_HIGH_QUALITY: Int = 1

        const val BREAK_STRATEGY_BALANCED: Int = 2

        const val HYPHENATION_FREQUENCY_NONE: Int = 0

        const val HYPHENATION_FREQUENCY_NORMAL: Int = 1

        const val HYPHENATION_FREQUENCY_FULL: Int = 2

        const val JUSTIFICATION_MODE_NONE: Int = 0

        const val JUSTIFICATION_MODE_INTER_WORD: Int = 1

        const val JUSTIFICATION_MODE_INTER_CHARACTER: Int = 2
    }
}
