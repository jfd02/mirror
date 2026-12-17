// Translated from frameworks/base/core/java/android/text/TextUtils.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
@file:OptIn(ExperimentalWasmJsInterop::class)

package android.text

import android.content.Context
import android.text.style.CharacterStyle
import android.text.style.ParagraphStyle
import android.text.style.ReplacementSpan
import android.text.style.UpdateAppearance
import com.android.internal.util.ArrayUtils
import mirror.compat.format
import java.lang.Character
import java.util.Locale
import kotlin.reflect.KClass
import org.jetbrains.skia.icu.CharDirection

open class TextUtils private constructor() {
    // Not ported: Parcel, Android Printer logging, and HTML presentation sanitization
    // depend on framework services not included in the browser text stack.

    interface StringSplitter : Iterable<String> {
        fun setString(string: String)
    }

    open class SimpleStringSplitter(private val mDelimiter: Char) :
        StringSplitter, Iterator<String> {
        private lateinit var mString: String
        private var mPosition = 0
        private var mLength = 0

        override fun setString(string: String) {
            mString = string
            mPosition = 0
            mLength = mString.length
        }

        override fun iterator(): Iterator<String> = this

        override fun hasNext(): Boolean = mPosition < mLength

        override fun next(): String {
            if (!hasNext()) throw NoSuchElementException()
            var end = mString.indexOf(mDelimiter, mPosition)
            if (end == -1) end = mLength
            val nextString = mString.substring(mPosition, end)
            mPosition = end + 1 // Skip the delimiter.
            return nextString
        }

        open fun remove() {
            throw UnsupportedOperationException()
        }
    }

    private class Reverser(
        private val mSource: CharSequence,
        private val mStart: Int,
        private val mEnd: Int,
    ) : GetChars {
        override val length: Int
            get() = mEnd - mStart

        override fun subSequence(start: Int, end: Int): CharSequence {
            val buf = CharArray(end - start)
            getChars(start, end, buf, 0)
            return buf.concatToString()
        }

        override fun toString(): String = subSequence(0, length).toString()

        // Divergence: the Wasm ICU bindings do not expose bidi mirroring glyphs.
        override fun get(index: Int): Char = mSource[mEnd - 1 - index]

        override fun getChars(start: Int, end: Int, dest: CharArray, destoff: Int) {
            TextUtils.getChars(mSource, start + mStart, end + mStart, dest, destoff)
            val len = end - start
            for (i in 0 until len / 2) {
                val tmp = dest[destoff + i]
                dest[destoff + i] = dest[destoff + len - i - 1]
                dest[destoff + len - i - 1] = tmp
            }
        }
    }

    enum class TruncateAt {
        START,
        MIDDLE,
        END,
        MARQUEE,
        END_SMALL,
    }

    interface EllipsizeCallback {
        fun ellipsized(start: Int, end: Int)
    }

