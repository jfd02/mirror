package java.io

import java.net.decodeFormBytes
import java.nio.charset.Charset
import java.nio.charset.UnsupportedCharsetException

open class ByteArrayOutputStream(initialSize: Int = 32) : OutputStream() {
    init { require(initialSize >= 0) { "Negative initial size: $initialSize" } }

    protected var buf: ByteArray = ByteArray(initialSize)
    protected var count: Int = 0

    override fun write(value: Int) {
        reserve(1)
        buf[count++] = value.toByte()
    }

    override fun write(bytes: ByteArray, offset: Int, length: Int) {
        checkByteRange(bytes, offset, length)
        reserve(length)
        bytes.copyInto(buf, count, offset, offset + length)
        count += length
    }

    fun writeBytes(bytes: ByteArray) = write(bytes)
    open fun writeTo(output: OutputStream) = output.write(buf, 0, count)
    open fun toByteArray(): ByteArray = buf.copyOf(count)
    open fun size(): Int = count
    open fun reset() { count = 0 }

    override fun toString(): String = buf.decodeToString(endIndex = count)

    fun toString(charset: Charset): String = decodeFormBytes(buf, count, charset)

    fun toString(charsetName: String): String {
        val charset = try {
            Charset.forName(charsetName)
        } catch (_: IllegalArgumentException) {
            throw UnsupportedEncodingException(charsetName)
        }
        return try {
            toString(charset)
        } catch (_: UnsupportedCharsetException) {
            throw UnsupportedEncodingException(charsetName)
        }
    }

    private fun reserve(length: Int) {
        val required = count.toLong() + length
        if (required <= buf.size) return
        check(required <= Int.MAX_VALUE) { "Byte array is too large" }
        val capacity = maxOf(required, buf.size.toLong() * 2).coerceAtMost(Int.MAX_VALUE.toLong())
        buf = buf.copyOf(capacity.toInt())
    }
}
