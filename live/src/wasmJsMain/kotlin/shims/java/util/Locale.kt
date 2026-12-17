package java.util

class Locale private constructor(val language: String, val country: String, val variant: String, val script: String) {
    constructor(language: String, country: String = "", variant: String = "") : this(language, country, variant, "")

    fun toLanguageTag(): String = listOf(language, script, country, variant).filter(String::isNotEmpty).joinToString("-")
    fun getDisplayName(): String = toLanguageTag()
    fun getDisplayName(locale: Locale): String = localizedDisplayName(locale, "language", toLanguageTag())
    fun getDisplayLanguage(locale: Locale): String = localizedDisplayName(locale, "language", language)
    fun getDisplayCountry(locale: Locale): String = localizedDisplayName(locale, "region", country)
    fun getDisplayScript(locale: Locale): String = localizedDisplayName(locale, "script", script)
    val displayLanguage: String get() = language
    override fun toString(): String = if (country.isEmpty()) language else "${language}_$country"
    override fun equals(other: Any?) = other is Locale && other.language == language && other.country == country &&
        other.variant == variant && other.script == script
    override fun hashCode() = toLanguageTag().hashCode()

    enum class Category { DISPLAY, FORMAT }

    companion object {
        val US = Locale("en", "US")
        val UK = Locale("en", "GB")
        val ENGLISH = Locale("en")
        val JAPANESE = Locale("ja")
        val JAPAN = Locale("ja", "JP")
        val ROOT = Locale("")
        val GERMANY = Locale("de", "DE")
        val FRANCE = Locale("fr", "FR")
        // ISO 639 alpha-2 codes exposed by java.util.Locale, including its legacy aliases.
        private val isoLanguages = """
            aa ab ae af ak am an ar as av ay az ba be bg bh bi bm bn bo br bs ca ce ch co cr cs cu cv cy
            da de dv dz ee el en eo es et eu fa ff fi fj fo fr fy ga gd gl gn gu gv ha he hi ho hr ht hu
            hy hz ia id ie ig ii ik in io is it iu iw ja ji jv ka kg ki kj kk kl km kn ko kr ks ku kv kw
            ky la lb lg li ln lo lt lu lv mg mh mi mk ml mn mo mr ms mt my na nb nd ne ng nl nn no nr nv
            ny oc oj om or os pa pi pl ps pt qu rm rn ro ru rw sa sc sd se sg si sk sl sm sn so sq sr ss
            st su sv sw ta te tg th ti tk tl tn to tr ts tt tw ty ug uk ur uz ve vi vo wa wo xh yi yo za
            zh zu
        """.trim().split(Regex("\\s+")).toTypedArray()
        private var default = US
        private val categoryDefaults = mutableMapOf<Category, Locale>()
        fun getISOLanguages(): Array<String> = isoLanguages.copyOf()
        fun getDefault(): Locale = default
        fun getDefault(category: Category): Locale = categoryDefaults[category] ?: default
        fun setDefault(locale: Locale) {
            default = locale
            categoryDefaults.clear()
        }
        fun setDefault(category: Category, locale: Locale) {
            categoryDefaults[category] = locale
        }
        fun forLanguageTag(tag: String): Locale {
            val parts = tag.split('-', '_')
            val script = parts.getOrElse(1) { "" }.takeIf { it.length == 4 && it.all(Char::isLetter) }.orEmpty()
            val countryIndex = if (script.isEmpty()) 1 else 2
            val country = parts.getOrElse(countryIndex) { "" }.takeIf {
                (it.length == 2 && it.all(Char::isLetter)) || (it.length == 3 && it.all(Char::isDigit))
            }.orEmpty()
            val variants = parts.drop(countryIndex + if (country.isEmpty()) 0 else 1)
            return Locale(parts[0], country, variants.joinToString("-"), script)
        }
    }
}

private fun localizedDisplayName(locale: Locale, type: String, code: String): String =
    if (code.isEmpty()) "" else intlDisplayName(locale.toLanguageTag().ifEmpty { "en-US" }, type, code)

private fun intlDisplayName(locale: String, type: String, code: String): String = js("""(() => {
    try { return new Intl.DisplayNames([locale], { type }).of(code) || code; }
    catch (_) { return code; }
})()""")
