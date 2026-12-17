package java.util

// Wasm has no weak references to Kotlin objects. Remove entries explicitly at disposal.
typealias WeakHashMap<K, V> = HashMap<K, V>
