// Translated from frameworks/base/core/java/android/text/SpannableStringBuilder.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
@file:OptIn(ExperimentalWasmJsInterop::class)

package android.text

import android.graphics.BaseCanvas
import android.graphics.Paint
import android.util.Log
import com.android.internal.util.ArrayUtils
import com.android.internal.util.GrowingArrayUtils
import kotlin.js.JsAny
import kotlin.js.toJsReference
import kotlin.reflect.KClass

open class SpannableStringBuilder :
    CharSequence, GetChars, Spannable, Editable, Appendable, GraphicsOperations {
    private var mFilters = NO_FILTERS
    private var mText: CharArray
    private var mGapStart: Int
    private var mGapLength: Int
    private var mSpans: Array<Any?> = emptyArray()
    private var mSpanStarts = IntArray(0)
    private var mSpanEnds = IntArray(0)
    private var mSpanMax = IntArray(0)
    private var mSpanFlags = IntArray(0)
    private var mSpanOrder = IntArray(0)
    private var mSpanInsertCount = 0
    private var mSpanCount = 0
    private var mIndexOfSpan: SpanIndex? = null
    private var mLowWaterMark = 0
    private var mTextWatcherDepth = 0

    // A JavaScript Map uses the externalized Wasm references as identity keys.
    private class SpanIndex {
        private val indices = newSpanIndex()

        operator fun get(span: Any): Int? =
            spanIndexGet(indices, span.toJsReference()).takeIf { it >= 0 }

        operator fun set(span: Any, index: Int) {
            spanIndexSet(indices, span.toJsReference(), index)
        }

        fun remove(span: Any): Int? =
            spanIndexRemove(indices, span.toJsReference()).takeIf { it >= 0 }

        fun clear() = spanIndexClear(indices)
    }

    constructor() : this("")

    constructor(text: CharSequence) : this(text, 0, text.length)

    constructor(text: CharSequence, start: Int, end: Int) {
        val srclen = end - start

        if (srclen < 0) throw IndexOutOfBoundsException()

        mText = ArrayUtils.newUnpaddedCharArray(GrowingArrayUtils.growSize(srclen))
        mGapStart = srclen
        mGapLength = mText.size - srclen

        TextUtils.getChars(text, start, end, mText, 0)

        mSpanCount = 0
        mSpanInsertCount = 0
        mSpans = emptyArray()
        mSpanStarts = IntArray(0)
        mSpanEnds = IntArray(0)
        mSpanFlags = IntArray(0)
        mSpanMax = IntArray(0)
        mSpanOrder = IntArray(0)

        if (text is Spanned) {
            val sp = text
            var spans = sp.getSpans(start, end, Any::class)

            for (i in 0 until spans.size) {
                if (spans[i] is NoCopySpan) {
                    continue
                }

                var st = sp.getSpanStart(spans[i]) - start
                var en = sp.getSpanEnd(spans[i]) - start
                var fl = sp.getSpanFlags(spans[i])

                if (st < 0) st = 0
                if (st > end - start) st = end - start

                if (en < 0) en = 0
                if (en > end - start) en = end - start

                setSpan(false, spans[i], st, en, fl, false /*enforceParagraph*/)
            }
            restoreInvariants()
        }
    }

    override fun get(where: Int): Char {
        val len = this.length
        if (where < 0) {
            throw IndexOutOfBoundsException("charAt: " + where + " < 0")
        } else if (where >= len) {
            throw IndexOutOfBoundsException("charAt: " + where + " >= length " + len)
        }

        if (where >= mGapStart) return mText[where + mGapLength] else return mText[where]
    }

    override val length: Int
        get() = mText.size - mGapLength

    private fun resizeFor(size: Int) {
        val oldLength = mText.size
        if (size + 1 <= oldLength) {
            return
        }

        val newText = ArrayUtils.newUnpaddedCharArray(GrowingArrayUtils.growSize(size))
        mText.copyInto(newText, 0, 0, mGapStart)
        val newLength = newText.size
        val delta = newLength - oldLength
        val after = oldLength - (mGapStart + mGapLength)
        mText.copyInto(newText, newLength - after, oldLength - after, oldLength - after + (after))
        mText = newText

        mGapLength += delta
        if (mGapLength < 1) Log.e(TAG, "mGapLength < 1")

        if (mSpanCount != 0) {
            for (i in 0 until mSpanCount) {
                if (mSpanStarts[i] > mGapStart) mSpanStarts[i] += delta
                if (mSpanEnds[i] > mGapStart) mSpanEnds[i] += delta
            }
            calcMax(treeRoot())
        }
    }

    private fun moveGapTo(where: Int) {
        if (where == mGapStart) return

        val atEnd = (where == this.length)

        if (where < mGapStart) {
            val overlap = mGapStart - where
            mText.copyInto(mText, mGapStart + mGapLength - overlap, where, where + (overlap))
        } else /* where > mGapStart */ {
            val overlap = where - mGapStart
            mText.copyInto(
                mText,
                mGapStart,
                where + mGapLength - overlap,
                where + mGapLength - overlap + (overlap),
            )
        }

        // TODO: be more clever (although the win really isn't that big)
        if (mSpanCount != 0) {
            for (i in 0 until mSpanCount) {
                var start = mSpanStarts[i]
                var end = mSpanEnds[i]

                if (start > mGapStart) start -= mGapLength
                if (start > where) start += mGapLength
                else if (start == where) {
                    val flag = ((mSpanFlags[i] and START_MASK) shr START_SHIFT)

                    if (flag == POINT || (atEnd && flag == PARAGRAPH)) start += mGapLength
                }

                if (end > mGapStart) end -= mGapLength
                if (end > where) end += mGapLength
                else if (end == where) {
                    val flag = (mSpanFlags[i] and END_MASK)

                    if (flag == POINT || (atEnd && flag == PARAGRAPH)) end += mGapLength
                }

                mSpanStarts[i] = start
                mSpanEnds[i] = end
            }
            calcMax(treeRoot())
        }

        mGapStart = where
    }

    override fun insert(
        where: Int,
        tb: CharSequence,
        start: Int,
        end: Int,
    ): SpannableStringBuilder {
        return replace(where, where, tb, start, end)
    }

    override fun insert(where: Int, tb: CharSequence): SpannableStringBuilder {
        return replace(where, where, tb, 0, tb.length)
    }

    override fun delete(start: Int, end: Int): SpannableStringBuilder {
        val ret = replace(start, end, "", 0, 0)

        if (mGapLength > 2 * this.length) resizeFor(this.length)

        return ret // == this
    }

    override fun clear() {
        replace(0, this.length, "", 0, 0)
        mSpanInsertCount = 0
    }

    override fun clearSpans() {
        for (i in mSpanCount - 1 downTo 0) {
            val what = mSpans[i]!!
            var ostart = mSpanStarts[i]
            var oend = mSpanEnds[i]

            if (ostart > mGapStart) ostart -= mGapLength
            if (oend > mGapStart) oend -= mGapLength

            mSpanCount = i
            mSpans[i] = null

            sendSpanRemoved(what, ostart, oend)
        }
        if (mIndexOfSpan != null) {
            mIndexOfSpan?.clear()
        }
        mSpanInsertCount = 0
    }

    override fun append(text: CharSequence?): SpannableStringBuilder {
        val text = text ?: "null"
        val length = this.length
        return replace(length, length, text, 0, text.length)
    }

    override fun append(text: Char): SpannableStringBuilder {
        return append(text.toString())
    }

    open fun append(text: CharSequence?, what: Any, flags: Int): SpannableStringBuilder {
        val start = this.length
        append(text)
        setSpan(what, start, this.length, flags)
        return this
    }

    override fun append(text: CharSequence?, start: Int, end: Int): SpannableStringBuilder {
        val text = text ?: "null"
        val length = this.length
        return replace(length, length, text, start, end)
    }

    private fun removeSpansForChange(
        start: Int,
        end: Int,
        textIsRemoved: Boolean,
        i: Int,
    ): Boolean {
        if ((i and 1) != 0) {
            // internal tree node
            if (
                resolveGap(mSpanMax[i]) >= start &&
                    removeSpansForChange(start, end, textIsRemoved, leftChild(i))
            ) {
                return true
            }
        }
        if (i < mSpanCount) {
            if (
                (mSpanFlags[i] and Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) ==
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE &&
                    mSpanStarts[i] >= start &&
                    mSpanStarts[i] < mGapStart + mGapLength &&
                    mSpanEnds[i] >= start &&
                    mSpanEnds[i] < mGapStart + mGapLength &&
                    // The following condition indicates that the span would become empty
                    (textIsRemoved || mSpanStarts[i] > start || mSpanEnds[i] < mGapStart)
            ) {
                mIndexOfSpan?.remove(mSpans[i]!!)
                removeSpan(i, 0 /* flags */)
                return true
            }
            return resolveGap(mSpanStarts[i]) <= end &&
                (i and 1) != 0 &&
                removeSpansForChange(start, end, textIsRemoved, rightChild(i))
        }
        return false
    }

    private fun change(start: Int, end: Int, cs: CharSequence, csStart: Int, csEnd: Int) {
        // Can be negative
        val replacedLength = end - start
        val replacementLength = csEnd - csStart
        val nbNewChars = replacementLength - replacedLength

        var changed = false
        for (i in mSpanCount - 1 downTo 0) {
            var spanStart = mSpanStarts[i]
            if (spanStart > mGapStart) spanStart -= mGapLength

            var spanEnd = mSpanEnds[i]
            if (spanEnd > mGapStart) spanEnd -= mGapLength

            if ((mSpanFlags[i] and Spanned.SPAN_PARAGRAPH) == Spanned.SPAN_PARAGRAPH) {
                val ost = spanStart
                val oen = spanEnd
                val clen = this.length

                if (spanStart > start && spanStart <= end) {
                    spanStart = end
                    while (spanStart < clen) {
                        if (spanStart > end && this[spanStart - 1] == '\n') break
                        spanStart++
                    }
                }

                if (spanEnd > start && spanEnd <= end) {
                    spanEnd = end
                    while (spanEnd < clen) {
                        if (spanEnd > end && this[spanEnd - 1] == '\n') break
                        spanEnd++
                    }
                }

                if (spanStart != ost || spanEnd != oen) {
                    setSpan(
                        false,
                        mSpans[i]!!,
                        spanStart,
                        spanEnd,
                        mSpanFlags[i],
                        true, /*enforceParagraph*/
                    )
                    changed = true
                }
            }

            var flags = 0
            if (spanStart == start) flags = flags or SPAN_START_AT_START
            else if (spanStart == end + nbNewChars) flags = flags or SPAN_START_AT_END
            if (spanEnd == start) flags = flags or SPAN_END_AT_START
            else if (spanEnd == end + nbNewChars) flags = flags or SPAN_END_AT_END
            mSpanFlags[i] = mSpanFlags[i] or flags
        }
        if (changed) {
            restoreInvariants()
        }

        moveGapTo(end)

        if (nbNewChars >= mGapLength) {
            resizeFor(mText.size + nbNewChars - mGapLength)
        }

        val textIsRemoved = replacementLength == 0
        // The removal pass needs to be done before the gap is updated in order to broadcast the
        // correct previous positions to the correct intersecting SpanWatchers
        if (replacedLength > 0) { // no need for span fixup on pure insertion
            while (mSpanCount > 0 && removeSpansForChange(start, end, textIsRemoved, treeRoot())) {
                // keep deleting spans as needed, and restart from root after every deletion
                // because deletion can invalidate an index.
            }
        }

        mGapStart += nbNewChars
        mGapLength -= nbNewChars

        if (mGapLength < 1) Log.e(TAG, "mGapLength < 1")

        TextUtils.getChars(cs, csStart, csEnd, mText, start)

        if (replacedLength > 0) { // no need for span fixup on pure insertion
            // TODO potential optimization: only update bounds on intersecting spans
            val atEnd = (mGapStart + mGapLength == mText.size)

            for (i in 0 until mSpanCount) {
                val startFlag = ((mSpanFlags[i] and START_MASK) shr START_SHIFT)
                mSpanStarts[i] =
                    updatedIntervalBound(
                        mSpanStarts[i],
                        start,
                        nbNewChars,
                        startFlag,
                        atEnd,
                        textIsRemoved,
                    )

                val endFlag = (mSpanFlags[i] and END_MASK)
                mSpanEnds[i] =
                    updatedIntervalBound(
                        mSpanEnds[i],
                        start,
                        nbNewChars,
                        endFlag,
                        atEnd,
                        textIsRemoved,
                    )
            }
            // TODO potential optimization: only fix up invariants when bounds actually changed
            restoreInvariants()
        }

        if (cs is Spanned) {
            val sp = cs
            val spans = sp.getSpans(csStart, csEnd, Any::class)

            for (i in 0 until spans.size) {
                var st = sp.getSpanStart(spans[i])
                var en = sp.getSpanEnd(spans[i])

                if (st < csStart) st = csStart
                if (en > csEnd) en = csEnd

                // Add span only if this object is not yet used as a span in this string
                if (getSpanStart(spans[i]) < 0) {
                    val copySpanStart = st - csStart + start
                    val copySpanEnd = en - csStart + start
                    val copySpanFlags = (sp.getSpanFlags(spans[i]) or SPAN_ADDED)

                    setSpan(
                        false,
                        spans[i],
                        copySpanStart,
                        copySpanEnd,
                        copySpanFlags,
                        false, /*enforceParagraph*/
                    )
                }
            }
            restoreInvariants()
        }
    }

    private fun updatedIntervalBound(
        offset: Int,
        start: Int,
        nbNewChars: Int,
        flag: Int,
        atEnd: Boolean,
        textIsRemoved: Boolean,
    ): Int {
        if (offset >= start && offset < mGapStart + mGapLength) {
            if (flag == POINT) {
                // A POINT located inside the replaced range should be moved to the end of the
                // replaced text.
                // The exception is when the point is at the start of the range and we are doing a
                // text replacement (as opposed to a deletion): the point stays there.
                if (textIsRemoved || offset > start) {
                    return mGapStart + mGapLength
                }
            } else {
                if (flag == PARAGRAPH) {
                    if (atEnd) {
                        return mGapStart + mGapLength
                    }
                } else { // MARK
                    // MARKs should be moved to the start, with the exception of a mark located at
                    // the end of the range (which will be < mGapStart + mGapLength since mGapLength
                    // is > 0, which should stay 'unchanged' at the end of the replaced text.
                    if (textIsRemoved || offset < mGapStart - nbNewChars) {
                        return start
                    } else {
                        // Move to the end of replaced text (needed if nbNewChars != 0)
                        return mGapStart
                    }
                }
            }
        }
        return offset
    }

    private fun removeSpan(i: Int, flags: Int) {
        val span = mSpans[i]!!

        var start = mSpanStarts[i]
        var end = mSpanEnds[i]

        if (start > mGapStart) start -= mGapLength
        if (end > mGapStart) end -= mGapLength

        val count = mSpanCount - (i + 1)
        mSpans.copyInto(mSpans, i, i + 1, i + 1 + (count))
        mSpanStarts.copyInto(mSpanStarts, i, i + 1, i + 1 + (count))
        mSpanEnds.copyInto(mSpanEnds, i, i + 1, i + 1 + (count))
        mSpanFlags.copyInto(mSpanFlags, i, i + 1, i + 1 + (count))
        mSpanOrder.copyInto(mSpanOrder, i, i + 1, i + 1 + (count))

        mSpanCount--

        invalidateIndex(i)
        mSpans[mSpanCount] = null

        // Invariants must be restored before sending span removed notifications.
        restoreInvariants()

        if ((flags and Spanned.SPAN_INTERMEDIATE) == 0) {
            sendSpanRemoved(span, start, end)
        }
    }

    override fun removeSpan(what: Any, flags: Int) {
        if (mIndexOfSpan == null) return
        val i = mIndexOfSpan?.remove(what)
        if (i != null) {
            removeSpan(i, flags)
        }
    }

    override fun replace(start: Int, end: Int, tb: CharSequence): SpannableStringBuilder {
        return replace(start, end, tb, 0, tb.length)
    }

    override fun replace(
        start: Int,
        end: Int,
        tb: CharSequence,
        tbstart: Int,
        tbend: Int,
    ): SpannableStringBuilder {
        var tb = tb
        var tbstart = tbstart
        var tbend = tbend
        checkRange("replace", start, end)

        val filtercount = mFilters.size
        for (i in 0 until filtercount) {
            val repl = mFilters[i].filter(tb, tbstart, tbend, this, start, end)

            if (repl != null) {
                tb = repl
                tbstart = 0
                tbend = repl.length
            }
        }

        val origLen = end - start
        val newLen = tbend - tbstart

        if (origLen == 0 && newLen == 0 && !hasNonExclusiveExclusiveSpanAt(tb, tbstart)) {
            // This is a no-op iif there are no spans in tb that would be added (with a 0-length)
            // Early exit so that the text watchers do not get notified
            return this
        }

        val textWatchers = getSpans(start, start + origLen, TextWatcher::class)
        sendBeforeTextChanged(textWatchers, start, origLen, newLen)

        // Not ported: relative selection adjustment requires android.text.Selection.
        change(start, end, tb, tbstart, tbend)

        sendTextChanged(textWatchers, start, origLen, newLen)
        sendAfterTextChanged(textWatchers)

        // Span watchers need to be called after text watchers, which may update the layout
        sendToSpanWatchers(start, end, newLen - origLen)

        return this
    }

    private fun sendToSpanWatchers(replaceStart: Int, replaceEnd: Int, nbNewChars: Int) {
        for (i in 0 until mSpanCount) {
            val spanFlags = mSpanFlags[i]

            // This loop handles only modified (not added) spans.
            if ((spanFlags and SPAN_ADDED) != 0) continue
            var spanStart = mSpanStarts[i]
            var spanEnd = mSpanEnds[i]
            if (spanStart > mGapStart) spanStart -= mGapLength
            if (spanEnd > mGapStart) spanEnd -= mGapLength

            val newReplaceEnd = replaceEnd + nbNewChars
            var spanChanged = false

            var previousSpanStart = spanStart
            if (spanStart > newReplaceEnd) {
                if (nbNewChars != 0) {
                    previousSpanStart -= nbNewChars
                    spanChanged = true
                }
            } else if (spanStart >= replaceStart) {
                // No change if span start was already at replace interval boundaries before replace
                if (
                    (spanStart != replaceStart ||
                        ((spanFlags and SPAN_START_AT_START) != SPAN_START_AT_START)) &&
                        (spanStart != newReplaceEnd ||
                            ((spanFlags and SPAN_START_AT_END) != SPAN_START_AT_END))
                ) {
                    // TODO A correct previousSpanStart cannot be computed at this point.
                    // It would require to save all the previous spans' positions before the replace
                    // Using an invalid -1 value to convey this would break the broacast range
                    spanChanged = true
                }
            }

            var previousSpanEnd = spanEnd
            if (spanEnd > newReplaceEnd) {
                if (nbNewChars != 0) {
                    previousSpanEnd -= nbNewChars
                    spanChanged = true
                }
            } else if (spanEnd >= replaceStart) {
                // No change if span start was already at replace interval boundaries before replace
                if (
                    (spanEnd != replaceStart ||
                        ((spanFlags and SPAN_END_AT_START) != SPAN_END_AT_START)) &&
                        (spanEnd != newReplaceEnd ||
                            ((spanFlags and SPAN_END_AT_END) != SPAN_END_AT_END))
                ) {
                    // TODO same as above for previousSpanEnd
                    spanChanged = true
                }
            }

            if (spanChanged) {
                sendSpanChanged(mSpans[i]!!, previousSpanStart, previousSpanEnd, spanStart, spanEnd)
            }
            mSpanFlags[i] = mSpanFlags[i] and (SPAN_START_END_MASK).inv()
        }

        // Handle added spans
        for (i in 0 until mSpanCount) {
            val spanFlags = mSpanFlags[i]
            if ((spanFlags and SPAN_ADDED) != 0) {
                mSpanFlags[i] = mSpanFlags[i] and (SPAN_ADDED).inv()
                var spanStart = mSpanStarts[i]
                var spanEnd = mSpanEnds[i]
                if (spanStart > mGapStart) spanStart -= mGapLength
                if (spanEnd > mGapStart) spanEnd -= mGapLength
                sendSpanAdded(mSpans[i]!!, spanStart, spanEnd)
            }
        }
    }

    override fun setSpan(what: Any, start: Int, end: Int, flags: Int) {
        setSpan(true, what, start, end, flags, true /*enforceParagraph*/)
    }

    private fun setSpan(
        send: Boolean,
        what: Any,
        start: Int,
        end: Int,
        flags: Int,
        enforceParagraph: Boolean,
    ) {
        var start = start
        var end = end
        checkRange("setSpan", start, end)

        val flagsStart = ((flags and START_MASK) shr START_SHIFT)
        if (isInvalidParagraph(start, flagsStart)) {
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

        val flagsEnd = (flags and END_MASK)
        if (isInvalidParagraph(end, flagsEnd)) {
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

        // 0-length Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
        if (flagsStart == POINT && flagsEnd == MARK && start == end) {
            if (send) {
                Log.e(TAG, "SPAN_EXCLUSIVE_EXCLUSIVE spans cannot have a zero length")
            }
            // Silently ignore invalid spans when they are created from this class.
            // This avoids the duplication of the above test code before all the
            // calls to setSpan that are done in this class
            return
        }

        val nstart = start
        val nend = end

        if (start > mGapStart) {
            start += mGapLength
        } else if (start == mGapStart) {
            if (flagsStart == POINT || (flagsStart == PARAGRAPH && start == this.length))
                start += mGapLength
        }

        if (end > mGapStart) {
            end += mGapLength
        } else if (end == mGapStart) {
            if (flagsEnd == POINT || (flagsEnd == PARAGRAPH && end == this.length))
                end += mGapLength
        }

        if (mIndexOfSpan != null) {
            val index = mIndexOfSpan?.get(what)
            if (index != null) {
                val i = index
                var ostart = mSpanStarts[i]
                var oend = mSpanEnds[i]

                if (ostart > mGapStart) ostart -= mGapLength
                if (oend > mGapStart) oend -= mGapLength

                mSpanStarts[i] = start
                mSpanEnds[i] = end
                mSpanFlags[i] = flags

                if (send) {
                    restoreInvariants()
                    sendSpanChanged(what, ostart, oend, nstart, nend)
                }

                return
            }
        }

        mSpans = GrowingArrayUtils.append(mSpans, mSpanCount, what)
        mSpanStarts = GrowingArrayUtils.append(mSpanStarts, mSpanCount, start)
        mSpanEnds = GrowingArrayUtils.append(mSpanEnds, mSpanCount, end)
        mSpanFlags = GrowingArrayUtils.append(mSpanFlags, mSpanCount, flags)
        mSpanOrder = GrowingArrayUtils.append(mSpanOrder, mSpanCount, mSpanInsertCount)
        invalidateIndex(mSpanCount)
        mSpanCount++
        mSpanInsertCount++
        // Make sure there is enough room for empty interior nodes.
        // This magic formula computes the size of the smallest perfect binary
        // tree no smaller than mSpanCount.
        val sizeOfMax = 2 * treeRoot() + 1
        if (mSpanMax.size < sizeOfMax) {
            mSpanMax = IntArray(sizeOfMax)
        }

        if (send) {
            restoreInvariants()
            sendSpanAdded(what, nstart, nend)
        }
    }

    private fun isInvalidParagraph(index: Int, flag: Int): Boolean {
        return flag == PARAGRAPH && index != 0 && index != this.length && this[index - 1] != '\n'
    }

    override fun removeSpan(what: Any) {
        removeSpan(what, 0 /* flags */)
    }

    private fun resolveGap(i: Int): Int {
        return if (i > mGapStart) i - mGapLength else i
    }

    override fun getSpanStart(what: Any): Int {
        if (mIndexOfSpan == null) return -1
        val i = mIndexOfSpan?.get(what)
        return if (i == null) -1 else resolveGap(mSpanStarts[i])
    }

    override fun getSpanEnd(what: Any): Int {
        if (mIndexOfSpan == null) return -1
        val i = mIndexOfSpan?.get(what)
        return if (i == null) -1 else resolveGap(mSpanEnds[i])
    }

    override fun getSpanFlags(what: Any): Int {
        if (mIndexOfSpan == null) return 0
        val i = mIndexOfSpan?.get(what)
        return if (i == null) 0 else mSpanFlags[i]
    }

    override fun <T : Any> getSpans(queryStart: Int, queryEnd: Int, kind: KClass<T>): Array<T> {
        return getSpans(queryStart, queryEnd, kind, true)
    }

    @Suppress("UNCHECKED_CAST")
    open fun <T : Any> getSpans(
        queryStart: Int,
        queryEnd: Int,
        kind: KClass<T>?,
        sortByInsertionOrder: Boolean,
    ): Array<T> {
        if (kind == null) return (ArrayUtils.emptyArray(Any::class) as Array<T>)
        if (mSpanCount == 0) return ArrayUtils.emptyArray(kind)
        val count = countSpans(queryStart, queryEnd, kind, treeRoot())
        if (count == 0) {
            return ArrayUtils.emptyArray(kind)
        }

        // Safe conversion, but requires a suppressWarning
        val ret = ArrayUtils.newUnpaddedArray(kind, count)
        val prioSortBuffer = if (sortByInsertionOrder) obtain(count) else IntArray(0)
        val orderSortBuffer = if (sortByInsertionOrder) obtain(count) else IntArray(0)
        getSpansRec(
            queryStart,
            queryEnd,
            kind,
            treeRoot(),
            ret,
            prioSortBuffer,
            orderSortBuffer,
            0,
            sortByInsertionOrder,
        )
        if (sortByInsertionOrder) {
            sort(ret, prioSortBuffer, orderSortBuffer)
            recycle(prioSortBuffer)
            recycle(orderSortBuffer)
        }
        return ret as Array<T>
    }

    private fun countSpans(queryStart: Int, queryEnd: Int, kind: KClass<*>, i: Int): Int {
        var count = 0
        if ((i and 1) != 0) {
            // internal tree node
            val left = leftChild(i)
            var spanMax = mSpanMax[left]
            if (spanMax > mGapStart) {
                spanMax -= mGapLength
            }
            if (spanMax >= queryStart) {
                count = countSpans(queryStart, queryEnd, kind, left)
            }
        }
        if (i < mSpanCount) {
            var spanStart = mSpanStarts[i]
            if (spanStart > mGapStart) {
                spanStart -= mGapLength
            }
            if (spanStart <= queryEnd) {
                var spanEnd = mSpanEnds[i]
                if (spanEnd > mGapStart) {
                    spanEnd -= mGapLength
                }
                if (
                    spanEnd >= queryStart &&
                        (spanStart == spanEnd ||
                            queryStart == queryEnd ||
                            (spanStart != queryEnd && spanEnd != queryStart)) &&
                        (Any::class == kind || kind.isInstance(mSpans[i]))
                ) {
                    count++
                }
                if ((i and 1) != 0) {
                    count += countSpans(queryStart, queryEnd, kind, rightChild(i))
                }
            }
        }
        return count
    }

    @Suppress("UNCHECKED_CAST")
    private fun <T : Any> getSpansRec(
        queryStart: Int,
        queryEnd: Int,
        kind: KClass<T>,
        i: Int,
        ret: Array<T?>,
        priority: IntArray,
        insertionOrder: IntArray,
        count: Int,
        sort: Boolean,
    ): Int {
        var count = count
        if ((i and 1) != 0) {
            // internal tree node
            val left = leftChild(i)
            var spanMax = mSpanMax[left]
            if (spanMax > mGapStart) {
                spanMax -= mGapLength
            }
            if (spanMax >= queryStart) {
                count =
                    getSpansRec(
                        queryStart,
                        queryEnd,
                        kind,
                        left,
                        ret,
                        priority,
                        insertionOrder,
                        count,
                        sort,
                    )
            }
        }
        if (i >= mSpanCount) return count
        var spanStart = mSpanStarts[i]
        if (spanStart > mGapStart) {
            spanStart -= mGapLength
        }
        if (spanStart <= queryEnd) {
            var spanEnd = mSpanEnds[i]
            if (spanEnd > mGapStart) {
                spanEnd -= mGapLength
            }
            if (
                spanEnd >= queryStart &&
                    (spanStart == spanEnd ||
                        queryStart == queryEnd ||
                        (spanStart != queryEnd && spanEnd != queryStart)) &&
                    (Any::class == kind || kind.isInstance(mSpans[i]))
            ) {
                val spanPriority = (mSpanFlags[i] and Spanned.SPAN_PRIORITY)
                var target = count
                if (sort) {
                    priority[target] = spanPriority
                    insertionOrder[target] = mSpanOrder[i]
                } else if (spanPriority != 0) {
                    // insertion sort for elements with priority
                    var j = 0
                    while (j < count) {
                        val p = (getSpanFlags(ret[j]!!) and Spanned.SPAN_PRIORITY)
                        if (spanPriority > p) break
                        j++
                    }
                    ret.copyInto(ret, j + 1, j, j + (count - j))
                    target = j
                }
                ret[target] = (mSpans[i] as T)
                count++
            }
            if (count < ret.size && (i and 1) != 0) {
                count =
                    getSpansRec(
                        queryStart,
                        queryEnd,
                        kind,
                        rightChild(i),
                        ret,
                        priority,
                        insertionOrder,
                        count,
                        sort,
                    )
            }
        }
        return count
    }

    private fun <T> sort(array: Array<T>, priority: IntArray, insertionOrder: IntArray) {
        val size = array.size
        for (i in size / 2 - 1 downTo 0) {
            siftDown(i, array, size, priority, insertionOrder)
        }

        for (i in size - 1 downTo (0 + 1)) {
            val tmpSpan = array[0]
            array[0] = array[i]
            array[i] = tmpSpan

            val tmpPriority = priority[0]
            priority[0] = priority[i]
            priority[i] = tmpPriority

            val tmpOrder = insertionOrder[0]
            insertionOrder[0] = insertionOrder[i]
            insertionOrder[i] = tmpOrder

            siftDown(0, array, i, priority, insertionOrder)
        }
    }

    private fun <T> siftDown(
        index: Int,
        array: Array<T>,
        size: Int,
        priority: IntArray,
        insertionOrder: IntArray,
    ) {
        var index = index
        var left = 2 * index + 1
        while (left < size) {
            if (left < size - 1 && compareSpans(left, left + 1, priority, insertionOrder) < 0) {
                left++
            }
            if (compareSpans(index, left, priority, insertionOrder) >= 0) {
                break
            }

            val tmpSpan = array[index]
            array[index] = array[left]
            array[left] = tmpSpan

            val tmpPriority = priority[index]
            priority[index] = priority[left]
            priority[left] = tmpPriority

            val tmpOrder = insertionOrder[index]
            insertionOrder[index] = insertionOrder[left]
            insertionOrder[left] = tmpOrder

            index = left
            left = 2 * index + 1
        }
    }

    private fun compareSpans(
        left: Int,
        right: Int,
        priority: IntArray,
        insertionOrder: IntArray,
    ): Int {
        val priority1 = priority[left]
        val priority2 = priority[right]
        if (priority1 == priority2) {
            return insertionOrder[left].compareTo(insertionOrder[right])
        }
        // since high priority has to be before a lower priority, the arguments to compare are
        // opposite of the insertion order check.
        return priority2.compareTo(priority1)
    }

    override fun nextSpanTransition(start: Int, limit: Int, kind: KClass<*>?): Int {
        if (mSpanCount == 0) return limit
        return nextSpanTransitionRec(start, limit, kind ?: Any::class, treeRoot())
    }

    private fun nextSpanTransitionRec(start: Int, limit: Int, kind: KClass<*>, i: Int): Int {
        var limit = limit
        if ((i and 1) != 0) {
            // internal tree node
            val left = leftChild(i)
            if (resolveGap(mSpanMax[left]) > start) {
                limit = nextSpanTransitionRec(start, limit, kind, left)
            }
        }
        if (i < mSpanCount) {
            val st = resolveGap(mSpanStarts[i])
            val en = resolveGap(mSpanEnds[i])
            if (st > start && st < limit && kind.isInstance(mSpans[i])) limit = st
            if (en > start && en < limit && kind.isInstance(mSpans[i])) limit = en
            if (st < limit && (i and 1) != 0) {
                limit = nextSpanTransitionRec(start, limit, kind, rightChild(i))
            }
        }

        return limit
    }

    override fun subSequence(start: Int, end: Int): CharSequence {
        return SpannableStringBuilder(this, start, end)
    }

    override fun getChars(start: Int, end: Int, dest: CharArray, destoff: Int) {
        checkRange("getChars", start, end)

        if (end <= mGapStart) {
            mText.copyInto(dest, destoff, start, start + (end - start))
        } else if (start >= mGapStart) {
            mText.copyInto(dest, destoff, start + mGapLength, start + mGapLength + (end - start))
        } else {
            mText.copyInto(dest, destoff, start, start + (mGapStart - start))
            mText.copyInto(
                dest,
                destoff + (mGapStart - start),
                mGapStart + mGapLength,
                mGapStart + mGapLength + (end - mGapStart),
            )
        }
    }

    override fun toString(): String {
        val len = this.length
        val buf = CharArray(len)

        getChars(0, len, buf, 0)
        return buf.concatToString()
    }

    open fun substring(start: Int, end: Int): String {
        val buf = CharArray(end - start)
        getChars(start, end, buf, 0)
        return buf.concatToString()
    }

    open val textWatcherDepth: Int
        get() = mTextWatcherDepth

    private fun sendBeforeTextChanged(
        watchers: Array<TextWatcher>,
        start: Int,
        before: Int,
        after: Int,
    ) {
        val n = watchers.size

        mTextWatcherDepth++
        for (i in 0 until n) {
            watchers[i].beforeTextChanged(this, start, before, after)
        }
        mTextWatcherDepth--
    }

    private fun sendTextChanged(watchers: Array<TextWatcher>, start: Int, before: Int, after: Int) {
        val n = watchers.size

        mTextWatcherDepth++
        for (i in 0 until n) {
            watchers[i].onTextChanged(this, start, before, after)
        }
        mTextWatcherDepth--
    }

    private fun sendAfterTextChanged(watchers: Array<TextWatcher>) {
        val n = watchers.size

        mTextWatcherDepth++
        for (i in 0 until n) {
            watchers[i].afterTextChanged(this)
        }
        mTextWatcherDepth--
    }

    private fun sendSpanAdded(what: Any, start: Int, end: Int) {
        val recip = getSpans(start, end, SpanWatcher::class)
        val n = recip.size

        for (i in 0 until n) {
            recip[i].onSpanAdded(this, what, start, end)
        }
    }

    private fun sendSpanRemoved(what: Any, start: Int, end: Int) {
        val recip = getSpans(start, end, SpanWatcher::class)
        val n = recip.size

        for (i in 0 until n) {
            recip[i].onSpanRemoved(this, what, start, end)
        }
    }

    private fun sendSpanChanged(what: Any, oldStart: Int, oldEnd: Int, start: Int, end: Int) {
        // The bounds of a possible SpanWatcher are guaranteed to be set before this method is
        // called, so that the order of the span does not affect this broadcast.
        val spanWatchers =
            getSpans(
                minOf(oldStart, start),
                minOf(maxOf(oldEnd, end), this.length),
                SpanWatcher::class,
            )
        val n = spanWatchers.size
        for (i in 0 until n) {
            spanWatchers[i].onSpanChanged(this, what, oldStart, oldEnd, start, end)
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

    override fun drawText(c: BaseCanvas, start: Int, end: Int, x: Float, y: Float, p: Paint) {
        checkRange("drawText", start, end)

        if (end <= mGapStart) {
            c.drawText(mText, start, end - start, x, y, p)
        } else if (start >= mGapStart) {
            c.drawText(mText, start + mGapLength, end - start, x, y, p)
        } else {
            val buf = TextUtils.obtain(end - start)

            getChars(start, end, buf, 0)
            c.drawText(buf, 0, end - start, x, y, p)
            TextUtils.recycle(buf)
        }
    }

    override fun drawTextRun(
        c: BaseCanvas,
        start: Int,
        end: Int,
        contextStart: Int,
        contextEnd: Int,
        x: Float,
        y: Float,
        isRtl: Boolean,
        p: Paint,
    ) {
        checkRange("drawTextRun", start, end)

        val contextLen = contextEnd - contextStart
        val len = end - start
        if (contextEnd <= mGapStart) {
            c.drawTextRun(mText, start, len, contextStart, contextLen, x, y, isRtl, p)
        } else if (contextStart >= mGapStart) {
            c.drawTextRun(
                mText,
                start + mGapLength,
                len,
                contextStart + mGapLength,
                contextLen,
                x,
                y,
                isRtl,
                p,
            )
        } else {
            val buf = TextUtils.obtain(contextLen)
            getChars(contextStart, contextEnd, buf, 0)
            c.drawTextRun(buf, start - contextStart, len, 0, contextLen, x, y, isRtl, p)
            TextUtils.recycle(buf)
        }
    }

    override fun measureText(start: Int, end: Int, p: Paint): Float {
        checkRange("measureText", start, end)

        val ret: Float

        if (end <= mGapStart) {
            ret = p.measureText(mText, start, end - start)
        } else if (start >= mGapStart) {
            ret = p.measureText(mText, start + mGapLength, end - start)
        } else {
            val buf = TextUtils.obtain(end - start)

            getChars(start, end, buf, 0)
            ret = p.measureText(buf, 0, end - start)
            TextUtils.recycle(buf)
        }

        return ret
    }

    override fun getTextWidths(start: Int, end: Int, widths: FloatArray, p: Paint): Int {
        checkRange("getTextWidths", start, end)

        val ret: Int

        if (end <= mGapStart) {
            ret = p.getTextWidths(mText, start, end - start, widths)
        } else if (start >= mGapStart) {
            ret = p.getTextWidths(mText, start + mGapLength, end - start, widths)
        } else {
            val buf = TextUtils.obtain(end - start)

            getChars(start, end, buf, 0)
            ret = p.getTextWidths(buf, 0, end - start, widths)
            TextUtils.recycle(buf)
        }

        return ret
    }

    override fun getTextRunAdvances(
        start: Int,
        end: Int,
        contextStart: Int,
        contextEnd: Int,
        isRtl: Boolean,
        advances: FloatArray?,
        advancesPos: Int,
        p: Paint,
    ): Float {

        val ret: Float

        val contextLen = contextEnd - contextStart
        val len = end - start

        if (end <= mGapStart) {
            ret =
                p.getTextRunAdvances(
                    mText,
                    start,
                    len,
                    contextStart,
                    contextLen,
                    isRtl,
                    advances,
                    advancesPos,
                )
        } else if (start >= mGapStart) {
            ret =
                p.getTextRunAdvances(
                    mText,
                    start + mGapLength,
                    len,
                    contextStart + mGapLength,
                    contextLen,
                    isRtl,
                    advances,
                    advancesPos,
                )
        } else {
            val buf = TextUtils.obtain(contextLen)
            getChars(contextStart, contextEnd, buf, 0)
            ret =
                p.getTextRunAdvances(
                    buf,
                    start - contextStart,
                    len,
                    0,
                    contextLen,
                    isRtl,
                    advances,
                    advancesPos,
                )
            TextUtils.recycle(buf)
        }

        return ret
    }

    open fun getTextRunCursor(
        contextStart: Int,
        contextEnd: Int,
        dir: Int,
        offset: Int,
        cursorOpt: Int,
        p: Paint,
    ): Int {
        return getTextRunCursor(contextStart, contextEnd, dir == 1, offset, cursorOpt, p)
    }

    override fun getTextRunCursor(
        contextStart: Int,
        contextEnd: Int,
        isRtl: Boolean,
        offset: Int,
        cursorOpt: Int,
        p: Paint,
    ): Int {

        val ret: Int

        val contextLen = contextEnd - contextStart
        if (contextEnd <= mGapStart) {
            ret =
                p.getTextRunCursor(
                    mText,
                    contextStart,
                    contextLen,
                    isRtl,
                    offset,
                    cursorOpt,
                )
        } else if (contextStart >= mGapStart) {
            ret =
                p.getTextRunCursor(
                    mText,
                    contextStart + mGapLength,
                    contextLen,
                    isRtl,
                    offset + mGapLength,
                    cursorOpt,
                ) - mGapLength
        } else {
            val buf = TextUtils.obtain(contextLen)
            getChars(contextStart, contextEnd, buf, 0)
            ret =
                p.getTextRunCursor(
                    buf,
                    0,
                    contextLen,
                    isRtl,
                    offset - contextStart,
                    cursorOpt,
                ) + contextStart
            TextUtils.recycle(buf)
        }

        return ret
    }

    override fun setFilters(filters: Array<InputFilter>) {
        mFilters = filters
    }

    override var filters: Array<InputFilter>
        get() = mFilters
        set(value) {
            setFilters(value)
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

    private fun treeRoot(): Int {
        return mSpanCount.takeHighestOneBit() - 1
    }

    private fun calcMax(i: Int): Int {
        var max = 0
        if ((i and 1) != 0) {
            // internal tree node
            max = calcMax(leftChild(i))
        }
        if (i < mSpanCount) {
            max = maxOf(max, mSpanEnds[i])
            if ((i and 1) != 0) {
                max = maxOf(max, calcMax(rightChild(i)))
            }
        }
        mSpanMax[i] = max
        return max
    }

    private fun restoreInvariants() {
        if (mSpanCount == 0) return

        // invariant 1: span starts are nondecreasing

        // This is a simple insertion sort because we expect it to be mostly sorted.
        for (i in 1 until mSpanCount) {
            if (mSpanStarts[i] < mSpanStarts[i - 1]) {
                val span = mSpans[i]!!
                val start = mSpanStarts[i]
                val end = mSpanEnds[i]
                val flags = mSpanFlags[i]
                val insertionOrder = mSpanOrder[i]
                var j = i
                do {
                    mSpans[j] = mSpans[j - 1]
                    mSpanStarts[j] = mSpanStarts[j - 1]
                    mSpanEnds[j] = mSpanEnds[j - 1]
                    mSpanFlags[j] = mSpanFlags[j - 1]
                    mSpanOrder[j] = mSpanOrder[j - 1]
                    j--
                } while (j > 0 && start < mSpanStarts[j - 1])
                mSpans[j] = span
                mSpanStarts[j] = start
                mSpanEnds[j] = end
                mSpanFlags[j] = flags
                mSpanOrder[j] = insertionOrder
                invalidateIndex(j)
            }
        }

        // invariant 2: max is max span end for each node and its descendants
        calcMax(treeRoot())

        // invariant 3: mIndexOfSpan maps spans back to indices
        val indexOfSpan = mIndexOfSpan ?: SpanIndex().also { mIndexOfSpan = it }
        for (i in mLowWaterMark until mSpanCount) {
            val existing = indexOfSpan[mSpans[i]!!]
            if (existing == null || existing != i) {
                indexOfSpan[mSpans[i]!!] = i
            }
        }
        mLowWaterMark = Int.MAX_VALUE
    }

    private fun invalidateIndex(i: Int) {
        mLowWaterMark = minOf(i, mLowWaterMark)
    }

    companion object {
        private const val TAG = "SpannableStringBuilder"
        private val NO_FILTERS = emptyArray<InputFilter>()
        private val sCachedIntBuffer = Array<IntArray?>(6) { IntArray(0) }
        private const val MARK = 1
        private const val POINT = 2
        private const val PARAGRAPH = 3
        private const val START_MASK = 0xF0
        private const val END_MASK = 0x0F
        private const val START_SHIFT = 4
        private const val SPAN_ADDED = 0x800
        private const val SPAN_START_AT_START = 0x1000
        private const val SPAN_START_AT_END = 0x2000
        private const val SPAN_END_AT_START = 0x4000
        private const val SPAN_END_AT_END = 0x8000
        private const val SPAN_START_END_MASK = 0xF000

        fun valueOf(source: CharSequence): SpannableStringBuilder {
            if (source is SpannableStringBuilder) {
                return source
            } else {
                return SpannableStringBuilder(source)
            }
        }

        private fun hasNonExclusiveExclusiveSpanAt(text: CharSequence, offset: Int): Boolean {
            if (text is Spanned) {
                val spanned = text
                val spans = spanned.getSpans(offset, offset, Any::class)
                val length = spans.size
                for (i in 0 until length) {
                    val span = spans[i]
                    val flags = spanned.getSpanFlags(span)
                    if (flags != Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) return true
                }
            }
            return false
        }

        private fun obtain(elementCount: Int): IntArray {
            var result: IntArray? = null
            run {
                // try finding a tmp buffer with length of at least elementCount
                // if not get the first available one
                var candidateIndex = -1
                for (i in sCachedIntBuffer.size - 1 downTo 0) {
                    if (sCachedIntBuffer[i] != null) {
                        if (sCachedIntBuffer[i]!!.size >= elementCount) {
                            candidateIndex = i
                            break
                        } else if (candidateIndex == -1) {
                            candidateIndex = i
                        }
                    }
                }

                if (candidateIndex != -1) {
                    result = sCachedIntBuffer[candidateIndex]
                    sCachedIntBuffer[candidateIndex] = null
                }
            }
            return checkSortBuffer(result, elementCount)
        }

        private fun recycle(buffer: IntArray) {
            run {
                for (i in 0 until sCachedIntBuffer.size) {
                    if (sCachedIntBuffer[i] == null || buffer.size > sCachedIntBuffer[i]!!.size) {
                        sCachedIntBuffer[i] = buffer
                        break
                    }
                }
            }
        }

        private fun checkSortBuffer(buffer: IntArray?, size: Int): IntArray {
            if (buffer == null || size > buffer.size) {
                return ArrayUtils.newUnpaddedIntArray(GrowingArrayUtils.growSize(size))
            }
            return buffer
        }

        private fun region(start: Int, end: Int): String {
            return "(" + start + " ... " + end + ")"
        }

        private fun leftChild(i: Int): Int {
            return i - (((((i + 1) and (i).inv())) shr 1))
        }

        private fun rightChild(i: Int): Int {
            return i + (((((i + 1) and (i).inv())) shr 1))
        }
    }
}

private fun newSpanIndex(): JsAny = js("new Map()")

private fun spanIndexGet(map: JsAny, key: JsAny): Int = js("map.get(key) ?? -1")

private fun spanIndexSet(map: JsAny, key: JsAny, index: Int): Unit = js("{ map.set(key, index); }")

private fun spanIndexRemove(map: JsAny, key: JsAny): Int =
    js("{ const index = map.get(key) ?? -1; map.delete(key); return index; }")

private fun spanIndexClear(map: JsAny): Unit = js("{ map.clear(); }")
