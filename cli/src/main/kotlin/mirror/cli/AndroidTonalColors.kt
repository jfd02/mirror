package mirror.cli

// Framework color resources in android-all-instrumented:17-robolectric-16653203-i7.
private val tones = intArrayOf(0, 10, 50, 100, 200, 300, 400, 500, 600, 700, 800, 900, 1000)

private val lightPalettes = mapOf(
    "accent1" to listOf(
        "FFFFFF", "FEFBFF", "EEF0FF", "D9E2FF", "B3C6F9", "98AADC", "7E90C0",
        "6476A5", "4B5D8B", "334671", "1B2F59", "021943", "000000",
    ),
    "accent2" to listOf(
        "FFFFFF", "FEFBFF", "EEF0FF", "DCE2F9", "C0C6DC", "A4ABC1", "8A90A5",
        "70778B", "575E71", "404659", "2A3042", "151B2C", "000000",
    ),
    "accent3" to listOf(
        "FFFFFF", "FFFBFF", "F9ECFF", "EFDBFF", "D5BDEC", "B9A2D0", "9E88B4",
        "836E99", "6A567F", "513F66", "3A284E", "241338", "000000",
    ),
    "neutral1" to listOf(
        "FFFFFF", "FEFBFF", "F1F0F6", "E3E2E7", "C7C6CB", "ABABB0", "909095",
        "76777C", "5E5E63", "46464B", "2F3035", "1A1B20", "000000",
    ),
    "neutral2" to listOf(
        "FFFFFF", "FEFBFF", "EFF0FB", "E1E2ED", "C5C6D0", "A9ABB5", "8E909A",
        "757780", "5C5E67", "44464F", "2E3038", "191B23", "000000",
    ),
)

private val darkAccent = listOf(
    "FFFFFF", "FEFBFF", "EEF0FF", "D9E2FF", "B8C6EE", "9DABD1", "8390B6",
    "69769B", "505E81", "394668", "223050", "0B1A3A", "000000",
)

internal fun androidTonalColor(name: String, night: Boolean): String? {
    if (!name.startsWith("system_")) return null
    val palette = name.removePrefix("system_").substringBefore('_')
    val tone = name.substringAfterLast('_').toIntOrNull() ?: return null
    val colors = if (night && palette == "accent1") darkAccent else lightPalettes[palette] ?: return null
    return colors.getOrNull(tones.indexOf(tone))?.let { "#FF$it" }
}
