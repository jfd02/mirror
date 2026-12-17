package java.util

object Collections {
    fun <T> swap(list: List<T>, i: Int, j: Int) {
        val item = list[i]
        val other = list[j]
        val mutable = list as? MutableList<T> ?: throw UnsupportedOperationException("List is immutable")
        mutable[j] = item
        mutable[i] = other
    }
}
