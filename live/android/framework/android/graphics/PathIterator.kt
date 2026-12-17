// Adapted from frameworks/base/graphics/java/android/graphics/PathIterator.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2022 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics

import android.graphics.natives.wasm.FrameworkPaths
import org.jetbrains.skia.PathVerb
import org.jetbrains.skia.impl.use

class PathIterator internal constructor(private val path: Path) {
    private val generation = path.generationId
    private val buffer = FloatArray(8)
    // Snapshot the verbs so no native iterator outlives a replacement Skia path.
    private val segments = FrameworkPaths.path(path.mNativePath).iterator().use { iterator ->
        iterator.asSequence().filterNotNull().filterNot { it.isCloseLine }.toList()
    }
    private var index = 0

    fun hasNext(): Boolean = peek() != VERB_DONE

    fun peek(): Int {
        if (path.generationId != generation) throw ConcurrentModificationException("Iterator cannot be used on modified Path")
        return segments.getOrNull(index)?.verb?.ordinal ?: VERB_DONE
    }

    fun next(points: FloatArray, offset: Int): Int {
        if (offset < 0 || points.size - offset < buffer.size) throw IndexOutOfBoundsException("PathIterator needs eight floats")
        val verb = peek()
        if (verb != VERB_DONE) {
            val segment = segments[index++]
            if (segment.verb != PathVerb.CLOSE) {
                listOf(segment.p0, segment.p1, segment.p2, segment.p3).forEachIndexed { i, point ->
                    if (point != null) {
                        buffer[i * 2] = point.x
                        buffer[i * 2 + 1] = point.y
                    }
                }
            }
            if (segment.verb == PathVerb.CONIC) buffer[6] = segment.conicWeight
        }
        buffer.copyInto(points, offset)
        return verb
    }

    companion object {
        const val VERB_MOVE = 0
        const val VERB_LINE = 1
        const val VERB_QUAD = 2
        const val VERB_CONIC = 3
        const val VERB_CUBIC = 4
        const val VERB_CLOSE = 5
        const val VERB_DONE = 6
    }
}