    companion object {
        private const val TAG: String = "TextUtils"
        const val ELLIPSIS_FILLER: Char = '\ufeff'
        private const val ELLIPSIS_NORMAL: String = "\u2026"
        private const val ELLIPSIS_TWO_DOTS: String = "\u2025"
        const val LINE_FEED_CODE_POINT: Int = 10
        private const val NBSP_CODE_POINT: Int = 160
        const val SAFE_STRING_FLAG_TRIM: Int = 1
        const val SAFE_STRING_FLAG_SINGLE_LINE: Int = 2
        const val SAFE_STRING_FLAG_FIRST_LINE: Int = 4
        const val ALIGNMENT_SPAN: Int = 1
        const val FIRST_SPAN: Int = ALIGNMENT_SPAN
        const val FOREGROUND_COLOR_SPAN: Int = 2
        const val RELATIVE_SIZE_SPAN: Int = 3
        const val SCALE_X_SPAN: Int = 4
        const val STRIKETHROUGH_SPAN: Int = 5
        const val UNDERLINE_SPAN: Int = 6
        const val STYLE_SPAN: Int = 7
        const val BULLET_SPAN: Int = 8
        const val QUOTE_SPAN: Int = 9
        const val LEADING_MARGIN_SPAN: Int = 10
        const val URL_SPAN: Int = 11
        const val BACKGROUND_COLOR_SPAN: Int = 12
        const val TYPEFACE_SPAN: Int = 13
        const val SUPERSCRIPT_SPAN: Int = 14
        const val SUBSCRIPT_SPAN: Int = 15
        const val ABSOLUTE_SIZE_SPAN: Int = 16
        const val TEXT_APPEARANCE_SPAN: Int = 17
        const val ANNOTATION: Int = 18
        const val SUGGESTION_SPAN: Int = 19
        const val SPELL_CHECK_SPAN: Int = 20
        const val SUGGESTION_RANGE_SPAN: Int = 21
        const val EASY_EDIT_SPAN: Int = 22
        const val LOCALE_SPAN: Int = 23
        const val TTS_SPAN: Int = 24
        const val ACCESSIBILITY_CLICKABLE_SPAN: Int = 25
        const val ACCESSIBILITY_URL_SPAN: Int = 26
        const val LINE_BACKGROUND_SPAN: Int = 27
        const val LINE_HEIGHT_SPAN: Int = 28
        const val ACCESSIBILITY_REPLACEMENT_SPAN: Int = 29
        const val LINE_BREAK_CONFIG_SPAN: Int = 30
        const val NO_WRITING_TOOLS_SPAN: Int = 31
        const val LAST_SPAN: Int = NO_WRITING_TOOLS_SPAN
        private const val PARCEL_SAFE_TEXT_LENGTH: Int = 100000

        const val CAP_MODE_CHARACTERS = 0x1000
        const val CAP_MODE_WORDS = 0x2000
        const val CAP_MODE_SENTENCES = 0x4000

        private var sTemp: CharArray? = null

        fun getChars(s: CharSequence, start: Int, end: Int, dest: CharArray, destoff: Int) {
            when (s) {
                is String -> s.toCharArray(dest, destoff, start, end)
                is StringBuilder -> s.toCharArray(dest, destoff, start, end)
                is GetChars -> s.getChars(start, end, dest, destoff)
                else -> {
                    var offset = destoff
                    for (i in start until end) dest[offset++] = s[i]
                }
            }
        }

        fun getEllipsisString(method: TextUtils.TruncateAt): String {
            return if ((method == TextUtils.TruncateAt.END_SMALL)) ELLIPSIS_TWO_DOTS
            else ELLIPSIS_NORMAL
        }

        fun indexOf(s: CharSequence, ch: Char): Int {
            return indexOf(s, ch, 0)
        }

        fun indexOf(s: CharSequence, needle: CharSequence): Int {
            return indexOf(s, needle, 0, s.length)
        }

        fun indexOf(s: CharSequence, ch: Char, start: Int): Int {
            if (s is String) return s.indexOf(ch, start)

            return indexOf(s, ch, start, s.length)
        }

        fun indexOf(s: CharSequence, needle: CharSequence, start: Int): Int {
            return indexOf(s, needle, start, s.length)
        }

        fun indexOf(s: CharSequence, ch: Char, start: Int, end: Int): Int {
            var start = start
            if (s is GetChars || s is StringBuilder || s is String) {
                val INDEX_INCREMENT = 500
                val temp = obtain(INDEX_INCREMENT)

                while (start < end) {
                    var segend = start + INDEX_INCREMENT
                    if (segend > end) segend = end

                    getChars(s, start, segend, temp, 0)

                    val count = segend - start
                    for (i in 0 until count) {
                        if (temp[i] == ch) {
                            recycle(temp)
                            return i + start
                        }
                    }

                    start = segend
                }

                recycle(temp)
                return -1
            }

            for (i in start until end) if (s[i] == ch) return i

            return -1
        }

        fun indexOf(s: CharSequence, needle: CharSequence, start: Int, end: Int): Int {
            var start = start
            val nlen = needle.length
            if (nlen == 0) return start

            val c: Char = needle[0]

            while (true) {
                start = indexOf(s, c, start)
                if (start > end - nlen) {
                    break
                }

                if (start < 0) {
                    return -1
                }

                if (regionMatches(s, start, needle, 0, nlen)) {
                    return start
                }

                start++
            }
            return -1
        }

        fun lastIndexOf(s: CharSequence, ch: Char): Int {
            return lastIndexOf(s, ch, s.length - 1)
        }

        fun lastIndexOf(s: CharSequence, ch: Char, last: Int): Int {
            if (s is String) return s.lastIndexOf(ch, last)

            return lastIndexOf(s, ch, 0, last)
        }

        fun lastIndexOf(s: CharSequence, ch: Char, start: Int, last: Int): Int {
            var last = last
            if (last < 0) return -1
            if (last >= s.length) last = s.length - 1

            var end = last + 1

            if (s is GetChars || s is StringBuilder || s is String) {
                val INDEX_INCREMENT = 500
                val temp = obtain(INDEX_INCREMENT)

                while (start < end) {
                    var segstart = end - INDEX_INCREMENT
                    if (segstart < start) segstart = start

                    getChars(s, segstart, end, temp, 0)

                    val count = end - segstart
                    for (i in count - 1 downTo 0) {
                        if (temp[i] == ch) {
                            recycle(temp)
                            return i + segstart
                        }
                    }

                    end = segstart
                }

                recycle(temp)
                return -1
            }

            for (i in end - 1 downTo start) if (s[i] == ch) return i

            return -1
        }

        fun regionMatches(
            one: CharSequence,
            toffset: Int,
            two: CharSequence,
            ooffset: Int,
            len: Int,
        ): Boolean {
            val tempLen = 2 * len
            if (tempLen < len) {
                // Integer overflow; len is unreasonably large
                throw IndexOutOfBoundsException()
            }
            val temp = obtain(tempLen)

            getChars(one, toffset, toffset + len, temp, 0)
            getChars(two, ooffset, ooffset + len, temp, len)

            var match = true
            for (i in 0 until len) {
                if (temp[i] != temp[i + len]) {
                    match = false
                    break
                }
            }

            recycle(temp)
            return match
        }

        fun substring(source: CharSequence, start: Int, end: Int): String {
            if (source is String) return source.substring(start, end)
            if (source is StringBuilder) return source.substring(start, end)

            val temp = obtain(end - start)
            getChars(source, start, end, temp, 0)
            val ret = temp.concatToString(0, 0 + end - start)
            recycle(temp)

            return ret
        }

        fun stringOrSpannedString(source: CharSequence?): CharSequence? {
            if (source == null) return null
            if (source is SpannedString) return source
            if (source is Spanned) return SpannedString(source)

            return source.toString()
        }

        fun isEmpty(str: CharSequence?): Boolean {
            return str == null || str.length == 0
        }

        fun nullIfEmpty(str: String?): String? {
            return if (isEmpty(str)) null else str
        }

        fun emptyIfNull(str: String?): String {
            return if (str == null) "" else str
        }

        fun length(s: String?): Int {
            return if (s != null) s.length else 0
        }

        fun getTrimmedLength(s: CharSequence): Int {
            val len = s.length

            var start = 0
            while (start < len && s[start] <= ' ') {
                start++
            }

            var end = len
            while (end > start && s[end - 1] <= ' ') {
                end--
            }

            return end - start
        }

        fun getReverse(source: CharSequence, start: Int, end: Int): CharSequence {
            return Reverser(source, start, end)
        }

        fun replace(
            template: CharSequence,
            sources: Array<String>,
            destinations: Array<CharSequence>,
        ): CharSequence {
            val tb = SpannableStringBuilder(template)

            for (i in 0 until sources.size) {
                val where = indexOf(tb, sources[i])

                if (where >= 0)
                    tb.setSpan(
                        sources[i],
                        where,
                        where + sources[i].length,
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
                    )
            }

            for (i in 0 until sources.size) {
                val start = tb.getSpanStart(sources[i])
                val end = tb.getSpanEnd(sources[i])

                if (start >= 0) {
                    tb.replace(start, end, destinations[i])
                }
            }

            return tb
        }

        fun expandTemplate(template: CharSequence, vararg values: CharSequence): CharSequence {
            if (values.size > 9) {
                throw IllegalArgumentException("max of 9 values are supported")
            }

            val ssb = SpannableStringBuilder(template)

            try {
                var i = 0
                while (i < ssb.length) {
                    if (ssb[i] == '^') {
                        val next: Char = ssb[i + 1]
                        if (next == '^') {
                            ssb.delete(i + 1, i + 2)
                            ++i
                            continue
                        } else if (next.isDigit()) {
                            val which = next.digitToInt() - 1
                            if (which < 0) {
                                throw IllegalArgumentException(
                                    "template requests value ^" + (which + 1)
                                )
                            }
                            if (which >= values.size) {
                                throw IllegalArgumentException(
                                    "template requests value ^" +
                                        (which + 1) +
                                        "; only " +
                                        values.size +
                                        " provided"
                                )
                            }
                            ssb.replace(i, i + 2, values[which])
                            i += values[which].length
                            continue
                        }
                    }
                    ++i
                }
            } catch (_: IndexOutOfBoundsException) {
                // happens when ^ is the last character in the string.
            }
            return ssb
        }

        fun getOffsetBefore(text: CharSequence, offset: Int): Int {
            var offset = offset
            if (offset == 0) return 0
            if (offset == 1) return 0

            val c: Char = text[offset - 1]

            if (c >= '\uDC00' && c <= '\uDFFF') {
                val c1: Char = text[offset - 2]

                if (c1 >= '\uD800' && c1 <= '\uDBFF') offset -= 2 else offset -= 1
            } else {
                offset -= 1
            }

            if (text is Spanned) {
                val spans =
                    text.getSpans(
                        offset,
                        offset,
                        ReplacementSpan::class,
                    )

                for (i in 0 until spans.size) {
                    val start = text.getSpanStart(spans[i])
                    val end = text.getSpanEnd(spans[i])

                    if (start < offset && end > offset) offset = start
                }
            }

            return offset
        }

        fun getOffsetAfter(text: CharSequence, offset: Int): Int {
            var offset = offset
            val len = text.length

            if (offset == len) return len
            if (offset == len - 1) return len

            val c: Char = text[offset]

            if (c >= '\uD800' && c <= '\uDBFF') {
                val c1: Char = text[offset + 1]

                if (c1 >= '\uDC00' && c1 <= '\uDFFF') offset += 2 else offset += 1
            } else {
                offset += 1
            }

            if (text is Spanned) {
                val spans =
                    text.getSpans(
                        offset,
                        offset,
                        ReplacementSpan::class,
                    )

                for (i in 0 until spans.size) {
                    val start = text.getSpanStart(spans[i])
                    val end = text.getSpanEnd(spans[i])

                    if (start < offset && end > offset) offset = end
                }
            }

            return offset
        }

        fun copySpansFrom(
            source: Spanned,
            start: Int,
            end: Int,
            kind: KClass<*>?,
            dest: Spannable,
            destoff: Int,
        ) {
            val kind = kind ?: Any::class
            val spans = source.getSpans(start, end, kind)

            for (i in 0 until spans.size) {
                var st = source.getSpanStart(spans[i])
                var en = source.getSpanEnd(spans[i])
                val fl = source.getSpanFlags(spans[i])

                if (st < start) st = start
                if (en > end) en = end

                dest.setSpan(
                    spans[i],
                    st - start + destoff,
                    en - start + destoff,
                    fl,
                )
            }
        }

        fun ellipsize(
            text: CharSequence,
            p: TextPaint,
            avail: Float,
            where: TruncateAt,
        ): CharSequence {
            return ellipsize(text, p, avail, where, false, null)
        }

        fun ellipsize(
            text: CharSequence,
            paint: TextPaint,
            avail: Float,
            where: TruncateAt,
            preserveLength: Boolean,
            callback: EllipsizeCallback?,
        ): CharSequence {
            return ellipsize(
                text,
                paint,
                avail,
                where,
                preserveLength,
                callback,
                TextDirectionHeuristics.FIRSTSTRONG_LTR,
                getEllipsisString(where),
            )
        }

        fun ellipsize(
            text: CharSequence,
            paint: TextPaint,
            avail: Float,
            where: TruncateAt,
            preserveLength: Boolean,
            callback: EllipsizeCallback?,
            textDir: TextDirectionHeuristic,
            ellipsis: String,
        ): CharSequence {
            var avail = avail

            val len = text.length

            var mt: MeasuredParagraph? = null
            try {
                mt = MeasuredParagraph.buildForMeasurement(paint, text, 0, text.length, textDir, mt)
                val width: Float = mt.wholeWidth

                if (width <= avail) {
                    if (callback != null) {
                        callback.ellipsized(0, 0)
                    }

                    return text
                }

                // XXX assumes ellipsis string does not require shaping and
                // is unaffected by style
                val ellipsiswid: Float = paint.measureText(ellipsis)
                avail -= ellipsiswid

                var left = 0
                var right = len
                if (avail < 0) {
                    // it all goes
                } else if (where == TruncateAt.START) {
                    right = len - mt.breakText(len, false, avail)
                } else if (where == TruncateAt.END || where == TruncateAt.END_SMALL) {
                    left = mt.breakText(len, true, avail)
                } else {
                    right = len - mt.breakText(len, false, avail / 2)
                    avail -= mt.measure(right, len)
                    left = mt.breakText(right, true, avail)
                }

                if (callback != null) {
                    callback.ellipsized(left, right)
                }

                val buf = mt.chars
                val sp = text as? Spanned

                val removed = right - left
                val remaining = len - removed
                if (preserveLength) {
                    if (remaining > 0 && removed >= ellipsis.length) {
                        ellipsis.toCharArray(buf, left)
                        left += ellipsis.length
                    } // else skip the ellipsis
                    for (i in left until right) {
                        buf[i] = ELLIPSIS_FILLER
                    }
                    val s = buf.concatToString(0, 0 + len)
                    if (sp == null) {
                        return s
                    }
                    val ss = SpannableString(s)
                    copySpansFrom(sp, 0, len, Any::class, ss, 0)
                    return ss
                }

                if (remaining == 0) {
                    return ""
                }

                if (sp == null) {
                    val sb = StringBuilder(remaining + ellipsis.length)
                    sb.appendRange(buf, 0, left)
                    sb.append(ellipsis)
                    sb.appendRange(buf, right, len)
                    return sb.toString()
                }

                val ssb = SpannableStringBuilder()
                ssb.append(text, 0, left)
                ssb.append(ellipsis)
                ssb.append(text, right, len)
                return ssb
            } finally {
                if (mt != null) {
                    mt.recycle()
                }
            }
        }

        fun commaEllipsize(
            text: CharSequence,
            p: TextPaint,
            avail: Float,
            oneMore: String,
            more: String,
        ): CharSequence {
            return commaEllipsize(
                text,
                p,
                avail,
                oneMore,
                more,
                TextDirectionHeuristics.FIRSTSTRONG_LTR,
            )
        }

        fun commaEllipsize(
            text: CharSequence,
            p: TextPaint,
            avail: Float,
            oneMore: String,
            more: String,
            textDir: TextDirectionHeuristic,
        ): CharSequence {

            var mt: MeasuredParagraph? = null
            var tempMt: MeasuredParagraph? = null
            try {
                val len = text.length
                mt = MeasuredParagraph.buildForMeasurement(p, text, 0, len, textDir, mt)
                val width: Float = mt.wholeWidth
                if (width <= avail) {
                    return text
                }

                val buf = mt.chars

                var commaCount = 0
                for (i in 0 until len) {
                    if (buf[i] == ',') {
                        commaCount++
                    }
                }

                var remaining = commaCount + 1

                var ok = 0
                var okFormat = ""

                var w = 0
                var count = 0
                val widths = mt.widths.rawArray

                for (i in 0 until len) {
                    w = (w + widths[i]).toInt()

                    if (buf[i] == ',') {
                        count++

                        var format: String
                        // XXX should not insert spaces, should be part of string
                        // XXX should use plural rules and not assume English plurals
                        if (--remaining == 1) {
                            format = " " + oneMore
                        } else {
                            format = " " + String.format(more, remaining)
                        }

                        // XXX this is probably ok, but need to look at it more
                        tempMt =
                            MeasuredParagraph.buildForMeasurement(
                                p,
                                format,
                                0,
                                format.length,
                                textDir,
                                tempMt,
                            )
                        val moreWid: Float = tempMt.wholeWidth

                        if (w + moreWid <= avail) {
                            ok = i + 1
                            okFormat = format
                        }
                    }
                }

                val out = SpannableStringBuilder(okFormat)
                out.insert(0, text, 0, ok)
                return out
            } finally {
                if (mt != null) {
                    mt.recycle()
                }
                if (tempMt != null) {
                    tempMt.recycle()
                }
            }
        }

        fun couldAffectRtl(c: Char): Boolean {
            return c.code in 0x0590..0x08FF || // RTL scripts
                c.code == 0x200E || // Bidi format character
                c.code == 0x200F || // Bidi format character
                c.code in 0x202A..0x202E || // Bidi format characters
                c.code in 0x2066..0x2069 || // Bidi format characters
                c.code in 0xD800..0xDFFF || // Surrogate pairs
                c.code in 0xFB1D..0xFDFF || // Hebrew and Arabic presentation forms
                c.code in 0xFE70..0xFEFE // Arabic presentation forms
        }

        fun doesNotNeedBidi(text: CharArray, start: Int, len: Int): Boolean {
            val end = start + len
            for (i in start until end) {
                if (couldAffectRtl(text[i])) {
                    return false
                }
            }
            return true
        }

        fun obtain(len: Int): CharArray {
            var buf = sTemp
            sTemp = null

            if (buf == null || buf.size < len) buf = ArrayUtils.newUnpaddedCharArray(len)

            return buf
        }

        fun recycle(temp: CharArray) {
            if (temp.size > 1000) return

            sTemp = temp
        }

        fun concat(vararg text: CharSequence?): CharSequence? {
            if (text.size == 0) {
                return ""
            }

            if (text.size == 1) {
                return text[0]
            }

            var spanned = false
            for (piece in text) {
                if (piece is Spanned) {
                    spanned = true
                    break
                }
            }

            if (spanned) {
                val ssb = SpannableStringBuilder()
                for (piece in text) {
                    // If a piece is null, we append the string "null" for compatibility with the
                    // behavior of StringBuilder and the behavior of the concat() method in earlier
                    // versions of Android.
                    ssb.append(if (piece == null) "null" else piece)
                }
                return SpannedString(ssb)
            } else {
                val sb = StringBuilder()
                for (piece in text) {
                    sb.append(piece)
                }
                return sb.toString()
            }
        }

        fun isPrintableAscii(c: Char): Boolean {
            val asciiFirst = 0x20
            val asciiLast = 0x7E // included
            return (c.code in asciiFirst..asciiLast) || c == '\r' || c == '\n'
        }

        fun isPrintableAsciiOnly(str: CharSequence): Boolean {
            val len = str.length
            for (i in 0 until len) {
                if (!isPrintableAscii(str[i])) {
                    return false
                }
            }
            return true
        }

        @Suppress("UNCHECKED_CAST")
        fun <T : Any> removeEmptySpans(
            spans: Array<T>,
            spanned: Spanned,
            klass: KClass<T>,
        ): Array<T> {
            var copy: Array<T?>? = null
            var count = 0

            for (i in 0 until spans.size) {
                val span = spans[i]
                val start = spanned.getSpanStart(span)
                val end = spanned.getSpanEnd(span)

                if (start == end) {
                    if (copy == null) {
                        copy = ArrayUtils.newUnpaddedArray(klass, spans.size - 1)
                        spans.copyInto(copy, 0, 0, i)
                        count = i
                    }
                } else {
                    if (copy != null) {
                        copy[count] = span
                        count++
                    }
                }
            }

            if (copy != null) {
                val result = ArrayUtils.newUnpaddedArray(klass, count)
                copy.copyInto(result, 0, 0, count)
                return result as Array<T>
            } else {
                return spans
            }
        }

        fun packRangeInLong(start: Int, end: Int): Long {
            return (start.toLong() shl 32) or end.toLong()
        }

        fun unpackRangeStartFromLong(range: Long): Int {
            return (range ushr 32).toInt()
        }

        fun unpackRangeEndFromLong(range: Long): Int {
            return (range and 0x00000000FFFFFFFFL).toInt()
        }

        fun trimNoCopySpans(charSequence: CharSequence?): CharSequence? {
            if (charSequence != null && charSequence is Spanned) {
                // SpannableStringBuilder copy constructor trims NoCopySpans.
                return SpannableStringBuilder(charSequence)
            }
            return charSequence
        }

        fun wrap(builder: StringBuilder, start: String, end: String) {
            builder.insert(0, start)
            builder.append(end)
        }

        fun <T : CharSequence> trimToParcelableSize(text: T?): T? {
            return trimToSize(text, PARCEL_SAFE_TEXT_LENGTH)
        }

        @Suppress("UNCHECKED_CAST")
        fun <T : CharSequence> trimToSize(text: T?, size: Int): T? {
            var size = size
            require(size > 0)
            if (text == null || text.length <= size) return text
            if (Character.isHighSurrogate(text[size - 1]) && Character.isLowSurrogate(text[size])) {
                size = size - 1
            }
            return (text.subSequence(0, size) as T)
        }

        @Suppress("UNCHECKED_CAST")
        fun <T : CharSequence> trimToLengthWithEllipsis(text: T?, size: Int): T? {
            var trimmed = trimToSize(text, size)
            if (text != null && trimmed != null && trimmed.length < text.length) {
                trimmed = ((trimmed.toString() + "...") as T)
            }
            return trimmed
        }

        fun isWhitespaceExceptNewline(codePoint: Int): Boolean {
            return isWhitespace(codePoint) && !isNewline(codePoint)
        }

        fun withoutPrefix(prefix: String?, str: String?): String? {
            if (prefix == null || str == null) return str
            return if (str.startsWith(prefix)) str.substring(prefix.length) else str
        }

        fun truncateStringForUtf8Storage(str: String, maxbytes: Int): String {
            if (maxbytes < 0) throw IndexOutOfBoundsException()
            var bytes = 0
            var i = 0
            while (i < str.length) {
                val cp = Character.codePointAt(str, i)
                bytes +=
                    when {
                        cp < 0x80 -> 1
                        cp < 0x800 -> 2
                        cp < Character.MIN_SUPPLEMENTARY_CODE_POINT -> 3
                        else -> 4
                    }
                if (bytes > maxbytes) return str.substring(0, i)
                i += Character.charCount(cp)
            }
            return str
        }

        fun join(delimiter: CharSequence?, tokens: Array<out Any?>): String =
            join(delimiter, tokens.asIterable())

        fun join(delimiter: CharSequence?, tokens: Iterable<Any?>): String {
            val it = tokens.iterator()
            if (!it.hasNext()) return ""
            val sb = StringBuilder()
            sb.append(it.next())
            while (it.hasNext()) {
                sb.append(delimiter)
                sb.append(it.next())
            }
            return sb.toString()
        }

        fun split(text: String, expression: String): Array<String> =
            if (text.isEmpty()) emptyArray() else split(text, Regex(expression))

        // Divergence: Kotlin Regex uses the browser regex engine for this split API.
        fun split(text: String, pattern: Regex): Array<String> {
            if (text.isEmpty()) return emptyArray()
            val result = mutableListOf<String>()
            var end = 0
            for (match in pattern.findAll(text)) {
                val start = match.range.first
                // A zero-width match at the beginning does not produce an empty token.
                if (start == 0 && match.value.isEmpty()) continue
                result.add(text.substring(end, start))
                end = start + match.value.length
            }
            result.add(text.substring(end))
            return result.toTypedArray()
        }

        fun firstNotEmpty(a: String?, b: String): String {
            if (!a.isNullOrEmpty()) return a
            require(b.isNotEmpty())
            return b
        }

        // Divergence: Wasm provides no JVM String.intern pool.
        fun safeIntern(s: String?): String? = s

        fun equals(a: CharSequence?, b: CharSequence?): Boolean {
            if (a === b) return true
            if (a == null || b == null || a.length != b.length) return false
            if (a is String && b is String) return a == b
            for (i in 0 until a.length) {
                if (a[i] != b[i]) return false
            }
            return true
        }

        fun toUpperCase(locale: Locale?, source: CharSequence, copySpans: Boolean): CharSequence {
            val original = source.toString()
            val languageTag = (locale ?: Locale.getDefault()).toLanguageTag().ifEmpty { "und" }
            val upper = localeUpperCase(original, languageTag)
            if (upper == original) return source
            if (!copySpans) return StringBuilder(upper)

            // Divergence: the browser supplies casing but does not expose ICU's Edits.
            // Map boundaries through code-point casing, including contextual contractions.
            val offsets = IntArray(original.length + 1)
            var sourceIndex = 0
            var destIndex = 0
            val contextual = languageTag.substringBefore('-') in setOf("lt", "el")
            while (sourceIndex < original.length) {
                val cp = Character.codePointAt(original, sourceIndex)
                val next = sourceIndex + Character.charCount(cp)
                val piece = original.substring(sourceIndex, next)
                val destEnd =
                    if (contextual) localeUpperCase(original.substring(0, next), languageTag).length
                    else destIndex + localeUpperCase(piece, languageTag).length
                val unchanged =
                    destEnd - destIndex == piece.length &&
                        upper.regionMatches(destIndex, piece, 0, piece.length)
                for (i in sourceIndex + 1 until next) {
                    offsets[i] =
                        if (unchanged) destIndex + i - sourceIndex else minOf(destEnd, upper.length)
                }
                offsets[next] = minOf(destEnd, upper.length)
                destIndex = destEnd
                sourceIndex = next
            }
            offsets[original.length] = upper.length

            val result = SpannableStringBuilder(upper)
            val spanned = source as Spanned
            for (span in spanned.getSpans(0, original.length, Any::class)) {
                val start = offsets[spanned.getSpanStart(span).coerceIn(0, original.length)]
                val end = offsets[spanned.getSpanEnd(span).coerceIn(0, original.length)]
                result.setSpan(span, start, end, spanned.getSpanFlags(span))
            }
            return result
        }

        fun listEllipsize(
            context: Context?,
            elements: List<CharSequence>?,
            separator: String,
            paint: TextPaint,
            avail: Float,
            moreId: Int,
        ): CharSequence {
            if (elements.isNullOrEmpty()) return ""
            val res = context?.resources
            val formatter = BidiFormatter.getInstance(res?.configuration?.locale ?: Locale.getDefault())
            val output = SpannableStringBuilder()
            val endIndexes = IntArray(elements.size)
            for (i in elements.indices) {
                output.append(formatter.unicodeWrap(elements[i]))
                if (i != elements.lastIndex) output.append(separator)
                endIndexes[i] = output.length
            }

            for (i in elements.lastIndex downTo 0) {
                output.delete(endIndexes[i], output.length)
                val remaining = elements.lastIndex - i
                if (remaining > 0) {
                    val more =
                        res?.getQuantityString(moreId, remaining, remaining) ?: ELLIPSIS_NORMAL
                    output.append(formatter.unicodeWrap(more))
                }
                if (paint.measureText(output, 0, output.length) <= avail) return output
            }
            return ""
        }

        fun htmlEncode(s: String): String {
            val sb = StringBuilder()
            for (ch in s) {
                when (ch) {
                    '<' -> sb.append("&lt;")
                    '>' -> sb.append("&gt;")
                    '&' -> sb.append("&amp;")
                    '\'' -> sb.append("&#39;")
                    '"' -> sb.append("&quot;")
                    else -> sb.append(ch)
                }
            }
            return sb.toString()
        }

        fun isGraphic(str: CharSequence): Boolean {
            var i = 0
            while (i < str.length) {
                val cp = Character.codePointAt(str, i)
                if (isGraphicCodePoint(cp)) return true
                i += Character.charCount(cp)
            }
            return false
        }

        fun isGraphic(c: Char): Boolean = isGraphicCodePoint(c.code)

        fun isDigitsOnly(str: CharSequence): Boolean {
            var i = 0
            while (i < str.length) {
                val cp = Character.codePointAt(str, i)
                if (!isDecimalDigit(cp)) return false
                i += Character.charCount(cp)
            }
            return true
        }

        fun getCapsMode(cs: CharSequence, off: Int, reqModes: Int): Int {
            if (off < 0) return 0
            var mode = reqModes and CAP_MODE_CHARACTERS
            if ((reqModes and (CAP_MODE_WORDS or CAP_MODE_SENTENCES)) == 0) return mode

            // Back over allowed opening punctuation.
            var i = off
            while (i > 0) {
                val c = cs[i - 1]
                if (c != '"' && c != '\'' && c.category != CharCategory.START_PUNCTUATION) break
                i--
            }

            // Start of paragraph, with optional whitespace.
            var j = i
            while (j > 0 && (cs[j - 1] == ' ' || cs[j - 1] == '\t')) j--
            if (j == 0 || cs[j - 1] == '\n') return mode or CAP_MODE_WORDS
            if ((reqModes and CAP_MODE_SENTENCES) == 0) {
                if (i != j) mode = mode or CAP_MODE_WORDS
                return mode
            }
            if (i == j) return mode

            // Back over allowed closing punctuation.
            while (j > 0) {
                val c = cs[j - 1]
                if (c != '"' && c != '\'' && c.category != CharCategory.END_PUNCTUATION) break
                j--
            }

            if (j > 0) {
                val c = cs[j - 1]
                if (c == '.' || c == '?' || c == '!') {
                    // A word containing another period is an abbreviation.
                    if (c == '.') {
                        for (k in j - 2 downTo 0) {
                            val prior = cs[k]
                            if (prior == '.') return mode
                            if (!prior.isLetter()) break
                        }
                    }
                    return mode or CAP_MODE_SENTENCES
                }
            }
            return mode
        }

        fun delimitedStringContains(
            delimitedString: String?,
            delimiter: Char,
            item: String?,
        ): Boolean {
            if (delimitedString.isNullOrEmpty() || item.isNullOrEmpty()) return false
            var pos = delimitedString.indexOf(item)
            while (pos != -1) {
                if (pos == 0 || delimitedString[pos - 1] == delimiter) {
                    val expectedDelimiterPos = pos + item.length
                    if (
                        expectedDelimiterPos == delimitedString.length ||
                            delimitedString[expectedDelimiterPos] == delimiter
                    )
                        return true
                }
                pos = delimitedString.indexOf(item, pos + 1)
            }
            return false
        }

        fun getLayoutDirectionFromLocale(locale: Locale?): Int {
            // Not ported: the Android system property debug.force_rtl is unavailable in a browser.
            if (locale == null || locale == Locale.ROOT) return 0
            return if (isRtlLocale(locale.toLanguageTag())) 1 else 0
        }

        fun formatSimple(format: String, vararg args: Any?): String {
            val sb = StringBuilder(format)
            var j = 0
            var i = 0
            while (i < sb.length) {
                if (sb[i] != '%') {
                    i++
                    continue
                }
                var code = sb[i + 1]
                var prefixChar = '\u0000'
                var prefixLen = 0
                var consume = 2
                while (code in '0'..'9') {
                    if (prefixChar == '\u0000') prefixChar = if (code == '0') '0' else ' '
                    prefixLen = prefixLen * 10 + code.digitToInt()
                    consume++
                    code = sb[i + consume - 1]
                }
                val repl =
                    when (code) {
                        'b',
                        'c',
                        'd',
                        'f',
                        's',
                        'x' -> {
                            require(j < args.size) { "Too few arguments" }
                            val arg = args[j++]
                            when (code) {
                                'b' -> (if (arg is Boolean) arg else arg != null).toString()
                                'x' ->
                                    when (arg) {
                                        is Int -> arg.toUInt().toString(16)
                                        is Long -> arg.toULong().toString(16)
                                        else ->
                                            throw IllegalArgumentException(
                                                "Unsupported hex type " + arg!!::class
                                            )
                                    }
                                else -> arg.toString()
                            }
                        }
                        '%' -> "%"
                        else -> throw IllegalArgumentException("Unsupported format code " + code)
                    }
                sb.setRange(i, i + consume, repl)
                val prefixInsert = if (prefixChar == '0' && repl[0] == '-') 1 else 0
                for (k in repl.length until prefixLen) sb.insert(i + prefixInsert, prefixChar)
                i += maxOf(repl.length, prefixLen)
            }
            require(j == args.size) { "Too many arguments" }
            return sb.toString()
        }

        fun hasStyleSpan(spanned: Spanned): Boolean {
            val styleClasses =
                arrayOf(CharacterStyle::class, ParagraphStyle::class, UpdateAppearance::class)
            for (clazz in styleClasses) {
                if (spanned.nextSpanTransition(-1, spanned.length, clazz) < spanned.length)
                    return true
            }
            return false
        }

        fun isNewline(codePoint: Int): Boolean =
            codePoint == LINE_FEED_CODE_POINT || codePoint == 0x2028 || codePoint == 0x2029

        fun isWhitespace(codePoint: Int): Boolean =
            codePoint in 0x09..0x0D ||
                codePoint in 0x1C..0x20 ||
                codePoint == NBSP_CODE_POINT ||
                codePoint == 0x1680 ||
                codePoint in 0x2000..0x2006 ||
                codePoint in 0x2008..0x200A ||
                codePoint == 0x2028 ||
                codePoint == 0x2029 ||
                codePoint == 0x205F ||
                codePoint == 0x3000

        fun isPunctuation(codePoint: Int): Boolean =
            Character.isValidCodePoint(codePoint) && isPunctuationCodePoint(codePoint)
    }
}

