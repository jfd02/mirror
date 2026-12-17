// Translated from frameworks/base/graphics/java/android/graphics/text/MeasuredText.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2010 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics.text

import libcore.util.NativeAllocationRegistry
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.natives.MeasuredTextBuilderNatives
import android.graphics.natives.MeasuredTextNatives
import android.util.Log

open class MeasuredText {
    private val mNativePtr: Long

    private val mComputeHyphenation: Boolean

    private val mComputeLayout: Boolean

    private val mComputeBounds: Boolean

    private val mChars: CharArray

    private val mTop: Int

    private val mBottom: Int

    private constructor(
        ptr: Long,
        chars: CharArray,
        computeHyphenation: Boolean,
        computeLayout: Boolean,
        computeBounds: Boolean,
        top: Int,
        bottom: Int,
    ) {
        mNativePtr = ptr
        NativeAllocationRegistry.register(this, ptr, nGetReleaseFunc())
        mChars = chars
        mComputeHyphenation = computeHyphenation
        mComputeLayout = computeLayout
        mComputeBounds = computeBounds
        mTop = top
        mBottom = bottom
    }

    open val chars: CharArray
        get() = mChars

    private fun rangeCheck(start: Int, end: Int) {
        require(start >= 0 && start <= end && end <= mChars.size) {
            "start($start) end($end) length(${mChars.size}) out of bounds"
        }
    }

    private fun offsetCheck(offset: Int) {
        require(offset in mChars.indices) {
            "offset ($offset) length(${mChars.size}) out of bounds"
        }
    }

    open fun getWidth(start: Int, end: Int): Float {
        rangeCheck(start, end)
        return nGetWidth(mNativePtr, start, end)
    }

    open val memoryUsage: Int
        get() = nGetMemoryUsage(mNativePtr)

    open fun getBounds(start: Int, end: Int, rect: Rect) {
        rangeCheck(start, end)
        nGetBounds(mNativePtr, mChars, start, end, rect)
    }

    open fun getFontMetricsInt(start: Int, end: Int, outMetrics: Paint.FontMetricsInt) {
        rangeCheck(start, end)
        val packed = nGetExtent(mNativePtr, mChars, start, end)
        outMetrics.ascent = (packed shr 32).toInt()
        outMetrics.descent = (packed and 0xFFFFFFFFL).toInt()
        outMetrics.top = minOf(outMetrics.ascent, mTop)
        outMetrics.bottom = maxOf(outMetrics.descent, mBottom)
    }

    open fun getCharWidthAt(offset: Int): Float {
        offsetCheck(offset)
        return nGetCharWidthAt(mNativePtr, offset)
    }

    open val nativePtr: Long
        get() = mNativePtr

    class Builder {
        // Not ported: Parcel serialization and native allocation registries require Android runtime
        // services.

        private val releaseBuilder: () -> Unit
        private var mNativePtr: Long

        private val mText: CharArray

        private var mComputeHyphenation: Boolean = false

        private var mComputeLayout: Boolean = true

        private var mComputeBounds: Boolean = true

        private var mFastHyphenation: Boolean = false

        private var mCurrentOffset: Int = 0

        private var mHintMt: MeasuredText? = null

        private var mTop: Int = 0

        private var mBottom: Int = 0

        private var mCachedMetrics: Paint.FontMetricsInt = Paint.FontMetricsInt()

        constructor(text: CharArray) {
            mText = text
            mNativePtr = nInitBuilder()
            releaseBuilder = NativeAllocationRegistry.register(this, mNativePtr, ::nFreeBuilder)
        }

        constructor(text: MeasuredText) {
            mText = text.mChars
            mNativePtr = nInitBuilder()
            releaseBuilder = NativeAllocationRegistry.register(this, mNativePtr, ::nFreeBuilder)
            require(text.mComputeLayout) {
                "The input MeasuredText must not be created with setComputeLayout(false)."
            }
            mComputeHyphenation = text.mComputeHyphenation
            mComputeLayout = text.mComputeLayout
            mHintMt = text
        }

        fun appendStyleRun(paint: Paint, length: Int, isRtl: Boolean): Builder =
            appendStyleRun(paint, null, length, isRtl)

        fun appendStyleRun(
            paint: Paint,
            lineBreakConfig: LineBreakConfig?,
            length: Int,
            isRtl: Boolean,
        ): Builder {
            require(length > 0) { "length can not be negative" }
            val end = mCurrentOffset + length
            require(end <= mText.size) { "Style exceeds the text length" }
            val lbStyle = LineBreakConfig.getResolvedLineBreakStyle(lineBreakConfig)
            val lbWordStyle = LineBreakConfig.getResolvedLineBreakWordStyle(lineBreakConfig)
            val hyphenation =
                LineBreakConfig.getResolvedHyphenation(lineBreakConfig) ==
                    LineBreakConfig.HYPHENATION_ENABLED
            nAddStyleRun(
                mNativePtr,
                paint.nativeInstance,
                lbStyle,
                lbWordStyle,
                hyphenation,
                mCurrentOffset,
                end,
                isRtl,
            )
            mCurrentOffset = end

            paint.getFontMetricsInt(mCachedMetrics)
            mTop = minOf(mTop, mCachedMetrics.top)
            mBottom = maxOf(mBottom, mCachedMetrics.bottom)
            return this
        }

