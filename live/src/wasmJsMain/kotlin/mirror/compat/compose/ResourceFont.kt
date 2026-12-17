@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")

package mirror.compat.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font as LoadedFont
import mirror.live.AppResources
import org.jetbrains.compose.resources.Font as ComposeFont
import org.jetbrains.compose.resources.FontResource
import org.jetbrains.compose.resources.getResourceItemByEnvironment
import org.jetbrains.compose.resources.rememberResourceEnvironment

@Composable
fun Font(
    resource: FontResource,
    weight: FontWeight = FontWeight.Normal,
    style: FontStyle = FontStyle.Normal,
    variationSettings: FontVariation.Settings = FontVariation.Settings(weight, style),
): Font {
    val environment = rememberResourceEnvironment()
    val path = remember(resource, environment) { resource.getResourceItemByEnvironment(environment).path }
    val bytes = AppResources.composeFontData(path) ?: return ComposeFont(resource, weight, style, variationSettings)
    // Android resolves packaged fonts on the first composition. A temporary fallback in the
    // browser can otherwise be retained when callers remember their typography.
    return remember(path, weight, style, variationSettings) { LoadedFont(path, bytes, weight, style, variationSettings) }
}
