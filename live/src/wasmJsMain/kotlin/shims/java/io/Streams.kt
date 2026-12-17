package java.io

abstract class InputStream : AutoCloseable {
    abstract fun readAllBytes(): ByteArray
    override fun close() {}
}

class ByteArrayInputStream(private val bytes: ByteArray) : InputStream() {
    private var position = 0

    override fun readAllBytes(): ByteArray = bytes.copyOfRange(position, bytes.size).also {
        position = bytes.size
    }
}

abstract class OutputStream : AutoCloseable {
    abstract fun write(value: Int)

    open fun write(bytes: ByteArray) = write(bytes, 0, bytes.size)

    open fun write(bytes: ByteArray, offset: Int, length: Int) {
        checkByteRange(bytes, offset, length)
        for (index in offset until offset + length) write(bytes[index].toInt())
    }

    open fun flush() {}
    override fun close() {}
}

internal fun checkByteRange(bytes: ByteArray, offset: Int, length: Int) {
    if (offset < 0 || length < 0 || offset > bytes.size - length) throw IndexOutOfBoundsException()
}
