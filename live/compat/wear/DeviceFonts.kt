package androidx.compose.ui.text.font

import android.graphics.Typeface
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.platform.SystemFont

value class DeviceFontFamilyName(val name: String)

@OptIn(ExperimentalTextApi::class)
fun Font(
    familyName: DeviceFontFamilyName,
    weight: FontWeight = FontWeight.Normal,
    style: FontStyle = FontStyle.Normal,
    variationSettings: FontVariation.Settings = FontVariation.Settings(weight, style),
): Font = SystemFont(familyName.name, weight, style, variationSettings)

fun FontFamily.Resolver.resolveAsTypeface(
    fontFamily: FontFamily?,
    fontWeight: FontWeight,
    fontStyle: FontStyle,
    fontSynthesis: FontSynthesis,
): State<Typeface> {
    val resolved = resolve(fontFamily, fontWeight, fontStyle, fontSynthesis)
    return derivedStateOf {
        resolved.value as? Typeface ?: Typeface.create(
            Typeface.DEFAULT, fontWeight.weight, fontStyle == FontStyle.Italic,
        )
    }
}
