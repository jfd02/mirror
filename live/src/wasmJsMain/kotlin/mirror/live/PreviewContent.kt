package mirror.live

import android.content.res.Configuration
import android.view.WindowManager.LayoutParams
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.LocalSystemTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.SystemTheme
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.LocalPlatformWindowInsets
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.roundToInt

internal fun PreviewSpec.viewport(screen: Screen) =
    Screen(maxOf(screen.widthDp, frameWidthDp(screen)), maxOf(screen.heightDp, frameHeightDp(screen)))

/** Each scene uses its own Activity, layout constraints, and composition locals. */
@Composable
internal fun PreviewContent(
    entry: PreviewEntry,
    screen: Screen,
    dark: Boolean,
    inspection: Boolean,
    clearFrame: Boolean,
    interactive: Boolean,
    hasWindow: () -> Boolean = { false },
    onKeyboard: (PreviewIme) -> Unit = {},
    onContentReady: (() -> Unit)? = null,
    onHapticFeedback: ((Int) -> Unit)? = null,
    onBounds: (IntRect) -> Unit,
) {
    val spec = entry.spec
    val scale = LocalDensity.current.density
    val configuration = remember(spec, screen, dark, scale) {
        Configuration(
            uiMode = (spec.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()).let {
                when {
                    spec.watch -> (it and Configuration.UI_MODE_TYPE_MASK.inv()) or Configuration.UI_MODE_TYPE_WATCH
                    it and Configuration.UI_MODE_TYPE_MASK == 0 -> it or Configuration.UI_MODE_TYPE_NORMAL
                    else -> it
                }
            } or if (dark) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO,
            fontScale = spec.fontScale,
            screenWidthDp = screen.widthDp,
            screenHeightDp = screen.heightDp,
            smallestScreenWidthDp = minOf(screen.widthDp, screen.heightDp),
            densityDpi = (160 * scale).roundToInt(),
            orientation = if (screen.widthDp > screen.heightDp) Configuration.ORIENTATION_LANDSCAPE else Configuration.ORIENTATION_PORTRAIT,
            locale = spec.androidLocale(),
            screenLayout = if (spec.roundScreen) Configuration.SCREENLAYOUT_ROUND_YES else 0,
        )
    }
    val locale = spec.locale.ifBlank { "en-US" }
    val activity = remember(entry, dark) {
        // Android previews use an accelerated window even when captured to a CPU surface.
        ComponentActivity(locale, dark).apply {
            isHardwareAccelerated = true
            window.activityContent = entry.content
            AppResources.previewThemeId(dark)?.let(::setTheme)
        }
    }
    activity.previewConfiguration = configuration
    activity.previewHapticFeedback = if (interactive) onHapticFeedback else null
    val view = activity.hostView(inspection).also { it.attachedToPreview = true }
    val haptics = remember(view) { PreviewHapticFeedback(view) }
    val window = activity.window
    window.decorView.attachedToPreview = true
    val ime = if (interactive) remember(activity, inspection) {
        PreviewIme(window, activity.hostView(inspection), hasWindow).also {
            window.insetsController.keyboard = it
            onKeyboard(it)
        }
    } else null
    val density = remember(scale, spec.fontScale) { AndroidDensity(scale, spec.fontScale) }

    CompositionLocalProvider(
        LocalSystemTheme provides if (dark) SystemTheme.Dark else SystemTheme.Light,
        LocalInspectionMode provides inspection,
        LocalDensity provides density,
        LocalHapticFeedback provides haptics,
        LocalAppLocale provides locale,
        // Android's root View stays LTR without the test application's RTL opt-in.
        LocalLayoutDirection provides if (spec.supportsRtl && configuration.layoutDirection == 1) LayoutDirection.Rtl else LayoutDirection.Ltr,
        LocalActivity provides activity,
        LocalContext provides activity,
        LocalConfiguration provides configuration,
    ) {
        var frame: Modifier = Modifier
        if (spec.frameWidthDp(screen) > 0) frame = frame.width(spec.frameWidthDp(screen).dp)
        if (spec.frameHeightDp(screen) > 0) frame = frame.height(spec.frameHeightDp(screen).dp)
        if (spec.showBackground || spec.showSystemUi) {
            frame = frame.background(if (spec.backgroundColor != 0L) Color(spec.backgroundColor.toInt()) else Color.White)
        }
        val root = Modifier.fillMaxSize().then(if (clearFrame) Modifier.drawBehind {
            drawRect(Color.Black, blendMode = BlendMode.Clear)
        } else Modifier)
        // A cropped component on the board has room on every side for
        // tooltips, menus and dialogs. The crop keeps its board anchor fixed.
        val alignment = if (interactive && !clearFrame) Alignment.Center else Alignment.TopStart
        Box(if (ime == null) root else root.then(ime.input), contentAlignment = alignment) {
            Box(frame.onGloballyPositioned {
                ime?.frame = it.size
                val b = it.boundsInRoot()
                val x = b.left.roundToInt()
                val y = b.top.roundToInt()
                val bounds = IntRect(x, y, x + b.width.roundToInt(), y + b.height.roundToInt())
                if (ime != null) activity.hostView(inspection).windowBounds = bounds
                onBounds(bounds)
            }) {
                WithComposeValues(AppResources.composeValues) {
                    if (onContentReady != null) SideEffect(onContentReady)
                    val content = window.activityContent ?: entry.content
                    if (ime == null) {
                        WithAndroidImagePreview(dark) { content() }
                    } else {
                        CompositionLocalProvider(
                            LocalPlatformWindowInsets provides ime,
                            LocalSoftwareKeyboardController provides ime,
                        ) {
                            InterceptPlatformTextInput(ime) {
                                val resize = window.decorFitsSystemWindows &&
                                    window.attributes.softInputMode and LayoutParams.SOFT_INPUT_ADJUST_MASK ==
                                        LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                                if (resize) {
                                    Box(Modifier.imePadding()) { WithAndroidImagePreview(dark) { content() } }
                                } else WithAndroidImagePreview(dark) { content() }
                                window.PlatformWindows()
                            }
                            PreviewKeyboard(ime, spec, screen, dark)
                        }
                    }
                }
            }
        }
    }
}
