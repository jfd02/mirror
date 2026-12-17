package java.util

class EmptyStackException : RuntimeException()

/** A Java-style stack that retains the list operations inherited from Vector. */
class Stack<E> : AbstractMutableList<E>() {
    private val values = mutableListOf<E>()
    override val size get() = values.size
    override fun get(index: Int): E = values[index]
    override fun set(index: Int, element: E): E = values.set(index, element)
    override fun add(index: Int, element: E) = values.add(index, element)
    override fun removeAt(index: Int): E = values.removeAt(index)

    fun empty() = isEmpty()
    fun peek(): E = if (isEmpty()) throw EmptyStackException() else get(lastIndex)
    fun pop(): E = if (isEmpty()) throw EmptyStackException() else removeAt(lastIndex)

    fun push(value: E?): E {
        // Java's Stack accepts null even when the caller's Kotlin type argument is non-null.
        @Suppress("UNCHECKED_CAST")
        val element = value as E
        add(element)
        return element
    }
}
