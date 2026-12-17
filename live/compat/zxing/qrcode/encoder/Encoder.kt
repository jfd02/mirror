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

package com.google.zxing.qrcode.encoder

import com.google.zxing.EncodeHintType
import com.google.zxing.WriterException
import java.net.encodeFormBytes
import java.nio.charset.Charset

/** ZXing's single-segment encoder, using the Java-derived TypeScript bit and matrix primitives. */
internal fun encodeQr(text: String, level: String, hints: Map<EncodeHintType, *>?): QrMatrix {
    if (hints?.get(EncodeHintType.QR_COMPACT).toString().toBoolean()) {
        throw WriterException("Compact QR encoding is unavailable")
    }
    val encodingHint = hints?.get(EncodeHintType.CHARACTER_SET)?.toString()
    val charset = try { encodingHint?.let(Charset::forName) } catch (_: IllegalArgumentException) { null }
    val encoding = charset?.name() ?: "ISO-8859-1"
    try {
        val encoder = moduleDefault<QrEncoder>(QrEncoderModule)
        val ec = moduleDefault<QrLevel>(QrLevelModule).fromString(level)
        val mode = encoder.chooseMode(text, encoding)
        val header = newBits()
        val data = newBits()
        if (mode.getBits() == 4 && charset != null) {
            val eci = try {
                moduleDefault<QrCharset>(QrCharsetModule).getCharacterSetECIByName(encoding)
            } catch (_: JsException) {
                null
            }
            if (eci != null) encoder.appendECI(eci, header)
        }
        if (hints?.get(EncodeHintType.GS1_FORMAT).toString().toBoolean()) header.appendBits(5, 4)
        encoder.appendModeInfo(mode, header)
        if (mode.getBits() == 4) {
            val bytes = encodeFormBytes(text, charset ?: Charset.forName(encoding))
            for (byte in bytes) data.appendBits(byte.toInt() and 255, 8)
        } else {
            encoder.appendBytes(text, mode, data, encoding)
        }
        val specified = hints?.get(EncodeHintType.QR_VERSION)?.toString()?.toInt()
        val version = if (specified == null) encoder.recommendVersion(ec, mode, header, data)
            else moduleDefault<QrVersions>(QrVersionsModule).getVersionForNumber(specified)
        if (!encoder.willFit(encoder.calculateBitsNeeded(mode, header, data, version), version, ec)) {
            throw WriterException("Data too big for requested version")
        }

        val bits = newBits()
        bits.appendBitArray(header)
        encoder.appendLengthInfo(if (mode.getBits() == 4) data.getSizeInBytes() else text.length, version, mode, bits)
        bits.appendBitArray(data)
        val blocks = version.getECBlocksForLevel(ec)
        val total = version.getTotalCodewords()
        val payloadBytes = total - blocks.getTotalECCodewords()
        encoder.terminateBits(payloadBytes, bits)
        val finalBits = encoder.interleaveWithECBytes(bits, total, payloadBytes, blocks.getNumBlocks())
        val dimension = version.getDimensionForVersion()
        val matrix = newMatrix(moduleDefault(QrMatrixModule), dimension)
        val requestedMask = hints?.get(EncodeHintType.QR_MASK_PATTERN)?.toString()?.toInt()
        val mask = requestedMask?.takeIf { it in 0..7 } ?: encoder.chooseMaskPattern(finalBits, ec, version, matrix)
        moduleDefault<QrMatrixUtil>(QrMatrixUtilModule).buildMatrix(finalBits, ec, version, mask, matrix)
        return matrix
    } catch (error: JsException) {
        throw WriterException(error)
    } catch (error: java.io.UnsupportedEncodingException) {
        throw WriterException(error)
    }
}

@JsModule("@zxing/library/cjs/core/qrcode/encoder/Encoder.js")
private external object QrEncoderModule : JsAny

private external interface QrEncoder : JsAny {
    fun chooseMode(text: String, encoding: String): QrMode
    fun appendECI(eci: JsAny, bits: QrBits)
    fun appendModeInfo(mode: QrMode, bits: QrBits)
    fun appendBytes(text: String, mode: QrMode, bits: QrBits, encoding: String)
    fun recommendVersion(level: JsAny, mode: QrMode, header: QrBits, data: QrBits): QrVersion
    fun calculateBitsNeeded(mode: QrMode, header: QrBits, data: QrBits, version: QrVersion): Int
    fun willFit(bits: Int, version: QrVersion, level: JsAny): Boolean
    fun appendLengthInfo(length: Int, version: QrVersion, mode: QrMode, bits: QrBits)
    fun terminateBits(dataBytes: Int, bits: QrBits)
    fun interleaveWithECBytes(bits: QrBits, total: Int, dataBytes: Int, blockCount: Int): QrBits
    fun chooseMaskPattern(bits: QrBits, level: JsAny, version: QrVersion, matrix: QrMatrix): Int
}

private external interface QrMode : JsAny { fun getBits(): Int }
private external interface QrVersion : JsAny {
    fun getDimensionForVersion(): Int
    fun getTotalCodewords(): Int
    fun getECBlocksForLevel(level: JsAny): QrBlocks
}
private external interface QrBlocks : JsAny {
    fun getTotalECCodewords(): Int
    fun getNumBlocks(): Int
}

@JsModule("@zxing/library/cjs/core/qrcode/decoder/Version.js")
private external object QrVersionsModule : JsAny
private external interface QrVersions : JsAny { fun getVersionForNumber(version: Int): QrVersion }

@JsModule("@zxing/library/cjs/core/qrcode/decoder/ErrorCorrectionLevel.js")
private external object QrLevelModule : JsAny
private external interface QrLevel : JsAny { fun fromString(level: String): JsAny }

@JsModule("@zxing/library/cjs/core/common/CharacterSetECI.js")
private external object QrCharsetModule : JsAny
private external interface QrCharset : JsAny { fun getCharacterSetECIByName(name: String): JsAny? }

@JsModule("@zxing/library/cjs/core/common/BitArray.js")
private external object QrBitsModule : JsAny
private external interface QrBits : JsAny {
    fun appendBitArray(bits: QrBits)
    fun appendBits(value: Int, count: Int)
    fun getSizeInBytes(): Int
}

@JsModule("@zxing/library/cjs/core/qrcode/encoder/ByteMatrix.js")
private external object QrMatrixModule : JsAny
internal external interface QrMatrix : JsAny {
    fun getWidth(): Int
    fun getHeight(): Int
    fun get(x: Int, y: Int): Int
}

@JsModule("@zxing/library/cjs/core/qrcode/encoder/MatrixUtil.js")
private external object QrMatrixUtilModule : JsAny
private external interface QrMatrixUtil : JsAny {
    fun buildMatrix(bits: QrBits, level: JsAny, version: QrVersion, mask: Int, matrix: QrMatrix)
}

// Kotlin imports the namespace, while the TypeScript CommonJS modules export their classes as default.
private fun <T : JsAny> moduleDefault(module: JsAny): T = js("module.default?.default ?? module.default ?? module")
private fun newBits(): QrBits = newBits(moduleDefault(QrBitsModule))
private fun newBits(factory: JsAny): QrBits = js("new factory()")
private fun newMatrix(factory: JsAny, dimension: Int): QrMatrix = js("new factory(dimension, dimension)")
