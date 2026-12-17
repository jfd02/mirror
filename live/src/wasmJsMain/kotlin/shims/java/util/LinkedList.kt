package java.util

interface Deque<E> : MutableCollection<E> {
    fun addFirst(element: E)
    fun addLast(element: E)
    fun offerFirst(element: E): Boolean
    fun offerLast(element: E): Boolean
    fun removeFirst(): E
    fun removeLast(): E
    fun pollFirst(): E?
    fun pollLast(): E?
    fun getFirst(): E
    fun getLast(): E
    fun peekFirst(): E?
    fun peekLast(): E?
    fun removeFirstOccurrence(element: E): Boolean
    fun removeLastOccurrence(element: E): Boolean
    fun offer(element: E): Boolean
    fun remove(): E
    fun poll(): E?
    fun element(): E
    fun peek(): E?
    fun push(element: E)
    fun pop(): E
    fun descendingIterator(): MutableIterator<E>
}

/** A doubly linked List and Deque following OpenJDK's LinkedList. */
class LinkedList<E>() : AbstractMutableList<E>(), Deque<E> {
    constructor(elements: Collection<E>) : this() { addAll(elements) }

    private class Node<E>(var element: E, var previous: Node<E>?, var next: Node<E>?)

    private var head: Node<E>? = null
    private var tail: Node<E>? = null
    override var size: Int = 0
        private set

    private fun node(index: Int): Node<E> {
        if (index !in 0 until size) throw IndexOutOfBoundsException("Index: $index, Size: $size")
        if (index < size / 2) {
            var next = checkNotNull(head)
            repeat(index) { next = checkNotNull(next.next) }
            return next
        }
        var previous = checkNotNull(tail)
        repeat(size - 1 - index) { previous = checkNotNull(previous.previous) }
        return previous
    }

    private fun linkBefore(element: E, next: Node<E>?) {
        val previous = if (next == null) tail else next.previous
        val added = Node(element, previous, next)
        if (previous == null) head = added else previous.next = added
        if (next == null) tail = added else next.previous = added
        size++
        modCount++
    }

    private fun unlink(node: Node<E>): E {
        val previous = node.previous
        val next = node.next
        if (previous == null) head = next else previous.next = next
        if (next == null) tail = previous else next.previous = previous
        node.previous = null
        node.next = null
        size--
        modCount++
        return node.element
    }

    override fun get(index: Int): E = node(index).element
    override fun set(index: Int, element: E): E {
        val node = node(index)
        return node.element.also { node.element = element }
    }
    override fun add(index: Int, element: E) = linkBefore(element, if (index == size) null else node(index))
    override fun add(element: E): Boolean = offerLast(element)
    override fun removeAt(index: Int): E = unlink(node(index))
    override fun iterator(): MutableIterator<E> = listIterator()
    override fun listIterator(): MutableListIterator<E> = listIterator(0)

    override fun listIterator(index: Int): MutableListIterator<E> {
        val start = if (index == size) null else node(index)
        return object : MutableListIterator<E> {
            private var cursor = start
            private var position = index
            private var last: Node<E>? = null
            private var expected = modCount

            override fun hasNext(): Boolean = position < size
            override fun hasPrevious(): Boolean = position > 0
            override fun nextIndex(): Int = position
            override fun previousIndex(): Int = position - 1

            override fun next(): E {
                checkModifications()
                val current = cursor ?: throw NoSuchElementException()
                last = current
                cursor = current.next
                position++
                return current.element
            }

            override fun previous(): E {
                checkModifications()
                val current = (if (cursor == null) tail else cursor?.previous) ?: throw NoSuchElementException()
                last = current
                cursor = current
                position--
                return current.element
            }

            override fun remove() {
                checkModifications()
                val current = checkNotNull(last)
                if (cursor === current) cursor = current.next else position--
                unlink(current)
                last = null
                expected = modCount
            }

            override fun set(element: E) {
                checkModifications()
                checkNotNull(last).element = element
            }

            override fun add(element: E) {
                checkModifications()
                linkBefore(element, cursor)
                last = null
                position++
                expected = modCount
            }

            private fun checkModifications() {
                if (modCount != expected) throw ConcurrentModificationException()
            }
        }
    }

    override fun addFirst(element: E) = linkBefore(element, head)
    override fun addLast(element: E) = linkBefore(element, null)
    override fun offerFirst(element: E): Boolean { addFirst(element); return true }
    override fun offerLast(element: E): Boolean { addLast(element); return true }
    override fun removeFirst(): E = unlink(head ?: throw NoSuchElementException())
    override fun removeLast(): E = unlink(tail ?: throw NoSuchElementException())
    override fun pollFirst(): E? = head?.let(::unlink)
    override fun pollLast(): E? = tail?.let(::unlink)
    override fun getFirst(): E = (head ?: throw NoSuchElementException()).element
    override fun getLast(): E = (tail ?: throw NoSuchElementException()).element
    override fun peekFirst(): E? = head?.element
    override fun peekLast(): E? = tail?.element
    override fun removeFirstOccurrence(element: E): Boolean = remove(element)
    override fun removeLastOccurrence(element: E): Boolean {
        val iterator = descendingIterator()
        while (iterator.hasNext()) {
            if (iterator.next() == element) {
                iterator.remove()
                return true
            }
        }
        return false
    }

    override fun offer(element: E): Boolean = offerLast(element)
    override fun remove(): E = removeFirst()
    override fun poll(): E? = pollFirst()
    override fun element(): E = getFirst()
    override fun peek(): E? = peekFirst()
    override fun push(element: E) = addFirst(element)
    override fun pop(): E = removeFirst()

    override fun descendingIterator(): MutableIterator<E> = object : MutableIterator<E> {
        private val iterator = listIterator(size)
        override fun hasNext(): Boolean = iterator.hasPrevious()
        override fun next(): E = iterator.previous()
        override fun remove() = iterator.remove()
    }
}
