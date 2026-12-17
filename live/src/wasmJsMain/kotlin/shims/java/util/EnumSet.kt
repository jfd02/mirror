package java.util

/** EnumSet iterates in declaration order, independently of insertion order. */
class EnumSet<E : Enum<E>> private constructor() : AbstractMutableSet<E>() {
    private val values = mutableListOf<E>()
    override val size: Int get() = values.size
    override fun iterator(): MutableIterator<E> = values.iterator()
    override fun add(element: E): Boolean {
        val position = values.binarySearchBy(element.ordinal) { it.ordinal }
        if (position >= 0) return false
        values.add(-position - 1, element)
        return true
    }

    companion object {
        fun <E : Enum<E>> of(first: E, vararg rest: E): EnumSet<E> = EnumSet<E>().apply {
            add(first)
            addAll(rest)
        }

        fun <E : Enum<E>> noneOf(type: kotlin.reflect.KClass<E>): EnumSet<E> = EnumSet()
        fun <E : Enum<E>> copyOf(source: Collection<E>): EnumSet<E> {
            require(source.isNotEmpty() || source is EnumSet<*>) { "Collection is empty" }
            return EnumSet<E>().apply { addAll(source) }
        }
    }
}
