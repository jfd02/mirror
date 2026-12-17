package android.security

import android.app.Activity
import kotlinx.browser.window

object KeyChain {
    /** The browser has no Android client-key store. Report that no alias was selected. */
    @Suppress("UNUSED_PARAMETER")
    fun choosePrivateKeyAlias(
        activity: Activity,
        response: (String?) -> Unit,
        keyTypes: Array<String>?,
        issuers: Array<Any>?,
        host: String?,
        port: Int,
        alias: String?,
    ) {
        window.setTimeout({
            response(null)
            null
        }, 0)
    }
}
