package java.util.concurrent.atomic

import kotlin.concurrent.atomics.AtomicLong as KotlinAtomic
import kotlin.concurrent.atomics.ExperimentalAtomicApi

@OptIn(ExperimentalAtomicApi::class)
class AtomicLong(initialValue: Long = 0) : Number() {
    private val value = KotlinAtomic(initialValue)

    fun get(): Long = value.load()
    fun set(newValue: Long) = value.store(newValue)
    fun lazySet(newValue: Long) = set(newValue)
    fun compareAndSet(expected: Long, newValue: Long): Boolean = value.compareAndSet(expected, newValue)
    fun getAndSet(newValue: Long): Long = value.exchange(newValue)
    fun getAndAdd(delta: Long): Long = value.fetchAndAdd(delta)
    fun addAndGet(delta: Long): Long = getAndAdd(delta) + delta
    fun incrementAndGet(): Long = addAndGet(1)
    fun getAndIncrement(): Long = getAndAdd(1)
    fun decrementAndGet(): Long = addAndGet(-1)
    fun getAndDecrement(): Long = getAndAdd(-1)

    override fun toByte(): Byte = get().toByte()
    override fun toShort(): Short = get().toShort()
    override fun toInt(): Int = get().toInt()
    override fun toLong(): Long = get().toLong()
    override fun toFloat(): Float = get().toFloat()
    override fun toDouble(): Double = get().toDouble()
    override fun toString(): String = get().toString()
}
