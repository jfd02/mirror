package java.util

import kotlin.random.Random

class UUID(val mostSignificantBits: Long, val leastSignificantBits: Long) {
    override fun toString(): String {
        val hex = (mostSignificantBits.toULong().toString(16).padStart(16, '0') + leastSignificantBits.toULong().toString(16).padStart(16, '0'))
        return "${hex.substring(0, 8)}-${hex.substring(8, 12)}-${hex.substring(12, 16)}-${hex.substring(16, 20)}-${hex.substring(20)}"
    }

    override fun equals(other: Any?) = other is UUID && other.mostSignificantBits == mostSignificantBits && other.leastSignificantBits == leastSignificantBits
    override fun hashCode() = (mostSignificantBits xor leastSignificantBits).hashCode()

    companion object {
        fun randomUUID(): UUID = UUID(Random.nextLong(), Random.nextLong())
        fun fromString(s: String): UUID {
            val hex = s.replace("-", "")
            return UUID(hex.substring(0, 16).toULong(16).toLong(), hex.substring(16).toULong(16).toLong())
        }
    }
}
