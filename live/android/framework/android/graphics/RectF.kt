// Translated from frameworks/base/graphics/java/android/graphics/RectF.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics

import com.android.internal.util.FastMath

open class RectF {
    // Not ported: Parcel serialization and native allocation registries require Android runtime
    // services.

    var left: Float = 0f

    var top: Float = 0f

    var right: Float = 0f

    var bottom: Float = 0f

    constructor()

    constructor(left: Float, top: Float, right: Float, bottom: Float) {
        this.left = left
        this.top = top
        this.right = right
        this.bottom = bottom
    }

    constructor(r: RectF?) {
        if (r == null) {
            bottom = 0.0f
            right = bottom
            top = right
            left = top
        } else {
            left = r.left.toFloat()
            top = r.top.toFloat()
            right = r.right.toFloat()
            bottom = r.bottom.toFloat()
        }
    }

    constructor(r: Rect?) {
        if (r == null) {
            bottom = 0.0f
            right = bottom
            top = right
            left = top
        } else {
            left = r.left.toFloat()
            top = r.top.toFloat()
            right = r.right.toFloat()
            bottom = r.bottom.toFloat()
        }
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other == null || this::class != other::class) return false

        val r = (other as RectF)
        return left == r.left && top == r.top && right == r.right && bottom == r.bottom
    }

    override fun hashCode(): Int {
        var result = ((if (left != +0.0f) left.toBits() else 0))
        result = 31 * result + ((if (top != +0.0f) top.toBits() else 0))
        result = 31 * result + ((if (right != +0.0f) right.toBits() else 0))
        result = 31 * result + ((if (bottom != +0.0f) bottom.toBits() else 0))
        return result
    }

    override fun toString(): String = "RectF($left, $top - $right, $bottom)"

    open fun toShortString(): String = toShortString(StringBuilder(32))

    open fun toShortString(sb: StringBuilder): String {
        sb.setLength(0)
        sb.append('[').append(left).append(',').append(top).append("][")
        sb.append(right).append(',').append(bottom).append(']')
        return sb.toString()
    }

    val isEmpty: Boolean
        get() = left >= right || top >= bottom

    fun width(): Float = right - left

    fun height(): Float = bottom - top

    fun centerX(): Float = (left + right) * 0.5f

    fun centerY(): Float = (top + bottom) * 0.5f

    open fun setEmpty() {
        bottom = 0f
        top = bottom
        right = top
        left = right
    }

    open fun `set`(left: Float, top: Float, right: Float, bottom: Float) {
        this.left = left
        this.top = top
        this.right = right
        this.bottom = bottom
    }

    open fun `set`(src: RectF) {
        this.left = src.left
        this.top = src.top
        this.right = src.right
        this.bottom = src.bottom
    }

    open fun `set`(src: Rect) {
        this.left = src.left.toFloat()
        this.top = src.top.toFloat()
        this.right = src.right.toFloat()
        this.bottom = src.bottom.toFloat()
    }

    open fun offset(dx: Float, dy: Float) {
        left += dx
        top += dy
        right += dx
        bottom += dy
    }

    open fun offsetTo(newLeft: Float, newTop: Float) {
        right += newLeft - left
        bottom += newTop - top
        left = newLeft
        top = newTop
    }

    open fun inset(dx: Float, dy: Float) {
        left += dx
        top += dy
        right -= dx
        bottom -= dy
    }

    open fun contains(x: Float, y: Float): Boolean {
        return left < right && top < bottom // check for empty first &&
        x >= left && x < right && y >= top && y < bottom
    }

    open fun contains(left: Float, top: Float, right: Float, bottom: Float): Boolean {
        // check for empty first
        return this.left < this.right && this.top < this.bottom
        // now check for containment &&
        this.left <= left && this.top <= top && this.right >= right && this.bottom >= bottom
    }

    open fun contains(r: RectF): Boolean {
        // check for empty first
        return this.left < this.right && this.top < this.bottom
        // now check for containment &&
        left <= r.left && top <= r.top && right >= r.right && bottom >= r.bottom
    }

    open fun intersect(left: Float, top: Float, right: Float, bottom: Float): Boolean {
        if (this.left < right && left < this.right && this.top < bottom && top < this.bottom) {
            if (this.left < left) {
                this.left = left
            }
            if (this.top < top) {
                this.top = top
            }
            if (this.right > right) {
                this.right = right
            }
            if (this.bottom > bottom) {
                this.bottom = bottom
            }
            return true
        }
        return false
    }

    open fun intersect(r: RectF): Boolean = intersect(r.left, r.top, r.right, r.bottom)

    open fun setIntersect(a: RectF, b: RectF): Boolean {
        if (a.left < b.right && b.left < a.right && a.top < b.bottom && b.top < a.bottom) {
            left = maxOf(a.left, b.left)
            top = maxOf(a.top, b.top)
            right = minOf(a.right, b.right)
            bottom = minOf(a.bottom, b.bottom)
            return true
        }
        return false
    }

    open fun intersects(left: Float, top: Float, right: Float, bottom: Float): Boolean {
        return this.left < right && left < this.right && this.top < bottom && top < this.bottom
    }

    open fun round(dst: Rect) {
        dst.`set`(
            FastMath.round(left),
            FastMath.round(top),
            FastMath.round(right),
            FastMath.round(bottom),
        )
    }

    open fun roundOut(dst: Rect) {
        dst.`set`(
            kotlin.math.floor(left).toInt(),
            kotlin.math.floor(top).toInt(),
            kotlin.math.ceil(right).toInt(),
            kotlin.math.ceil(bottom).toInt(),
        )
    }

    open fun union(left: Float, top: Float, right: Float, bottom: Float) {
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

    open fun union(r: RectF) {
        union(r.left, r.top, r.right, r.bottom)
    }

    open fun union(x: Float, y: Float) {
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

    open fun sort() {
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

    open fun scale(scale: Float) {
        if (scale != 1.0f) {
            left = left * scale
            top = top * scale
            right = right * scale
            bottom = bottom * scale
        }
    }

    companion object {
        fun intersects(a: RectF, b: RectF): Boolean {
            return a.left < b.right && b.left < a.right && a.top < b.bottom && b.top < a.bottom
        }
    }
}
