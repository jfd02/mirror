package java.net

import java.io.IOException

/** URL values used by previews. Comparing them never resolves a hostname. */
class URL(spec: String) {
    private val parts = absolute.matchEntire(spec.trim().removePrefix("url:"))
        ?: throw MalformedURLException("no protocol: $spec")

    val protocol: String = parts.groupValues[1].lowercase().also {
        if (it !in protocolPorts) throw MalformedURLException("unknown protocol: $it")
    }
    val defaultPort: Int get() = protocolPorts.getValue(protocol)
    val authority: String? = parts.groups[2]?.value
    val userInfo: String? = authority?.takeIf { '@' in it }?.substringBeforeLast('@')

    private val server = authority.orEmpty().substringAfterLast('@')
    private val hostAndPort = serverPattern.matchEntire(server)
        ?: throw MalformedURLException("invalid authority: $server")

    val host: String = hostAndPort.groupValues[1]
    val port: Int = hostAndPort.groups[2]?.value?.takeIf { it.isNotEmpty() }?.let {
        it.toIntOrNull()?.takeIf { number -> number >= -1 }
            ?: throw MalformedURLException("invalid port: $it")
    } ?: -1
    val path: String = parts.groupValues[3]
    val query: String? = parts.groups[4]?.value
    val ref: String? = parts.groups[5]?.value
    val file: String get() = path + (query?.let { "?$it" } ?: "")

    constructor(protocol: String, host: String, port: Int, file: String) :
        this("$protocol://${if (':' in host && !host.startsWith('[')) "[$host]" else host}" +
            (if (port == -1) "" else ":$port") + file)

    constructor(context: URL, spec: String) : this(
        if (absolute.matches(spec.trim())) spec
        else resolveUrl(context.toExternalForm(), spec)
            ?: throw MalformedURLException("cannot resolve $spec against $context")
    )

    fun toExternalForm(): String = buildString {
        append(protocol).append(':')
        if (!authority.isNullOrEmpty()) append("//").append(authority)
        append(file)
        ref?.let { append('#').append(it) }
    }

    fun toURI(): URI = URI(toExternalForm())

    override fun toString(): String = toExternalForm()

    private val canonicalHost: String get() = host.lowercase()
    private val effectivePort: Int get() = if (port == -1) defaultPort else port

    override fun equals(other: Any?): Boolean =
        other is URL && protocol == other.protocol && canonicalHost == other.canonicalHost &&
            effectivePort == other.effectivePort && file == other.file && ref == other.ref

    override fun hashCode(): Int {
        var hash = protocol.hashCode()
        hash = 31 * hash + canonicalHost.hashCode()
        hash = 31 * hash + effectivePort
        hash = 31 * hash + file.hashCode()
        return 31 * hash + ref.hashCode()
    }

    private companion object {
        val absolute = Regex("""([A-Za-z][A-Za-z0-9+.-]*):(?://([^/?#]*))?([^?#]*)(?:\?([^#]*))?(?:#(.*))?""")
        val serverPattern = Regex("""(\[[0-9A-Fa-f:.]+]|[^\s:\[\]]*)(?::(-?\d*))?""")
        val protocolPorts = mapOf("http" to 80, "https" to 443, "ftp" to 21, "file" to -1,
            "jar" to -1, "jrt" to -1, "mailto" to -1)
    }
}

class MalformedURLException(message: String? = null) : IOException(message)

@JsFun("(base, spec) => { try { return new URL(spec, base).href } catch (_) { return null } }")
private external fun resolveUrl(base: String, spec: String): String?
