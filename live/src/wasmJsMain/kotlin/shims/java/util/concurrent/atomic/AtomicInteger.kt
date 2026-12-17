package java.util.concurrent.atomic

import kotlin.concurrent.atomics.AtomicInt as KotlinAtomic
import kotlin.concurrent.atomics.ExperimentalAtomicApi

@OptIn(ExperimentalAtomicApi::class)
class AtomicInteger(initialValue: Int = 0) : Number() {
    private val value = KotlinAtomic(initialValue)

    fun get(): Int = value.load()
    fun set(newValue: Int) = value.store(newValue)
    fun lazySet(newValue: Int) = set(newValue)
    fun compareAndSet(expected: Int, newValue: Int): Boolean = value.compareAndSet(expected, newValue)
    fun getAndSet(newValue: Int): Int = value.exchange(newValue)
    fun getAndAdd(delta: Int): Int = value.fetchAndAdd(delta)
    fun addAndGet(delta: Int): Int = getAndAdd(delta) + delta
    fun incrementAndGet(): Int = addAndGet(1)
    fun getAndIncrement(): Int = getAndAdd(1)
    fun decrementAndGet(): Int = addAndGet(-1)
    fun getAndDecrement(): Int = getAndAdd(-1)

    override fun toByte(): Byte = get().toByte()
    override fun toShort(): Short = get().toShort()
    override fun toInt(): Int = get().toInt()
    override fun toLong(): Long = get().toLong()
    override fun toFloat(): Float = get().toFloat()
    override fun toDouble(): Double = get().toDouble()
    override fun toString(): String = get().toString()
}