        fun appendReplacementRun(paint: Paint, length: Int, width: Float): Builder {
            require(length > 0) { "length can not be negative" }
            val end = mCurrentOffset + length
            require(end <= mText.size) { "Replacement exceeds the text length" }
            nAddReplacementRun(mNativePtr, paint.nativeInstance, mCurrentOffset, end, width)
            mCurrentOffset = end
            return this
        }

        fun setComputeHyphenation(computeHyphenation: Boolean): Builder {
            setComputeHyphenation(
                if (computeHyphenation) HYPHENATION_MODE_NORMAL else HYPHENATION_MODE_NONE
            )
            return this
        }

        fun setComputeHyphenation(mode: Int): Builder {
            when (mode) {
                HYPHENATION_MODE_NONE -> {
                    mComputeHyphenation = false
                    mFastHyphenation = false
                }
                HYPHENATION_MODE_NORMAL -> {
                    mComputeHyphenation = true
                    mFastHyphenation = false
                }
                HYPHENATION_MODE_FAST -> {
                    mComputeHyphenation = true
                    mFastHyphenation = true
                }
                else -> {
                    Log.e(TAG, "Unknown hyphenation mode: $mode")
                    mComputeHyphenation = false
                    mFastHyphenation = false
                }
            }
            return this
        }

        fun setComputeLayout(computeLayout: Boolean): Builder {
            mComputeLayout = computeLayout
            return this
        }

        fun setComputeBounds(computeBounds: Boolean): Builder {
            mComputeBounds = computeBounds
            return this
        }

        fun build(): MeasuredText {
            check(mNativePtr != 0L) { "Builder can not be reused." }
            check(mCurrentOffset == mText.size) { "Style info has not been provided for all text." }
            val hintMt = mHintMt
            require(hintMt == null || hintMt.mComputeHyphenation == mComputeHyphenation) {
                "The hyphenation configuration is different from given hint MeasuredText"
            }
            try {
                val hintPtr = hintMt?.nativePtr ?: 0L
                val ptr =
                    nBuildMeasuredText(
                        mNativePtr,
                        hintPtr,
                        mText,
                        mComputeHyphenation,
                        mComputeLayout,
                        mComputeBounds,
                        mFastHyphenation,
                    )
                return MeasuredText(
                    ptr,
                    mText,
                    mComputeHyphenation,
                    mComputeLayout,
                    mComputeBounds,
                    mTop,
                    mBottom,
                )
            } finally {
                releaseBuilder()
                mNativePtr = 0L
            }
        }

        companion object {
            private fun nInitBuilder(): Long = MeasuredTextBuilderNatives.nInitBuilder()

            private fun nAddStyleRun(
                nativeBuilderPtr: Long,
                paintPtr: Long,
                lineBreakStyle: Int,
                lineBreakWordStyle: Int,
                hyphenation: Boolean,
                start: Int,
                end: Int,
                isRtl: Boolean,
            ) =
                MeasuredTextBuilderNatives.nAddStyleRun(
                    nativeBuilderPtr,
                    paintPtr,
                    lineBreakStyle,
                    lineBreakWordStyle,
                    hyphenation,
                    start,
                    end,
                    isRtl,
                )

            private fun nAddReplacementRun(
                nativeBuilderPtr: Long,
                paintPtr: Long,
                start: Int,
                end: Int,
                width: Float,
            ) =
                MeasuredTextBuilderNatives.nAddReplacementRun(
                    nativeBuilderPtr,
                    paintPtr,
                    start,
                    end,
                    width,
                )

            private fun nBuildMeasuredText(
                nativeBuilderPtr: Long,
                hintMtPtr: Long,
                text: CharArray,
                computeHyphenation: Boolean,
                computeLayout: Boolean,
                computeBounds: Boolean,
                fastHyphenationMode: Boolean,
            ): Long =
                MeasuredTextBuilderNatives.nBuildMeasuredText(
                    nativeBuilderPtr,
                    hintMtPtr,
                    text,
                    computeHyphenation,
                    computeLayout,
                    computeBounds,
                    fastHyphenationMode,
                )

            private fun nFreeBuilder(nativeBuilderPtr: Long) =
                MeasuredTextBuilderNatives.nFreeBuilder(nativeBuilderPtr)

            const val HYPHENATION_MODE_NONE: Int = 0

            const val HYPHENATION_MODE_NORMAL: Int = 1

            const val HYPHENATION_MODE_FAST: Int = 2
        }
    }

    companion object {
        private fun nGetWidth(nativePtr: Long, start: Int, end: Int): Float =
            MeasuredTextNatives.nGetWidth(nativePtr, start, end)

        private fun nGetReleaseFunc(): Long = MeasuredTextNatives.nGetReleaseFunc()

        private fun nGetMemoryUsage(nativePtr: Long): Int =
            MeasuredTextNatives.nGetMemoryUsage(nativePtr)

        private fun nGetBounds(nativePtr: Long, buf: CharArray, start: Int, end: Int, rect: Rect) =
            MeasuredTextNatives.nGetBounds(nativePtr, buf, start, end, rect)

        private fun nGetCharWidthAt(nativePtr: Long, offset: Int): Float =
            MeasuredTextNatives.nGetCharWidthAt(nativePtr, offset)

        private fun nGetExtent(nativePtr: Long, buf: CharArray, start: Int, end: Int): Long =
            MeasuredTextNatives.nGetExtent(nativePtr, buf, start, end)

        private const val TAG: String = "MeasuredText"
    }
}
