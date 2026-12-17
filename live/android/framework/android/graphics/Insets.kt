// Translated from frameworks/base/graphics/java/android/graphics/Insets.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics

class Insets {
    // Not ported: Parcel serialization and native allocation registries require Android runtime
    // services.

    val left: Int

    val top: Int

    val right: Int

    val bottom: Int

    private constructor(left: Int, top: Int, right: Int, bottom: Int) {
        this.left = left
        this.top = top
        this.right = right
        this.bottom = bottom
    }

    fun toRect(): Rect = Rect(left, top, right, bottom)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other == null || this::class != other::class) return false

        val insets = (other as Insets)

        if (bottom != insets.bottom) return false
        if (left != insets.left) return false
        if (right != insets.right) return false
        if (top != insets.top) return false

        return true
    }

    override fun hashCode(): Int {
        var result = left
        result = 31 * result + top
        result = 31 * result + right
        result = 31 * result + bottom
        return result
    }

    override fun toString(): String {
        return "Insets{" +
            "left=" +
            left +
            ", top=" +
            top +
            ", right=" +
            right +
            ", bottom=" +
            bottom +
            '}'
    }

    companion object {
        val NONE: Insets = Insets(0, 0, 0, 0)

        fun of(left: Int, top: Int, right: Int, bottom: Int): Insets {
            if (left == 0 && top == 0 && right == 0 && bottom == 0) {
                return NONE
            }
            return Insets(left, top, right, bottom)
        }

        fun of(r: Rect?): Insets = (if ((r == null)) NONE else of(r.left, r.top, r.right, r.bottom))

        fun add(a: Insets, b: Insets): Insets =
            Insets.of(a.left + b.left, a.top + b.top, a.right + b.right, a.bottom + b.bottom)

        fun subtract(a: Insets, b: Insets): Insets =
            Insets.of(a.left - b.left, a.top - b.top, a.right - b.right, a.bottom - b.bottom)

        fun max(a: Insets, b: Insets): Insets {
            return Insets.of(
                maxOf(a.left, b.left),
                maxOf(a.top, b.top),
                maxOf(a.right, b.right),
                maxOf(a.bottom, b.bottom),
            )
        }

        fun min(a: Insets, b: Insets): Insets {
            return Insets.of(
                minOf(a.left, b.left),
                minOf(a.top, b.top),
                minOf(a.right, b.right),
                minOf(a.bottom, b.bottom),
            )
        }

        fun scale(insets: Insets, scale: Float): Insets {
            if (scale == 1.0f) {
                return insets
            }
            return Insets.of(
                (insets.left * scale + 0.5f).toInt(),
                (insets.top * scale + 0.5f).toInt(),
                (insets.right * scale + 0.5f).toInt(),
                (insets.bottom * scale + 0.5f).toInt(),
            )
        }
    }
}
