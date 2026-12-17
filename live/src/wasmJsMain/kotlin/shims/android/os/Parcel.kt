package android.os

import kotlin.math.max
import kotlin.reflect.KClass

/** In-process parcels use Android's little-endian, four-byte-aligned primitive layout. */
class Parcel private constructor() {
    private var bytes = ByteArray(64)
    private var position = 0
    private var size = 0

    fun dataPosition(): Int = position
    fun dataSize(): Int = size
    fun dataAvail(): Int = (size - position).coerceAtLeast(0)
    fun dataCapacity(): Int = bytes.size

    fun setDataPosition(position: Int) {
        require(position >= 0) { "Invalid parcel position: $position" }
        this.position = position
    }

    fun setDataSize(size: Int) {
        require(size >= 0)
        ensureCapacity(size)
        if (size < this.size) bytes.fill(0, size, this.size)
        this.size = size
        position = minOf(position, size)
    }

    fun setDataCapacity(size: Int) {
        require(size >= 0)
        ensureCapacity(size)
    }

    fun marshall(): ByteArray = bytes.copyOf(size)

    fun unmarshall(data: ByteArray, offset: Int, length: Int) {
        require(offset >= 0 && length >= 0 && offset <= data.size - length)
        bytes = data.copyOfRange(offset, offset + length)
        size = length
        position = 0
    }

    fun appendFrom(parcel: Parcel, offset: Int, length: Int) {
        require(offset >= 0 && length >= 0 && offset <= parcel.size - length)
        val start = writeSpace(length)
        parcel.bytes.copyInto(bytes, start, offset, offset + length)
    }

    fun recycle() {
        bytes = ByteArray(0)
        position = 0
        size = 0
    }

    fun writeInt(value: Int) = writeBits(value.toLong(), 4)
    fun readInt(): Int = readBits(4).toInt()
    fun writeLong(value: Long) = writeBits(value, 8)
    fun readLong(): Long = readBits(8)
    fun writeFloat(value: Float) = writeInt(value.toRawBits())
    fun readFloat(): Float = Float.fromBits(readInt())
    fun writeDouble(value: Double) = writeLong(value.toRawBits())
    fun readDouble(): Double = Double.fromBits(readLong())
    fun writeByte(value: Byte) = writeInt(value.toInt())
    fun readByte(): Byte = readInt().toByte()
    fun writeBoolean(value: Boolean) = writeInt(if (value) 1 else 0)
    fun readBoolean(): Boolean = readInt() != 0

    fun writeString(value: String?) {
        writeInt(value?.length ?: -1)
        if (value == null) return
        require(value.length < Int.MAX_VALUE / 2)
        val start = writeSpace(align((value.length + 1) * 2))
        for ((index, char) in value.withIndex()) {
            bytes[start + index * 2] = char.code.toByte()
            bytes[start + index * 2 + 1] = (char.code ushr 8).toByte()
        }
    }

    fun readString(): String? {
        if (dataAvail() < 4) return null
        val length = readInt()
        if (length < 0 || length >= Int.MAX_VALUE / 2) return null
        val start = readSpace(align((length + 1) * 2)) ?: return null
        return CharArray(length) { index ->
            ((bytes[start + index * 2].toInt() and 255) or ((bytes[start + index * 2 + 1].toInt() and 255) shl 8)).toChar()
        }.concatToString()
    }

    fun writeString8(value: String?) {
        val utf8 = value?.encodeToByteArray()
        writeInt(utf8?.size ?: -1)
        if (utf8 != null) {
            val start = writeSpace(align(utf8.size + 1))
            utf8.copyInto(bytes, start)
        }
    }

    fun readString8(): String? {
        if (dataAvail() < 4) return null
        val length = readInt()
        if (length < 0 || length >= dataAvail()) return null
        val start = readSpace(align(length + 1)) ?: return null
        return bytes.decodeToString(start, start + length)
    }

    fun writeByteArray(value: ByteArray?) {
        if (value == null) writeInt(-1) else writeByteArray(value, 0, value.size)
    }

    fun writeByteArray(value: ByteArray, offset: Int, length: Int) {
        require(offset >= 0 && length >= 0 && offset <= value.size - length)
        writeInt(length)
        val start = writeSpace(align(length))
        value.copyInto(bytes, start, offset, offset + length)
    }

    fun createByteArray(): ByteArray? {
        if (dataAvail() < 4) return null
        val length = readInt()
        if (length < 0 || length > dataAvail()) return null
        val start = readSpace(align(length)) ?: return null
        return bytes.copyOfRange(start, start + length)
    }

    fun readByteArray(destination: ByteArray) {
        val value = createByteArray()
        if (value == null || value.size != destination.size) throw RuntimeException("bad array lengths")
        value.copyInto(destination)
    }

    fun writeIntArray(value: IntArray?) {
        writeInt(value?.size ?: -1)
        value?.forEach(::writeInt)
    }

    fun createIntArray(): IntArray? {
        if (dataAvail() < 4) return null
        val size = readInt()
        return if (size < 0 || size > dataAvail() / 4) null else IntArray(size) { readInt() }
    }

    fun writeStringList(value: List<String?>?) {
        writeInt(value?.size ?: -1)
        value?.forEach(::writeString)
    }

    fun createStringArrayList(): ArrayList<String?>? {
        if (dataAvail() < 4) return null
        val size = readInt()
        return if (size < 0 || size > dataAvail() / 4) null else ArrayList(List(size) { readString() })
    }

    fun <T : Parcelable> writeTypedObject(value: T?, flags: Int) {
        writeInt(if (value == null) 0 else 1)
        value?.writeToParcel(this, flags)
    }

