package androidx.activity

import android.app.Activity
import android.content.Intent
import androidx.core.util.Consumer
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import kotlinx.coroutines.Runnable

open class ComponentActivity(locale: String = "", night: Boolean = false) : Activity(locale, night), OnBackPressedDispatcherOwner {
    private val newIntentListeners = mutableListOf<Consumer<Intent>>()
    override val lifecycle: Lifecycle = LifecycleRegistry.createUnsafe(this).apply {
        currentState = Lifecycle.State.RESUMED
    }
    override val onBackPressedDispatcher = OnBackPressedDispatcher(Runnable { super.onBackPressed() })

    override fun onBackPressed() = onBackPressedDispatcher.onBackPressed()

    fun addOnNewIntentListener(listener: Consumer<Intent>) {
        newIntentListeners.add(listener)
    }

    fun removeOnNewIntentListener(listener: Consumer<Intent>) {
        newIntentListeners.remove(listener)
    }

    // Wasm represents the nullable framework and non-null AndroidX signatures separately.
    override fun onNewIntent(intent: Intent?) {
        if (intent != null) onNewIntent(intent)
    }

    protected open fun onNewIntent(intent: Intent) {
        newIntentListeners.toList().forEach { it.accept(intent) }
    }

    open fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {}
}
