/*
 * Adapted from JourneyApps BarcodeEncoder and ZXing's QRCodeEncoder.
 * Licensed under the Apache License, Version 2.0.
 * http://www.apache.org/licenses/LICENSE-2.0
 */
package com.journeyapps.barcodescanner

import android.graphics.Bitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import com.google.zxing.WriterException
import com.google.zxing.common.BitMatrix
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.Bitmap as SkiaBitmap
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.ImageInfo

class BarcodeEncoder {
    fun createBitmap(matrix: BitMatrix): Bitmap {
        val width = matrix.width
        val height = matrix.height
        val pixels = ByteArray(width * height * 4)
        var offset = 0
        for (y in 0 until height) {
            for (x in 0 until width) {
                val channel: Byte = if (matrix[x, y]) 0 else -1
                pixels[offset++] = channel
                pixels[offset++] = channel
                pixels[offset++] = channel
                pixels[offset++] = -1
            }
        }
        val bitmap = SkiaBitmap()
        val info = ImageInfo(width, height, ColorType.RGBA_8888, ColorAlphaType.PREMUL)
        if (!bitmap.installPixels(info, pixels, width * 4)) {
            bitmap.close()
            error("Could not allocate barcode bitmap")
        }
        return Bitmap.wrap(bitmap)
    }

    fun encode(contents: String, format: BarcodeFormat, width: Int, height: Int,
               hints: Map<EncodeHintType, *>? = null): BitMatrix =
        try {
            MultiFormatWriter().encode(contents, format, width, height, hints)
        } catch (error: WriterException) {
            throw error
        } catch (error: Exception) {
            throw WriterException(error)
        }

    fun encodeBitmap(contents: String, format: BarcodeFormat, width: Int, height: Int,
                     hints: Map<EncodeHintType, *>? = null): Bitmap =
        createBitmap(encode(contents, format, width, height, hints))
}
