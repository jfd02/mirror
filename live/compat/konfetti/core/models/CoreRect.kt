/*
 * ISC License
 *
 * Copyright (c) 2017 Dion Segijn
 *
 * Permission to use, copy, modify, and/or distribute this software for any
 * purpose with or without fee is hereby granted, provided that the above
 * copyright notice and this permission notice appear in all copies.
 *
 * THE SOFTWARE IS PROVIDED "AS IS" AND THE AUTHOR DISCLAIMS ALL WARRANTIES
 * WITH REGARD TO THIS SOFTWARE INCLUDING ALL IMPLIED WARRANTIES OF
 * MERCHANTABILITY AND FITNESS. IN NO EVENT SHALL THE AUTHOR BE LIABLE FOR
 * ANY SPECIAL, DIRECT, INDIRECT, OR CONSEQUENTIAL DAMAGES OR ANY DAMAGES
 * WHATSOEVER RESULTING FROM LOSS OF USE, DATA OR PROFITS, WHETHER IN AN
 * ACTION OF CONTRACT, NEGLIGENCE OR OTHER TORTIOUS ACTION, ARISING OUT OF
 * OR IN CONNECTION WITH THE USE OR PERFORMANCE OF THIS SOFTWARE.
 */
// From Konfetti 2.0.5.
package nl.dionsegijn.konfetti.core.models

interface CoreRect {
    var x: Float
    var y: Float
    var width: Float
    var height: Float

    fun set(
        x: Float,
        y: Float,
        width: Float,
        height: Float,
    ) {
        this.x = x
        this.y = y
        this.width = width
        this.height = height
    }

    fun contains(
        px: Int,
        py: Int,
    ): Boolean {
        return px >= x && px <= x + width && py >= y && py <= y + height
    }
}

class CoreRectImpl(
    override var x: Float = 0f,
    override var y: Float = 0f,
    override var width: Float = 0f,
    override var height: Float = 0f,
) : CoreRect {
    override fun set(
        x: Float,
        y: Float,
        width: Float,
        height: Float,
    ) {
        super.set(x, y, width, height)
    }

    override fun contains(
        px: Int,
        py: Int,
    ): Boolean {
        return super.contains(px, py)
    }
}
