package android.view.accessibility

class AccessibilityEvent {
    var eventType: Int = 0

    companion object {
        const val TYPE_VIEW_CLICKED = 1

        fun obtain(): AccessibilityEvent = AccessibilityEvent()
        fun obtain(eventType: Int): AccessibilityEvent = obtain().apply { this.eventType = eventType }
    }
}
