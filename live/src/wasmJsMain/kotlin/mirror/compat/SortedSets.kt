package mirror.compat

import java.util.SortedSet
import java.util.TreeSet

// The JVM stdlib delegates these overloads to java.util.TreeSet.
fun <T : Comparable<T>> Iterable<T>.toSortedSet(): SortedSet<T> = TreeSet<T>().also { it.addAll(this) }

fun <T> Iterable<T>.toSortedSet(comparator: Comparator<in T>): SortedSet<T> =
    TreeSet(comparator).also { it.addAll(this) }

fun <T : Comparable<T>> Array<out T>.toSortedSet(): SortedSet<T> = asIterable().toSortedSet()

fun <T> Array<out T>.toSortedSet(comparator: Comparator<in T>): SortedSet<T> =
    asIterable().toSortedSet(comparator)

fun ByteArray.toSortedSet(): SortedSet<Byte> = asIterable().toSortedSet()
fun ShortArray.toSortedSet(): SortedSet<Short> = asIterable().toSortedSet()
fun IntArray.toSortedSet(): SortedSet<Int> = asIterable().toSortedSet()
fun LongArray.toSortedSet(): SortedSet<Long> = asIterable().toSortedSet()
fun FloatArray.toSortedSet(): SortedSet<Float> = asIterable().toSortedSet()
fun DoubleArray.toSortedSet(): SortedSet<Double> = asIterable().toSortedSet()
fun BooleanArray.toSortedSet(): SortedSet<Boolean> = asIterable().toSortedSet()
fun CharArray.toSortedSet(): SortedSet<Char> = asIterable().toSortedSet()

fun <T> sortedSetOf(vararg elements: T): TreeSet<T> = TreeSet<T>().also { it.addAll(elements) }

fun <T> sortedSetOf(comparator: Comparator<in T>, vararg elements: T): TreeSet<T> =
    TreeSet(comparator).also { it.addAll(elements) }
