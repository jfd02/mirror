package java.nio

enum class ByteOrder {
    BIG_ENDIAN,
    LITTLE_ENDIAN;

    companion object {
        fun nativeOrder(): ByteOrder = LITTLE_ENDIAN
    }
}
