package java.text

/** UTF-16 iterator over the specified range of a string, with Java's end sentinel. */
class StringCharacterIterator(
    internal val source: String,
    val beginIndex: Int,
    val endIndex: Int,
    initialIndex: Int,
) {
    init {
        require(beginIndex in 0..endIndex && endIndex <= source.length)
        require(initialIndex in beginIndex..endIndex)
    }

    constructor(text: String) : this(text, 0, text.length, 0)
    constructor(text: String, position: Int) : this(text, 0, text.length, position)

    private var cursor = initialIndex
    val index: Int get() = cursor

    fun current(): Char = if (index < endIndex) source[index] else DONE
    fun first(): Char = setIndex(beginIndex)
    fun last(): Char = setIndex((endIndex - 1).coerceAtLeast(beginIndex))
    fun next(): Char = setIndex((index + 1).coerceAtMost(endIndex))
    fun previous(): Char = if (index == beginIndex) DONE else setIndex(index - 1)

    fun setIndex(position: Int): Char {
        require(position in beginIndex..endIndex)
        cursor = position
        return current()
    }

    companion object {
        const val DONE: Char = '\uFFFF'
    }
}
