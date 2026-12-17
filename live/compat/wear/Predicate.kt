package androidx.core.util

fun interface Predicate<T> {
    fun test(value: T): Boolean
}
