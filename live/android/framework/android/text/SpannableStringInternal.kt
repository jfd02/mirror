// Translated from frameworks/base/core/java/android/text/SpannableStringInternal.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.text

import com.android.internal.util.ArrayUtils
import com.android.internal.util.GrowingArrayUtils
import kotlin.reflect.KClass

abstract class SpannableStringInternal {
    private val mText: String
    private var mSpans: Array<Any?>
    private var mSpanData: IntArray
    private var mSpanCount = 0

    constructor(source: CharSequence, start: Int, end: Int, ignoreNoCopySpan: Boolean) {
        if (start == 0 && end == source.length) mText = source.toString()
        else mText = source.toString().substring(start, end)

        mSpans = emptyArray()
        // Invariant: mSpanData.length = mSpans.length * COLUMNS
        mSpanData = IntArray(0)

        if (source is Spanned) {
            if (source is SpannableStringInternal) {
                copySpansFromInternal(
                    source,
                    start,
                    end,
                    ignoreNoCopySpan,
                )
            } else {
                copySpansFromSpanned(source, start, end, ignoreNoCopySpan)
            }
        }
    }

    constructor(
        source: CharSequence,
        start: Int,
        end: Int,
    ) : this(source, start, end, false /* ignoreNoCopySpan */) {}

    private fun copySpansFromSpanned(
        src: Spanned,
        start: Int,
        end: Int,
        ignoreNoCopySpan: Boolean,
    ) {
        val spans = src.getSpans(start, end, Any::class)

        for (i in 0 until spans.size) {
            if (ignoreNoCopySpan && spans[i] is NoCopySpan) {
                continue
            }
            var st = src.getSpanStart(spans[i])
            var en = src.getSpanEnd(spans[i])
            val fl = src.getSpanFlags(spans[i])

            if (st < start) st = start
            if (en > end) en = end

            setSpan(spans[i], st - start, en - start, fl, false /*enforceParagraph*/)
        }
    }

    private fun copySpansFromInternal(
        src: SpannableStringInternal,
        start: Int,
        end: Int,
        ignoreNoCopySpan: Boolean,
    ) {
        var count = 0
        val srcData = src.mSpanData
        val srcSpans = src.mSpans
        val limit = src.mSpanCount
        var hasNoCopySpan = false

        for (i in 0 until limit) {
            var spanStart = srcData[i * COLUMNS + START]
            var spanEnd = srcData[i * COLUMNS + END]
            if (isOutOfCopyRange(start, end, spanStart, spanEnd)) continue
            if (srcSpans[i] is NoCopySpan) {
                hasNoCopySpan = true
                if (ignoreNoCopySpan) {
                    continue
                }
            }
            count++
        }

        if (count == 0) return

        if (!hasNoCopySpan && start == 0 && end == src.length) {
            mSpans = ArrayUtils.newUnpaddedObjectArray(src.mSpans.size)
            mSpanData = IntArray(src.mSpanData.size)
            mSpanCount = src.mSpanCount
            src.mSpans.copyInto(mSpans, 0, 0, src.mSpans.size)
            src.mSpanData.copyInto(mSpanData, 0, 0, mSpanData.size)
        } else {
            mSpanCount = count
            mSpans = ArrayUtils.newUnpaddedObjectArray(mSpanCount)
            mSpanData = IntArray(mSpans.size * COLUMNS)
            var j = 0
            for (i in 0 until limit) {
                var spanStart = srcData[i * COLUMNS + START]
                var spanEnd = srcData[i * COLUMNS + END]
                if (
                    isOutOfCopyRange(start, end, spanStart, spanEnd) ||
                        (ignoreNoCopySpan && srcSpans[i] is NoCopySpan)
                ) {
                    continue
                }
                if (spanStart < start) spanStart = start
                if (spanEnd > end) spanEnd = end

                mSpans[j] = srcSpans[i]
                mSpanData[j * COLUMNS + START] = spanStart - start
                mSpanData[j * COLUMNS + END] = spanEnd - start
                mSpanData[j * COLUMNS + FLAGS] = srcData[i * COLUMNS + FLAGS]
                j++
            }
        }
    }

