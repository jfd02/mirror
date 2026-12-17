package mirror.live

import androidx.compose.runtime.Composable
import java.util.Locale

/** A preview's @Preview parameters, as generated from the app's annotations. Mirrors the JVM renderer's Spec. */
data class PreviewSpec(
    val method: String,
    val name: String = "",
    val group: String = "",
    val uiMode: Int = 0,
    val fontScale: Float = 1f,
    val widthDp: Int = -1,
    val heightDp: Int = -1,
    val locale: String = "",
    val supportsRtl: Boolean = true,
    val showBackground: Boolean = false,
    val backgroundColor: Long = 0,
    val showSystemUi: Boolean = false,
    val device: String = "",
    /** The screen the JVM render resolved for this preview's device (411×891 dp unless a device says otherwise). */
    val screenWidthDp: Int = SCREEN_W,
    val screenHeightDp: Int = SCREEN_H,
    val captureDensity: Float = 2f,
) {
    fun androidLocale() = if (locale.isBlank()) Locale.US else Locale.forLanguageTag(locale.replace(Regex("-r(?=[A-Z]{2})"), "-"))

    val night: Boolean get() = uiMode and 0x30 == 0x20
    val watch: Boolean = device.startsWith("id:wearos_")
    val roundScreen: Boolean = (watch && device.endsWith("_round")) ||
        device.substringAfter("spec:", "").split(',').any { it.trim() in setOf("isRound=true", "shape=Round") }

    /** An explicit widthDp/heightDp is the preview's own size; with showSystemUi the frame is the whole screen. */
    fun frameWidthDp(screen: Screen): Int = if (widthDp > 0) widthDp else if (showSystemUi) screen.widthDp else -1
    fun frameHeightDp(screen: Screen): Int = if (heightDp > 0) heightDp else if (showSystemUi) screen.heightDp else -1
}

class PreviewEntry(val spec: PreviewSpec, val module: String = "", val content: @Composable () -> Unit)

internal var previewModule = ""
