// Translated from frameworks/base/core/java/android/text/AndroidBidi.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2010 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.text

import android.text.Layout.Directions
import java.lang.Character
import org.jetbrains.skia.icu.CharDirection
import org.jetbrains.skia.shaper.IcuBidiRunIterator

open class AndroidBidi {
    companion object {
        fun bidi(dir: Int, chs: CharArray, chInfo: ByteArray): Int {
            val length = chs.size
            if (chInfo.size < length) throw IndexOutOfBoundsException()

            val defaultRtl = dir == Layout.DIR_REQUEST_DEFAULT_RTL
            val defaultDirection = defaultRtl || dir == Layout.DIR_REQUEST_DEFAULT_LTR
            val baseLevel =
                if (defaultDirection) {
                    resolveBaseLevel(chs, 0, paragraphLimit(chs, 0), defaultRtl)
                } else if (dir == Layout.DIR_REQUEST_RTL) {
                    1
                } else {
                    0
                }

            // Skiko exposes forced LTR/RTL analysis. Resolve contextual levels per paragraph
            // before invoking it and copy the logical runs to the UTF-16 levels buffer.
            var start = 0
            while (start < length) {
                val end = paragraphLimit(chs, start)
                val level =
                    if (start == 0 || !defaultDirection) baseLevel
                    else resolveBaseLevel(chs, start, end, defaultRtl)
                fillLevels(chs, start, end, level, chInfo)
                start = end
            }
            return if (baseLevel == 0) Layout.DIR_LEFT_TO_RIGHT else Layout.DIR_RIGHT_TO_LEFT
        }

        internal fun paragraphLimit(chars: CharArray, start: Int): Int {
            var i = start
            while (i < chars.size) {
                val cp = Character.codePointAt(chars, i)
                i += Character.charCount(cp)
                if (CharDirection.of(cp) == CharDirection.BLOCK_SEPARATOR) {
                    // CRLF is a single paragraph separator.
                    return if (cp == 0x0D && i < chars.size && chars[i] == '\n') i + 1 else i
                }
            }
            return chars.size
        }

        private fun resolveBaseLevel(
            chars: CharArray,
            start: Int,
            end: Int,
            defaultRtl: Boolean,
        ): Int {
            var isolates = 0
            var i = start
            while (i < end) {
                val cp = Character.codePointAt(chars, i, end)
                i += Character.charCount(cp)
                when (CharDirection.of(cp)) {
                    CharDirection.LEFT_TO_RIGHT_ISOLATE,
                    CharDirection.RIGHT_TO_LEFT_ISOLATE,
                    CharDirection.FIRST_STRONG_ISOLATE -> isolates++
                    CharDirection.POP_DIRECTIONAL_ISOLATE -> if (isolates > 0) isolates--
                    CharDirection.LEFT_TO_RIGHT -> if (isolates == 0) return 0
                    CharDirection.RIGHT_TO_LEFT,
                    CharDirection.RIGHT_TO_LEFT_ARABIC -> if (isolates == 0) return 1
                }
            }
            return if (defaultRtl) 1 else 0
        }

        private fun fillLevels(
            chars: CharArray,
            start: Int,
            end: Int,
            level: Int,
            levels: ByteArray,
        ) {
            val text =
                buildString(end - start) {
                    var i = start
                    while (i < end) {
                        val ch = chars[i++]
                        if (
                            Character.isHighSurrogate(ch) &&
                                i < end &&
                                Character.isLowSurrogate(chars[i])
                        ) {
                            append(ch)
                            append(chars[i++])
                        } else {
                            // Skiko transports through UTF-8. An unpaired surrogate has bidi class
                            // L.
                            append(if (Character.isSurrogate(ch)) 'a' else ch)
                        }
                    }
                }
            val iterator = IcuBidiRunIterator(text, level)
            try {
                var offset = 0
                while (iterator.hasNext()) {
                    val run = iterator.next()
                    // ManagedRunIterator converts Skia's UTF-8 positions to UTF-16.
                    levels.fill(run.level.toByte(), start + offset, start + run.end)
                    offset = run.end
                }
            } finally {
                iterator.close()
            }
        }

        fun directions(
            dir: Int,
            levels: ByteArray,
            lstart: Int,
            chars: CharArray,
            cstart: Int,
            len: Int,
        ): Directions {
            if (len == 0) {
                return Layout.DIRS_ALL_LEFT_TO_RIGHT
            }

            val baseLevel = if (dir == Layout.DIR_LEFT_TO_RIGHT) 0 else 1
            var curLevel = levels[lstart].toInt()
            var minLevel = curLevel
            var runCount = 1
            var e = lstart + len
            for (i in lstart + 1 until e) {
                val level = levels[i].toInt()
                if (level != curLevel) {
                    curLevel = level
                    ++runCount
                }
            }

            // add final run for trailing counter-directional whitespace
            var visLen = len
            if (((curLevel and 1)) != ((baseLevel and 1))) {
                // look for visible end
                while (--visLen >= 0) {
                    val ch: Char = chars[cstart + visLen]

                    if (ch == '\n') {
                        --visLen
                        break
                    }

                    if (ch != ' ' && ch != '\t') {
                        break
                    }
                }
                ++visLen
                if (visLen != len) {
                    ++runCount
                }
            }

            if (runCount == 1 && minLevel == baseLevel) {
                // we're done, only one run on this line
                if (((minLevel and 1)) != 0) {
                    return Layout.DIRS_ALL_RIGHT_TO_LEFT
                }
                return Layout.DIRS_ALL_LEFT_TO_RIGHT
            }

            val ld = IntArray(runCount * 2)
            var maxLevel = minLevel
            var levelBits = (minLevel shl Layout.RUN_LEVEL_SHIFT)
            run {
                // Start of first pair is always 0, we write
                // length then start at each new run, and the
                // last run length after we're done.
                var n = 1
                var prev = lstart
                curLevel = minLevel
                var e = lstart + visLen
                for (i in lstart until e) {
                    val level = levels[i].toInt()
                    if (level != curLevel) {
                        curLevel = level
                        if (level > maxLevel) {
                            maxLevel = level
                        } else if (level < minLevel) {
                            minLevel = level
                        }
                        // XXX ignore run length limit of 2^RUN_LEVEL_SHIFT
                        ld[n++] = ((i - prev) or levelBits)
                        ld[n++] = i - lstart
                        levelBits = (curLevel shl Layout.RUN_LEVEL_SHIFT)
                        prev = i
                    }
                }
                ld[n] = ((lstart + visLen - prev) or levelBits)
                if (visLen < len) {
                    ld[++n] = visLen
                    ld[++n] = ((len - visLen) or ((baseLevel shl Layout.RUN_LEVEL_SHIFT)))
                }
            }

            // See if we need to swap any runs.
            // If the min level run direction doesn't match the base
            // direction, we always need to swap (at this point
            // we have more than one run).
            // Otherwise, we don't need to swap the lowest level.
            // Since there are no logically adjacent runs at the same
            // level, if the max level is the same as the (new) min
            // level, we have a series of alternating levels that
            // is already in order, so there's no more to do.
            //
            val swap: Boolean
            if (((minLevel and 1)) == baseLevel) {
                minLevel += 1
                swap = maxLevel > minLevel
            } else {
                swap = runCount > 1
            }
            if (swap) {
                for (level in maxLevel - 1 downTo minLevel) {
                    var i = 0
                    while (i < ld.size) {
                        if (levels[ld[i]] >= level) {
                            var e = i + 2
                            while (e < ld.size && levels[ld[e]] >= level) {
                                e += 2
                            }
                            var low = i
                            var hi = e - 2
                            while (low < hi) {
                                var x = ld[low]
                                ld[low] = ld[hi]
                                ld[hi] = x
                                x = ld[low + 1]
                                ld[low + 1] = ld[hi + 1]
                                ld[hi + 1] = x
                                low += 2
                                hi -= 2
                            }
                            i = e + 2
                        }
                        i += 2
                    }
                }
            }
            return Directions(ld)
        }
    }
}
