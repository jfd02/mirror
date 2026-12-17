// Translated from frameworks/base/graphics/java/android/graphics/Rect.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics

class Rect {
    // Not ported: Parcel serialization and native allocation registries require Android runtime
    // services.

    var left: Int = 0

    var top: Int = 0

    var right: Int = 0

    var bottom: Int = 0

    constructor()

    constructor(left: Int, top: Int, right: Int, bottom: Int) {
        this.left = left
        this.top = top
        this.right = right
        this.bottom = bottom
    }

    constructor(r: Rect?) {
        if (r == null) {
            bottom = 0
            right = bottom
            top = right
            left = top
        } else {
            left = r.left
            top = r.top
            right = r.right
            bottom = r.bottom
        }
    }

    constructor(r: Insets?) {
        if (r == null) {
            bottom = 0
            right = bottom
            top = right
            left = top
        } else {
            left = r.left
            top = r.top
            right = r.right
            bottom = r.bottom
        }
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other == null || this::class != other::class) return false

        val r = (other as Rect)
        return left == r.left && top == r.top && right == r.right && bottom == r.bottom
    }

    override fun hashCode(): Int {
        var result = left
        result = 31 * result + top
        result = 31 * result + right
        result = 31 * result + bottom
        return result
    }

    override fun toString(): String = "Rect($left, $top - $right, $bottom)"

    fun toShortString(): String = toShortString(StringBuilder(32))

    fun toShortString(sb: StringBuilder): String {
        sb.setLength(0)
        sb.append('[').append(left).append(',').append(top).append("][")
        sb.append(right).append(',').append(bottom).append(']')
        return sb.toString()
    }

    fun flattenToString(): String {
        val sb = StringBuilder(32)
        // WARNING: Do not change the format of this string, it must be
        // preserved because Rects are saved in this flattened format.
        sb.append(left)
        sb.append(' ')
        sb.append(top)
        sb.append(' ')
        sb.append(right)
        sb.append(' ')
        sb.append(bottom)
        return sb.toString()
    }

    val isEmpty: Boolean
        get() = left >= right || top >= bottom

    val isValid: Boolean
        get() = left <= right && top <= bottom

    fun width(): Int = right - left

    fun height(): Int = bottom - top

    fun centerX(): Int = (left + right) shr 1

    fun centerY(): Int = (top + bottom) shr 1

    fun exactCenterX(): Float = (left + right) * 0.5f

    fun exactCenterY(): Float = (top + bottom) * 0.5f

    fun setEmpty() {
        bottom = 0
        top = bottom
        right = top
        left = right
    }

    fun `set`(left: Int, top: Int, right: Int, bottom: Int) {
        this.left = left
        this.top = top
        this.right = right
        this.bottom = bottom
    }

    fun `set`(src: Rect) {
        this.left = src.left
        this.top = src.top
        this.right = src.right
        this.bottom = src.bottom
    }

    fun offset(dx: Int, dy: Int) {
        left += dx
        top += dy
        right += dx
        bottom += dy
    }

    fun offsetTo(newLeft: Int, newTop: Int) {
        right += newLeft - left
        bottom += newTop - top
        left = newLeft
        top = newTop
    }

    fun inset(dx: Int, dy: Int) {
        left += dx
        top += dy
        right -= dx
        bottom -= dy
    }

    fun inset(insets: Rect) {
        left += insets.left
        top += insets.top
        right -= insets.right
        bottom -= insets.bottom
    }

    fun inset(insets: Insets) {
        left += insets.left
        top += insets.top
        right -= insets.right
        bottom -= insets.bottom
    }

    fun inset(left: Int, top: Int, right: Int, bottom: Int) {
        this.left += left
        this.top += top
        this.right -= right
        this.bottom -= bottom
    }

    fun contains(x: Int, y: Int): Boolean {
        return left < right && top < bottom // check for empty first &&
        x >= left && x < right && y >= top && y < bottom
    }

    fun contains(left: Int, top: Int, right: Int, bottom: Int): Boolean {
        // check for empty first
        return this.left < this.right && this.top < this.bottom
        // now check for containment &&
        this.left <= left && this.top <= top && this.right >= right && this.bottom >= bottom
    }

    fun contains(r: Rect): Boolean {
        // check for empty first
        return this.left < this.right && this.top < this.bottom
        // now check for containment &&
        left <= r.left && top <= r.top && right >= r.right && bottom >= r.bottom
    }

    fun intersect(left: Int, top: Int, right: Int, bottom: Int): Boolean {
        if (this.left < right && left < this.right && this.top < bottom && top < this.bottom) {
            if (this.left < left) this.left = left
            if (this.top < top) this.top = top
            if (this.right > right) this.right = right
            if (this.bottom > bottom) this.bottom = bottom
            return true
        }
        return false
    }

    fun intersect(r: Rect): Boolean = intersect(r.left, r.top, r.right, r.bottom)

    fun intersectUnchecked(other: Rect) {
        left = maxOf(left, other.left)
        top = maxOf(top, other.top)
        right = minOf(right, other.right)
        bottom = minOf(bottom, other.bottom)
    }

    fun setIntersect(a: Rect, b: Rect): Boolean {
        if (a.left < b.right && b.left < a.right && a.top < b.bottom && b.top < a.bottom) {
            left = maxOf(a.left, b.left)
            top = maxOf(a.top, b.top)
            right = minOf(a.right, b.right)
            bottom = minOf(a.bottom, b.bottom)
            return true
        }
        return false
    }

    fun intersects(left: Int, top: Int, right: Int, bottom: Int): Boolean =
        this.left < right && left < this.right && this.top < bottom && top < this.bottom

    fun union(left: Int, top: Int, right: Int, bottom: Int) {
        if ((left < right) && (top < bottom)) {
            if ((this.left < this.right) && (this.top < this.bottom)) {
                if (this.left > left) this.left = left
                if (this.top > top) this.top = top
                if (this.right < right) this.right = right
                if (this.bottom < bottom) this.bottom = bottom
            } else {
                this.left = left
                this.top = top
                this.right = right
                this.bottom = bottom
            }
        }
    }

    fun union(r: Rect) {
        union(r.left, r.top, r.right, r.bottom)
    }

    fun union(x: Int, y: Int) {
        if (x < left) {
            left = x
        } else if (x > right) {
            right = x
        }
        if (y < top) {
            top = y
        } else if (y > bottom) {
            bottom = y
        }
    }

    fun sort() {
        if (left > right) {
            val temp = left
            left = right
            right = temp
        }
        if (top > bottom) {
            val temp = top
            top = bottom
            bottom = temp
        }
    }

    fun splitVertically(vararg splits: Rect) {
        val count = splits.size
        val splitWidth = width() / count
        for (i in 0 until count) {
            val split = splits[i]
            split.left = left + (splitWidth * i)
            split.top = top
            split.right = split.left + splitWidth
            split.bottom = bottom
        }
    }

    fun splitHorizontally(vararg outSplits: Rect) {
        val count = outSplits.size
        val splitHeight = height() / count
        for (i in 0 until count) {
            val split = outSplits[i]
            split.left = left
            split.top = top + (splitHeight * i)
            split.right = right
            split.bottom = split.top + splitHeight
        }
    }

    fun scale(scale: Float) {
        if (scale != 1.0f) {
            left = (left * scale + 0.5f).toInt()
            top = (top * scale + 0.5f).toInt()
            right = (right * scale + 0.5f).toInt()
            bottom = (bottom * scale + 0.5f).toInt()
        }
    }

    companion object {
        private val FLATTENED_PATTERN = Regex("(-?[0-9]+) (-?[0-9]+) (-?[0-9]+) (-?[0-9]+)")

        fun copyOrNull(r: Rect?): Rect? = (if (r == null) null else Rect(r))

        fun unflattenFromString(str: String?): Rect? {
            if (str.isNullOrEmpty()) return null
            val matcher = FLATTENED_PATTERN.matchEntire(str) ?: return null
            return Rect(
                matcher.groupValues[1].toInt(),
                matcher.groupValues[2].toInt(),
                matcher.groupValues[3].toInt(),
                matcher.groupValues[4].toInt(),
            )
        }

        fun intersects(a: Rect, b: Rect): Boolean =
            a.left < b.right && b.left < a.right && a.top < b.bottom && b.top < a.bottom
    }
}
