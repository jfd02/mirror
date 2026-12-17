package android.net

import android.os.BadParcelableException
import android.os.Parcel
import android.os.Parcelable

/** Hierarchical URIs as android.net.Uri parses them (scheme://authority/path?query#fragment). */
class Uri private constructor(private val raw: String) : Parcelable {
    val scheme: String?
    val authority: String?
    val path: String?
    val query: String?
    val fragment: String?
    private val encodedPath: String
    private val encodedFragment: String?

    init {
        var rest = raw
        encodedFragment = rest.substringAfter('#', "").takeIf { '#' in rest }
        fragment = encodedFragment?.let(::percentDecode)
        rest = rest.substringBefore('#')
        query = rest.substringAfter('?', "").takeIf { '?' in rest }
        rest = rest.substringBefore('?')
        val colon = rest.indexOf(':')
        scheme = if (colon > 0 && rest.substring(0, colon).all { it.isLetterOrDigit() || it in "+-." }) rest.substring(0, colon) else null
        if (scheme != null) rest = rest.substring(colon + 1)
        if (rest.startsWith("//")) {
            rest = rest.substring(2)
            authority = rest.substringBefore('/')
            rest = if ('/' in rest) "/" + rest.substringAfter('/') else ""
        } else {
            authority = null
        }
        encodedPath = rest
        path = percentDecode(rest).ifEmpty { null }
    }

    val host: String? get() = authority?.substringAfter('@')?.substringBefore(':')
    val port: Int get() = authority?.substringAfter('@')?.substringAfter(':', "")?.toIntOrNull() ?: -1
    val userInfo: String? get() = authority?.takeIf { '@' in it }?.substringBefore('@')
    val pathSegments: List<String> get() = encodedPath.split('/').filter { it.isNotEmpty() }.map(::percentDecode)
    val lastPathSegment: String? get() = pathSegments.lastOrNull()
    val isAbsolute: Boolean get() = scheme != null
    val isRelative: Boolean get() = scheme == null
    val queryParameterNames: Set<String> get() = params().map { it.first }.toSet()

    fun getQueryParameter(key: String): String? = params().firstOrNull { it.first == key }?.second
    fun getQueryParameters(key: String): List<String> = params().filter { it.first == key }.map { it.second }
    fun getBooleanQueryParameter(key: String, defaultValue: Boolean): Boolean =
        getQueryParameter(key)?.let { it != "false" && it != "0" } ?: defaultValue

    fun buildUpon(): Builder = Builder(scheme, authority, encodedPath, query, encodedFragment)

    class Builder internal constructor(
        private var scheme: String?,
        private var authority: String?,
        private var path: String,
        private var query: String?,
        private var fragment: String?,
    ) {
        constructor() : this(null, null, "", null, null)

        fun scheme(scheme: String?): Builder = apply { this.scheme = scheme }
        fun authority(authority: String?): Builder = apply {
            this.authority = authority?.let { encodeUriComponent(it, "@:[]") }
        }
        fun encodedAuthority(authority: String?): Builder = apply { this.authority = authority }
        fun path(path: String?): Builder = apply { this.path = path?.let { encodeUriComponent(it, "/") }.orEmpty() }
        fun fragment(fragment: String?): Builder = apply { this.fragment = encode(fragment) }
        fun appendPath(segment: String): Builder = apply {
            path += (if (path.endsWith('/')) "" else "/") + encode(segment)
        }
        fun appendQueryParameter(key: String, value: String?): Builder = apply {
            val pair = "${encode(key)}=${encode(value).orEmpty()}"
            query = if (query.isNullOrEmpty()) pair else "$query&$pair"
        }

        fun build(): Uri = Uri(buildString {
            scheme?.let { append(it).append(':') }
            authority?.let { append("//").append(it) }
            if (path.isNotEmpty() && !path.startsWith('/') && authority != null) append('/')
            append(path)
            query?.let { append('?').append(it) }
            fragment?.let { append('#').append(it) }
        })
    }

    private fun params(): List<Pair<String, String>> =
        query?.split('&')?.filter { it.isNotEmpty() }?.map { percentDecode(it.substringBefore('=')) to percentDecode(it.substringAfter('=', "")) } ?: emptyList()

    override fun toString(): String = raw
    override fun writeToParcel(dest: Parcel, flags: Int) {
        Parcel.registerCreator(Uri::class, CREATOR)
        dest.writeInt(1)
        dest.writeString8(raw)
    }
    override fun equals(other: Any?): Boolean = other is Uri && other.raw == raw
    override fun hashCode(): Int = raw.hashCode()

    companion object {
        val CREATOR: Parcelable.Creator<Uri> = object : Parcelable.Creator<Uri> {
            override fun createFromParcel(source: Parcel): Uri {
                if (source.readInt() !in 1..3) throw BadParcelableException("Unknown URI parcel type")
                return parse(checkNotNull(source.readString8()))
            }

            override fun newArray(size: Int): Array<Uri?> = arrayOfNulls(size)
        }
        val EMPTY: Uri = Uri("")
        fun parse(uriString: String): Uri = Uri(uriString)
        fun fromParts(scheme: String, schemeSpecificPart: String, fragment: String?): Uri = Uri(buildString {
            append(scheme).append(':').append(encodeURIComponent(schemeSpecificPart))
            if (fragment != null) append('#').append(encodeURIComponent(fragment))
        })
        fun encode(s: String?): String? = s?.let { encodeURIComponent(it) }
        fun decode(s: String?): String? = s?.let { percentDecode(it) }
    }
}

private fun encodeUriComponent(value: String, allowed: String): String {
    var encoded = encodeURIComponent(value)
    for (character in allowed) {
        encoded = encoded.replace(encodeURIComponent(character.toString()), character.toString())
    }
    return encoded
}

private fun percentDecode(s: String): String = try { decodeURIComponent(s.replace('+', ' ')) } catch (_: Throwable) { s }
private external fun encodeURIComponent(s: String): String
private external fun decodeURIComponent(s: String): String
