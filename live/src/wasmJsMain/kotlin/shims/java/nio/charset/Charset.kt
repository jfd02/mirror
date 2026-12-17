package java.nio.charset

/** Charset descriptors for Java APIs that resolve an encoding by name. */
class Charset private constructor(
    private val canonicalName: String,
    private val alternateNames: Set<String>,
) : Comparable<Charset> {
    fun name(): String = canonicalName
    fun displayName(): String = canonicalName
    fun aliases(): Set<String> = alternateNames.toSet()
    fun isRegistered(): Boolean = !canonicalName.startsWith("x-", ignoreCase = true)

    override fun compareTo(other: Charset): Int = canonicalName.compareTo(other.canonicalName, ignoreCase = true)
    override fun equals(other: Any?): Boolean = other is Charset && canonicalName == other.canonicalName
    override fun hashCode(): Int = canonicalName.hashCode()
    override fun toString(): String = canonicalName

    companion object {
        private val byName by lazy {
            buildMap {
                for (line in charsetRegistry.trim().lineSequence()) {
                    val names = line.split(' ')
                    val charset = Charset(names.first(), names.drop(1).toSet())
                    for (name in names) put(name.lowercase(), charset)
                }
            }
        }
        private val legalName = Regex("[a-zA-Z0-9][a-zA-Z0-9+._:-]*")

        private fun lookup(name: String?): Charset? {
            requireNotNull(name) { "Null charset name" }
            if (!legalName.matches(name)) throw IllegalCharsetNameException(name)
            return byName[name.lowercase()]
        }

        fun forName(name: String?): Charset = lookup(name) ?: throw UnsupportedCharsetException(checkNotNull(name))
        fun isSupported(name: String?): Boolean = lookup(name) != null
        fun defaultCharset(): Charset = StandardCharsets.UTF_8
    }
}

class IllegalCharsetNameException(val charsetName: String) : IllegalArgumentException(charsetName)
class UnsupportedCharsetException(val charsetName: String) : IllegalArgumentException(charsetName)
