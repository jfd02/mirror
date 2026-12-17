// Translated from frameworks/minikin/include/minikin/LayoutCache.h (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2018 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package minikin

import android.util.LruCache

open class LayoutCacheKey {
    constructor(
        text: U16StringPiece,
        range: Range,
        paint: MinikinPaint,
        dir: Boolean,
        startHyphen: StartHyphenEdit,
        endHyphen: EndHyphenEdit,
    ) { TODO("T1") }

    override fun equals(other: Any?): Boolean = TODO("T1")

    fun hash(): Int = TODO("T1")

    fun getMemoryUsage(): Int = TODO("T1")

    private var mChars: PackedVector<Int>
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mStart: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mCount: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mFontFlags: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mId: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mStyle: FontStyle
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mSize: Float
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mScaleX: Float
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mSkewX: Float
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mLetterSpacing: Float
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mWordSpacing: Float
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mLocaleListId: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mVerticalText: Boolean
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mFamilyVariant: FamilyVariant
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mStartHyphen: StartHyphenEdit
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mEndHyphen: EndHyphenEdit
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mIsRtl: Boolean
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mFontFeatureSettings: PackedVector<FontFeature>
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mVariationSettings: VariationSettings
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mHash: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private fun computeHash(): Int = TODO("T1")
}

class LayoutSlot {
    constructor(layout: LayoutPiece) { TODO("T1") }

    constructor(layout: LayoutPiece, bounds: MinikinRect) { TODO("T1") }

    val mLayout: LayoutPiece
        get() = TODO("T1")

    var mBounds: MinikinRect
        get() = TODO("T1")
        set(value) { TODO("T1") }
}

class LayoutCache {
    fun clear() { TODO("T1") }

    fun <F> getOrCreate(
        text: U16StringPiece,
        range: Range,
        paint: MinikinPaint,
        dir: Boolean,
        startHyphen: StartHyphenEdit,
        endHyphen: EndHyphenEdit,
        boundsCalculation: Boolean,
        ctx: LayoutContext,
        f: F,
    ) { TODO("T1") }

    protected constructor(maxEntries: Int) { TODO("T1") }

    protected fun getCacheSize(): Int = TODO("T1")

    private fun invoke(arg0: LayoutCacheKey, value: LayoutSlot) { TODO("T1") }

    // Not ported: the cache is confined to the browser thread.
    private val mCache: LruCache<LayoutCacheKey, LayoutSlot>
        get() = TODO("T1")

    companion object {
        fun getInstance(): LayoutCache = TODO("T1")

        private const val kMaxEntries: Int = 5000
    }
}

fun hash_type(key: LayoutCacheKey): Int = TODO("T1")
