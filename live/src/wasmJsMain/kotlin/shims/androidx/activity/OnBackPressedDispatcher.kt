package androidx.activity

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.Runnable

interface OnBackPressedDispatcherOwner : LifecycleOwner {
    val onBackPressedDispatcher: OnBackPressedDispatcher
}

abstract class OnBackPressedCallback(var isEnabled: Boolean) {
    internal val cancellers = mutableListOf<() -> Unit>()
    abstract fun handleOnBackPressed()
    fun remove() = cancellers.toList().forEach { it() }
}

class OnBackPressedDispatcher(private val fallbackOnBackPressed: Runnable? = null) {
    private class Registration(val callback: OnBackPressedCallback, val lifecycle: Lifecycle?)
    private val callbacks = mutableListOf<Registration>()

    fun addCallback(onBackPressedCallback: OnBackPressedCallback) = register(onBackPressedCallback, null)

    fun addCallback(owner: LifecycleOwner, onBackPressedCallback: OnBackPressedCallback) {
        if (owner.lifecycle.currentState != Lifecycle.State.DESTROYED) register(onBackPressedCallback, owner.lifecycle)
    }

    private fun register(callback: OnBackPressedCallback, lifecycle: Lifecycle?) {
        val registration = Registration(callback, lifecycle)
        lateinit var remove: () -> Unit
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_DESTROY) remove()
        }
        remove = {
            callbacks.remove(registration)
            lifecycle?.removeObserver(observer)
            callback.cancellers.remove(remove)
        }
        callbacks.add(registration)
        callback.cancellers.add(remove)
        lifecycle?.addObserver(observer)
    }

    private fun lastEnabled() = callbacks.lastOrNull {
        it.callback.isEnabled && it.lifecycle?.currentState?.isAtLeast(Lifecycle.State.STARTED) != false
    }?.callback

    fun hasEnabledCallbacks(): Boolean = lastEnabled() != null

    fun onBackPressed() {
        val callback = lastEnabled()
        if (callback == null) fallbackOnBackPressed?.run() else callback.handleOnBackPressed()
    }
}

fun OnBackPressedDispatcher.addCallback(
    owner: LifecycleOwner? = null,
    enabled: Boolean = true,
    onBackPressed: OnBackPressedCallback.() -> Unit,
): OnBackPressedCallback = object : OnBackPressedCallback(enabled) {
    override fun handleOnBackPressed() = onBackPressed(this)
}.also {
    if (owner == null) addCallback(it) else addCallback(owner, it)
}
