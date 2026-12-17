package android.graphics.natives.wasm

internal fun Boolean.native() = if (this) 1 else 0

/** Temporary storage in Skiko's linear memory. Kotlin objects never cross the WASM boundary. */
internal class NativeMemory : AutoCloseable {
    private val allocations = ArrayList<Int>()

    fun alloc(size: Int): Int = at_alloc(size.coerceAtLeast(1)).also {
        check(it != 0) { "Skiko allocation failed for $size bytes" }
        allocations += it
    }

    fun bytes(value: ByteArray): Int = alloc(value.size).also { pointer ->
        value.forEachIndexed { i, byte -> skia_memSetByte(pointer + i, byte.toInt()) }
    }

    fun utf8(value: String): Int = bytes(value.encodeToByteArray() + byteArrayOf(0))

    fun nullableUtf8(value: String?): Int = if (value == null) 0 else utf8(value)

    fun utf16(value: CharSequence): Int = alloc(value.length * 2).also { pointer ->
        value.forEachIndexed { i, char -> skia_memSetChar(pointer + i * 2, char.code) }
    }

    fun ints(value: IntArray): Int = alloc(value.size * 4).also { pointer ->
        value.forEachIndexed { i, int -> skia_memSetInt(pointer + i * 4, int) }
    }

    fun floats(value: FloatArray): Int = alloc(value.size * 4).also { pointer ->
        value.forEachIndexed { i, float -> skia_memSetFloat(pointer + i * 4, float) }
    }

    override fun close() {
        allocations.asReversed().forEach(::at_free)
        allocations.clear()
    }
}

internal fun readNativeBytes(pointer: Int, length: Int): ByteArray =
    ByteArray(length) { skia_memGetByte(pointer + it).toByte() }

internal fun readNativeUtf8(pointer: Int): String? {
    if (pointer == 0) return null
    var length = 0
    while (skia_memGetByte(pointer + length) != 0) length++
    return readNativeBytes(pointer, length).decodeToString()
}
