package androidx.lifecycle

import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

/** Holds the current value for browser UI. Android's observer APIs are platform-specific. */
open class LiveData<T> private constructor(initialValue: T?, initialized: Boolean) {
    private val state = mutableStateOf(initialValue)

    protected constructor() : this(null, false)
    protected constructor(value: T) : this(value, true)

    var isInitialized by mutableStateOf(initialized)
        private set

    open var value: T?
        get() = state.value
        protected set(value) {
            state.value = value
            isInitialized = true
        }
}

open class MutableLiveData<T> : LiveData<T> {
    constructor() : super()
    constructor(value: T) : super(value)

    public override var value: T?
        get() = super.value
        set(value) { super.value = value }
}
