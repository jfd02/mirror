package java.nio

class ByteBuffer private constructor(
    private val bytes: ByteArray,
    private val offset: Int,
    private val capacity: Int,
    private val direct: Boolean,
    private val readOnly: Boolean = false,
) {
    private var cursor = 0
    private var end = capacity
    private var order = ByteOrder.BIG_ENDIAN

    val isDirect: Boolean get() = direct
    val isReadOnly: Boolean get() = readOnly

    fun capacity(): Int = capacity
    fun remaining(): Int = end - cursor
    fun hasRemaining(): Boolean = remaining() != 0
    fun position(): Int = cursor
    fun position(position: Int): ByteBuffer = apply {
        require(position in 0..end)
        cursor = position
    }
    fun limit(): Int = end
    fun limit(limit: Int): ByteBuffer = apply {
        require(limit in 0..capacity)
        end = limit
        cursor = cursor.coerceAtMost(end)
    }
    fun rewind(): ByteBuffer = position(0)
    fun clear(): ByteBuffer = limit(capacity).position(0)
    fun flip(): ByteBuffer = limit(cursor).position(0)
    fun order(): ByteOrder = order
    fun order(order: ByteOrder): ByteBuffer = apply { this.order = order }

    fun duplicate(): ByteBuffer =
        ByteBuffer(bytes, offset, capacity, direct, readOnly).limit(end).position(cursor)

    fun asReadOnlyBuffer(): ByteBuffer =
        ByteBuffer(bytes, offset, capacity, direct, true).limit(end).position(cursor)

    fun slice(): ByteBuffer = ByteBuffer(bytes, offset + cursor, remaining(), direct, readOnly)

    fun hasArray(): Boolean = !direct && !readOnly
    fun array(): ByteArray {
        check(hasArray())
        return bytes
    }
    fun arrayOffset(): Int {
        check(hasArray())
        return offset
    }

    fun get(): Byte = get(next(1))
    fun get(index: Int): Byte {
        checkIndex(index, 1)
        return bytes[offset + index]
    }
    fun get(destination: ByteArray): ByteBuffer = get(destination, 0, destination.size)
    fun get(destination: ByteArray, offset: Int, length: Int): ByteBuffer = apply {
        checkRange(offset, length, destination.size)
        val start = this.offset + next(length)
        bytes.copyInto(destination, offset, start, start + length)
    }
    fun getShort(): Short = getShort(next(2))
    fun getShort(index: Int): Short = read(index, 2).toShort()
    fun getChar(): Char = getChar(next(2))
    fun getChar(index: Int): Char = read(index, 2).toInt().toChar()
    fun getInt(): Int = getInt(next(4))
    fun getInt(index: Int): Int = read(index, 4).toInt()
    fun getLong(): Long = getLong(next(8))
    fun getLong(index: Int): Long = read(index, 8)
    fun getFloat(): Float = Float.fromBits(getInt())
    fun getFloat(index: Int): Float = Float.fromBits(getInt(index))

    fun put(value: Byte): ByteBuffer = put(nextWrite(1), value)
    fun put(index: Int, value: Byte): ByteBuffer = apply { write(index, value.toLong(), 1) }
    fun put(source: ByteArray): ByteBuffer = put(source, 0, source.size)
    fun put(source: ByteArray, offset: Int, length: Int): ByteBuffer = apply {
        checkRange(offset, length, source.size)
        val start = this.offset + nextWrite(length)
        source.copyInto(bytes, start, offset, offset + length)
    }
    fun put(source: ByteBuffer): ByteBuffer = apply {
        require(source !== this)
        val count = source.remaining()
        val start = offset + nextWrite(count)
        source.get(bytes, start, count)
    }
    fun putShort(value: Short): ByteBuffer = putShort(nextWrite(2), value)
    fun putShort(index: Int, value: Short): ByteBuffer = apply { write(index, value.toLong(), 2) }
    fun putInt(value: Int): ByteBuffer = putInt(nextWrite(4), value)
    fun putInt(index: Int, value: Int): ByteBuffer = apply { write(index, value.toLong(), 4) }
    fun putLong(value: Long): ByteBuffer = putLong(nextWrite(8), value)
    fun putLong(index: Int, value: Long): ByteBuffer = apply { write(index, value, 8) }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ByteBuffer || remaining() != other.remaining()) return false
        for (index in 0 until remaining()) {
            if (get(cursor + index) != other.get(other.cursor + index)) return false
        }
        return true
    }

    override fun hashCode(): Int {
        var hash = 1
        for (index in end - 1 downTo cursor) {
            hash = 31 * hash + get(index)
        }
        return hash
    }

    private fun nextWrite(size: Int): Int {
        check(!readOnly)
        return next(size)
    }

    private fun next(size: Int): Int {
        val index = cursor
        checkIndex(index, size)
        cursor += size
        return index
    }

    private fun checkIndex(index: Int, size: Int) = checkRange(index, size, end)

    private fun read(index: Int, size: Int): Long {
        checkIndex(index, size)
        var result = 0L
        for (byte in 0 until size) {
            val value = bytes[offset + index + byte].toLong() and 0xff
            result = result or (value shl bitShift(byte, size))
        }
        return result
    }

    private fun write(index: Int, value: Long, size: Int) {
        check(!readOnly)
        checkIndex(index, size)
        for (byte in 0 until size) {
            bytes[offset + index + byte] = (value ushr bitShift(byte, size)).toByte()
        }
    }

    private fun bitShift(byte: Int, size: Int): Int =
        8 * if (order == ByteOrder.BIG_ENDIAN) size - 1 - byte else byte

    companion object {
        fun wrap(bytes: ByteArray): ByteBuffer = ByteBuffer(bytes, 0, bytes.size, false)
        fun wrap(bytes: ByteArray, offset: Int, length: Int): ByteBuffer {
            checkRange(offset, length, bytes.size)
            return wrap(bytes).limit(offset + length).position(offset)
        }

        fun allocate(capacity: Int): ByteBuffer = wrap(ByteArray(capacity))
        fun allocateDirect(capacity: Int): ByteBuffer = ByteBuffer(ByteArray(capacity), 0, capacity, true)

        private fun checkRange(index: Int, length: Int, limit: Int) {
            if (index < 0 || length < 0 || index > limit - length) {
                throw IndexOutOfBoundsException("index=$index, length=$length, limit=$limit")
            }
        }
    }
}
