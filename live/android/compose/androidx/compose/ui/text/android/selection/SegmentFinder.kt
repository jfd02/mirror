// Copied from ui-text-android 1.13.1: androidMain/androidx/compose/ui/text/android/selection/SegmentFinder.android.kt.
// Modified for Mirror’s WebAssembly runtime.
// SPDX-License-Identifier: Apache-2.0
/*
 * Copyright 2024 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package androidx.compose.ui.text.android.selection

import android.text.SegmentFinder.Companion.DONE
import androidx.compose.ui.text.android.BreakIterator

// Divergence: API 37 has native segment finders. Use the translated grapheme finder
// and extend Android's SegmentFinder directly for Compose's word boundaries.
internal class WordSegmentFinder(
    private val text: CharSequence,
    private val wordIterator: WordIterator,
) : android.text.SegmentFinder() {
    override fun previousStartBoundary(offset: Int): Int {
        var boundary = offset
        do {
            boundary = wordIterator.prevBoundary(boundary)
            if (boundary == BreakIterator.DONE) {
                return DONE
            }
        } while (text[boundary].isJavaWhitespace())
        return boundary
    }

    override fun previousEndBoundary(offset: Int): Int {
        var boundary = offset
        do {
            boundary = wordIterator.prevBoundary(boundary)
            if (boundary == BreakIterator.DONE || boundary == 0) {
                return DONE
            }
        } while (text[boundary - 1].isJavaWhitespace())
        return boundary
    }

    override fun nextStartBoundary(offset: Int): Int {
        var boundary = offset
        do {
            boundary = wordIterator.nextBoundary(boundary)
            if (boundary == BreakIterator.DONE || boundary == text.length) {
                return DONE
            }
        } while (text[boundary].isJavaWhitespace())
        return boundary
    }

    override fun nextEndBoundary(offset: Int): Int {
        var boundary = offset
        do {
            boundary = wordIterator.nextBoundary(boundary)
            if (boundary == BreakIterator.DONE) {
                return DONE
            }
        } while (text[boundary - 1].isJavaWhitespace())
        return boundary
    }
}

// Divergence: match Java's whitespace classification without java.lang.Character.
private fun Char.isJavaWhitespace(): Boolean =
    this in '\u001C'..'\u001F' ||
        (isWhitespace() && this != '\u00A0' && this != '\u2007' && this != '\u202F')
