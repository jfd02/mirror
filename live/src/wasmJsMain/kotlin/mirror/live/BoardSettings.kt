package mirror.live

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.jsonPrimitive

// Only board manifests carry these overrides. Preserve the original entry for
// capture and for frames whose annotation already describes the requested view.
internal fun PreviewEntry.configured(meta: JsonObject) = configured(
    meta["boardFontScale"]?.jsonPrimitive?.floatOrNull ?: 1f,
    meta["boardLocale"]?.jsonPrimitive?.contentOrNull.orEmpty()
)

internal fun PreviewEntry.configured(scale: Float, locale: String): PreviewEntry {
    val language = locale.takeUnless { it.isEmpty() || it == "declared" }
    val font = scale.takeIf { it == 1.3f || it == 1.5f || it == 2f }
    if (language == null && font == null) return this
    return PreviewEntry(spec.copy(fontScale = font ?: spec.fontScale,
        locale = language ?: spec.locale, supportsRtl = language != null || spec.supportsRtl), module, content)
}

// Pseudo-localize resource text, leaving format arguments and escaped % intact.
// A one-to-one alphabet preserves span indices. Expansion follows the original.
private const val PLAIN = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ"
private const val ACCENTED = "åƀçðéƒĝĥîĵķļɱñöþǫŕšţûṽŵẋýžÅƁÇÐÉƑĜĤÎĴĶĻṀÑÖÞǪŔŠŢÛṼŴẊÝŽ"
private val tokens = Regex("""%(?:\d+\$)?[-#+ 0,(<]*\d*(?:\.\d+)?[tT]?[a-zA-Z%]|.""")
private val words = Regex("""\S+""")

internal fun String.pseudo(locale: String): String {
    if (isBlank()) return this
    return when (locale) {
        "en-XA" -> {
            val text = tokens.replace(this) { token ->
                val i = PLAIN.indexOf(token.value)
                if (i >= 0) ACCENTED[i].toString() else token.value
            }
            val padding = " one two three four five six seven eight nine ten"
            "[" + text + padding.repeat(1 + length / padding.length).take(maxOf(4,length/3)) + "]"
        }
        "ar-XB" -> words.replace(this) { "\u200f\u202e" + it.value + "\u202c\u200f" }
        else -> this
    }
}
