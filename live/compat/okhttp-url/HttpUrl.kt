package okhttp3

/** HTTP origin and canonical spelling for the app's URL input and server display data. */
class HttpUrl private constructor(private val url: String, val scheme: String, val host: String, val port: Int) {
    override fun toString(): String = url
    override fun equals(other: Any?): Boolean = other is HttpUrl && url == other.url
    override fun hashCode(): Int = url.hashCode()

    companion object {
        fun String.toHttpUrlOrNull(): HttpUrl? {
            val normalized = canonicalHttpUrl(trim()) ?: return null
            val parsed = java.net.URL(normalized)
            return HttpUrl(normalized, parsed.protocol, parsed.host.removeSurrounding("[", "]"),
                parsed.port.takeIf { it != -1 } ?: parsed.defaultPort)
        }

        fun String.toHttpUrl(): HttpUrl = toHttpUrlOrNull() ?: throw IllegalArgumentException("Invalid HTTP URL")
        fun java.net.URL.toHttpUrlOrNull(): HttpUrl? = toExternalForm().toHttpUrlOrNull()
    }
}

@JsFun("""(input) => {
    try {
        if (!/^https?:\/\//i.test(input)) return null;
        return new URL(input).href;
    } catch (_) {
        return null;
    }
}""")
private external fun canonicalHttpUrl(input: String): String?
