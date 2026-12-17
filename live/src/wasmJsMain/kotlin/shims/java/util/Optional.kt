package java.util

class Optional<T : Any> private constructor(private val value: T?) {
    val isPresent: Boolean get() = value != null
    val isEmpty: Boolean get() = value == null
    fun get(): T = value ?: throw NoSuchElementException("No value present")
    fun orElse(fallback: T?): T? = value ?: fallback
    fun <R : Any> map(transform: (T) -> R?): Optional<R> = ofNullable(value?.let(transform))
    override fun equals(other: Any?): Boolean = other is Optional<*> && value == other.value
    override fun hashCode(): Int = value?.hashCode() ?: 0
    override fun toString(): String = if (value == null) "Optional.empty" else "Optional[$value]"

    companion object {
        fun <T : Any> empty(): Optional<T> = Optional(null)
        fun <T : Any> of(value: T): Optional<T> = Optional(value)
        fun <T : Any> ofNullable(value: T?): Optional<T> = Optional(value)
    }
}
