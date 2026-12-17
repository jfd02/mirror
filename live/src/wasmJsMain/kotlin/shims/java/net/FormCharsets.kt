package java.net

import java.io.UnsupportedEncodingException
import java.nio.charset.Charset
import java.nio.charset.IllegalCharsetNameException
import java.nio.charset.UnsupportedCharsetException

internal fun formCharset(name: String): Charset = try {
    Charset.forName(name)
} catch (_: IllegalCharsetNameException) {
    throw UnsupportedEncodingException(name)
} catch (_: UnsupportedCharsetException) {
    throw UnsupportedEncodingException(name)
}

private class SingleByteCodec(val decode: CharArray, val encode: Map<Int, Int>, val replacement: Byte)

private val singleByteRows by lazy { singleByteFormData.lineSequence().filter(String::isNotBlank).associateBy { it.substringBefore(' ') } }
private val singleByteCodecs = mutableMapOf<String, SingleByteCodec>()

private fun singleByte(name: String): SingleByteCodec = singleByteCodecs.getOrPut(name) {
    val fields = singleByteRows[name]?.split(' ') ?: throw UnsupportedEncodingException(name)
    val decode = fields[2].chunked(4).map { it.toInt(16).toChar() }.toCharArray()
    val encode = mutableMapOf<Int, Int>()
    decode.forEachIndexed { byte, char -> if (char != '\ufffd') encode[char.code] = byte }
    for (change in fields.drop(3)) {
        val char = change.substringBefore(':').toInt(16)
        val byte = change.substringAfter(':').toInt()
        if (byte == -1) encode.remove(char) else encode[char] = byte
    }
    SingleByteCodec(decode, encode, fields[1].toInt().toByte())
}

internal fun encodeFormBytes(text: String, charset: Charset): ByteArray {
    val name = charset.name()
    if (name == "UTF-8") return buildString(text.length) {
        text.forEachPoint { appendPoint(if (it in 0xd800..0xdfff) '?'.code else it) }
    }.encodeToByteArray()
    val width = when {
        "UTF-16" in name -> 2
        "UTF-32" in name -> 4
        else -> 1
    }
    val codec = if (width == 1) singleByte(name) else null
    val little = "LE" in name
    val bom = name == "UTF-16" || name.endsWith("-BOM")
    val bytes = ByteArray((text.length + if (bom) 1 else 0) * width)
    var index = 0
    fun appendUnit(value: Int) {
        for (unit in 0 until width) {
            bytes[index++] = (value ushr (8 * (if (little) unit else width - 1 - unit))).toByte()
        }
    }
    if (bom) appendUnit(0xfeff)
    text.forEachPoint { point ->
        when {
            codec != null -> bytes[index++] = codec.encode[point]?.toByte() ?: codec.replacement
            width == 2 && point > 0xffff -> {
                appendUnit(0xd800 + ((point - 0x10000) shr 10))
                appendUnit(0xdc00 + (point and 0x3ff))
            }
            else -> appendUnit(if (point in 0xd800..0xdfff) 0xfffd else point)
        }
    }
    return bytes.copyOf(index)
}

internal fun decodeFormBytes(bytes: ByteArray, size: Int, charset: Charset): String = when (val name = charset.name()) {
    "UTF-8" -> decodeUtf8(bytes, size)
    "UTF-16", "UTF-16BE", "UTF-16LE", "x-UTF-16LE-BOM" -> decodeUnicode(bytes, size, name, 2)
    "UTF-32", "UTF-32BE", "UTF-32LE", "X-UTF-32BE-BOM", "X-UTF-32LE-BOM" -> decodeUnicode(bytes, size, name, 4)
    else -> singleByte(name).let { codec -> buildString(size) {
        for (index in 0 until size) append(codec.decode[bytes[index].toInt() and 255])
    } }
}

private inline fun String.forEachPoint(action: (Int) -> Unit) {
    var index = 0
    while (index < length) {
        val first = this[index++]
        val second = getOrNull(index)
        if (first.isHighSurrogate() && second != null && second.isLowSurrogate()) {
            action(0x10000 + (first.code - 0xd800) * 1024 + second.code - 0xdc00)
            index++
        } else action(first.code)
    }
}

private fun StringBuilder.appendPoint(point: Int) {
    if (point <= 0xffff) append(point.toChar()) else {
        append((0xd800 + ((point - 0x10000) shr 10)).toChar())
        append((0xdc00 + (point and 0x3ff)).toChar())
    }
}

private fun decodeUtf8(bytes: ByteArray, size: Int): String = buildString(size) {
    fun byte(i: Int) = if (i < size) bytes[i].toInt() and 255 else -1
    var index = 0
    while (index < size) {
        val first = byte(index++)
        if (first < 128) {
            append(first.toChar())
            continue
        }
        val length = when (first) {
            in 0xc2..0xdf -> 2
            in 0xe0..0xef -> 3
            in 0xf0..0xf4 -> 4
            else -> 0
        }
        var count = 1
        var point = first and (127 shr length)
        while (count < length) {
            val next = byte(index)
            if (next !in 0x80..0xbf || count == 1 &&
                (first == 0xe0 && next < 0xa0 || first == 0xf0 && next < 0x90 || first == 0xf4 && next >= 0x90)
            ) break
            point = (point shl 6) or (next and 63)
            count++
            index++
        }
        if (count == length && point !in 0xd800..0xdfff) appendPoint(point) else append('\ufffd')
    }
}

private fun decodeUnicode(bytes: ByteArray, size: Int, name: String, width: Int): String = buildString {
    fun read(index: Int, little: Boolean): Int {
        var value = 0
        for (unit in 0 until width) {
            value = (value shl 8) or (bytes[index + (if (little) width - 1 - unit else unit)].toInt() and 255)
        }
        return value
    }
    var little = "LE" in name
    var index = 0
    val auto = name == "UTF-16" || name == "UTF-32" || (width == 2 && name.endsWith("-BOM"))
    if (size >= width) {
        when (read(0, false)) {
            0xfeff -> if (auto || width == 4 && !little) { little = false; index = width }
            (if (width == 2) 0xfffe else 0xfffe0000.toInt()) ->
                if (auto || width == 4 && little) { little = true; index = width }
        }
    }
    while (index + width <= size) {
        val point = read(index, little)
        index += width
        if (width == 2 && point in 0xd800..0xdbff) {
            if (index + width > size) {
                index = size
                append('\ufffd')
                break
            }
            val low = read(index, little)
            index += width
            if (low in 0xdc00..0xdfff) append(point.toChar()).append(low.toChar()) else append('\ufffd')
        } else if (point in 0..0x10ffff && (width == 4 || point !in 0xdc00..0xdfff)) appendPoint(point)
        else append('\ufffd')
    }
    if (index < size) append('\ufffd')
}
