package java.util.concurrent.atomic

import kotlin.concurrent.atomics.AtomicBoolean as KotlinAtomicBoolean
import kotlin.concurrent.atomics.ExperimentalAtomicApi

@OptIn(ExperimentalAtomicApi::class)
class AtomicBoolean(initialValue: Boolean = false) {
    private val value = KotlinAtomicBoolean(initialValue)

    fun get(): Boolean = value.load()
    fun set(newValue: Boolean) = value.store(newValue)
    fun getAndSet(newValue: Boolean): Boolean = value.exchange(newValue)
    fun compareAndSet(expected: Boolean, newValue: Boolean): Boolean = value.compareAndSet(expected, newValue)
    override fun toString(): String = get().toString()
}
