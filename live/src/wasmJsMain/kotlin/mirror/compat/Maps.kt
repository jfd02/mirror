package mirror.compat

import java.util.TreeMap

fun <K, V> MutableMap<K, V>.putIfAbsent(key: K, value: V): V? {
    val previous = this[key]
    if (previous == null) this[key] = value
    return previous
}

fun <K, V : Any> MutableMap<K, V?>.computeIfAbsent(key: K, compute: (K) -> V?): V? =
    this[key] ?: compute(key)?.also { this[key] = it }

fun <K : Comparable<K>, V> sortedMapOf(vararg pairs: Pair<K, V>): TreeMap<K, V> =
    TreeMap<K, V>().apply { for ((key, value) in pairs) put(key, value) }

fun <K, V> sortedMapOf(comparator: Comparator<in K>, vararg pairs: Pair<K, V>): TreeMap<K, V> =
    TreeMap<K, V>(comparator).apply { putAll(pairs) }

// Android's Java Map member distinguishes an absent key from a stored null value.
fun <K, V> Map<out K, V>.getOrDefault(key: K, defaultValue: V): V {
    val value = get(key)
    if (value != null) return value
    if (!containsKey(key)) return defaultValue
    @Suppress("UNCHECKED_CAST")
    return value as V
}
