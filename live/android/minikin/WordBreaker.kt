// Translated from frameworks/minikin/libs/minikin/WordBreaker.h (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2015 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package minikin

abstract class BreakIterator {
    constructor() { TODO("T1") }

    abstract fun setText(text: String, size: Int)

    abstract fun isBoundary(i: Int): Boolean

    abstract fun following(i: Int): Int

    abstract fun next(): Int
}

abstract class ICULineBreakerPool {
    class Slot {
        constructor() { TODO("T1") }

        constructor(
            localeId: Long,
            lbStyle: LineBreakStyle,
            lbWordStyle: LineBreakWordStyle,
            breaker: BreakIterator,
        ) { TODO("T1") }

        constructor(other: Slot) { TODO("T1") }

        fun assign(other: Slot): Slot = TODO("T1")

        var localeId: Long
            get() = TODO("T1")
            set(value) { TODO("T1") }

        var lbStyle: LineBreakStyle
            get() = TODO("T1")
            set(value) { TODO("T1") }

        var lbWordStyle: LineBreakWordStyle
            get() = TODO("T1")
            set(value) { TODO("T1") }

        var breaker: BreakIterator
            get() = TODO("T1")
            set(value) { TODO("T1") }
    }

    abstract fun acquire(locale: Locale, lbStyle: LineBreakStyle, lbWordStyle: LineBreakWordStyle): Slot

    abstract fun release(slot: Slot)
}

class ICULineBreakerPoolImpl : ICULineBreakerPool {
    override fun acquire(
        locale: Locale,
        lbStyle: LineBreakStyle,
        lbWordStyle: LineBreakWordStyle,
    ): Slot = TODO("T1")

    override fun release(slot: Slot) { TODO("T1") }

    protected constructor() : super() { TODO("T1") }

    protected fun getPoolSize(): Int = TODO("T1")

    companion object {
        fun getInstance(): ICULineBreakerPoolImpl = TODO("T1")

        protected const val MAX_POOL_SIZE: Int = 4
    }
}

class ICUBreakIterator : BreakIterator {
    constructor(breaker: IcuUbrkUniquePtr) : super() { TODO("T1") }

    override fun setText(text: String, size: Int) { TODO("T1") }

    override fun isBoundary(i: Int): Boolean = TODO("T1")

    override fun following(i: Int): Int = TODO("T1")

    override fun next(): Int = TODO("T1")

    private var mBreaker: IcuUbrkUniquePtr
        get() = TODO("T1")
        set(value) { TODO("T1") }
}

class NoBreakBreakIterator : BreakIterator {
    constructor() : super() { TODO("T1") }

    override fun setText(arg0: String, size: Int) { TODO("T1") }

    override fun isBoundary(i: Int): Boolean = TODO("T1")

    override fun following(arg0: Int): Int = TODO("T1")

    override fun next(): Int = TODO("T1")

    private var mSize: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }
}

class WordBreaker {
    constructor() { TODO("T1") }

    fun setText(data: CharArray, size: Int) { TODO("T1") }

    fun next(): Int = TODO("T1")

    fun followingWithLocale(
        locale: Locale,
        lbStyle: LineBreakStyle,
        lbWordStyle: LineBreakWordStyle,
        from: Int,
    ): Int = TODO("T1")

    fun current(): Int = TODO("T1")

    fun wordStart(): Int = TODO("T1")

    fun wordEnd(): Int = TODO("T1")

    fun wordRange(): Range = TODO("T1")

    fun breakBadness(): Int = TODO("T1")

    fun finish() { TODO("T1") }

    protected constructor(pool: ICULineBreakerPool) { TODO("T1") }

    private fun iteratorNext(): Int = TODO("T1")

    private fun detectEmailOrUrl() { TODO("T1") }

    private fun findNextBreakInEmailOrUrl(): Int = TODO("T1")

    private var mPool: ICULineBreakerPool
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mIcuBreaker: ICULineBreakerPool.Slot
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mUText: String
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private val mText: CharArray
        get() = TODO("T1")

    private var mTextSize: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mLast: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mCurrent: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mScanOffset: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mInEmailOrUrl: Boolean
        get() = TODO("T1")
        set(value) { TODO("T1") }
}
