// Translated from frameworks/base/core/java/android/text/SegmentFinder.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2022 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.text

abstract class SegmentFinder {
    abstract fun previousStartBoundary(offset: Int): Int

    abstract fun previousEndBoundary(offset: Int): Int

    abstract fun nextStartBoundary(offset: Int): Int

    abstract fun nextEndBoundary(offset: Int): Int

    open class PrescribedSegmentFinder(segments: IntArray) : SegmentFinder() {
        private val mSegments: IntArray

        init {
            checkSegmentsValid(segments)
            mSegments = segments
        }

        override fun previousStartBoundary(offset: Int): Int {
            return findPrevious(offset, /* isStart= */ true)
        }

        override fun previousEndBoundary(offset: Int): Int {
            return findPrevious(offset, /* isStart= */ false)
        }

        override fun nextStartBoundary(offset: Int): Int {
            return findNext(offset, /* isStart= */ true)
        }

        override fun nextEndBoundary(offset: Int): Int {
            return findNext(offset, /* isStart= */ false)
        }

        private fun findNext(offset: Int, isStart: Boolean): Int {
            if (offset < 0) return DONE
            if (mSegments.size < 1 || offset > mSegments[mSegments.size - 1]) return DONE

            if (offset < mSegments[0]) {
                return if (isStart) mSegments[0] else mSegments[1]
            }

            var index = mSegments.asList().binarySearch(offset)
            if (index >= 0) {
                // mSegments may have duplicate elements (The previous segments end equals
                // to the following segments start.) Move the index forwards since we are searching
                // for the next segment.
                if (index + 1 < mSegments.size && mSegments[index + 1] == offset) {
                    index = index + 1
                }
                // Point the index to the first segment boundary larger than the given offset.
                index += 1
            } else {
                // binarySearch returns the insertion point, it's the first segment boundary larger
                // than the given offset.
                index = -(index + 1)
            }
            if (index >= mSegments.size) return DONE

            //  +---------------------------------------+
            //  |               | isStart   | isEnd     |
            //  |---------------+-----------+-----------|
            //  | indexIsStart  | index     | index + 1 |
            //  |---------------+-----------+-----------|
            //  | indexIsEnd    | index + 1 | index     |
            //  +---------------------------------------+
            val indexIsStart = index % 2 == 0
            if (isStart != indexIsStart) {
                return if ((index + 1 < mSegments.size)) mSegments[index + 1] else DONE
            }
            return mSegments[index]
        }

        private fun findPrevious(offset: Int, isStart: Boolean): Int {
            if (mSegments.size < 1 || offset < mSegments[0]) return DONE

            if (offset > mSegments[mSegments.size - 1]) {
                return if (isStart) mSegments[mSegments.size - 2] else mSegments[mSegments.size - 1]
            }

            var index = mSegments.asList().binarySearch(offset)
            if (index >= 0) {
                // mSegments may have duplicate elements (when the previous segments end equal
                // to the following segments start). Move the index backwards since we are searching
                // for the previous segment.
                if (index > 0 && mSegments[index - 1] == offset) {
                    index = index - 1
                }
                // Point the index to the first segment boundary smaller than the given offset.
                index -= 1
            } else {
                // binarySearch returns the insertion point, insertionPoint - 1 is the first
                // segment boundary smaller than the given offset.
                index = -(index + 1) - 1
            }
            if (index < 0) return DONE

            //  +---------------------------------------+
            //  |               | isStart   | isEnd     |
            //  |---------------+-----------+-----------|
            //  | indexIsStart  | index     | index - 1 |
            //  |---------------+-----------+-----------|
            //  | indexIsEnd    | index - 1 | index     |
            //  +---------------------------------------+
            val indexIsStart = index % 2 == 0
            if (isStart != indexIsStart) {
                return if ((index > 0)) mSegments[index - 1] else DONE
            }
            return mSegments[index]
        }

        private fun checkSegmentsValid(segments: IntArray) {
            require(segments.size % 2 == 0) { "the length of segments must be even" }
            if (segments.size == 0) return
            var lastSegmentEnd = Int.MIN_VALUE
            var index = 0
            while (index < segments.size) {
                if (segments[index] < lastSegmentEnd) {
                    throw IllegalArgumentException("segments can't overlap")
                }
                if (segments[index] >= segments[index + 1]) {
                    throw IllegalArgumentException("the segment range can't be empty")
                }
                lastSegmentEnd = segments[index + 1]
                index += 2
            }
        }
    }

    companion object {
        const val DONE = -1
    }
}
