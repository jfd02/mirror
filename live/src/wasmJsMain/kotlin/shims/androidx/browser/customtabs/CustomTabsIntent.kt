package androidx.browser.customtabs

import android.content.Context
import android.net.Uri
import kotlinx.browser.window

class CustomTabColorSchemeParams private constructor(val toolbarColor: Int?) {
    class Builder {
        private var toolbarColor: Int? = null
        fun setToolbarColor(color: Int): Builder = apply { toolbarColor = color or 0xff000000.toInt() }
        fun build(): CustomTabColorSchemeParams = CustomTabColorSchemeParams(toolbarColor)
    }
}

class CustomTabsIntent private constructor(val colorScheme: CustomTabColorSchemeParams?) {
    class Builder {
        private var colorScheme: CustomTabColorSchemeParams? = null
        fun setDefaultColorSchemeParams(params: CustomTabColorSchemeParams): Builder = apply { colorScheme = params }
        fun build(): CustomTabsIntent = CustomTabsIntent(colorScheme)
    }

    fun launchUrl(context: Context, uri: Uri) {
        require(uri.scheme.equals("https", true) || uri.scheme.equals("http", true)) { "Expected an HTTP(S) URL" }
        window.open(uri.toString(), "_blank", "noopener,noreferrer")
    }
}
