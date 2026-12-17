package android.util

import java.lang.ArrayIndexOutOfBoundsException
import java.lang.NegativeArraySizeException

/** AOSP SparseBooleanArray's parallel arrays, with keys stored in ascending order. */
class SparseBooleanArray(initialCapacity: Int = 0) {
    private var keys = IntArray(initialCapacity.also {
        if (it < 0) throw NegativeArraySizeException(it.toString())
    })
    private var values = BooleanArray(keys.size)
    private var size = 0

    operator fun get(key: Int): Boolean = get(key, false)
    operator fun get(key: Int, valueIfKeyNotFound: Boolean): Boolean {
        val index = indexOfKey(key)
        return if (index < 0) valueIfKeyNotFound else values[index]
    }

    fun put(key: Int, value: Boolean) {
        val index = indexOfKey(key)
        if (index >= 0) values[index] = value else insert(-index - 1, key, value)
    }

    fun append(key: Int, value: Boolean) {
        if (size != 0 && key <= keys[size - 1]) put(key, value) else insert(size, key, value)
    }

    private fun insert(index: Int, key: Int, value: Boolean) {
        if (size == keys.size) {
            val capacity = if (size <= 4) 8 else size * 2
            keys = keys.copyOf(capacity)
            values = values.copyOf(capacity)
        }
        keys.copyInto(keys, index + 1, index, size)
        values.copyInto(values, index + 1, index, size)
        keys[index] = key
        values[index] = value
        size++
    }

    fun delete(key: Int) {
        val index = indexOfKey(key)
        if (index >= 0) removeAt(index)
    }

    fun removeAt(index: Int) {
        checkIndex(index)
        keys.copyInto(keys, index, index + 1, size)
        values.copyInto(values, index, index + 1, size)
        size--
    }

    fun size(): Int = size
    fun keyAt(index: Int): Int = keys[checkIndex(index)]
    fun valueAt(index: Int): Boolean = values[checkIndex(index)]
    fun setValueAt(index: Int, value: Boolean) { values[checkIndex(index)] = value }
    fun setKeyAt(index: Int, key: Int) { keys[checkIndex(index)] = key }

    fun indexOfKey(key: Int): Int {
        var low = 0
        var high = size - 1
        while (low <= high) {
            val middle = (low + high) ushr 1
            when {
                keys[middle] < key -> low = middle + 1
                keys[middle] > key -> high = middle - 1
                else -> return middle
            }
        }
        return low.inv()
    }
    fun indexOfValue(value: Boolean): Int = (0 until size).firstOrNull { values[it] == value } ?: -1

    fun clear() { size = 0 }

    fun clone(): SparseBooleanArray = SparseBooleanArray(0).also {
        it.keys = keys.copyOf()
        it.values = values.copyOf()
        it.size = size
    }

    private fun checkIndex(index: Int): Int {
        if (index !in 0 until size) throw ArrayIndexOutOfBoundsException(index.toString())
        return index
    }

    override fun equals(other: Any?): Boolean = other is SparseBooleanArray && size == other.size &&
        (0 until size).all { keys[it] == other.keys[it] && values[it] == other.values[it] }

    override fun hashCode(): Int {
        var hash = size
        for (index in 0 until size) hash = (31 * hash + keys[index]) or if (values[index]) 1 else 0
        return hash
    }

    override fun toString(): String = (0 until size).joinToString(", ", "{", "}") { "${keys[it]}=${values[it]}" }
}
