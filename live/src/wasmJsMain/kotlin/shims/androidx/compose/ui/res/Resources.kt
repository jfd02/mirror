// androidx.compose.ui.res for Android resource ids, backed by the app's exported res/ directory.
package androidx.compose.ui.res

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import mirror.live.AppResources
import mirror.live.LocalAppLocale
import mirror.live.bitmapPainter
import mirror.live.drawableFile
import mirror.live.formatAndroid
import mirror.live.imageAtDensity
import mirror.live.resource

@Composable
@ReadOnlyComposable
fun stringResource(id: Int): String = AppResources.string(id, LocalAppLocale.current)

@Composable
@ReadOnlyComposable
fun stringResource(id: Int, vararg formatArgs: Any): String = formatAndroid(stringResource(id), formatArgs)

@Composable
@ReadOnlyComposable
fun pluralStringResource(id: Int, count: Int): String = AppResources.plural(id, LocalAppLocale.current, count)

@Composable
@ReadOnlyComposable
fun pluralStringResource(id: Int, count: Int, vararg formatArgs: Any): String =
    formatAndroid(pluralStringResource(id, count), formatArgs)

@Composable
@ReadOnlyComposable
fun stringArrayResource(id: Int): Array<String> = AppResources.stringArray(id, LocalAppLocale.current)

@Composable
@ReadOnlyComposable
fun colorResource(id: Int): Color = AppResources.color(id, isSystemInDarkTheme())

@Composable
@ReadOnlyComposable
fun dimensionResource(id: Int): Dp = AppResources.dimenDp(id).dp

@Composable
@ReadOnlyComposable
fun integerResource(id: Int): Int = AppResources.integer(id)

@Composable
@ReadOnlyComposable
fun booleanResource(id: Int): Boolean = AppResources.bool(id)

@Composable
fun painterResource(id: Int): Painter {
    // Android throws for an id that names no resource package (0, -1), so the preview fails as it does in Studio.
    // Magenta stays for a real drawable the browser build can't load.
    val pkg = id ushr 24
    if (pkg == 0 || pkg == 0xff) throw android.content.res.Resources.NotFoundException("Resource ID #0x" + id.toUInt().toString(16))
    val file = drawableFile(id, isSystemInDarkTheme()) ?: return remember { ColorPainter(Color.Magenta) }
    if (file.path.endsWith(".xml") || file.path.endsWith(".svg")) {
        val loaded = rememberUpdatedState(org.jetbrains.compose.resources.painterResource(file.resource()))
        // Coil can retain the fallback painter before Compose Resources finishes loading the vector.
        return remember(file.path) {
            object : Painter() {
                override val intrinsicSize: Size get() = loaded.value.intrinsicSize
                private var alpha = 1f
                private var colorFilter: ColorFilter? = null

                override fun applyAlpha(alpha: Float): Boolean {
                    this.alpha = alpha
                    return true
                }

                override fun applyColorFilter(colorFilter: ColorFilter?): Boolean {
                    this.colorFilter = colorFilter
                    return true
                }

                override fun DrawScope.onDraw() {
                    with(loaded.value) { draw(size, alpha, colorFilter) }
                }
            }
        }
    }
    return file.bitmapPainter()
}

@Composable
fun ImageVector.Companion.vectorResource(id: Int): ImageVector {
    val file = drawableFile(id, isSystemInDarkTheme()) ?: error("No drawable ${AppResources.name(id)}")
    return org.jetbrains.compose.resources.vectorResource(file.resource())
}

@Composable
fun ImageBitmap.Companion.imageResource(id: Int): ImageBitmap {
    val file = drawableFile(id, isSystemInDarkTheme()) ?: error("No drawable ${AppResources.name(id)}")
    return file.imageAtDensity()
}