private fun localeUpperCase(text: String, tag: String): String =
    js("{try { return text.toLocaleUpperCase(tag); } catch (e) { return text.toUpperCase(); }}")

// Divergence: browser locale data supplies the likely script in place of Android ULocale.
private fun isRtlLocale(tag: String): Boolean =
    js(
        "{try { const locale = new Intl.Locale(tag); if ((locale.getTextInfo?.() ?? locale.textInfo)?.direction === 'rtl') return true; const script = locale.maximize().script; return /^(Adlm|Arab|Armi|Avst|Chrs|Elym|Hatr|Hebr|Hung|Khar|Lydi|Mand|Mani|Mend|Merc|Mero|Narb|Nbat|Nkoo|Orkh|Ougr|Palm|Phli|Phlp|Phnx|Prti|Rohg|Samr|Sarb|Sogd|Sogo|Syrc|Thaa|Yezi)$/.test(script); } catch (e) { return false; }}"
    )

private fun isGraphicCodePoint(cp: Int): Boolean =
    js("/[^\\p{Cc}\\p{Cf}\\p{Cs}\\p{Cn}\\p{Z}]/u.test(String.fromCodePoint(cp))")

private fun isDecimalDigit(cp: Int): Boolean = js("/\\p{Nd}/u.test(String.fromCodePoint(cp))")

private fun isPunctuationCodePoint(cp: Int): Boolean =
    js("/\\p{P}/u.test(String.fromCodePoint(cp))")
