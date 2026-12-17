package mirror.live

import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType

internal class PreviewHapticFeedback(private val view: View) : HapticFeedback {
    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
        val constant = when (hapticFeedbackType) {
            HapticFeedbackType.Confirm -> HapticFeedbackConstants.CONFIRM
            HapticFeedbackType.ContextClick -> HapticFeedbackConstants.CONTEXT_CLICK
            HapticFeedbackType.GestureEnd -> HapticFeedbackConstants.GESTURE_END
            HapticFeedbackType.GestureThresholdActivate -> HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE
            HapticFeedbackType.KeyboardTap -> HapticFeedbackConstants.KEYBOARD_TAP
            HapticFeedbackType.LongPress -> HapticFeedbackConstants.LONG_PRESS
            HapticFeedbackType.Reject -> HapticFeedbackConstants.REJECT
            HapticFeedbackType.SegmentFrequentTick -> HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
            HapticFeedbackType.SegmentTick -> HapticFeedbackConstants.SEGMENT_TICK
            HapticFeedbackType.TextHandleMove -> HapticFeedbackConstants.TEXT_HANDLE_MOVE
            HapticFeedbackType.ToggleOff -> HapticFeedbackConstants.TOGGLE_OFF
            HapticFeedbackType.ToggleOn -> HapticFeedbackConstants.TOGGLE_ON
            HapticFeedbackType.VirtualKey -> HapticFeedbackConstants.VIRTUAL_KEY
            else -> return
        }
        view.performHapticFeedback(constant)
    }
}

internal fun hapticFeedbackName(constant: Int): String? = when (constant) {
    HapticFeedbackConstants.NO_HAPTICS -> null
    HapticFeedbackConstants.LONG_PRESS -> "Long press"
    HapticFeedbackConstants.VIRTUAL_KEY -> "Virtual key"
    HapticFeedbackConstants.KEYBOARD_TAP -> "Keyboard tap"
    HapticFeedbackConstants.CLOCK_TICK -> "Clock tick"
    HapticFeedbackConstants.CALENDAR_DATE -> "Calendar date"
    HapticFeedbackConstants.CONTEXT_CLICK -> "Context click"
    HapticFeedbackConstants.KEYBOARD_RELEASE -> "Keyboard release"
    HapticFeedbackConstants.VIRTUAL_KEY_RELEASE -> "Virtual key release"
    HapticFeedbackConstants.TEXT_HANDLE_MOVE -> "Text handle move"
    HapticFeedbackConstants.DRAG_CROSSING -> "Drag crossing"
    HapticFeedbackConstants.GESTURE_START -> "Gesture start"
    HapticFeedbackConstants.GESTURE_END -> "Gesture end"
    HapticFeedbackConstants.EDGE_SQUEEZE -> "Edge squeeze"
    HapticFeedbackConstants.EDGE_RELEASE -> "Edge release"
    HapticFeedbackConstants.CONFIRM -> "Confirm"
    HapticFeedbackConstants.REJECT -> "Reject"
    HapticFeedbackConstants.SCROLL_TICK -> "Scroll tick"
    HapticFeedbackConstants.SCROLL_ITEM_FOCUS -> "Scroll item focus"
    HapticFeedbackConstants.SCROLL_LIMIT -> "Scroll limit"
    HapticFeedbackConstants.TOGGLE_ON -> "Toggle on"
    HapticFeedbackConstants.TOGGLE_OFF -> "Toggle off"
    HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE -> "Gesture threshold activate"
    HapticFeedbackConstants.GESTURE_THRESHOLD_DEACTIVATE -> "Gesture threshold deactivate"
    HapticFeedbackConstants.DRAG_START -> "Drag start"
    HapticFeedbackConstants.SEGMENT_TICK -> "Segment tick"
    HapticFeedbackConstants.SEGMENT_FREQUENT_TICK -> "Segment frequent tick"
    HapticFeedbackConstants.SAFE_MODE_ENABLED -> "Safe mode enabled"
    HapticFeedbackConstants.ASSISTANT_BUTTON -> "Assistant button"
    HapticFeedbackConstants.LONG_PRESS_POWER_BUTTON -> "Long press power button"
    HapticFeedbackConstants.BIOMETRIC_CONFIRM -> "Biometric confirm"
    HapticFeedbackConstants.BIOMETRIC_REJECT -> "Biometric reject"
    else -> "Feedback $constant"
}