    fun <T> readTypedObject(creator: Parcelable.Creator<T>): T? =
        if (readInt() == 0) null else creator.createFromParcel(this)

    fun <T : Parcelable> writeTypedList(value: List<T?>?, flags: Int = 0) {
        writeInt(value?.size ?: -1)
        value?.forEach { writeTypedObject(it, flags) }
    }

    fun <T> createTypedArrayList(creator: Parcelable.Creator<T>): ArrayList<T?>? {
        if (dataAvail() < 4) return null
        val size = readInt()
        return if (size < 0 || size > dataAvail() / 4) null else ArrayList(List(size) { readTypedObject(creator) })
    }

    fun writeParcelable(value: Parcelable?, flags: Int) {
        writeString(value?.let { parcelName(it::class) })
        value?.writeToParcel(this, flags)
    }

    @Suppress("UNCHECKED_CAST")
    fun <T : Parcelable> readParcelable(loader: Any?): T? {
        val name = readString() ?: return null
        val creator = creators[name] ?: throw BadParcelableException("No CREATOR for $name")
        return creator.createFromParcel(this) as T
    }

    fun <T : Parcelable> readParcelable(loader: Any?, clazz: KClass<T>): T? =
        readParcelable<Parcelable>(loader)?.let {
            if (clazz.isInstance(it)) @Suppress("UNCHECKED_CAST") (it as T)
            else throw BadParcelableException("Expected ${clazz.qualifiedName} in parcel")
        }

    fun writeValue(value: Any?) {
        when (value) {
            null -> writeInt(-1)
            is String -> { writeInt(0); writeString(value) }
            is Int -> { writeInt(1); writeInt(value) }
            is Long -> { writeInt(6); writeLong(value) }
            is Float -> { writeInt(7); writeFloat(value) }
            is Double -> { writeInt(8); writeDouble(value) }
            is Boolean -> { writeInt(9); writeBoolean(value) }
            is Byte -> { writeInt(20); writeInt(value.toInt()) }
            is Short -> { writeInt(5); writeInt(value.toInt()) }
            is Char -> { writeInt(29); writeInt(value.code) }
            is ByteArray -> { writeInt(13); writeByteArray(value) }
            is IntArray -> { writeInt(18); writeIntArray(value) }
            is Parcelable -> {
                writeInt(4)
                writeSized { writeParcelable(value, 0) }
            }
            is List<*> -> {
                writeInt(11)
                writeSized {
                    writeInt(value.size)
                    value.forEach(::writeValue)
                }
            }
            else -> throw IllegalArgumentException("Unsupported parcel value: ${value::class}")
        }
    }

    fun readValue(loader: Any?): Any? = when (val type = readInt()) {
        -1 -> null
        0 -> readString()
        1 -> readInt()
        4 -> readSized { readParcelable<Parcelable>(loader) }
        5 -> readInt().toShort()
        6 -> readLong()
        7 -> readFloat()
        8 -> readDouble()
        9 -> readBoolean()
        11 -> readSized {
            val count = readInt()
            if (count !in 0..dataAvail() / 4) throw BadParcelableException("Invalid parcel list size: $count")
            List(count) { readValue(loader) }
        }
        13 -> createByteArray()
        18 -> createIntArray()
        20 -> readByte()
        29 -> readInt().toChar()
        else -> throw BadParcelableException("Unknown parcel value type: $type")
    }

    private inline fun writeSized(block: () -> Unit) {
        val lengthPosition = position
        writeInt(0)
        val start = position
        block()
        val end = position
        position = lengthPosition
        writeInt(end - start)
        position = end
    }

    private inline fun <T> readSized(block: () -> T): T {
        val length = readInt()
        if (length !in 0..dataAvail()) throw BadParcelableException("Invalid parcel value size: $length")
        val end = position + length
        return block().also {
            if (position != end) throw BadParcelableException("Parcel value did not consume $length bytes")
        }
    }

    private fun writeBits(value: Long, count: Int) {
        val start = writeSpace(count)
        for (i in 0 until count) bytes[start + i] = (value ushr (i * 8)).toByte()
    }

    private fun readBits(count: Int): Long {
        val start = readSpace(count) ?: return 0
        var value = 0L
        for (i in 0 until count) value = value or ((bytes[start + i].toLong() and 255) shl (i * 8))
        return value
    }

    private fun writeSpace(count: Int): Int {
        require(count >= 0 && position <= Int.MAX_VALUE - count)
        val start = position
        position += count
        ensureCapacity(position)
        bytes.fill(0, start, position)
        size = max(size, position)
        return start
    }

    private fun readSpace(count: Int): Int? {
        if (count > dataAvail()) return null
        return position.also { position += count }
    }

    private fun ensureCapacity(needed: Int) {
        if (needed > bytes.size) bytes = bytes.copyOf(max(needed, bytes.size + bytes.size / 2))
    }

    private fun align(count: Int): Int {
        require(count <= Int.MAX_VALUE - 3)
        return (count + 3) and -4
    }

    companion object {
        private val creators = mutableMapOf<String, Parcelable.Creator<*>>()

        fun obtain(): Parcel = Parcel()

        private fun parcelName(type: KClass<*>): String =
            type.qualifiedName ?: throw BadParcelableException("Cannot parcel an anonymous class")

        fun <T : Parcelable> registerCreator(type: KClass<T>, creator: Parcelable.Creator<T>) {
            creators[parcelName(type)] = creator
        }

        @Suppress("UNCHECKED_CAST")
        fun <T : Parcelable> creator(type: KClass<T>): Parcelable.Creator<T> =
            (creators[parcelName(type)] ?: throw BadParcelableException("No CREATOR for ${parcelName(type)}")) as Parcelable.Creator<T>
    }
}

class BadParcelableException(message: String) : RuntimeException(message)
