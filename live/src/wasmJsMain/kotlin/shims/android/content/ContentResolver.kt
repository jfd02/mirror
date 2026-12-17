package android.content

import android.database.ContentObserver
import android.net.Uri

class ContentResolver internal constructor() {
    private val motionObservers = mutableMapOf<ContentObserver, JsAny>()

    fun registerContentObserver(uri: Uri, notifyForDescendants: Boolean, observer: ContentObserver) {
        if (uri.toString() == "content://settings/global/reduce_motion" && observer !in motionObservers) {
            motionObservers[observer] = observeReducedMotion { observer.onChange(false, uri) }
        }
    }

    fun unregisterContentObserver(observer: ContentObserver) {
        motionObservers.remove(observer)?.let(::stopObserving)
    }
}

private fun observeReducedMotion(change: () -> Unit): JsAny =
    js("(() => { const query = matchMedia('(prefers-reduced-motion: reduce)'); query.addEventListener('change', change); return () => query.removeEventListener('change', change); })()")

private fun stopObserving(remove: JsAny): Unit = js("remove()")
