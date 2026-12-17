// Android's Font(resId): the bytes were fetched before the first composition, so this stays synchronous.
package androidx.compose.ui.text.font

import android.os.VirtualFiles
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.platform.LoadedFont
import mirror.live.AppResources
import java.io.File
import java.io.IOException

@OptIn(ExperimentalTextApi::class)
fun Font(resId: Int, weight: FontWeight = FontWeight.Normal, style: FontStyle = FontStyle.Normal): Font =
    Font(resId, weight, style, variationSettings = FontVariation.Settings())

fun Font(resId: Int, weight: FontWeight, style: FontStyle, loadingStrategy: FontLoadingStrategy): Font =
    Font(resId, weight, style)

@OptIn(ExperimentalTextApi::class)
fun Font(
    resId: Int,
    weight: FontWeight = FontWeight.Normal,
    style: FontStyle = FontStyle.Normal,
    loadingStrategy: FontLoadingStrategy = FontLoadingStrategy.Blocking,
    variationSettings: FontVariation.Settings,
): Font {
    val path = AppResources.fontPath(resId, weight, style) ?: error("No font resource ${AppResources.name(resId)}")
    return LoadedFont("res:$path:${weight.weight}:$style", { AppResources.fontData(path) }, weight, style, variationSettings)
}

// A file-backed family can use files already staged in the browser's virtual filesystem.
@OptIn(ExperimentalTextApi::class)
fun Font(
    file: File,
    weight: FontWeight = FontWeight.Normal,
    style: FontStyle = FontStyle.Normal,
    variationSettings: FontVariation.Settings = FontVariation.Settings(),
): Font = LoadedFont(
    "file:${file.path}",
    { VirtualFiles.read(file.path) ?: throw IOException("No preview font at ${file.path}") },
    weight,
    style,
    variationSettings,
)
