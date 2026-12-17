package java.text

object Normalizer {
    enum class Form { NFC, NFD, NFKC, NFKD }

    fun normalize(source: CharSequence, form: Form): String = normalizeText(source.toString(), form.name)

    fun isNormalized(source: CharSequence, form: Form): Boolean = normalize(source, form) == source.toString()
}

private fun normalizeText(source: String, form: String): String = js("source.normalize(form)")
