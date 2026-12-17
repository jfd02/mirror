package androidx.compose.ui.text.googlefonts

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontLoadingStrategy
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight

class GoogleFont(val name: String, val bestEffort: Boolean = true) {
    class Provider(val providerAuthority: String, val providerPackage: String, val certificates: Int)
}

// The Play Services font provider is unavailable on the web. Mark the font optional so
// Compose resolves the next font in the family's fallback list, usually an app resource.
fun Font(
    googleFont: GoogleFont,
    fontProvider: GoogleFont.Provider,
    weight: FontWeight = FontWeight.Normal,
    style: FontStyle = FontStyle.Normal,
): Font = UnavailableProviderFont(googleFont.name, fontProvider.providerAuthority, weight, style)

private data class UnavailableProviderFont(
    val name: String,
    val authority: String,
    override val weight: FontWeight,
    override val style: FontStyle,
) : Font {
    override val loadingStrategy = FontLoadingStrategy.OptionalLocal
}
