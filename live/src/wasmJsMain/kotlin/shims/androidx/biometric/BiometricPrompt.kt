package androidx.biometric

import androidx.fragment.app.FragmentActivity
import java.util.concurrent.Executor

/** Android's biometric hardware prompt has no provider in the preview host. */
class BiometricPrompt(
    activity: FragmentActivity,
    private val executor: Executor,
    private val callback: AuthenticationCallback,
) {
    fun authenticate(promptInfo: PromptInfo) {
        executor.execute {
            callback.onAuthenticationError(ERROR_HW_NOT_PRESENT, "No biometric hardware provider")
        }
    }

    abstract class AuthenticationCallback {
        open fun onAuthenticationSucceeded(result: AuthenticationResult) = Unit
        open fun onAuthenticationError(errorCode: Int, errString: CharSequence) = Unit
    }

    class AuthenticationResult private constructor()

    class PromptInfo private constructor(
        val title: CharSequence,
        val subtitle: CharSequence?,
        val allowedAuthenticators: Int,
    ) {
        class Builder {
            private var title: CharSequence = ""
            private var subtitle: CharSequence? = null
            private var allowedAuthenticators = 0

            fun setTitle(title: CharSequence): Builder = apply { this.title = title }
            fun setSubtitle(subtitle: CharSequence?): Builder = apply { this.subtitle = subtitle }
            fun setAllowedAuthenticators(authenticators: Int): Builder = apply { allowedAuthenticators = authenticators }

            fun build(): PromptInfo {
                require(title.isNotEmpty()) { "Title must be set and non-empty" }
                return PromptInfo(title, subtitle, allowedAuthenticators)
            }
        }
    }

    companion object {
        const val ERROR_LOCKOUT = 7
        const val ERROR_LOCKOUT_PERMANENT = 9
        const val ERROR_NO_BIOMETRICS = 11
        const val ERROR_HW_NOT_PRESENT = 12
        const val ERROR_NO_DEVICE_CREDENTIAL = 14
    }
}

class BiometricManager private constructor() {
    object Authenticators {
        const val BIOMETRIC_STRONG = 0x000F
        const val BIOMETRIC_WEAK = 0x00FF
        const val DEVICE_CREDENTIAL = 1 shl 15
    }
}
