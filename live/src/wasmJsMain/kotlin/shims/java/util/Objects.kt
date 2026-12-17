package java.util

object Objects {
    fun hash(vararg values: Any?): Int = values.contentHashCode()
}
