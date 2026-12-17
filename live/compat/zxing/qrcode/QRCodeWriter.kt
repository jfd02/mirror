/*
 * Copyright 2008 ZXing authors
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

package com.google.zxing.qrcode

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.Writer
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.encoder.encodeQr
import kotlin.math.max
import kotlin.math.min

class QRCodeWriter : Writer {
    override fun encode(contents: String, format: BarcodeFormat, width: Int, height: Int,
                        hints: Map<EncodeHintType, *>?): BitMatrix {
        require(contents.isNotEmpty()) { "Found empty contents" }
        require(format == BarcodeFormat.QR_CODE) { "Can only encode QR_CODE, but got $format" }
        require(width >= 0 && height >= 0) { "Requested dimensions are too small: ${width}x$height" }
        val level = hints?.get(EncodeHintType.ERROR_CORRECTION)?.toString() ?: "L"
        require(level == "L" || level == "M" || level == "Q" || level == "H") {
            "No enum constant com.google.zxing.qrcode.decoder.ErrorCorrectionLevel.$level"
        }
        val margin = hints?.get(EncodeHintType.MARGIN)?.toString()?.toInt() ?: 4
        val input = encodeQr(contents, level, hints)
        val inputWidth = input.getWidth()
        val inputHeight = input.getHeight()
        val qrWidth = inputWidth + margin * 2
        val qrHeight = inputHeight + margin * 2
        val outputWidth = max(width, qrWidth)
        val outputHeight = max(height, qrHeight)
        val multiple = min(outputWidth / qrWidth, outputHeight / qrHeight)
        val left = (outputWidth - inputWidth * multiple) / 2
        val top = (outputHeight - inputHeight * multiple) / 2
        return BitMatrix(outputWidth, outputHeight).apply {
            for (y in 0 until inputHeight) for (x in 0 until inputWidth) {
                if (input.get(x, y) == 1) setRegion(left + x * multiple, top + y * multiple, multiple, multiple)
            }
        }
    }
}