    private fun isOutOfCopyRange(start: Int, end: Int, spanStart: Int, spanEnd: Int): Boolean {
        if (spanStart > end || spanEnd < start) return true
        if (spanStart != spanEnd && start != end) {
            if (spanStart == end || spanEnd == start) return true
        }
        return false
    }

    val length: Int
        get() = mText.length

    operator fun get(i: Int): Char {
        return mText[i]
    }

    final override fun toString(): String = mText

    fun getChars(start: Int, end: Int, dest: CharArray, off: Int) {
        mText.toCharArray(dest, off, start, end)
    }

    protected open fun setSpan(what: Any, start: Int, end: Int, flags: Int) {
        setSpan(what, start, end, flags, true /*enforceParagraph*/)
    }

    private fun isIndexFollowsNextLine(index: Int): Boolean {
        return index != 0 && index != this.length && this[index - 1] != '\n'
    }

    private fun setSpan(what: Any, start: Int, end: Int, flags: Int, enforceParagraph: Boolean) {
        val nstart = start
        val nend = end

        checkRange("setSpan", start, end)

        if ((flags and Spanned.SPAN_PARAGRAPH) == Spanned.SPAN_PARAGRAPH) {
            if (isIndexFollowsNextLine(start)) {
                if (!enforceParagraph) {
                    // do not set the span
                    return
                }
                throw RuntimeException(
                    "PARAGRAPH span must start at paragraph boundary" +
                        " (" +
                        start +
                        " follows " +
                        this[start - 1] +
                        ")"
                )
            }

            if (isIndexFollowsNextLine(end)) {
                if (!enforceParagraph) {
                    // do not set the span
                    return
                }
                throw RuntimeException(
                    "PARAGRAPH span must end at paragraph boundary" +
                        " (" +
                        end +
                        " follows " +
                        this[end - 1] +
                        ")"
                )
            }
        }

        val count = mSpanCount
        val spans = mSpans
        val data = mSpanData

        for (i in 0 until count) {
            if (spans[i] === what) {
                val ostart = data[i * COLUMNS + START]
                val oend = data[i * COLUMNS + END]

                data[i * COLUMNS + START] = start
                data[i * COLUMNS + END] = end
                data[i * COLUMNS + FLAGS] = flags

                sendSpanChanged(what, ostart, oend, nstart, nend)
                return
            }
        }

        if (mSpanCount + 1 >= mSpans.size) {
            val newtags = ArrayUtils.newUnpaddedObjectArray(GrowingArrayUtils.growSize(mSpanCount))
            val newdata = IntArray(newtags.size * 3)

            mSpans.copyInto(newtags, 0, 0, mSpanCount)
            mSpanData.copyInto(newdata, 0, 0, mSpanCount * 3)

            mSpans = newtags
            mSpanData = newdata
        }

        mSpans[mSpanCount] = what
        mSpanData[mSpanCount * COLUMNS + START] = start
        mSpanData[mSpanCount * COLUMNS + END] = end
        mSpanData[mSpanCount * COLUMNS + FLAGS] = flags
        mSpanCount++

        if (this is Spannable) sendSpanAdded(what, nstart, nend)
    }

    protected open fun removeSpan(what: Any) {
        removeSpan(what, 0 /* flags */)
    }

    protected open fun removeSpan(what: Any, flags: Int) {
        val count = mSpanCount
        val spans = mSpans
        val data = mSpanData

        for (i in count - 1 downTo 0) {
            if (spans[i] === what) {
                val ostart = data[i * COLUMNS + START]
                val oend = data[i * COLUMNS + END]

                val c = count - (i + 1)

                spans.copyInto(spans, i, i + 1, i + 1 + (c))
                data.copyInto(
                    data,
                    i * COLUMNS,
                    (i + 1) * COLUMNS,
                    (i + 1) * COLUMNS + (c * COLUMNS),
                )

                mSpanCount--

                if ((flags and Spanned.SPAN_INTERMEDIATE) == 0) {
                    sendSpanRemoved(what, ostart, oend)
                }
                return
            }
        }
    }

