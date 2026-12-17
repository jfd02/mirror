package java.util

/** A sorted map with Java's comparator-based key equality and neighboring-entry lookups. */
class TreeMap<K, V>(private val comparator: Comparator<in K>? = null) : AbstractMutableMap<K, V>() {
    private data class Entry<K, V>(override val key: K, override var value: V) : MutableMap.MutableEntry<K, V> {
        override fun setValue(newValue: V): V = value.also { value = newValue }
        override fun equals(other: Any?): Boolean =
            other is Map.Entry<*, *> && key == other.key && value == other.value

        override fun toString(): String = "$key=$value"
        override fun hashCode(): Int = key.hashCode() xor value.hashCode()
    }

    private val ordered = mutableListOf<Entry<K, V>>()
    override val entries: MutableSet<MutableMap.MutableEntry<K, V>> =
        object : AbstractMutableSet<MutableMap.MutableEntry<K, V>>() {
            override val size: Int get() = ordered.size
            override fun iterator(): MutableIterator<MutableMap.MutableEntry<K, V>> = ordered.iterator()
            override fun contains(element: MutableMap.MutableEntry<K, V>): Boolean {
                val entry = ordered.getOrNull(this@TreeMap.indexOf(element.key)) ?: return false
                return entry.value == element.value
            }
            override fun remove(element: MutableMap.MutableEntry<K, V>): Boolean {
                if (!contains(element)) return false
                this@TreeMap.remove(element.key)
                return true
            }
            override fun add(element: MutableMap.MutableEntry<K, V>): Boolean =
                throw UnsupportedOperationException("Add entries through put")
        }

    override fun containsKey(key: K): Boolean = indexOf(key) >= 0
    override fun get(key: K): V? = ordered.getOrNull(indexOf(key))?.value

    override fun put(key: K, value: V): V? {
        if (ordered.isEmpty()) comparator?.compare(key, key)
        val index = indexOf(key)
        if (index >= 0) return ordered[index].setValue(value)
        ordered.add(-index - 1, Entry(key, value))
        return null
    }

    override fun remove(key: K): V? {
        val index = indexOf(key)
        return if (index >= 0) ordered.removeAt(index).value else null
    }

    fun floorEntry(key: K): Map.Entry<K, V>? = indexOf(key).let { snapshot(if (it >= 0) it else -it - 2) }
    fun ceilingEntry(key: K): Map.Entry<K, V>? = indexOf(key).let { snapshot(if (it >= 0) it else -it - 1) }

    private fun snapshot(index: Int): Map.Entry<K, V>? = ordered.getOrNull(index)?.copy()

    @Suppress("UNCHECKED_CAST")
    private fun indexOf(key: K): Int = ordered.binarySearch { entry ->
        comparator?.compare(entry.key, key) ?: (entry.key as Comparable<K>).compareTo(key)
    }
}
