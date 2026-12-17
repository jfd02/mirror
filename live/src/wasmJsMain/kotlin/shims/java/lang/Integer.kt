package java.lang

object Integer {
    fun toHexString(value: Int): String = value.toUInt().toString(16)
    fun parseInt(value: String): Int = value.toInt()
}