    open fun getSpanStart(what: Any): Int {
        val count = mSpanCount
        val spans = mSpans
        val data = mSpanData

        for (i in count - 1 downTo 0) {
            if (spans[i] === what) {
                return data[i * COLUMNS + START]
            }
        }

        return -1
    }

    open fun getSpanEnd(what: Any): Int {
        val count = mSpanCount
        val spans = mSpans
        val data = mSpanData

        for (i in count - 1 downTo 0) {
            if (spans[i] === what) {
                return data[i * COLUMNS + END]
            }
        }

        return -1
    }

    open fun getSpanFlags(what: Any): Int {
        val count = mSpanCount
        val spans = mSpans
        val data = mSpanData

        for (i in count - 1 downTo 0) {
            if (spans[i] === what) {
                return data[i * COLUMNS + FLAGS]
            }
        }

        return 0
    }

    @Suppress("UNCHECKED_CAST")
    open fun <T : Any> getSpans(queryStart: Int, queryEnd: Int, kind: KClass<T>): Array<T> {
        var count = 0

        val spanCount = mSpanCount
        val spans = mSpans
        val data = mSpanData
        var ret: Array<T?>? = null
        var ret1: T? = null

        for (i in 0 until spanCount) {
            val spanStart = data[i * COLUMNS + START]
            val spanEnd = data[i * COLUMNS + END]

            if (spanStart > queryEnd) {
                continue
            }
            if (spanEnd < queryStart) {
                continue
            }

            if (spanStart != spanEnd && queryStart != queryEnd) {
                if (spanStart == queryEnd) {
                    continue
                }
                if (spanEnd == queryStart) {
                    continue
                }
            }

            // verify span class as late as possible, since it is expensive
            if (kind != Any::class && !kind.isInstance(spans[i])) {
                continue
            }

            if (count == 0) {
                ret1 = spans[i] as T
                count++
            } else {
                if (count == 1) {
                    ret = ArrayUtils.newUnpaddedArray(kind, spanCount - i + 1)
                    ret[0] = ret1
                }

                val prio = (data[i * COLUMNS + FLAGS] and Spanned.SPAN_PRIORITY)
                if (prio != 0) {
                    var j = 0
                    while (j < count) {
                        val p = (getSpanFlags(ret!![j]!!) and Spanned.SPAN_PRIORITY)

                        if (prio > p) {
                            break
                        }
                        j++
                    }

                    ret!!.copyInto(ret, j + 1, j, j + (count - j))
                    ret[j] = spans[i] as T
                    count++
                } else {
                    ret!![count++] = spans[i] as T
                }
            }
        }

        if (count == 0) {
            return ArrayUtils.emptyArray(kind)
        }
        if (count == 1) {
            ret = ArrayUtils.newUnpaddedArray(kind, 1)
            ret[0] = ret1
            return (ret as Array<T>)
        }
        if (count == ret!!.size) {
            return (ret as Array<T>)
        }

        val nret = ArrayUtils.newUnpaddedArray(kind, count)
        ret.copyInto(nret, 0, 0, count)
        return (nret as Array<T>)
    }

    open fun nextSpanTransition(start: Int, limit: Int, kind: KClass<*>?): Int {
        var limit = limit
        val kind = kind ?: Any::class
        val count = mSpanCount
        val spans = mSpans
        val data = mSpanData

        for (i in 0 until count) {
            val st = data[i * COLUMNS + START]
            val en = data[i * COLUMNS + END]

            if (st > start && st < limit && kind.isInstance(spans[i])) limit = st
            if (en > start && en < limit && kind.isInstance(spans[i])) limit = en
        }

        return limit
    }

