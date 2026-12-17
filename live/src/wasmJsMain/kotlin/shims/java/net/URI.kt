package java.net

/** URI components used by preview code. Keeps the input spelling and permits relative URIs. */
class URI(private val input: String) {
    val scheme: String?
    val host: String?
    val port: Int
    val rawPath: String?
    val rawQuery: String?
    val rawFragment: String?
    val path: String? get() = rawPath?.let(::decodeUri)
    val query: String? get() = rawQuery?.let(::decodeUri)
    val fragment: String? get() = rawFragment?.let(::decodeUri)
    val isAbsolute: Boolean get() = scheme != null

    init {
        invalidCharacter.find(input)?.let { throw URISyntaxException(input, "Illegal character", it.range.first) }
        invalidEscape.find(input)?.let { throw URISyntaxException(input, "Malformed escape pair", it.range.first) }
        val address = input.substringBefore('#')
        rawFragment = input.substringAfter('#', "").takeIf { '#' in input }
        if (rawFragment?.contains('#') == true) {
            throw URISyntaxException(input, "Illegal character in fragment", input.indexOf('#', input.indexOf('#') + 1))
        }

        val colon = address.indexOf(':')
        scheme = if (colon >= 0 && colon < address.indexOfAny(charArrayOf('/', '?')).let { if (it < 0) address.length else it }) {
            address.substring(0, colon).also {
                if (!schemePattern.matches(it)) throw URISyntaxException(input, "Illegal scheme", 0)
                if (colon + 1 == address.length) throw URISyntaxException(input, "Expected scheme-specific part", colon + 1)
            }
        } else null

        val body = if (scheme == null) address else address.substring(colon + 1)
        val opaque = scheme != null && !body.startsWith('/')
        val pathWithAuthority = body.substringBefore('?')
        val authority = if (!opaque && pathWithAuthority.startsWith("//")) pathWithAuthority.drop(2).substringBefore('/') else null
        val server = authority?.substringAfterLast('@')?.let(serverPattern::matchEntire)
        host = server?.groupValues?.get(1)
        port = server?.groupValues?.get(2)?.toIntOrNull() ?: -1
        rawPath = when {
            opaque -> null
            authority != null -> pathWithAuthority.drop(2 + authority.length)
            else -> pathWithAuthority
        }
        rawQuery = if (!opaque && '?' in body) body.substringAfter('?') else null
    }

    fun toURL(): URL {
        require(isAbsolute) { "URI is not absolute" }
        return URL(input)
    }

    override fun toString(): String = input
    override fun equals(other: Any?): Boolean = other is URI && input == other.input
    override fun hashCode(): Int = input.hashCode()

    companion object {
        fun create(value: String): URI =
            try {
                URI(value)
            } catch (error: URISyntaxException) {
                throw IllegalArgumentException(error.message, error)
            }

        private val invalidCharacter = Regex("""[\s\p{Cc}<>"{}|\\^`]""")
        private val invalidEscape = Regex("%(?![a-fA-F0-9]{2})")
        private val schemePattern = Regex("[A-Za-z][a-zA-Z0-9.+-]*")
        private val serverPattern = Regex("""(\[[0-9A-Fa-f:.]+]|[A-Za-z0-9][A-Za-z0-9.-]*)(?::([0-9]*))?""")
    }
}

class URISyntaxException(val input: String, val reason: String, val index: Int = -1) :
    Exception(if (index < 0) "$reason: $input" else "$reason at index $index: $input")

private val escapedBytes = Regex("(?:%[0-9a-fA-F]{2})+")

private fun decodeUri(value: String): String = escapedBytes.replace(value) { match ->
    val bytes = ByteArray(match.value.length / 3) { index ->
        match.value.substring(index * 3 + 1, index * 3 + 3).toInt(16).toByte()
    }
    bytes.decodeToString()
}
