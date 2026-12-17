package androidx.metrics.performance

import android.view.View

class PerformanceMetricsState internal constructor() {
    private val state = linkedMapOf<String, String>()

    fun putState(key: String, value: String) {
        state[key] = value
    }

    fun removeState(key: String) {
        state.remove(key)
    }

    // Android exposes null until a JankStats collector is attached to this hierarchy.
    class Holder internal constructor(var state: PerformanceMetricsState? = null)

    companion object {
        fun getHolderForHierarchy(view: View): Holder = view.performanceMetrics
    }
}
