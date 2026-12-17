package java.util

interface SortedSet<E> : MutableSet<E> {
    fun comparator(): Comparator<in E>?
    fun first(): E
    fun last(): E
    fun headSet(toElement: E): SortedSet<E>
    fun tailSet(fromElement: E): SortedSet<E>
    fun subSet(fromElement: E, toElement: E): SortedSet<E>
}

interface NavigableSet<E> : SortedSet<E> {
    fun lower(element: E): E?
    fun floor(element: E): E?
    fun ceiling(element: E): E?
    fun higher(element: E): E?
    fun pollFirst(): E?
    fun pollLast(): E?
    fun descendingSet(): NavigableSet<E>
    fun descendingIterator(): MutableIterator<E>
    fun headSet(toElement: E, inclusive: Boolean): NavigableSet<E>
    fun tailSet(fromElement: E, inclusive: Boolean): NavigableSet<E>
    fun subSet(fromElement: E, fromInclusive: Boolean, toElement: E, toInclusive: Boolean): NavigableSet<E>
}

/** OpenJDK TreeSet ordering and backed views, using an indexed sorted sequence on Wasm. */
class TreeSet<E> private constructor(
    private val state: State<E>,
    private val lowerBound: Bound<E>? = null,
    private val upperBound: Bound<E>? = null,
    private val reversed: Boolean = false,
) : AbstractMutableSet<E>(), NavigableSet<E> {
    constructor() : this(null as Comparator<in E>?)
    constructor(comparator: Comparator<in E>?) : this(State(comparator))
    constructor(elements: Collection<E>) : this() { addAll(elements) }
    constructor(elements: SortedSet<E>) : this(elements.comparator()) { addAll(elements) }

    private class State<E>(val comparator: Comparator<in E>?) {
        val elements = mutableListOf<E>()
        var modifications = 0
    }

    private data class Bound<E>(val key: E, val inclusive: Boolean)

    @Suppress("UNCHECKED_CAST")
    private fun naturalKey(key: E): Comparable<E> = (key ?: throw NullPointerException()) as Comparable<E>

    private fun compare(a: E, b: E): Int = state.comparator?.compare(a, b) ?: naturalKey(a).compareTo(b)

    private fun search(key: E): Int {
        if (state.comparator == null) naturalKey(key)
        return state.elements.binarySearch { compare(key, it).compareTo(0) * -1 }
    }

    private fun boundary(key: E, afterEqual: Boolean): Int {
        val index = search(key)
        return if (index < 0) -index - 1 else index + if (afterEqual) 1 else 0
    }

    private fun start(): Int = lowerBound?.let { boundary(it.key, !it.inclusive) } ?: 0
    private fun end(): Int = upperBound?.let { boundary(it.key, it.inclusive) } ?: state.elements.size

    private fun inRange(key: E, inclusive: Boolean = true): Boolean {
        val low = lowerBound?.let { compare(key, it.key) }
        val high = upperBound?.let { compare(key, it.key) }
        return (low == null || low > 0 || low == 0 && (!inclusive || lowerBound!!.inclusive)) &&
            (high == null || high < 0 || high == 0 && (!inclusive || upperBound!!.inclusive))
    }

    override val size: Int get() = (end() - start()).coerceAtLeast(0)

    override fun comparator(): Comparator<in E>? =
        if (reversed) Comparator { a, b -> compare(b, a) } else state.comparator

    override fun contains(element: E): Boolean = inRange(element) && search(element) >= 0

    override fun add(element: E): Boolean {
        require(inRange(element)) { "key out of range" }
        if (state.elements.isEmpty()) compare(element, element)
        val index = search(element)
        if (index >= 0) return false
        state.elements.add(-index - 1, element)
        state.modifications++
        return true
    }

    override fun remove(element: E): Boolean {
        if (!inRange(element)) return false
        val index = search(element)
        if (index < 0) return false
        removeAt(index)
        return true
    }

    private fun removeAt(index: Int): E {
        state.modifications++
        return state.elements.removeAt(index)
    }

    private fun edge(first: Boolean): Int = if (first != reversed) start() else end() - 1

    override fun first(): E = if (isEmpty()) throw NoSuchElementException() else state.elements[edge(true)]
    override fun last(): E = if (isEmpty()) throw NoSuchElementException() else state.elements[edge(false)]
    override fun pollFirst(): E? = if (isEmpty()) null else removeAt(edge(true))
    override fun pollLast(): E? = if (isEmpty()) null else removeAt(edge(false))

    override fun lower(element: E): E? = neighbor(element, before = true, inclusive = false)
    override fun floor(element: E): E? = neighbor(element, before = true, inclusive = true)
    override fun ceiling(element: E): E? = neighbor(element, before = false, inclusive = true)
    override fun higher(element: E): E? = neighbor(element, before = false, inclusive = false)

    private fun neighbor(element: E, before: Boolean, inclusive: Boolean): E? {
        if (state.elements.isEmpty()) return null
        val index = if (before != reversed) minOf(end(), boundary(element, inclusive)) - 1
            else maxOf(start(), boundary(element, !inclusive))
        return if (index in start() until end()) state.elements[index] else null
    }

    override fun headSet(toElement: E): SortedSet<E> = headSet(toElement, false)
    override fun tailSet(fromElement: E): SortedSet<E> = tailSet(fromElement, true)
    override fun subSet(fromElement: E, toElement: E): SortedSet<E> = subSet(fromElement, true, toElement, false)

    override fun headSet(toElement: E, inclusive: Boolean): NavigableSet<E> {
        val bound = checkedBound(toElement, inclusive)
        return if (reversed) TreeSet(state, bound, upperBound, true) else TreeSet(state, lowerBound, bound)
    }

    override fun tailSet(fromElement: E, inclusive: Boolean): NavigableSet<E> {
        val bound = checkedBound(fromElement, inclusive)
        return if (reversed) TreeSet(state, lowerBound, bound, true) else TreeSet(state, bound, upperBound)
    }

    override fun subSet(fromElement: E, fromInclusive: Boolean, toElement: E, toInclusive: Boolean): NavigableSet<E> {
        val from = checkedBound(fromElement, fromInclusive)
        val to = checkedBound(toElement, toInclusive)
        val low = if (reversed) to else from
        val high = if (reversed) from else to
        require(compare(low.key, high.key) <= 0) { "fromKey > toKey" }
        return TreeSet(state, low, high, reversed)
    }

    private fun checkedBound(key: E, inclusive: Boolean): Bound<E> {
        if (lowerBound == null && upperBound == null) compare(key, key)
        require(inRange(key, inclusive)) { "key out of range" }
        return Bound(key, inclusive)
    }

    override fun descendingSet(): NavigableSet<E> = TreeSet(state, lowerBound, upperBound, !reversed)
    override fun descendingIterator(): MutableIterator<E> = descendingSet().iterator()

    override fun iterator(): MutableIterator<E> = object : MutableIterator<E> {
        private val step = if (reversed) -1 else 1
        private var next = edge(true)
        private var fence = if (reversed) start() - 1 else end()
        private var last = -1
        private var expected = state.modifications

        override fun hasNext(): Boolean = if (reversed) next > fence else next < fence

        override fun next(): E {
            if (!hasNext()) throw NoSuchElementException()
            checkModifications()
            last = next
            next += step
            return state.elements[last]
        }

        override fun remove() {
            check(last >= 0)
            checkModifications()
            removeAt(last)
            expected = state.modifications
            if (!reversed) {
                next--
                fence--
            }
            last = -1
        }

        private fun checkModifications() {
            if (expected != state.modifications) throw ConcurrentModificationException()
        }
    }
}
