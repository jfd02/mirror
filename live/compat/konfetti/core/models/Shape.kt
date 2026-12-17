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

sealed interface Shape {
    object Circle : Shape {
        // Default replacement for RectF
        val rect = CoreRectImpl()
    }

    object Square : Shape

    class Rectangle(
        /** The ratio of height to width. Must be within range [0, 1] */
        val heightRatio: Float,
    ) : Shape {
        init {
            require(heightRatio in 0f..1f)
        }
    }

    /**
     * A drawable shape
     * @param image CoreImage
     * @param tint Set to `false` to opt out of tinting the drawable, keeping its original colors.
     * @param applyAlpha Set to false to not apply alpha to drawables
     */
    data class DrawableShape(
        val image: CoreImage,
        val tint: Boolean = true,
        val applyAlpha: Boolean = true,
    ) : Shape {
        val heightRatio =
            if (image.height == -1 && image.width == -1) {
                // If the image has no intrinsic size, fill the available space.
                1f
            } else if (image.height == -1 || image.width == -1) {
                // Currently cannot handle an image with only one intrinsic dimension.
                0f
            } else {
                image.height.toFloat() / image.width.toFloat()
            }
    }
}
