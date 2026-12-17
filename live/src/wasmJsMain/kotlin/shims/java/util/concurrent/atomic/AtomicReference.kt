package java.util.concurrent.atomic

/** Java atomic operations on the single Wasm application thread. */
class AtomicReference<T>(private var value: T) {
    fun get(): T = value
    fun set(newValue: T) {
        value = newValue
    }
    fun compareAndSet(expected: T, newValue: T): Boolean {
        if (value !== expected) return false
        value = newValue
        return true
    }
    fun getAndSet(newValue: T): T = value.also { value = newValue }
}
