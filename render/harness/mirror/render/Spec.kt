package mirror.render

import sergio.sastre.composable.preview.scanner.android.AndroidPreviewInfo
import sergio.sastre.composable.preview.scanner.android.device.DevicePreviewInfoParser
import sergio.sastre.composable.preview.scanner.android.device.domain.Orientation
import sergio.sastre.composable.preview.scanner.android.device.domain.Shape
import sergio.sastre.composable.preview.scanner.android.device.domain.Type

/** How one preview is staged: window size, night mode, locale and font scale. Density is always 2x (xhdpi). */
class Spec(info: AndroidPreviewInfo) {
    val widthDp = info.widthDp
    val heightDp = info.heightDp
    val night = info.uiMode and UI_MODE_NIGHT_MASK == UI_MODE_NIGHT_YES
    val fontScale = info.fontScale.takeIf { it > 0f } ?: 1f
    val showBackground = info.showBackground || info.showSystemUi
    val backgroundColor = info.backgroundColor
    val locale = androidLocale(info.locale)

    private val device = info.device.takeIf { it.isNotBlank() }?.let { runCatching { DevicePreviewInfoParser.parse(it) }.getOrNull() }
    val watch = device?.type == Type.WEAR
    // The scanner preserves the raw dimensions even when the spec explicitly asks to rotate them.
    private val orientation = device?.orientation?.takeIf {
        info.device.substringAfter("spec:", "").split(',').any { part ->
            part.substringBefore('=').trim() == "orientation"
        }
    }
    private val deviceDp = device?.let {
        val size = it.dimensions.inDp(it.densityDpi)
        val rotate = when (orientation) {
            Orientation.PORTRAIT -> size.width > size.height
            Orientation.LANDSCAPE -> size.width < size.height
            null -> false
        }
        if (rotate) size.copy(width = size.height, height = size.width) else size
    }

    /** A device spec sizes the frame like Studio does; otherwise content wraps inside a phone-sized window. */
    val frameWidthDp = if (widthDp > 0) widthDp else if (info.showSystemUi) deviceDp?.width?.toInt() ?: SCREEN_W else -1
    val frameHeightDp = if (heightDp > 0) heightDp else if (info.showSystemUi) deviceDp?.height?.toInt() ?: SCREEN_H else -1

    val screenWidthDp = maxOf(frameWidthDp, deviceDp?.width?.toInt() ?: SCREEN_W)
    val screenHeightDp = maxOf(frameHeightDp, deviceDp?.height?.toInt() ?: SCREEN_H)

    private val orientationQualifier = when (orientation) {
        Orientation.PORTRAIT -> "-port"
        Orientation.LANDSCAPE -> "-land"
        null -> ""
    }
    val qualifiers = buildString {
        append("$locale-w${screenWidthDp}dp-h${screenHeightDp}dp")
        if (device?.shape == Shape.ROUND) append("-round")
        append(orientationQualifier)
        if (watch) append("-watch")
        append(if (night) "-night-xhdpi" else "-notnight-xhdpi")
    }

    companion object {
        const val SCREEN_W = 411
        const val SCREEN_H = 891
        const val DENSITY = 2f
        private const val UI_MODE_NIGHT_MASK = 0x30
        private const val UI_MODE_NIGHT_YES = 0x20

        /** "pt-BR", "pt_BR" or "pt-rBR" → "pt-rBR"; blank → "en-rUS". */
        fun androidLocale(tag: String): String {
            val parts = tag.trim().replace('_', '-').split('-').filter { it.isNotEmpty() }
            if (parts.isEmpty()) return "en-rUS"
            val lang = parts[0].lowercase()
            val region = parts.drop(1).firstOrNull { it.length == 2 || (it.length == 3 && it.startsWith("r")) }
                ?.removePrefix("r")?.uppercase()
            return if (region != null) "$lang-r$region" else lang
        }
    }
}