    private fun sendSpanAdded(what: Any, start: Int, end: Int) {
        val recip = getSpans(start, end, SpanWatcher::class)
        val n = recip.size

        for (i in 0 until n) {
            recip[i].onSpanAdded((this as Spannable), what, start, end)
        }
    }

    private fun sendSpanRemoved(what: Any, start: Int, end: Int) {
        val recip = getSpans(start, end, SpanWatcher::class)
        val n = recip.size

        for (i in 0 until n) {
            recip[i].onSpanRemoved((this as Spannable), what, start, end)
        }
    }

    private fun sendSpanChanged(what: Any, s: Int, e: Int, st: Int, en: Int) {
        val recip =
            getSpans(
                minOf(s, st),
                maxOf(e, en),
                SpanWatcher::class,
            )
        val n = recip.size

        for (i in 0 until n) {
            recip[i].onSpanChanged((this as Spannable), what, s, e, st, en)
        }
    }

    private fun checkRange(operation: String, start: Int, end: Int) {
        if (end < start) {
            throw IndexOutOfBoundsException(
                operation + " " + region(start, end) + " has end before start"
            )
        }

        val len = this.length

        if (start > len || end > len) {
            throw IndexOutOfBoundsException(
                operation + " " + region(start, end) + " ends beyond length " + len
            )
        }

        if (start < 0 || end < 0) {
            throw IndexOutOfBoundsException(
                operation + " " + region(start, end) + " starts before 0"
            )
        }
    }

    override fun equals(o: Any?): Boolean {
        if (o is Spanned && toString().equals(o.toString())) {
            val other = o
            // Check span data
            val otherSpans = other.getSpans(0, other.length, Any::class)
            val thisSpans = getSpans(0, this.length, Any::class)
            if (mSpanCount == otherSpans.size) {
                for (i in 0 until mSpanCount) {
                    val thisSpan = thisSpans[i]
                    val otherSpan = otherSpans[i]
                    if (thisSpan === this) {
                        if (
                            other !== otherSpan ||
                                getSpanStart(thisSpan) != other.getSpanStart(otherSpan) ||
                                getSpanEnd(thisSpan) != other.getSpanEnd(otherSpan) ||
                                getSpanFlags(thisSpan) != other.getSpanFlags(otherSpan)
                        ) {
                            return false
                        }
                    } else if (
                        !thisSpan.equals(otherSpan) ||
                            getSpanStart(thisSpan) != other.getSpanStart(otherSpan) ||
                            getSpanEnd(thisSpan) != other.getSpanEnd(otherSpan) ||
                            getSpanFlags(thisSpan) != other.getSpanFlags(otherSpan)
                    ) {
                        return false
                    }
                }
                return true
            }
        }
        return false
    }

    override fun hashCode(): Int {
        var hash = toString().hashCode()
        hash = hash * 31 + mSpanCount
        for (i in 0 until mSpanCount) {
            val span = mSpans[i]!!
            if (span !== this) {
                hash = hash * 31 + span.hashCode()
            }
            hash = hash * 31 + getSpanStart(span)
            hash = hash * 31 + getSpanEnd(span)
            hash = hash * 31 + getSpanFlags(span)
        }
        return hash
    }

    private fun copySpans(src: Spanned, start: Int, end: Int) {
        copySpansFromSpanned(src, start, end, false)
    }

    private fun copySpans(src: SpannableStringInternal, start: Int, end: Int) {
        copySpansFromInternal(src, start, end, false)
    }

    companion object {
        val EMPTY: Array<Any> = emptyArray()
        private const val START = 0
        private const val END = 1
        private const val FLAGS = 2
        private const val COLUMNS = 3

        private fun region(start: Int, end: Int): String {
            return "(" + start + " ... " + end + ")"
        }
    }
}
