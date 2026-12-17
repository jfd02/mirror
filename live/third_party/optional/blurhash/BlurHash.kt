// From Vanniktech BlurHash 0.3.0. See LICENSE.
// Copyright (c) 2022 Niklas Baudy
// SPDX-License-Identifier: MIT
package com.vanniktech.blurhash

import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorSpace
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.ImageInfo

/** The Android API backed by the same BlurHash calculations and a browser Skia bitmap. */
object BlurHash {
    fun clearCache() = CommonBlurHash.clearCache()

    fun averageColor(blurHash: String, punch: Float = 1f): Int? =
        CommonBlurHash.averageColor(blurHash, punch)

    fun encode(bitmap: Bitmap, componentX: Int, componentY: Int): String {
        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height) { bitmap.getColor(it % width, it / width) }
        return CommonBlurHash.encode(PixelReaderArgb8888(pixels, width), width, height, componentX, componentY)
    }

    fun decode(
        blurHash: String,
        width: Int,
        height: Int,
        punch: Float = 1f,
        useCache: Boolean = true,
    ): Bitmap? {
        require(width > 0 && height > 0 && width <= Int.MAX_VALUE / 4 / height) { "Invalid bitmap dimensions" }
        val pixels = CommonBlurHash.decode(
            blurHash, PixelWriterArgb8888(width, height), width, height, punch, useCache,
        ) ?: return null
        val rgba = ByteArray(pixels.size * 4)
        for ((i, color) in pixels.withIndex()) {
            val offset = i * 4
            rgba[offset] = (color ushr 16).toByte()
            rgba[offset + 1] = (color ushr 8).toByte()
            rgba[offset + 2] = color.toByte()
            rgba[offset + 3] = (color ushr 24).toByte()
        }
        val info = ImageInfo(width, height, ColorType.RGBA_8888, ColorAlphaType.OPAQUE, ColorSpace.sRGB)
        val bitmap = Bitmap()
        if (bitmap.installPixels(info, rgba, width * 4)) return bitmap
        bitmap.close()
        return null
    }
}
